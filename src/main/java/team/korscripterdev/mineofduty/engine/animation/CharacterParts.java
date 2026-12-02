package team.korscripterdev.mineofduty.engine.animation;

import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.mesh.Primitives;
import team.korscripterdev.mineofduty.math.Noise;

import java.util.ArrayList;
import java.util.List;

/** Shared body-part meshes for every humanoid (instanced across all characters). Render thread only. */
public final class CharacterParts {
	public Mesh pelvis, abdomen, chest, neck, head, hairShort, hairLong, upperArm, lowerArm, hand, upperLeg, lowerLeg, foot, growth, rifle, backpack;
	private final List<Mesh> all = new ArrayList<>();
	private static final int W = -1;

	private Mesh m(String name, MeshData d) {
		Mesh mesh = new Mesh(name, d);
		all.add(mesh);
		return mesh;
	}

	public void build() {
		MeshData d = new MeshData();
		Primitives.box(d, -0.17f, -0.1f, -0.11f, 0.17f, 0.08f, 0.11f, W);
		pelvis = m("char_pelvis", d);
		d = new MeshData();
		Primitives.box(d, -0.15f, 0f, -0.09f, 0.15f, 0.29f, 0.09f, W);
		abdomen = m("char_abdomen", d);
		d = new MeshData();
		Primitives.box(d, -0.19f, 0f, -0.11f, 0.19f, 0.3f, 0.11f, W);
		Primitives.box(d, -0.21f, 0.2f, -0.1f, 0.21f, 0.3f, 0.1f, W);
		chest = m("char_chest", d);
		d = new MeshData();
		Primitives.cylinder(d, 0, 0, 0, 0.09f, 0.05f, 0.045f, 8, W, W, false);
		neck = m("char_neck", d);
		d = new MeshData();
		Primitives.sphere(d, 0, 0.11f, 0, 0.105f, 0.125f, 0.115f, 10, 14, W, null, 0);
		// eyes and brow give the face a direction (forward is -Z)
		int dark = MeshData.rgba(0.12f, 0.1f, 0.1f, 1);
		Primitives.box(d, -0.055f, 0.12f, -0.112f, -0.025f, 0.14f, -0.1f, dark);
		Primitives.box(d, 0.025f, 0.12f, -0.112f, 0.055f, 0.14f, -0.1f, dark);
		Primitives.box(d, -0.012f, 0.075f, -0.122f, 0.012f, 0.115f, -0.105f, MeshData.rgba(0.95f, 0.85f, 0.8f, 1));
		head = m("char_head", d);
		d = new MeshData();
		Primitives.sphere(d, 0, 0.14f, 0.012f, 0.115f, 0.11f, 0.12f, 8, 12, W, null, 0);
		hairShort = m("char_hair_short", d);
		d = new MeshData();
		Primitives.sphere(d, 0, 0.13f, 0.02f, 0.12f, 0.13f, 0.13f, 8, 12, W, null, 0);
		Primitives.box(d, -0.11f, -0.12f, 0.02f, 0.11f, 0.12f, 0.12f, W);
		hairLong = m("char_hair_long", d);
		d = new MeshData();
		Primitives.cylinder(d, 0, 0, -0.29f, 0.02f, 0.05f, 0.058f, 8, W, W, true);
		upperArm = m("char_upper_arm", d);
		d = new MeshData();
		Primitives.cylinder(d, 0, 0, -0.27f, 0.01f, 0.038f, 0.048f, 8, W, W, true);
		lowerArm = m("char_lower_arm", d);
		d = new MeshData();
		Primitives.box(d, -0.035f, -0.1f, -0.045f, 0.035f, 0f, 0.035f, W);
		hand = m("char_hand", d);
		d = new MeshData();
		Primitives.cylinder(d, 0, 0, -0.45f, 0.02f, 0.065f, 0.085f, 8, W, W, true);
		upperLeg = m("char_upper_leg", d);
		d = new MeshData();
		Primitives.cylinder(d, 0, 0, -0.43f, 0.01f, 0.05f, 0.065f, 8, W, W, true);
		lowerLeg = m("char_lower_leg", d);
		d = new MeshData();
		Primitives.box(d, -0.055f, -0.06f, -0.17f, 0.055f, 0.03f, 0.06f, W);
		foot = m("char_foot", d);
		d = new MeshData();
		Noise n = new Noise(99);
		Primitives.sphere(d, -0.08f, 0.2f, 0.12f, 0.09f, 0.11f, 0.08f, 6, 8, W, n, 0.35f);
		Primitives.sphere(d, 0.1f, 0.12f, 0.11f, 0.07f, 0.08f, 0.07f, 6, 8, W, n, 0.35f);
		Primitives.sphere(d, 0.02f, 0.27f, 0.1f, 0.06f, 0.06f, 0.06f, 6, 8, W, n, 0.35f);
		growth = m("char_growth", d);
		d = new MeshData();
		// compact pulse rifle held in the right hand, barrel pointing forward (-Z)
		Primitives.box(d, -0.03f, -0.06f, -0.5f, 0.03f, 0.02f, 0.18f, W);
		Primitives.box(d, -0.022f, -0.17f, -0.05f, 0.022f, -0.06f, 0.0f, W);
		Primitives.box(d, -0.04f, 0.0f, -0.25f, 0.04f, 0.06f, 0.05f, W);
		rifle = m("char_rifle", d);
		d = new MeshData();
		Primitives.box(d, -0.15f, 0.0f, 0.1f, 0.15f, 0.34f, 0.27f, W);
		backpack = m("char_backpack", d);
	}

	public void dispose() {
		for (Mesh mesh : all) mesh.dispose();
		all.clear();
	}
}
