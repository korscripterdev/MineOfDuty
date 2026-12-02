package team.korscripterdev.mineofduty.hud;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * First-person camera: interpolated eye position, head bob tied to footsteps, recoil kick, aim zoom,
 * landing dip and damage shake (scaled by the accessibility camera-shake setting), and a lowered view
 * while downed.
 */
public final class PlayerCamera implements GameEngine.CameraDriver {
	private final GameEngine engine;
	private float bobPhase;
	private float bob;
	private float shake;
	private float landDip;
	private boolean wasGrounded = true;
	private float currentFov = 80f;

	public PlayerCamera(GameEngine engine) {
		this.engine = engine;
	}

	public void addShake(float amount) {
		shake = Math.min(1f, shake + amount);
	}

	@Override
	public void update(Camera cam, float dt) {
		GameSession s = engine.session();
		if (s == null) return;
		Player p = s.player();
		Vec3 pos = p.renderPosition(s.renderAlpha(), new Vec3());
		float speed = p.controller.velocity.horizontalLength();
		boolean grounded = p.controller.onGround;
		if (grounded && !wasGrounded) landDip = Math.min(0.25f, Math.abs(p.controller.velocity.y) * 0.02f + 0.06f);
		wasGrounded = grounded;
		landDip = MathUtil.approach(landDip, 0, dt * 0.8f);
		if (grounded && speed > 0.5f) bobPhase += dt * speed * 1.7f;
		float bobTarget = grounded ? Math.min(1f, speed / 6f) : 0f;
		bob += (bobTarget - bob) * MathUtil.damp(8f, dt);
		float shakeScale = engine.settings().accessibility.cameraShake;
		if (s.hurtFlash() > 0.9f) addShake(0.35f);
		shake = Math.max(0, shake - dt * 2.5f);
		float sx = (float) Math.sin(engine.frameCount() * 1.7f) * shake * 0.02f * shakeScale;
		float sy = (float) Math.cos(engine.frameCount() * 2.3f) * shake * 0.02f * shakeScale;
		float eye = p.downed ? 0.35f : p.controller.eyeHeight();
		float bobY = (float) Math.abs(Math.sin(bobPhase * Math.PI)) * 0.045f * bob * shakeScale;
		float bobX = (float) Math.sin(bobPhase * Math.PI) * 0.03f * bob * shakeScale;
		cam.position.set(pos.x + (float) Math.cos(p.yaw) * bobX, pos.y + eye + bobY - landDip, pos.z - (float) Math.sin(p.yaw) * bobX);
		cam.yaw = p.yaw + sx;
		cam.pitch = MathUtil.clamp(p.pitch + p.recoil * 0.035f + sy, -1.5f, 1.5f);
		cam.roll = p.downed ? 0.35f : (float) Math.sin(bobPhase * Math.PI) * 0.004f * bob * shakeScale;
		float fov = engine.settings().controls.fov;
		float target = MathUtil.lerp(fov, fov * 0.72f, p.aimBlend) + (speed > 5.5f ? 4f : 0f);
		currentFov += (target - currentFov) * MathUtil.damp(10f, dt);
		cam.fovY = currentFov * MathUtil.DEG2RAD * 0.75f;
		cam.near = 0.06f;
	}
}
