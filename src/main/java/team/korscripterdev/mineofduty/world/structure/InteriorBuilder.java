package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.mesh.Primitives;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Builds enterable interiors from axis-aligned walls with door openings, floors and ceilings. Geometry is
 * merged per material and emitted as world-space meshes with matching solid colliders.
 */
public final class InteriorBuilder {
	public static final float DOOR_W = 1.6f, DOOR_H = 2.4f;
	private final ContentSink sink;
	private final Map<String, MeshData> byMaterial = new HashMap<>();
	private final float exposure;

	/** @param exposure 0 for fully indoor geometry (never wet), 1 for exterior shells */
	public InteriorBuilder(ContentSink sink, float exposure) {
		this.sink = sink;
		this.exposure = exposure;
	}

	private MeshData mesh(String material) {
		return byMaterial.computeIfAbsent(material, k -> new MeshData());
	}

	public InteriorBuilder box(String material, float x0, float y0, float z0, float x1, float y1, float z1, boolean solid) {
		Primitives.box(mesh(material), x0, y0, z0, x1, y1, z1, -1, true);
		if (solid) sink.collider(BoxCollider.aabb(x0, y0, z0, x1, y1, z1));
		return this;
	}

	/**
	 * Wall along X (when z0 == z1) or Z (when x0 == x1) with optional door openings given as offsets
	 * from the wall start.
	 */
	public InteriorBuilder wall(String material, float x0, float z0, float x1, float z1, float y, float height, float thickness, float... doors) {
		boolean alongX = Math.abs(z1 - z0) < 1e-3f;
		float len = alongX ? Math.abs(x1 - x0) : Math.abs(z1 - z0);
		float sx = alongX ? Math.min(x0, x1) : x0, sz = alongX ? z0 : Math.min(z0, z1);
		float t = thickness / 2;
		float cursor = 0;
		java.util.Arrays.sort(doors);
		for (float d : doors) {
			float g0 = Math.max(0, d - DOOR_W / 2), g1 = Math.min(len, d + DOOR_W / 2);
			if (g0 > cursor) segment(material, alongX, sx, sz, cursor, g0, y, y + height, t);
			// lintel above the door
			if (height > DOOR_H + 0.05f) segment(material, alongX, sx, sz, g0, g1, y + DOOR_H, y + height, t);
			cursor = g1;
		}
		if (cursor < len) segment(material, alongX, sx, sz, cursor, len, y, y + height, t);
		return this;
	}

	private void segment(String material, boolean alongX, float sx, float sz, float a, float b, float y0, float y1, float t) {
		if (alongX) box(material, sx + a, y0, sz - t, sx + b, y1, sz + t, true);
		else box(material, sx - t, y0, sz + a, sx + t, y1, sz + b, true);
	}

	/** Floor slab whose top is at {@code y}. */
	public InteriorBuilder floor(String material, float x0, float z0, float x1, float z1, float y) {
		return box(material, x0, y - 0.3f, z0, x1, y, z1, true);
	}

	/** Ceiling slab whose underside is at {@code y}. */
	public InteriorBuilder ceiling(String material, float x0, float z0, float x1, float z1, float y) {
		return box(material, x0, y, z0, x1, y + 0.3f, z1, true);
	}

	/** Emits merged meshes into the sink. */
	public void finish(String name) {
		for (Map.Entry<String, MeshData> e : byMaterial.entrySet()) {
			sink.mesh(name + "_" + e.getKey(), e.getValue(), e.getKey(), RenderObject.Pass.OPAQUE, new Vec3(), 0f, exposure);
		}
		byMaterial.clear();
	}
}
