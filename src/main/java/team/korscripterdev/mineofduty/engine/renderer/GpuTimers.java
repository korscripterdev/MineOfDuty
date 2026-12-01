package team.korscripterdev.mineofduty.engine.renderer;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-pass GPU timing with GL_TIME_ELAPSED queries. Each pass owns two queries used alternately so
 * results are read a frame later without stalling the pipeline.
 */
public final class GpuTimers {
	private final boolean supported;
	private final Map<String, int[]> queries = new HashMap<>();
	private final Map<String, boolean[]> issued = new HashMap<>();
	private int frame;
	private String open;

	public GpuTimers(boolean supported) {
		this.supported = supported;
	}

	public void beginFrame() {
		frame ^= 1;
	}

	public void begin(String pass) {
		if (!supported || open != null) return;
		int[] q = queries.computeIfAbsent(pass, k -> new int[] {GL15.glGenQueries(), GL15.glGenQueries()});
		issued.computeIfAbsent(pass, k -> new boolean[2]);
		GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, q[frame]);
		open = pass;
	}

	public void end() {
		if (!supported || open == null) return;
		GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
		issued.get(open)[frame] = true;
		open = null;
	}

	/** Reads last frame's results into {@code out} (milliseconds). */
	public void collect(Map<String, Float> out) {
		if (!supported) return;
		int prev = frame ^ 1;
		for (Map.Entry<String, int[]> e : queries.entrySet()) {
			boolean[] iss = issued.get(e.getKey());
			if (!iss[prev]) continue;
			int q = e.getValue()[prev];
			if (GL15.glGetQueryObjecti(q, GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
				long ns = org.lwjgl.opengl.GL.getCapabilities().OpenGL33 ? GL33.glGetQueryObjecti64(q, GL15.GL_QUERY_RESULT) : org.lwjgl.opengl.ARBTimerQuery.glGetQueryObjecti64(q, GL15.GL_QUERY_RESULT);
				out.put(e.getKey(), ns / 1e6f);
				iss[prev] = false;
			}
		}
	}

	public void dispose() {
		for (int[] q : queries.values()) {
			GL15.glDeleteQueries(q[0]);
			GL15.glDeleteQueries(q[1]);
		}
		queries.clear();
	}
}
