package team.korscripterdev.mineofduty.engine.atmosphere;

import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Converts time of day, weather and infection into sun/moon direction, sky colors, ambient light and fog.
 * Colors are keyed at night, dawn, day and dusk and blended continuously; overcast weather desaturates
 * and darkens everything, and the infection adds a violet cast that the ending removes.
 */
public final class SkyModel {
	private static final float LATITUDE_TILT = 0.38f;

	private SkyModel() {
	}

	/** @param hours 0..24 */
	public static void evaluate(float hours, float cloudCover, float rain, float fogAmount, float infection, Environment env) {
		env.timeOfDay = hours;
		// sun travels east → south → west; elevation peaks at noon
		float dayAngle = (hours - 6f) / 24f * MathUtil.TAU;
		float sx = (float) Math.cos(dayAngle);
		float sy = (float) Math.sin(dayAngle);
		Vec3 sun = new Vec3(sx, sy * (1f - LATITUDE_TILT * 0.3f), -LATITUDE_TILT).normalize();
		float elevation = sun.y;
		float dayFactor = MathUtil.smoothstep(-0.12f, 0.12f, elevation);
		float twilight = 1f - Math.abs(MathUtil.smoothstep(-0.2f, 0.25f, elevation) * 2f - 1f);
		env.night = 1f - dayFactor;

		// light from the sun by day, the moon (opposite the sun) by night
		if (dayFactor > 0.02f) {
			env.sunDir.set(sun);
			float warm = MathUtil.smoothstep(0.35f, 0.02f, elevation);
			env.sunColor.set(MathUtil.lerp(1.0f, 1.0f, warm), MathUtil.lerp(0.96f, 0.62f, warm), MathUtil.lerp(0.9f, 0.35f, warm));
			env.sunIntensity = 3.4f * dayFactor * MathUtil.smoothstep(-0.05f, 0.15f, elevation);
		} else {
			Vec3 moon = new Vec3(-sun.x, Math.max(0.15f, -sun.y), -sun.z).normalize();
			env.sunDir.set(moon);
			env.sunColor.set(0.62f, 0.72f, 1.0f);
			env.sunIntensity = 0.22f * env.night;
		}
		float overcast = MathUtil.saturate(cloudCover * 0.8f + rain * 0.5f);
		env.sunIntensity *= 1f - overcast * 0.82f;

		Vec3 dayZenith = new Vec3(0.18f, 0.36f, 0.72f), dayHorizon = new Vec3(0.62f, 0.72f, 0.82f);
		Vec3 duskZenith = new Vec3(0.20f, 0.22f, 0.42f), duskHorizon = new Vec3(1.0f, 0.52f, 0.28f);
		Vec3 nightZenith = new Vec3(0.008f, 0.012f, 0.03f), nightHorizon = new Vec3(0.03f, 0.04f, 0.07f);
		Vec3 zenith = nightZenith.copy().lerp(dayZenith, dayFactor).lerp(duskZenith, twilight * 0.6f);
		Vec3 horizon = nightHorizon.copy().lerp(dayHorizon, dayFactor).lerp(duskHorizon, twilight * 0.7f);
		// overcast: grey and darker
		Vec3 grey = new Vec3(0.42f, 0.45f, 0.48f).mul(0.15f + 0.85f * dayFactor);
		zenith.lerp(grey, overcast * 0.85f);
		horizon.lerp(grey.copy().mul(1.15f), overcast * 0.8f);
		// infection tint
		Vec3 sick = new Vec3(0.30f, 0.24f, 0.36f).mul(0.2f + 0.8f * dayFactor);
		zenith.lerp(sick, infection * 0.28f);
		horizon.lerp(sick.copy().mul(1.3f), infection * 0.22f);
		env.zenith.set(zenith).mul(1.2f);
		env.horizon.set(horizon).mul(1.2f);

		env.groundAmbient.set(horizon).mul(0.35f).add(0.01f, 0.01f, 0.012f);
		env.cloudCover = MathUtil.saturate(cloudCover);
		env.cloudShadow = 0.45f * (1f - overcast) * dayFactor;

		env.fogColor.set(horizon).mul(0.85f).lerp(new Vec3(0.55f, 0.58f, 0.6f).mul(0.1f + 0.9f * dayFactor), overcast * 0.4f);
		env.fogDensity = 0.0018f + fogAmount * 0.03f + rain * 0.004f + infection * 0.002f;
		env.fogHeightFalloff = 0.035f + (1f - fogAmount) * 0.03f;
		env.fogSunScatter = 0.25f + (1f - overcast) * 0.6f;
		env.volumetric = (0.25f + fogAmount * 0.5f + twilight * 0.4f) * (1f - overcast * 0.6f);
		env.infection = infection;
	}
}
