package team.korscripterdev.mineofduty.entity;

import team.korscripterdev.mineofduty.engine.animation.CharacterAnimator;
import team.korscripterdev.mineofduty.engine.animation.CharacterModel;
import team.korscripterdev.mineofduty.engine.collision.CapsuleBody;
import team.korscripterdev.mineofduty.engine.physics.CharacterController;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * A simulated character (player, survivor, infected). Holds physics, health and the optional visual
 * model; models are only attached while the actor is close enough to be seen (AI level of detail).
 */
public abstract class Actor {
	public final String id;
	public final CharacterController controller = new CharacterController();
	public final CapsuleBody body;
	public final CharacterAnimator animator;
	public CharacterModel model;
	public float facing;
	public float health = 100f;
	public float maxHealth = 100f;
	/** Previous fixed-step position for render interpolation. */
	public final Vec3 prevPosition = new Vec3();

	protected Actor(String id) {
		this.id = id;
		this.body = new CapsuleBody(this);
		this.animator = new CharacterAnimator((id.hashCode() & 0xFFFF) / 65535f);
	}

	public Vec3 position() {
		return controller.position;
	}

	public boolean alive() {
		return health > 0f;
	}

	public void heal(float amount) {
		health = Math.min(maxHealth, health + amount);
	}

	public Vec3 eyePosition(Vec3 out) {
		return out.set(controller.position).add(0, controller.eyeHeight(), 0);
	}

	public void syncBody() {
		body.position.set(controller.position);
		body.height = controller.height;
		body.radius = controller.radius;
	}

	/** Render position interpolated between fixed simulation steps. */
	public Vec3 renderPosition(float alpha, Vec3 out) {
		return out.set(prevPosition).lerp(controller.position, alpha);
	}

	public float distanceTo(Actor o) {
		return controller.position.distance(o.controller.position);
	}
}
