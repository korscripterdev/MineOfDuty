package team.korscripterdev.mineofduty.engine.renderer;

import team.korscripterdev.mineofduty.engine.atmosphere.Environment;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.gl.UniformBuffer;
import team.korscripterdev.mineofduty.engine.scene.PointLight;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Fills the Frame, Lights and Shadows uniform buffers (layouts mirror common/frame.glsl and lighting.glsl). */
public final class FrameUniforms {
	public static final int MAX_LIGHTS = 32;
	private static final int VEC_BASE = 7 * 64;

	private final UniformBuffer frame = new UniformBuffer(VEC_BASE + 14 * 16, UniformBuffer.FRAME);
	private final UniformBuffer lights = new UniformBuffer(MAX_LIGHTS * 16 * 3 + 16, UniformBuffer.LIGHTS);
	private final UniformBuffer shadows = new UniformBuffer(3 * 64 + 32, UniformBuffer.SHADOWS);
	private int activeLights;

	public void writeFrame(Camera cam, Environment env, float time, int width, int height, int frameIndex, float envMaxLod) {
		frame.mat4(0, cam.view).mat4(64, cam.proj).mat4(128, cam.viewProj).mat4(192, cam.invView).mat4(256, cam.invProj).mat4(320, cam.invViewProj).mat4(384, cam.prevViewProj);
		vec(0, cam.position.x, cam.position.y, cam.position.z, time);
		vec(1, env.sunDir.x, env.sunDir.y, env.sunDir.z, env.sunIntensity);
		vec(2, env.sunColor.x, env.sunColor.y, env.sunColor.z, env.night);
		vec(3, env.zenith.x, env.zenith.y, env.zenith.z, env.infection);
		vec(4, env.horizon.x, env.horizon.y, env.horizon.z, env.restorationRadius);
		vec(5, env.groundAmbient.x, env.groundAmbient.y, env.groundAmbient.z, env.cloudShadow);
		vec(6, env.fogColor.x, env.fogColor.y, env.fogColor.z, env.fogDensity);
		vec(7, env.fogHeightFalloff, env.fogBaseHeight, env.fogSunScatter, env.volumetric);
		vec(8, env.wetness, env.rain, env.puddles, env.snow);
		vec(9, env.wind.x, env.wind.y, env.wind.z, env.gust);
		vec(10, width, height, 1f / width, 1f / height);
		vec(11, cam.near, cam.far, (float) Math.tan(cam.fovY * 0.5f), cam.aspect());
		vec(12, env.lightning, env.cloudCover, frameIndex % 1024, envMaxLod);
		vec(13, env.towerTop.x, env.towerTop.y, env.towerTop.z, env.orbCorruption);
		frame.upload();
	}

	private void vec(int i, float x, float y, float z, float w) {
		frame.vec4(VEC_BASE + i * 16, x, y, z, w);
	}

	/** Picks the lights most relevant to the camera and uploads them. Returns the selected list. */
	public List<PointLight> writeLights(List<PointLight> all, Vec3 eye, float time, team.korscripterdev.mineofduty.math.Frustum frustum) {
		List<PointLight> candidates = new ArrayList<>();
		for (PointLight l : all) {
			if (!l.enabled) continue;
			if (l.position.distance(eye) - l.range > 120f) continue;
			if (frustum != null && !frustum.testSphere(l.position.x, l.position.y, l.position.z, l.range)) continue;
			candidates.add(l);
		}
		candidates.sort((a, b) -> Float.compare(a.position.distance(eye) - a.range, b.position.distance(eye) - b.range));
		int n = Math.min(MAX_LIGHTS, candidates.size());
		for (int i = 0; i < n; i++) {
			PointLight l = candidates.get(i);
			float in = l.currentIntensity(time);
			lights.vec4(i * 16, l.position.x, l.position.y, l.position.z, l.range);
			lights.vec4(MAX_LIGHTS * 16 + i * 16, l.r * in, l.g * in, l.b * in, l.spot ? 1f : 0f);
			lights.vec4(MAX_LIGHTS * 32 + i * 16, l.direction.x, l.direction.y, l.direction.z, l.coneCos);
		}
		lights.vec4(MAX_LIGHTS * 48, n, 0.12f, 0, 0);
		lights.upload();
		activeLights = n;
		return candidates.subList(0, n);
	}

	public void writeShadows(Mat4[] matrices, float[] splits, boolean enabled, float texel, float bias, float softness) {
		for (int i = 0; i < 3; i++) shadows.mat4(i * 64, matrices[i]);
		shadows.vec4(192, splits[0], splits[1], splits[2], enabled ? 1f : 0f);
		shadows.vec4(208, texel, bias, softness, 3);
		shadows.upload();
	}

	public void bindAll() {
		frame.bind();
		lights.bind();
		shadows.bind();
	}

	public int activeLights() {
		return activeLights;
	}

	public void dispose() {
		frame.dispose();
		lights.dispose();
		shadows.dispose();
	}
}
