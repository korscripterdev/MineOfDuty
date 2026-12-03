package team.korscripterdev.mineofduty.diagnostics;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.gl.GpuResources;
import team.korscripterdev.mineofduty.engine.renderer.RenderStats;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The game's own F3 screen: frame time graph, CPU/JVM/GPU memory, render statistics and GPU time per
 * pass, streaming, physics, AI level-of-detail counts, the nearest NPC's mind, missions and threads.
 */
public final class DebugOverlay {
	private final GameEngine engine;
	private boolean visible;
	private final float[] frameTimes = new float[240];
	private int head;
	private final OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
	private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();

	public DebugOverlay(GameEngine engine) {
		this.engine = engine;
	}

	public void toggle() {
		visible = !visible;
	}

	public boolean visible() {
		return visible;
	}

	public void render(UiRenderer r) {
		frameTimes[head] = engine.frameDt() * 1000f;
		head = (head + 1) % frameTimes.length;
		if (!visible) return;
		List<String> left = new ArrayList<>();
		float avg = 0, max = 0;
		for (float f : frameTimes) {
			avg += f;
			max = Math.max(max, f);
		}
		avg /= frameTimes.length;
		Runtime rt = Runtime.getRuntime();
		long used = (rt.totalMemory() - rt.freeMemory()) / 1048576, total = rt.maxMemory() / 1048576;
		left.add(String.format(Locale.ROOT, "Mine of Duty %s  |  %.0f FPS  avg %.2f ms  max %.2f ms", engine.version(), 1000f / Math.max(0.01f, avg), avg, max));
		left.add(String.format(Locale.ROOT, "CPU load %.0f%%  cores %d  |  JVM %d / %d MB", Math.max(0, os.getSystemLoadAverage()) * 100 / Math.max(1, os.getAvailableProcessors()),
				os.getAvailableProcessors(), used, total));
		if (engine.caps() != null) {
			int free = engine.caps().freeVideoMemoryKb();
			left.add("GPU " + engine.caps().renderer);
			left.add(String.format(Locale.ROOT, "GL %s  |  engine VRAM ≈ %d MB%s  |  GPU objects %d", engine.caps().version, GpuResources.estimatedBytes() / 1048576,
					free >= 0 ? "  free " + free / 1024 + " MB" : "", GpuResources.count()));
			left.add("Shaders " + engine.shaders().programCount() + "  failed " + engine.shaders().failedCount() + (engine.safeMode() ? "  [SAFE MODE]" : ""));
		}
		if (engine.renderer() != null) {
			RenderStats s = engine.renderer().stats();
			var au = engine.audio();
			left.add(String.format(Locale.ROOT, "Audio %s  sources %d/%d  buffers %d (%.1f MB)  dropped %d  music %s", au.disabled() ? "disabled" : (au.available() ? "on" : "no device"),
					au.sourcesInUse(), au.sourcesTotal(), au.buffersUploaded(), au.bufferBytes() / 1048576.0, au.dropped(),
					engine.gameAudio() == null ? "-" : engine.gameAudio().musicState()));
			left.add(String.format(Locale.ROOT, "Render %dx%d  draws %d  tris %,d  verts %,d  instances %d", s.width, s.height, s.drawCalls, s.triangles, s.vertices, s.instancesDrawn));
			left.add(String.format(Locale.ROOT, "Visible %d  culled %d  lights %d  particles %d", s.visibleObjects, s.culledObjects, s.activeLights, s.particles));
			StringBuilder passes = new StringBuilder("GPU ms:");
			for (Map.Entry<String, Float> e : s.passMillis.entrySet()) passes.append(String.format(Locale.ROOT, " %s %.2f", e.getKey(), e.getValue()));
			left.add(passes.toString());
			Float cpu = s.cpuMillis.get("render");
			if (cpu != null) left.add(String.format(Locale.ROOT, "CPU render %.2f ms", cpu));
		}
		if (engine.world() != null && engine.world().streamer() != null) {
			var w = engine.world();
			left.add(String.format(Locale.ROOT, "World objects %d  colliders %d  chunks %d  jobs %d  bodies awake %d", w.scene.objectCount(), w.collision.boxCount(),
					w.streamer().loadedChunks(), w.streamer().pendingJobs(), w.physics.awakeCount()));
			left.add(String.format(Locale.ROOT, "Time %05.2f  day %d  weather %s  rain %.2f  wet %.2f  puddles %.2f  infection %.2f", w.timeOfDay(), w.day(), w.weather.current(),
					w.environment.rain, w.environment.wetness, w.environment.puddles, w.infection()));
		}
		var cam = engine.camera();
		left.add(String.format(Locale.ROOT, "Camera %.1f %.1f %.1f  yaw %.1f°  pitch %.1f°", cam.position.x, cam.position.y, cam.position.z, Math.toDegrees(cam.yaw), Math.toDegrees(cam.pitch)));
		GameSession s = engine.session();
		List<String> right = new ArrayList<>();
		if (s != null) {
			int[] c = s.aiCounts();
			left.add(String.format(Locale.ROOT, "Player %.1f %.1f %.1f  hp %.0f  infection %s %.2f  ground %b", s.player().position().x, s.player().position().y, s.player().position().z,
					s.player().health, s.player().infection.state(), s.player().infection.progress(), s.player().controller.onGround));
			left.add(String.format(Locale.ROOT, "AI %.2f ms  NPCs %d (full %d / medium %d / low %d)  paths pending %d solved %d cache %d  nav tiles %d",
					s.aiMillis(), s.npcs().size(), c[0], c[1], c[2], s.paths().pending(), s.paths().totalSolved(), s.paths().cacheHits(), s.nav().cachedTiles()));
			left.add("Mission " + s.missions().tracked() + "  active " + s.missions().active().size() + "  done " + s.missions().completed().size());
			Npc near = null;
			float bd = 25f;
			for (Npc n : s.npcs()) {
				float d = n.position().distance(s.player().position());
				if (d < bd) {
					bd = d;
					near = n;
				}
			}
			if (near != null) {
				right.add("Nearest NPC: " + near.displayName(false) + " (" + near.id + ")");
				right.add("status " + near.status + "  lod " + near.lod + "  goal " + near.goal);
				right.add(String.format(Locale.ROOT, "hp %.0f  infection %s %.2f  downed %b", near.health, near.infection.state(), near.infection.progress(), near.downed));
				right.add(String.format(Locale.ROOT, "fatigue %.2f mood %.2f stress %.2f", near.fatigue, near.mood, near.stress));
				right.add("path " + near.pathIndex() + "/" + near.path().size() + (near.pathPending() ? " (pending)" : ""));
				right.add("memories " + near.memories.size() + "  community " + near.community);
				if (near.identity != null) {
					var rel = s.relations().get(near.id, "player");
					right.add(String.format(Locale.ROOT, "→player affinity %.2f trust %.2f (%s)", rel.affinity, rel.trust, rel.type()));
				}
			}
		}
		right.add("Threads " + threads.getThreadCount() + "  daemon " + threads.getDaemonThreadCount());
		right.add("Glyphs " + engine.fonts().cachedGlyphs() + "  atlas " + Math.round(engine.fonts().atlasFill() * 100) + "%");
		for (String err : engine.shaders().errors()) right.add("Shader error: " + err.lines().findFirst().orElse(""));
		float y = 10;
		float lw = 0;
		for (String l : left) lw = Math.max(lw, r.measure(l, FontWeight.MEDIUM, 12));
		r.roundRect(6, 6, lw + 16, left.size() * 17 + 92, 6, 0xB0000000);
		for (String l : left) {
			r.text(l, 14, y, FontWeight.MEDIUM, 12, 0xFFE8F0E8);
			y += 17;
		}
		// frame time graph (green < 16.7 ms, yellow < 33 ms, red above)
		float gx = 14, gy = y + 6, gh = 64;
		r.rect(gx, gy, frameTimes.length, gh, 0x40FFFFFF);
		r.rect(gx, gy + gh - 16.7f * 2f, frameTimes.length, 1, 0x80FFFFFF);
		for (int i = 0; i < frameTimes.length; i++) {
			float f = frameTimes[(head + i) % frameTimes.length];
			float hgt = Math.min(gh, f * 2f);
			int col = f < 17.5f ? 0xFF7BCB7A : (f < 34f ? 0xFFF0C24E : 0xFFE5574F);
			r.rect(gx + i, gy + gh - hgt, 1, hgt, col);
		}
		float rw = 0;
		for (String l : right) rw = Math.max(rw, r.measure(l, FontWeight.MEDIUM, 12));
		float rx = r.width() - rw - 22;
		r.roundRect(rx - 8, 6, rw + 16, right.size() * 17 + 10, 6, 0xB0000000);
		float ry = 10;
		for (String l : right) {
			r.text(l, rx, ry, FontWeight.MEDIUM, 12, l.startsWith("Shader error") ? 0xFFFF8A80 : 0xFFE8F0E8);
			ry += 17;
		}
	}
}
