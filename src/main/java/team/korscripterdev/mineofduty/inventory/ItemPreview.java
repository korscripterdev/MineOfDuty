package team.korscripterdev.mineofduty.inventory;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.gl.Framebuffer;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.mesh.Primitives;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.item.ItemRegistry;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Quat;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders a rotating 3D model of an item into an offscreen texture for the inventory's detail panel.
 * Item models are built procedurally per category and cached.
 */
public final class ItemPreview {
	private final GameEngine engine;
	private Framebuffer target;
	private ShaderLibrary.Handle shader;
	private final Map<String, Mesh> meshes = new HashMap<>();
	private float angle;

	public ItemPreview(GameEngine engine) {
		this.engine = engine;
	}

	private void init() {
		target = new Framebuffer("item-preview", 512, 512, List.of(Framebuffer.ColorFormat.RGBA8), true);
		shader = engine.shaders().get("ui/preview.vert", "ui/preview.frag");
	}

	private Mesh mesh(ItemRegistry.ItemDef def) {
		return meshes.computeIfAbsent(def.id(), k -> {
			MeshData m = new MeshData();
			int w = -1;
			switch (def.category()) {
				case WEAPON -> {
					Primitives.box(m, -0.06f, -0.12f, -1f, 0.06f, 0.04f, 0.36f, w);
					Primitives.box(m, -0.045f, -0.34f, -0.1f, 0.045f, -0.12f, 0.0f, w);
					Primitives.box(m, -0.08f, 0.0f, -0.5f, 0.08f, 0.12f, 0.1f, w);
				}
				case CURE -> {
					Primitives.cylinder(m, 0, 0, -0.5f, 0.35f, 0.08f, 0.08f, 16, w, w, true);
					Primitives.cylinder(m, 0, 0, 0.35f, 0.5f, 0.11f, 0.11f, 16, w, w, true);
					Primitives.cylinder(m, 0, 0, -0.8f, -0.5f, 0.012f, 0.012f, 6, w, w, true);
				}
				case AMMO -> {
					for (int i = -1; i <= 1; i++) Primitives.cylinder(m, i * 0.22f, 0, -0.35f, 0.35f, 0.09f, 0.09f, 12, w, w, true);
				}
				case FOOD -> Primitives.cylinder(m, 0, 0, -0.3f, 0.3f, 0.32f, 0.32f, 18, w, w, true);
				case MEDICAL -> {
					Primitives.box(m, -0.45f, -0.3f, -0.18f, 0.45f, 0.3f, 0.18f, w);
					Primitives.box(m, -0.07f, -0.2f, 0.18f, 0.07f, 0.2f, 0.21f, MeshData.rgba(0.9f, 0.2f, 0.2f, 1));
					Primitives.box(m, -0.2f, -0.07f, 0.18f, 0.2f, 0.07f, 0.21f, MeshData.rgba(0.9f, 0.2f, 0.2f, 1));
				}
				case RELIC -> Primitives.sphere(m, 0, 0, 0, 0.45f, 0.55f, 0.45f, 16, 20, w, new team.korscripterdev.mineofduty.math.Noise(def.id().hashCode()), 0.18f);
				case TOOL -> {
					Primitives.cylinder(m, 0, 0, -0.45f, 0.25f, 0.09f, 0.09f, 14, w, w, true);
					Primitives.cylinder(m, 0, 0, 0.25f, 0.45f, 0.16f, 0.12f, 14, w, w, true);
				}
				case KEY -> Primitives.box(m, -0.4f, -0.25f, -0.02f, 0.4f, 0.25f, 0.02f, w);
				default -> Primitives.box(m, -0.35f, -0.25f, -0.3f, 0.35f, 0.25f, 0.3f, w);
			}
			return new Mesh("preview_" + def.id(), m);
		});
	}

	/** Renders the item and returns the texture id (framebuffer orientation: flip V when drawing). */
	public int render(ItemRegistry.ItemDef def, float dt) {
		if (target == null) init();
		angle += dt * 0.8f;
		int prevFbo = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		int[] vp = new int[4];
		org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT, vp);
		target.bind();
		GL.clearColor(0, 0, 0, 0);
		GL.clear(true, true);
		GL.opaque3d();
		GL.cull(false);
		ShaderProgram p = shader.get();
		p.use();
		Mat4 proj = new Mat4().perspective(0.6f, 1f, 0.1f, 20f);
		Mat4 view = new Mat4().lookAt(new Vec3(0, 0.6f, 3.2f), new Vec3(), new Vec3(0, 1, 0));
		p.set("u_ViewProj", Mat4.mul(proj, view, new Mat4()));
		p.set("u_Model", new Mat4().compose(new Vec3(), Quat.fromEuler(angle, 0.35f, 0), new Vec3(1, 1, 1)));
		int c = def.color();
		p.set("u_Tint", ((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
		float e = def.category() == ItemRegistry.Category.RELIC || def.category() == ItemRegistry.Category.CURE ? 0.25f : 0f;
		p.set("u_Emissive", ((c >> 16) & 255) / 255f * e, ((c >> 8) & 255) / 255f * e, (c & 255) / 255f * e);
		Mesh mesh = mesh(def);
		mesh.bindSingle();
		mesh.draw();
		Mesh.unbind();
		GL.bindFramebuffer(prevFbo);
		GL.viewport(vp[0], vp[1], vp[2], vp[3]);
		GL.blend(true);
		GL.blendAlpha();
		GL.depthTest(false);
		return target.color(0).id();
	}

	public void dispose() {
		for (Mesh m : meshes.values()) m.dispose();
		meshes.clear();
		if (target != null) target.dispose();
	}
}
