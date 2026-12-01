package team.korscripterdev.mineofduty.engine.physics;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple rigid-body simulation for loose props (cans, debris, dropped items, shell casings): spheres with
 * gravity, drag, restitution and friction against terrain and box colliders. Bodies fall asleep when they
 * stop moving so a settled street costs nothing.
 */
public final class PhysicsWorld {
	public static final class Body {
		public final Vec3 position = new Vec3();
		public final Vec3 prevPosition = new Vec3();
		public final Vec3 velocity = new Vec3();
		public float radius = 0.15f;
		public float restitution = 0.35f;
		public float friction = 0.6f;
		public float spin;
		public float angle;
		public boolean asleep;
		public Object owner;
		float sleepTimer;
	}

	private final CollisionWorld world;
	private final List<Body> bodies = new ArrayList<>();
	public float gravity = 21f;

	public PhysicsWorld(CollisionWorld world) {
		this.world = world;
	}

	public Body add(Vec3 pos, Vec3 vel, float radius) {
		Body b = new Body();
		b.position.set(pos);
		b.prevPosition.set(pos);
		b.velocity.set(vel);
		b.radius = radius;
		bodies.add(b);
		return b;
	}

	public void remove(Body b) {
		bodies.remove(b);
	}

	public List<Body> bodies() {
		return bodies;
	}

	public int awakeCount() {
		int n = 0;
		for (Body b : bodies) if (!b.asleep) n++;
		return n;
	}

	public void step(float dt) {
		Vec3 push = new Vec3();
		for (Body b : bodies) {
			b.prevPosition.set(b.position);
			if (b.asleep) continue;
			b.velocity.y -= gravity * dt;
			b.velocity.mul(1f / (1f + 0.05f * dt));
			b.position.addScaled(b.velocity, dt);
			b.angle += b.spin * dt;
			// boxes
			for (BoxCollider c : world.near(b.position.x, b.position.z, b.radius + 0.5f)) {
				if (!c.solid) continue;
				float top = c.topAt(b.position.x, b.position.z);
				if (!Float.isNaN(top) && b.position.y - b.radius < top && b.position.y > top - 0.4f) {
					b.position.y = top + b.radius;
					bounce(b, 0, 1, 0);
					continue;
				}
				if (b.position.y > c.cy - c.hy && b.position.y < c.cy + c.hy && c.pushOutCircle(b.position.x, b.position.z, b.radius, push)) {
					b.position.add(push.x, 0, push.z);
					float l = (float) Math.sqrt(push.x * push.x + push.z * push.z);
					if (l > 1e-6f) bounce(b, push.x / l, 0, push.z / l);
				}
			}
			// terrain
			float g = world.terrainHeight(b.position.x, b.position.z);
			if (b.position.y - b.radius < g) {
				b.position.y = g + b.radius;
				float e = 0.5f;
				Vec3 n = new Vec3(world.terrainHeight(b.position.x - e, b.position.z) - world.terrainHeight(b.position.x + e, b.position.z), 2 * e,
						world.terrainHeight(b.position.x, b.position.z - e) - world.terrainHeight(b.position.x, b.position.z + e)).normalize();
				bounce(b, n.x, n.y, n.z);
			}
			if (b.velocity.lengthSquared() < 0.02f) {
				b.sleepTimer += dt;
				if (b.sleepTimer > 0.6f) {
					b.asleep = true;
					b.velocity.set(0, 0, 0);
				}
			} else {
				b.sleepTimer = 0;
			}
		}
	}

	private static void bounce(Body b, float nx, float ny, float nz) {
		float vn = b.velocity.x * nx + b.velocity.y * ny + b.velocity.z * nz;
		if (vn >= 0) return;
		// split into normal and tangential components
		float tx = b.velocity.x - vn * nx, ty = b.velocity.y - vn * ny, tz = b.velocity.z - vn * nz;
		float fr = 1f - b.friction * 0.5f;
		b.velocity.set(tx * fr - vn * nx * b.restitution, ty * fr - vn * ny * b.restitution, tz * fr - vn * nz * b.restitution);
		b.spin *= 0.7f;
	}

	/** Wakes bodies near a point (explosions, footsteps kicking debris). */
	public void impulse(Vec3 at, float radius, float strength) {
		for (Body b : bodies) {
			float d = b.position.distance(at);
			if (d < radius) {
				Vec3 dir = b.position.copy().sub(at).normalize();
				float k = strength * (1f - d / radius);
				b.velocity.add(dir.x * k, Math.abs(dir.y) * k + k * 0.4f, dir.z * k);
				b.spin += k * 4f;
				b.asleep = false;
				b.sleepTimer = 0;
			}
		}
	}

	public void clear() {
		bodies.clear();
	}
}
