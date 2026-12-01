package team.korscripterdev.mineofduty.engine.atmosphere;

import team.korscripterdev.mineofduty.math.Vec3;

/** Lighting and atmosphere values for one frame, produced by {@link SkyModel} and the weather system. */
public final class Environment {
	public final Vec3 sunDir = new Vec3(0.3f, 0.8f, 0.2f);
	public float sunIntensity = 3f;
	public final Vec3 sunColor = new Vec3(1f, 0.95f, 0.85f);
	public float night;
	public final Vec3 zenith = new Vec3(0.2f, 0.35f, 0.6f);
	public final Vec3 horizon = new Vec3(0.6f, 0.7f, 0.8f);
	public final Vec3 groundAmbient = new Vec3(0.12f, 0.12f, 0.1f);
	public final Vec3 fogColor = new Vec3(0.5f, 0.55f, 0.6f);
	public float fogDensity = 0.004f;
	public float fogHeightFalloff = 0.05f;
	public float fogBaseHeight = 0f;
	public float fogSunScatter = 0.6f;
	public float volumetric = 0.5f;
	public float cloudCover = 0.3f;
	public float cloudShadow = 0.4f;
	public final Vec3 wind = new Vec3(1f, 0f, 0.3f);
	public float gust;
	public float wetness;
	public float rain;
	public float puddles;
	public float snow;
	public float lightning;
	/** 1 = fully infected world, 0 = restored. */
	public float infection = 1f;
	/** Radius of the ending's restoration wave in meters; negative when inactive. */
	public float restorationRadius = -1f;
	public final Vec3 towerTop = new Vec3(0, 400, -2600);
	public float orbCorruption = 1f;
	public float timeOfDay = 9f;

	public void set(Environment o) {
		sunDir.set(o.sunDir);
		sunIntensity = o.sunIntensity;
		sunColor.set(o.sunColor);
		night = o.night;
		zenith.set(o.zenith);
		horizon.set(o.horizon);
		groundAmbient.set(o.groundAmbient);
		fogColor.set(o.fogColor);
		fogDensity = o.fogDensity;
		fogHeightFalloff = o.fogHeightFalloff;
		fogBaseHeight = o.fogBaseHeight;
		fogSunScatter = o.fogSunScatter;
		volumetric = o.volumetric;
		cloudCover = o.cloudCover;
		cloudShadow = o.cloudShadow;
		wind.set(o.wind);
		gust = o.gust;
		wetness = o.wetness;
		rain = o.rain;
		puddles = o.puddles;
		snow = o.snow;
		lightning = o.lightning;
		infection = o.infection;
		restorationRadius = o.restorationRadius;
		towerTop.set(o.towerTop);
		orbCorruption = o.orbCorruption;
		timeOfDay = o.timeOfDay;
	}
}
