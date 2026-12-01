package team.korscripterdev.mineofduty.engine.scene;

import team.korscripterdev.mineofduty.math.Aabb;
import team.korscripterdev.mineofduty.math.Frustum;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Container of render objects, lights and water bodies. Static objects live in a uniform XZ grid so
 * visibility queries only touch cells near the camera; dynamic objects are tested every frame.
 */
public final class Scene {
	public static final float CELL = 48f;

	public record WaterBody(float minX, float minZ, float maxX, float maxZ, float height, float flow, float waves, float murk, float infection) {
	}

	private final Map<Integer, List<RenderObject>> grid = new HashMap<>();
	private final List<RenderObject> dynamic = new ArrayList<>();
	private final List<RenderObject> alwaysVisible = new ArrayList<>();
	private final List<PointLight> lights = new ArrayList<>();
	private final List<WaterBody> water = new ArrayList<>();
	private int staticCount;

	private static int key(int cx, int cz) {
		return (cx & 0xFFFF) << 16 | (cz & 0xFFFF);
	}

	public void add(RenderObject o) {
		o.updateTransform();
		if (o.dynamic) {
			dynamic.add(o);
			return;
		}
		int cx = (int) Math.floor(o.bounds.centerX() / CELL), cz = (int) Math.floor(o.bounds.centerZ() / CELL);
		int k = key(cx, cz);
		o.gridKey = k;
		grid.computeIfAbsent(k, kk -> new ArrayList<>()).add(o);
		staticCount++;
	}

	/** Objects that must never be distance-culled (the tower silhouette, skyline). */
	public void addAlwaysVisible(RenderObject o) {
		o.updateTransform();
		alwaysVisible.add(o);
	}

	public void remove(RenderObject o) {
		if (o.dynamic) {
			dynamic.remove(o);
		} else if (alwaysVisible.remove(o)) {
			return;
		} else {
			List<RenderObject> cell = grid.get(o.gridKey);
			if (cell != null && cell.remove(o)) staticCount--;
		}
	}

	public void addLight(PointLight l) {
		lights.add(l);
	}

	public void removeLight(PointLight l) {
		lights.remove(l);
	}

	public void addWater(WaterBody w) {
		water.add(w);
	}

	public List<PointLight> lights() {
		return lights;
	}

	public List<WaterBody> water() {
		return water;
	}

	public void clear() {
		grid.clear();
		dynamic.clear();
		alwaysVisible.clear();
		lights.clear();
		water.clear();
		staticCount = 0;
	}

	public int objectCount() {
		return staticCount + dynamic.size() + alwaysVisible.size();
	}

	/**
	 * Visits objects whose bounds intersect the frustum within {@code maxDistance} of {@code eye}. Returns
	 * the number of objects rejected by culling for statistics.
	 */
	public int query(Vec3 eye, Frustum frustum, float maxDistance, Consumer<RenderObject> visitor) {
		int culled = 0;
		int r = (int) Math.ceil(maxDistance / CELL) + 1;
		int ccx = (int) Math.floor(eye.x / CELL), ccz = (int) Math.floor(eye.z / CELL);
		float maxD2 = maxDistance * maxDistance;
		for (int dz = -r; dz <= r; dz++) {
			for (int dx = -r; dx <= r; dx++) {
				List<RenderObject> cell = grid.get(key(ccx + dx, ccz + dz));
				if (cell == null) continue;
				// whole-cell rejection
				float x0 = (ccx + dx) * CELL - CELL, z0 = (ccz + dz) * CELL - CELL;
				Aabb cb = new Aabb(x0, -500, z0, x0 + CELL * 3, 1500, z0 + CELL * 3);
				if (frustum != null && !frustum.testAabb(cb)) {
					culled += cell.size();
					continue;
				}
				for (RenderObject o : cell) {
					if (!o.visible) continue;
					if (accept(o, eye, frustum, maxD2)) visitor.accept(o);
					else culled++;
				}
			}
		}
		for (RenderObject o : dynamic) {
			if (o.visible && accept(o, eye, frustum, maxD2)) visitor.accept(o);
			else culled++;
		}
		for (RenderObject o : alwaysVisible) {
			if (o.visible && (frustum == null || frustum.testAabb(o.bounds))) visitor.accept(o);
		}
		return culled;
	}

	private static boolean accept(RenderObject o, Vec3 eye, Frustum frustum, float maxD2) {
		float cx = o.bounds.centerX() - eye.x, cy = o.bounds.centerY() - eye.y, cz = o.bounds.centerZ() - eye.z;
		float rad = o.bounds.radius();
		float d2 = cx * cx + cy * cy + cz * cz;
		float limit = o.maxDistance > 0 ? Math.min(o.maxDistance * o.maxDistance, maxD2) : maxD2;
		if (d2 > (Math.sqrt(limit) + rad) * (Math.sqrt(limit) + rad)) return false;
		return frustum == null || frustum.testAabb(o.bounds);
	}

	/** Every static object within a radius (used by physics and AI to build local data). */
	public void forEachNear(float x, float z, float radius, Consumer<RenderObject> visitor) {
		int r = (int) Math.ceil(radius / CELL) + 1;
		int ccx = (int) Math.floor(x / CELL), ccz = (int) Math.floor(z / CELL);
		for (int dz = -r; dz <= r; dz++) {
			for (int dx = -r; dx <= r; dx++) {
				List<RenderObject> cell = grid.get(key(ccx + dx, ccz + dz));
				if (cell != null) cell.forEach(visitor);
			}
		}
	}
}
