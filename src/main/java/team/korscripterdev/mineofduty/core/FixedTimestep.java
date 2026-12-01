package team.korscripterdev.mineofduty.core;

/**
 * Fixed-step accumulator: simulation runs at a constant rate regardless of frame rate, and rendering
 * interpolates between the last two simulation states with {@link #alpha()}.
 */
public final class FixedTimestep {
	private final float step;
	private final int maxSteps;
	private float accumulator;

	public FixedTimestep(float hz, int maxSteps) {
		this.step = 1f / hz;
		this.maxSteps = maxSteps;
	}

	/** Adds frame time and returns how many fixed steps to run now. */
	public int advance(float frameDt) {
		accumulator += Math.min(frameDt, step * maxSteps);
		int n = 0;
		while (accumulator >= step && n < maxSteps) {
			accumulator -= step;
			n++;
		}
		if (n == maxSteps) accumulator = Math.min(accumulator, step);
		return n;
	}

	public float step() {
		return step;
	}

	/** Interpolation factor between the previous and current simulation state. */
	public float alpha() {
		return accumulator / step;
	}

	public void reset() {
		accumulator = 0;
	}
}
