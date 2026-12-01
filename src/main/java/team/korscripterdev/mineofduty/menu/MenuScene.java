package team.korscripterdev.mineofduty.menu;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.World;

/**
 * Live 3D backdrop of the title menu: a slow dolly down a rain-soaked, overgrown avenue at dusk with the
 * Spire on the horizon. After the ending it shows the restored world in clear weather instead.
 */
public final class MenuScene implements GameEngine.CameraDriver {
	public static final Vec3 FOCUS = new Vec3(150f, 0f, -230f);
	private final World world;
	private float t;
	private final boolean restored;

	public MenuScene(World world, boolean restored) {
		this.world = world;
		this.restored = restored;
		world.weather.set(restored ? WeatherSystem.Type.CLEAR : WeatherSystem.Type.RAIN, true);
		world.weather.setLocked(true);
		world.setTimeOfDay(restored ? 8.5f : 18.4f);
	}

	@Override
	public void update(Camera cam, float dt) {
		t += dt;
		float cycle = (t * 0.6f) % 120f;
		float z = -170f - cycle;
		float x = 146.5f + (float) Math.sin(t * 0.07f) * 2.2f;
		float y = world.terrain.height(x, z) + 1.9f + (float) Math.sin(t * 0.21f) * 0.15f;
		cam.position.set(x, y, z);
		cam.yaw = (float) Math.atan2(150 - 0, 2600 - 230) * 0.25f + (float) Math.sin(t * 0.05f) * 0.08f;
		cam.pitch = 0.07f + (float) Math.sin(t * 0.11f) * 0.015f;
		cam.roll = 0f;
		cam.fovY = 62f * MathUtil.DEG2RAD;
	}

	public boolean restored() {
		return restored;
	}
}
