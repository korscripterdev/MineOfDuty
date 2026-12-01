package team.korscripterdev.mineofduty.engine.physics;

import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Kinematic capsule character: ground acceleration and friction, air control, gravity, jumping, step-up
 * onto curbs and stairs, slope limit and ground snapping. Designed to run at a fixed time step so movement
 * is identical at any frame rate.
 */
public final class CharacterController {
	public final Vec3 position = new Vec3();
	public final Vec3 velocity = new Vec3();
	public float radius = 0.35f;
	public float height = 1.75f;
	public float standingHeight = 1.75f;
	public float crouchHeight = 1.1f;
	public float stepHeight = 0.5f;
	public float maxSlopeY = 0.62f;
	public float gravity = 21f;
	public float jumpSpeed = 6.4f;
	public float groundAccel = 60f;
	public float airAccel = 8f;
	public float friction = 10f;
	public boolean onGround;
	public boolean crouching;
	public float groundHeight;
	/** Distance fallen since last grounded (for fall impact). */
	public float fallDistance;
	private float lastGroundY;
	public boolean noclip;

	/**
	 * @param wishX,wishZ desired horizontal direction (normalized or zero)
	 * @param speed       target speed in m/s
	 */
	public void step(CollisionWorld world, float dt, float wishX, float wishZ, float speed, boolean jump) {
		if (noclip) {
			position.add(wishX * speed * dt, 0, wishZ * speed * dt);
			velocity.set(wishX * speed, 0, wishZ * speed);
			return;
		}
		float targetH = crouching ? crouchHeight : standingHeight;
		if (!crouching && height < standingHeight) {
			// only stand up when there is room
			float ceiling = world.groundHeight(position.x, position.z, position.y + standingHeight + 0.2f, radius);
			if (ceiling > position.y + height + 0.05f && ceiling < position.y + standingHeight + 0.2f) targetH = height;
		}
		height = MathUtil.approach(height, targetH, dt * 6f);

		float vx = velocity.x, vz = velocity.z;
		if (onGround) {
			float spd = (float) Math.sqrt(vx * vx + vz * vz);
			if (spd > 0) {
				float drop = spd * friction * dt;
				float k = Math.max(spd - drop, 0) / spd;
				vx *= k;
				vz *= k;
			}
		}
		float accel = onGround ? groundAccel : airAccel;
		float cur = vx * wishX + vz * wishZ;
		float add = speed - cur;
		if (add > 0 && (wishX != 0 || wishZ != 0)) {
			float a = Math.min(accel * speed * dt, add);
			vx += wishX * a;
			vz += wishZ * a;
		}
		float vy = velocity.y;
		if (onGround && jump) {
			vy = jumpSpeed;
			onGround = false;
		}
		vy -= gravity * dt;
		vy = Math.max(vy, -55f);

		// horizontal move in substeps to avoid tunneling through thin walls
		float mx = vx * dt, mz = vz * dt;
		float len = (float) Math.sqrt(mx * mx + mz * mz);
		int sub = Math.max(1, (int) Math.ceil(len / (radius * 0.8f)));
		for (int i = 0; i < sub; i++) {
			float ox = position.x, oz = position.z;
			position.x += mx / sub;
			position.z += mz / sub;
			// slope limit on terrain
			if (onGround && world.terrainHeight(ox, oz) < position.y + 3f) {
				float hNew = world.terrainHeight(position.x, position.z);
				float rise = hNew - world.terrainHeight(ox, oz);
				float run = (float) Math.sqrt((position.x - ox) * (position.x - ox) + (position.z - oz) * (position.z - oz));
				if (run > 1e-5f && rise / run > 1.35f && hNew > position.y + stepHeight * 0.5f) {
					position.x = ox;
					position.z = oz;
					vx *= 0.3f;
					vz *= 0.3f;
					break;
				}
			}
			world.resolveCharacter(position, radius, height, onGround ? stepHeight : 0.05f);
		}
		// effective velocity after collisions
		if (dt > 0) {
			velocity.x = vx;
			velocity.z = vz;
		}

		position.y += vy * dt;
		float ground = world.groundHeight(position.x, position.z, position.y + (onGround ? stepHeight : 0.25f), radius * 0.9f);
		groundHeight = ground;
		boolean wasGround = onGround;
		if (position.y <= ground + (wasGround && vy <= 0 ? stepHeight * 0.6f : 0.0f)) {
			if (!wasGround) fallDistance = Math.max(0, lastGroundY - ground);
			position.y = ground;
			vy = Math.max(vy, 0f);
			if (vy == 0) {
				onGround = true;
				lastGroundY = ground;
			}
		} else {
			if (wasGround) lastGroundY = position.y;
			onGround = false;
		}
		// ceiling
		float ceilingProbe = position.y + height;
		if (vy > 0) {
			float above = world.groundHeight(position.x, position.z, ceilingProbe + 0.3f, radius * 0.5f);
			if (above > position.y + 0.6f && above < ceilingProbe + 0.3f) vy = 0;
		}
		velocity.y = vy;
	}

	public float eyeHeight() {
		return height - 0.12f;
	}

	public void teleport(float x, float y, float z) {
		position.set(x, y, z);
		velocity.set(0, 0, 0);
		onGround = false;
		lastGroundY = y;
	}
}
