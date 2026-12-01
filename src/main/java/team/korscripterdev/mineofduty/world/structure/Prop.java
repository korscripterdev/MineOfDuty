package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable multi-part model (e.g. tree = bark trunk + leaf cards, car = paint + glass + tires) with
 * collision boxes in local space. Instances share GPU meshes, so placing hundreds costs a few instanced
 * draw calls.
 */
public final class Prop {
	public record Part(Mesh mesh, String material, RenderObject.Pass pass, Mesh lod, float lodDistance) {
	}

	/** Local-space box: center, half extents (yaw follows the instance). */
	public record LocalBox(float cx, float cy, float cz, float hx, float hy, float hz) {
	}

	public final String name;
	public final List<Part> parts = new ArrayList<>();
	public final List<LocalBox> boxes = new ArrayList<>();
	public float maxDistance;
	public boolean castsShadow = true;

	public Prop(String name) {
		this.name = name;
	}

	public Prop part(Mesh mesh, String material, RenderObject.Pass pass) {
		parts.add(new Part(mesh, material, pass, null, 0));
		return this;
	}

	public Prop partLod(Mesh mesh, String material, RenderObject.Pass pass, Mesh lod, float lodDistance) {
		parts.add(new Part(mesh, material, pass, lod, lodDistance));
		return this;
	}

	public Prop box(float cx, float cy, float cz, float hx, float hy, float hz) {
		boxes.add(new LocalBox(cx, cy, cz, hx, hy, hz));
		return this;
	}
}
