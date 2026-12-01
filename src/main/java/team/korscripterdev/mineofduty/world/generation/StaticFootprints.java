package team.korscripterdev.mineofduty.world.generation;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable snapshot of static structure footprints, safe to read from vegetation worker threads, so
 * trees never grow through buildings, roads or landmark plazas.
 */
public final class StaticFootprints {
	private static final float CELL = 16f;
	private final Map<Long, List<float[]>> grid = new HashMap<>();

	public StaticFootprints(List<BoxCollider> colliders, List<float[]> reservedRects) {
		for (BoxCollider b : colliders) addRect(b.bounds.minX, b.bounds.minZ, b.bounds.maxX, b.bounds.maxZ);
		for (float[] r : reservedRects) addRect(r[0], r[1], r[2], r[3]);
	}

	private void addRect(float x0, float z0, float x1, float z1) {
		float[] r = {x0, z0, x1, z1};
		for (int x = (int) Math.floor(x0 / CELL); x <= (int) Math.floor(x1 / CELL); x++) {
			for (int z = (int) Math.floor(z0 / CELL); z <= (int) Math.floor(z1 / CELL); z++) {
				grid.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> new ArrayList<>()).add(r);
			}
		}
	}

	public boolean blocked(float x, float z, float margin) {
		List<float[]> l = grid.get(((long) Math.floor(x / CELL) << 32) ^ ((int) Math.floor(z / CELL) & 0xFFFFFFFFL));
		if (l == null) return false;
		for (float[] r : l) if (x > r[0] - margin && x < r[2] + margin && z > r[1] - margin && z < r[3] + margin) return true;
		return false;
	}
}
