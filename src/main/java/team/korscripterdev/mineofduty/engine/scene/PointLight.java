package team.korscripterdev.mineofduty.engine.scene;

import team.korscripterdev.mineofduty.math.Vec3;

/** Point or spot light. Spot lights use {@link #direction} and {@link #coneCos}. */
public final class PointLight {
	public final Vec3 position = new Vec3();
	public final Vec3 direction = new Vec3(0, -1, 0);
	public float r = 1f, g = 0.8f, b = 0.6f;
	public float intensity = 10f;
	public float range = 12f;
	public boolean spot;
	public float coneCos = 0.8f;
	public boolean enabled = true;
	/** Flicker amount for broken fluorescent tubes and fires (0 = steady). */
	public float flicker;
	public float flickerSeed;
	/** Role marker used by systems that control groups of lights ("street", "orb", "interior"). */
	public String tag = "";

	public PointLight color(int rgb) {
		r = ((rgb >> 16) & 255) / 255f;
		g = ((rgb >> 8) & 255) / 255f;
		b = (rgb & 255) / 255f;
		return this;
	}

	public PointLight at(float x, float y, float z) {
		position.set(x, y, z);
		return this;
	}

	public PointLight power(float intensity, float range) {
		this.intensity = intensity;
		this.range = range;
		return this;
	}

	/** Brightness multiplier at time {@code t}, including flicker. */
	public float currentIntensity(float t) {
		if (flicker <= 0) return intensity;
		double n = Math.sin(t * 23.0 + flickerSeed * 13.0) * Math.sin(t * 7.3 + flickerSeed) + Math.sin(t * 61.0 + flickerSeed * 3.0) * 0.3;
		float off = n > 0.85 - flicker * 0.5 ? 0.15f : 1f;
		return intensity * off;
	}
}
