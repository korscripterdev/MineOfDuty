package team.korscripterdev.mineofduty.engine.reflection;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.Texture;
import team.korscripterdev.mineofduty.engine.renderer.Fullscreen;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Sky reflection probe: the procedural sky is rendered into a cube map and mip-filtered so rough
 * surfaces sample blurrier levels (image based lighting). It is refreshed periodically and whenever the
 * time of day or weather changes noticeably.
 */
public final class EnvironmentProbe {
	private static final Vec3[] DIRS = {new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1)};
	private static final Vec3[] UPS = {new Vec3(0, -1, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(0, -1, 0), new Vec3(0, -1, 0)};

	private Texture cube;
	private int fbo;
	private int size;
	private ShaderLibrary.Handle skyShader;
	private float timer;
	private boolean dirty = true;

	public void init(ShaderLibrary shaders, int size) {
		this.size = size;
		cube = Texture.createCube("env-probe", size, GL30.GL_RGBA16F, true);
		fbo = GL30.glGenFramebuffers();
		skyShader = shaders.get("world/sky.vert", "world/sky.frag");
	}

	public void invalidate() {
		dirty = true;
	}

	public float maxLod() {
		return (float) (Math.log(size) / Math.log(2));
	}

	public Texture cube() {
		return cube;
	}

	/** Re-renders the probe when needed. Requires the Frame uniform buffer to be current. */
	public void update(float dt, Fullscreen fs) {
		timer -= dt;
		if (!dirty && timer > 0) return;
		timer = 2.5f;
		dirty = false;
		ShaderProgram p = skyShader.get();
		p.use();
		p.set("u_CubeFace", 1f);
		GL.fullscreen();
		GL.bindFramebuffer(fbo);
		GL.viewport(0, 0, size, size);
		Mat4 proj = new Mat4().perspective((float) Math.PI / 2f, 1f, 0.1f, 10f);
		for (int face = 0; face < 6; face++) {
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL13.GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, cube.id(), 0);
			GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			Mat4 view = new Mat4().lookAt(new Vec3(), DIRS[face], UPS[face]);
			Mat4 vp = Mat4.mul(proj, view, new Mat4());
			p.set("u_FaceInvViewProj", vp.invert());
			fs.draw();
		}
		p.set("u_CubeFace", 0f);
		cube.generateMipmaps();
	}

	public void dispose() {
		if (cube != null) cube.dispose();
		if (fbo != 0) GL30.glDeleteFramebuffers(fbo);
		fbo = 0;
	}
}
