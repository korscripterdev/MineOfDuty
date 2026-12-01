package team.korscripterdev.mineofduty.engine.renderer;

import java.util.LinkedHashMap;
import java.util.Map;

/** Counters gathered by the renderer each frame for the debug screen. */
public final class RenderStats {
	public int drawCalls;
	public long triangles;
	public long vertices;
	public int visibleObjects;
	public int culledObjects;
	public int instancesDrawn;
	public int activeLights;
	public int particles;
	public int width, height;
	/** GPU time per pass in milliseconds (one frame delayed). */
	public final Map<String, Float> passMillis = new LinkedHashMap<>();
	/** CPU time per section in milliseconds. */
	public final Map<String, Float> cpuMillis = new LinkedHashMap<>();

	public void reset() {
		drawCalls = 0;
		triangles = 0;
		vertices = 0;
		visibleObjects = 0;
		culledObjects = 0;
		instancesDrawn = 0;
		particles = 0;
	}
}
