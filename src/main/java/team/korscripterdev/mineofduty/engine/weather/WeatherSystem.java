package team.korscripterdev.mineofduty.engine.weather;

import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Rng;

/**
 * Weather state machine. Weather types blend smoothly into each other; surface wetness and puddles
 * accumulate while it rains and dry slowly afterwards. Storms produce lightning strikes that other
 * systems (audio, NPC reactions) can listen to. Snow replaces rain in cold regions.
 */
public final class WeatherSystem {
	public enum Type {
		CLEAR(0.12f, 0f, 0.05f, 0.6f), CLOUDY(0.65f, 0f, 0.12f, 1.0f), RAIN(0.85f, 0.75f, 0.2f, 1.4f),
		STORM(1.0f, 1.0f, 0.25f, 2.6f), FOG(0.5f, 0f, 1.0f, 0.3f), SNOW(0.8f, 0.6f, 0.35f, 1.2f);

		public final float clouds, precipitation, fog, wind;

		Type(float clouds, float precipitation, float fog, float wind) {
			this.clouds = clouds;
			this.precipitation = precipitation;
			this.fog = fog;
			this.wind = wind;
		}
	}

	public interface Listener {
		void onLightning(float strength);

		void onWeatherChanged(Type from, Type to);
	}

	private Type current = Type.CLOUDY;
	private Type target = Type.CLOUDY;
	private float blend = 1f;
	private float clouds, precipitation, fog, windStrength;
	private float wetness, puddles, snowCover;
	private float windAngle = 0.6f;
	private float gust;
	private float lightning;
	private float lightningTimer = 8f;
	private float nextChange = 600f;
	private boolean locked;
	private float coldness;
	private final Rng rng;
	private Listener listener;
	private float time;

	public WeatherSystem(long seed) {
		rng = new Rng(seed ^ 0x77ee11L);
		applyInstant(current);
	}

	public void setListener(Listener l) {
		listener = l;
	}

	/** Changes weather. {@code immediate} skips the transition (cinematics, menus). */
	public void set(Type t, boolean immediate) {
		if (t != target && listener != null) listener.onWeatherChanged(target, t);
		target = t;
		blend = immediate ? 1f : 0f;
		if (immediate) {
			current = t;
			applyInstant(t);
		}
	}

	/** Prevents random weather changes (story sequences, menu scene, ending). */
	public void setLocked(boolean l) {
		locked = l;
	}

	private void applyInstant(Type t) {
		clouds = t.clouds;
		precipitation = t.precipitation;
		fog = t.fog;
		windStrength = t.wind;
		if (t.precipitation > 0.5f) {
			wetness = 1f;
			puddles = t == Type.STORM ? 1f : 0.8f;
		}
	}

	/**
	 * @param dt       seconds of game time
	 * @param coldness 0 temperate .. 1 alpine; above 0.6 precipitation falls as snow
	 */
	public void update(float dt, float coldness) {
		time += dt;
		this.coldness = coldness;
		if (blend < 1f) {
			blend = Math.min(1f, blend + dt / 45f);
			if (blend >= 1f) current = target;
		}
		float k = MathUtil.damp(0.08f, dt);
		clouds += (target.clouds - clouds) * k;
		precipitation += (target.precipitation - precipitation) * k;
		fog += (target.fog - fog) * k;
		windStrength += (target.wind - windStrength) * k;

		boolean snowing = coldness > 0.6f;
		float rainNow = snowing ? 0f : precipitation;
		float snowNow = snowing ? precipitation : 0f;
		// wetness responds within a minute; puddles fill over a few minutes and dry slowly
		if (rainNow > 0.05f) {
			wetness = Math.min(1f, wetness + dt * 0.05f * rainNow);
			puddles = Math.min(1f, puddles + dt * 0.006f * rainNow);
		} else {
			wetness = Math.max(0f, wetness - dt * 0.004f);
			puddles = Math.max(0f, puddles - dt * 0.0012f);
		}
		if (snowNow > 0.05f) snowCover = Math.min(1f, snowCover + dt * 0.004f * snowNow);
		else snowCover = Math.max(coldness > 0.8f ? 0.6f : 0f, snowCover - dt * 0.0015f);

		windAngle += (float) Math.sin(time * 0.013) * dt * 0.01f;
		gust = MathUtil.saturate((float) (Math.sin(time * 0.37) * Math.sin(time * 0.11 + 1.3) * 0.5 + 0.5) * windStrength / 2.6f);

		lightning = Math.max(0f, lightning - dt * 4f);
		if (current == Type.STORM || (target == Type.STORM && blend > 0.6f)) {
			lightningTimer -= dt;
			if (lightningTimer <= 0f) {
				float strength = 0.5f + rng.nextFloat() * 0.5f;
				lightning = strength;
				lightningTimer = 6f + rng.nextFloat() * 18f;
				if (listener != null) listener.onLightning(strength);
			}
		}
		if (!locked) {
			nextChange -= dt;
			if (nextChange <= 0f) {
				nextChange = 420f + rng.nextFloat() * 900f;
				set(randomNext(), false);
			}
		}
	}

	private Type randomNext() {
		float r = rng.nextFloat();
		if (coldness > 0.6f) return r < 0.5f ? Type.SNOW : (r < 0.8f ? Type.CLOUDY : Type.FOG);
		if (r < 0.28f) return Type.CLEAR;
		if (r < 0.52f) return Type.CLOUDY;
		if (r < 0.78f) return Type.RAIN;
		if (r < 0.88f) return Type.STORM;
		return Type.FOG;
	}

	public Type current() {
		return blend >= 1f ? current : target;
	}

	public float clouds() {
		return clouds;
	}

	public float rain() {
		return coldness > 0.6f ? 0f : precipitation;
	}

	public float snowfall() {
		return coldness > 0.6f ? precipitation : 0f;
	}

	public float fog() {
		return fog;
	}

	public float wetness() {
		return wetness;
	}

	public float puddles() {
		return puddles;
	}

	public float snowCover() {
		return snowCover;
	}

	public float lightning() {
		return lightning;
	}

	public float windStrength() {
		return windStrength;
	}

	public float windX() {
		return (float) Math.cos(windAngle) * windStrength;
	}

	public float windZ() {
		return (float) Math.sin(windAngle) * windStrength;
	}

	public float gust() {
		return gust;
	}

	// ---------------------------------------------------------------- persistence

	public record State(String current, String target, float wetness, float puddles, float snowCover, float nextChange, boolean locked) {
	}

	public State save() {
		return new State(current.name(), target.name(), wetness, puddles, snowCover, nextChange, locked);
	}

	public void load(State s) {
		try {
			current = Type.valueOf(s.current());
			target = Type.valueOf(s.target());
		} catch (IllegalArgumentException | NullPointerException e) {
			current = target = Type.CLOUDY;
		}
		applyInstant(target);
		blend = 1f;
		wetness = MathUtil.saturate(s.wetness());
		puddles = MathUtil.saturate(s.puddles());
		snowCover = MathUtil.saturate(s.snowCover());
		nextChange = Math.max(30f, s.nextChange());
		locked = s.locked();
	}
}
