package team.korscripterdev.mineofduty.math;

/** Scalar helpers shared by the engine. All angles are radians unless noted. */
public final class MathUtil {
	public static final float PI = (float) Math.PI;
	public static final float TAU = (float) (Math.PI * 2.0);
	public static final float DEG2RAD = PI / 180f;
	public static final float RAD2DEG = 180f / PI;

	private MathUtil() {
	}

	public static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	public static double clamp(double v, double lo, double hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	public static int clamp(int v, int lo, int hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	public static float saturate(float v) {
		return clamp(v, 0f, 1f);
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	public static float inverseLerp(float a, float b, float v) {
		return a == b ? 0f : (v - a) / (b - a);
	}

	public static float smoothstep(float e0, float e1, float x) {
		float t = saturate((x - e0) / (e1 - e0));
		return t * t * (3f - 2f * t);
	}

	/** Frame-rate independent exponential smoothing factor for a rate per second. */
	public static float damp(float rate, float dt) {
		return 1f - (float) Math.exp(-rate * dt);
	}

	public static float approach(float current, float target, float maxDelta) {
		if (current < target) return Math.min(current + maxDelta, target);
		return Math.max(current - maxDelta, target);
	}

	/** Wraps an angle into [-PI, PI). */
	public static float wrapAngle(float a) {
		a = (a + PI) % TAU;
		if (a < 0) a += TAU;
		return a - PI;
	}

	public static float angleDelta(float from, float to) {
		return wrapAngle(to - from);
	}

	public static float lerpAngle(float a, float b, float t) {
		return a + angleDelta(a, b) * t;
	}

	public static int fastFloor(float v) {
		int i = (int) v;
		return v < i ? i - 1 : i;
	}

	public static float fract(float v) {
		return v - fastFloor(v);
	}

	public static boolean nearlyEqual(float a, float b, float eps) {
		return Math.abs(a - b) <= eps;
	}

	public static int nextPowerOfTwo(int v) {
		int r = 1;
		while (r < v) r <<= 1;
		return r;
	}

	/** Hermite ease used by UI and cinematic tweens. */
	public static float easeOutCubic(float t) {
		float u = 1f - saturate(t);
		return 1f - u * u * u;
	}

	public static float easeInOutCubic(float t) {
		t = saturate(t);
		return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
	}
}
