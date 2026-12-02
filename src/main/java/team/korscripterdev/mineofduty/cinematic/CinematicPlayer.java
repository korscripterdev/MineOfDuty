package team.korscripterdev.mineofduty.cinematic;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Camera animation along keyframes (Catmull-Rom through positions and look targets, eased field of
 * view) with timed events. Used for story moments and the ending flyover; skippable.
 */
public final class CinematicPlayer implements GameEngine.CameraDriver {
	public record Key(float time, Vec3 position, Vec3 target, float fovDeg) {
	}

	public record Event(float time, Runnable action) {
	}

	private final List<Key> keys = new ArrayList<>();
	private final List<Event> events = new ArrayList<>();
	private float t;
	private int nextEvent;
	private boolean finished;
	public float letterbox = 1f;

	public CinematicPlayer key(float time, Vec3 pos, Vec3 target, float fov) {
		keys.add(new Key(time, pos.copy(), target.copy(), fov));
		return this;
	}

	public CinematicPlayer at(float time, Runnable action) {
		events.add(new Event(time, action));
		events.sort((a, b) -> Float.compare(a.time(), b.time()));
		return this;
	}

	public float duration() {
		float d = keys.isEmpty() ? 0 : keys.get(keys.size() - 1).time();
		for (Event e : events) d = Math.max(d, e.time());
		return d;
	}

	public float time() {
		return t;
	}

	public boolean finished() {
		return finished;
	}

	/** Jumps to the end, firing every remaining event so the world ends in the correct state. */
	public void skip() {
		t = duration();
		fireEvents();
		finished = true;
	}

	private void fireEvents() {
		while (nextEvent < events.size() && events.get(nextEvent).time() <= t) events.get(nextEvent++).action().run();
	}

	@Override
	public void update(Camera cam, float dt) {
		if (finished) return;
		t += dt;
		fireEvents();
		if (t >= duration()) finished = true;
		if (keys.isEmpty()) return;
		int i = 0;
		while (i < keys.size() - 2 && keys.get(i + 1).time() < t) i++;
		Key a = keys.get(Math.max(0, i - 1)), b = keys.get(i), c = keys.get(Math.min(keys.size() - 1, i + 1)), d = keys.get(Math.min(keys.size() - 1, i + 2));
		float span = Math.max(1e-3f, c.time() - b.time());
		float u = MathUtil.saturate((t - b.time()) / span);
		float e = MathUtil.easeInOutCubic(u);
		Vec3 pos = catmull(a.position(), b.position(), c.position(), d.position(), u);
		Vec3 tgt = catmull(a.target(), b.target(), c.target(), d.target(), e);
		cam.position.set(pos);
		cam.lookAt(tgt);
		cam.roll = 0;
		cam.fovY = MathUtil.lerp(b.fovDeg(), c.fovDeg(), e) * MathUtil.DEG2RAD;
	}

	static Vec3 catmull(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float t) {
		float t2 = t * t, t3 = t2 * t;
		return new Vec3(
				0.5f * (2 * p1.x + (-p0.x + p2.x) * t + (2 * p0.x - 5 * p1.x + 4 * p2.x - p3.x) * t2 + (-p0.x + 3 * p1.x - 3 * p2.x + p3.x) * t3),
				0.5f * (2 * p1.y + (-p0.y + p2.y) * t + (2 * p0.y - 5 * p1.y + 4 * p2.y - p3.y) * t2 + (-p0.y + 3 * p1.y - 3 * p2.y + p3.y) * t3),
				0.5f * (2 * p1.z + (-p0.z + p2.z) * t + (2 * p0.z - 5 * p1.z + 4 * p2.z - p3.z) * t2 + (-p0.z + 3 * p1.z - 3 * p2.z + p3.z) * t3));
	}
}
