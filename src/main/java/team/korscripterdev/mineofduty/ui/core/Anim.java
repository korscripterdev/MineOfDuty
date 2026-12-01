package team.korscripterdev.mineofduty.ui.core;

/** Critically damped value used for hover, press, fade and slide animations. */
public final class Anim {
	private float value;
	private float target;
	private float speed;

	public Anim(float initial, float speed) {
		this.value = initial;
		this.target = initial;
		this.speed = speed;
	}

	public void target(float t) {
		target = t;
	}

	public void set(float v) {
		value = target = v;
	}

	public float update(float dt, boolean reduceMotion) {
		if (reduceMotion) {
			value = target;
			return value;
		}
		value += (target - value) * (1f - (float) Math.exp(-speed * dt));
		if (Math.abs(target - value) < 1e-4f) value = target;
		return value;
	}

	public float get() {
		return value;
	}

	public float target() {
		return target;
	}

	public boolean settled() {
		return value == target;
	}
}
