package team.korscripterdev.mineofduty.engine.shadow;

import org.lwjgl.opengl.GL11;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.gl.Framebuffer;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.Texture;
import team.korscripterdev.mineofduty.engine.renderer.RenderQueue;
import team.korscripterdev.mineofduty.engine.renderer.RenderStats;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.math.Frustum;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.List;

/**
 * Cascaded shadow maps for the sun/moon. Each cascade is a stable, texel-snapped orthographic
 * projection around a bounding sphere of its slice of the view frustum, so shadows do not shimmer as
 * the camera moves or turns.
 */
public final class ShadowRenderer {
	public static final int CASCADES = 3;
	private final Framebuffer[] maps = new Framebuffer[CASCADES];
	private final RenderQueue[] queues = new RenderQueue[CASCADES];
	public final Mat4[] matrices = {new Mat4(), new Mat4(), new Mat4()};
	public final float[] splits = new float[CASCADES];
	private int size;
	private ShaderLibrary.Handle depthShader, foliageShader;

	public void init(ShaderLibrary shaders, int size, boolean instancing) {
		this.size = size;
		for (int i = 0; i < CASCADES; i++) {
			maps[i] = new Framebuffer("shadow" + i, size, size, List.of(), true);
			queues[i] = new RenderQueue(instancing);
			// enable hardware depth comparison for sampler2DShadow
			Texture d = maps[i].depth();
			d.bind(0);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL14.GL_TEXTURE_COMPARE_MODE, org.lwjgl.opengl.GL30.GL_COMPARE_REF_TO_TEXTURE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL14.GL_TEXTURE_COMPARE_FUNC, GL11.GL_LEQUAL);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		}
		depthShader = shaders.get("world/standard.vert", "world/standard.frag", "DEPTH_ONLY", "SHADOW");
		foliageShader = shaders.get("world/standard.vert", "world/standard.frag", "DEPTH_ONLY", "SHADOW", "FOLIAGE");
	}

	public int size() {
		return size;
	}

	public Texture map(int i) {
		return maps[i].depth();
	}

	/** Computes cascade matrices for the camera and light direction. */
	public void setup(Camera cam, Vec3 lightDir, float maxDistance) {
		float near = cam.near;
		float[] ends = {maxDistance * 0.12f, maxDistance * 0.38f, maxDistance};
		Vec3 l = lightDir.copy().normalize();
		float start = near;
		for (int c = 0; c < CASCADES; c++) {
			float end = ends[c];
			splits[c] = end;
			// bounding sphere of the frustum slice
			float tanY = (float) Math.tan(cam.fovY * 0.5f), tanX = tanY * cam.aspect();
			float mid = (start + end) * 0.5f;
			Vec3 fwd = cam.forward(new Vec3());
			Vec3 center = cam.position.copy().addScaled(fwd, mid);
			float farHalfDiag = (float) Math.sqrt(tanX * tanX + tanY * tanY) * end;
			float radius = (float) Math.sqrt((end - mid) * (end - mid) + farHalfDiag * farHalfDiag);
			radius = (float) Math.ceil(radius * 16f) / 16f;
			// texel snapping in light space
			Mat4 lightView = new Mat4();
			Vec3 up = Math.abs(l.y) > 0.98f ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
			lightView.lookAt(new Vec3(0, 0, 0), l.copy().negate(), up);
			Vec3 ls = lightView.transformPoint(center.copy());
			float texel = radius * 2f / size;
			ls.x = (float) Math.floor(ls.x / texel) * texel;
			ls.y = (float) Math.floor(ls.y / texel) * texel;
			Mat4 proj = new Mat4().orthographic(ls.x - radius, ls.x + radius, ls.y - radius, ls.y + radius, -ls.z - radius - 400f, -ls.z + radius + 50f);
			Mat4.mul(proj, lightView, matrices[c]);
			start = end;
		}
	}

	public void render(Scene scene, Vec3 eye, RenderStats stats) {
		GL.opaque3d();
		GL.polygonOffset(true, 1.6f, 2.5f);
		for (int c = 0; c < CASCADES; c++) {
			Frustum f = new Frustum().update(matrices[c]);
			queues[c].build(scene, eye, f, splits[c] + 400f, o -> o.castsShadow);
			maps[c].bind();
			GL.clear(false, true);
			GL.colorMask(false, false, false, false);
			ShaderProgram p = depthShader.get();
			p.use();
			p.set("u_LightViewProj", matrices[c]);
			p.set("u_Albedo", 0);
			GL.cull(true);
			queues[c].draw(RenderObject.Pass.OPAQUE, stats);
			queues[c].draw(RenderObject.Pass.TERRAIN, stats);
			if (!queues[c].isEmpty(RenderObject.Pass.FOLIAGE)) {
				ShaderProgram fp = foliageShader.get();
				fp.use();
				fp.set("u_LightViewProj", matrices[c]);
				fp.set("u_Albedo", 0);
				GL.cull(false);
				queues[c].draw(RenderObject.Pass.FOLIAGE, stats);
			}
		}
		GL.colorMask(true, true, true, true);
		GL.polygonOffset(false, 0, 0);
		GL.cull(true);
	}

	public void bind(int firstUnit) {
		for (int c = 0; c < CASCADES; c++) maps[c].depth().bind(firstUnit + c);
	}

	public void dispose() {
		for (int i = 0; i < CASCADES; i++) {
			if (maps[i] != null) maps[i].dispose();
			if (queues[i] != null) queues[i].dispose();
		}
	}
}
