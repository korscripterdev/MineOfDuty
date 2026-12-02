package team.korscripterdev.mineofduty.engine.renderer;

import org.lwjgl.opengl.GL11;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.atmosphere.Environment;
import team.korscripterdev.mineofduty.engine.gl.Framebuffer;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.Texture;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * HDR post chain: bloom mip chain, eye adaptation, final composite (tone mapping and grading), FXAA with
 * upscaling to the window, and the blurred backdrop the UI uses for its glass panels.
 */
public final class PostProcessor {
	private static final int BLOOM_LEVELS = 6;
	private final List<Framebuffer> bloom = new ArrayList<>();
	private Framebuffer luminance;
	private final Framebuffer[] exposure = new Framebuffer[2];
	private int exposureIndex;
	private Framebuffer ldr;
	private Framebuffer blurA, blurB, blurOut;
	private ShaderLibrary.Handle down, up, lum, expo, post, fxaa, copy;
	private int width, height;
	private boolean firstExposure = true;

	public void init(ShaderLibrary shaders) {
		down = shaders.get("post/fullscreen.vert", "post/bloom_down.frag");
		up = shaders.get("post/fullscreen.vert", "post/bloom_up.frag");
		lum = shaders.get("post/fullscreen.vert", "post/luminance.frag");
		expo = shaders.get("post/fullscreen.vert", "post/exposure.frag");
		post = shaders.get("post/fullscreen.vert", "post/post.frag");
		fxaa = shaders.get("post/fullscreen.vert", "post/fxaa.frag");
		copy = shaders.get("post/fullscreen.vert", "post/copy.frag");
		luminance = new Framebuffer("luminance", 256, 256, List.of(Framebuffer.ColorFormat.RG16F), false);
		for (int i = 0; i < 2; i++) exposure[i] = new Framebuffer("exposure" + i, 1, 1, List.of(Framebuffer.ColorFormat.R32F), false);
	}

	public void resize(int w, int h, int windowW, int windowH) {
		if (w == width && h == height && ldr != null) return;
		width = w;
		height = h;
		for (Framebuffer f : bloom) f.dispose();
		bloom.clear();
		int bw = Math.max(1, w / 2), bh = Math.max(1, h / 2);
		for (int i = 0; i < BLOOM_LEVELS; i++) {
			bloom.add(new Framebuffer("bloom" + i, bw, bh, List.of(Framebuffer.ColorFormat.RGBA16F), false));
			bw = Math.max(1, bw / 2);
			bh = Math.max(1, bh / 2);
		}
		if (ldr != null) ldr.dispose();
		ldr = new Framebuffer("ldr", w, h, List.of(Framebuffer.ColorFormat.RGBA8), false);
		resizeUiBlur(windowW, windowH);
	}

	private void resizeUiBlur(int windowW, int windowH) {
		if (blurA != null) {
			blurA.dispose();
			blurB.dispose();
			blurOut.dispose();
		}
		blurA = new Framebuffer("ui-blur-a", Math.max(1, windowW / 4), Math.max(1, windowH / 4), List.of(Framebuffer.ColorFormat.RGBA8), false);
		blurB = new Framebuffer("ui-blur-b", Math.max(1, windowW / 8), Math.max(1, windowH / 8), List.of(Framebuffer.ColorFormat.RGBA8), false);
		blurOut = new Framebuffer("ui-blur", Math.max(1, windowW / 4), Math.max(1, windowH / 4), List.of(Framebuffer.ColorFormat.RGBA8), false);
	}

	/** Bloom chain from the HDR scene. Leaves the result in bloom level 0. */
	public void bloom(Texture hdr, Fullscreen fs, float threshold) {
		GL.fullscreen();
		ShaderProgram d = down.get();
		d.use();
		d.set("u_Source", 0);
		d.set("u_Knee", 0.6f);
		Texture src = hdr;
		for (int i = 0; i < bloom.size(); i++) {
			Framebuffer t = bloom.get(i);
			t.bind();
			src.bind(0);
			d.set("u_SourceTexel", 1f / src.width(), 1f / src.height());
			d.set("u_Threshold", i == 0 ? threshold : -1f);
			d.set("u_Karis", i == 0 ? 1f : 0f);
			fs.draw();
			src = t.color(0);
		}
		ShaderProgram u = up.get();
		u.use();
		u.set("u_Source", 0);
		u.set("u_Radius", 1f);
		u.set("u_Strength", 1f);
		GL.blend(true);
		GL.blendAdditive();
		for (int i = bloom.size() - 1; i > 0; i--) {
			Framebuffer target = bloom.get(i - 1);
			Texture s = bloom.get(i).color(0);
			target.bind();
			s.bind(0);
			u.set("u_SourceTexel", 1f / s.width(), 1f / s.height());
			fs.draw();
		}
		GL.blend(false);
	}

	/** Updates the adapted exposure from the HDR image. */
	public void exposure(Texture hdr, Fullscreen fs, float dt, boolean auto, float bias) {
		GL.fullscreen();
		luminance.bind();
		ShaderProgram l = lum.get();
		l.use();
		l.set("u_Source", 0);
		hdr.bind(0);
		fs.draw();
		luminance.color(0).generateMipmaps();
		int prev = exposureIndex;
		exposureIndex ^= 1;
		exposure[exposureIndex].bind();
		ShaderProgram e = expo.get();
		e.use();
		e.set("u_Luminance", 0);
		e.set("u_Previous", 1);
		e.set("u_MaxLod", 8f);
		e.set("u_Dt", firstExposure ? 100f : dt);
		e.set("u_Bias", bias);
		e.set("u_Enabled", auto ? 1f : 0f);
		luminance.color(0).bind(0);
		exposure[prev].color(0).bind(1);
		fs.draw();
		firstExposure = false;
	}

	public void resetExposure() {
		firstExposure = true;
	}

	/** Tone maps and grades into the LDR target. */
	public void composite(Texture hdr, Texture depth, Fullscreen fs, RenderSettings rs, PostParams pp, Camera cam, Environment env) {
		GL.fullscreen();
		ldr.bind();
		ShaderProgram p = post.get();
		p.use();
		p.set("u_Color", 0);
		p.set("u_Bloom", 1);
		p.set("u_Depth", 2);
		p.set("u_Exposure", 3);
		hdr.bind(0);
		if (rs.bloom && !bloom.isEmpty()) bloom.get(0).color(0).bind(1);
		else GL.bindTexture(1, GL11.GL_TEXTURE_2D, 0);
		depth.bind(2);
		exposure[exposureIndex].color(0).bind(3);
		p.set("u_BloomStrength", rs.bloom ? 0.06f + env.infection * 0.02f : 0f);
		p.set("u_Vignette", (rs.vignette ? 0.35f : 0f) + pp.extraVignette * 0.6f);
		p.set("u_Grain", rs.filmGrain ? 0.016f : 0f);
		p.set("u_Chromatic", rs.chromatic ? 1f : 0f);
		p.set("u_MotionBlur", rs.motionBlur ? 0.6f : 0f);
		p.set("u_LensFlare", rs.lensFlare ? 1f : 0f);
		p.set("u_Dof", rs.dof && pp.dof ? 1f : 0f, pp.focusDistance, pp.focusRange, pp.maxBlur);
		p.set("u_Grade", pp.saturation * (1f - env.infection * 0.18f), pp.contrast, pp.warmth, pp.fadeToBlack);
		p.set("u_Lift", pp.liftR + env.infection * 0.012f, pp.liftG, pp.liftB + env.infection * 0.02f);
		p.set("u_Gain", pp.gainR, pp.gainG, pp.gainB);
		p.set("u_ColorBlind", rs.colorBlind);
		p.set("u_Flash", pp.flash);
		// sun position on screen for the lens flare
		float vis = 0f;
		float[] sp = null;
		if (env.night < 0.5f && env.sunIntensity > 0.3f) {
			Vec3 far = cam.position.copy().addScaled(env.sunDir, 1000f);
			sp = cam.project(far);
			if (sp != null && sp[0] > -0.2f && sp[0] < 1.2f && sp[1] > -0.2f && sp[1] < 1.2f) vis = (1f - env.cloudCover) * Math.min(1f, env.sunIntensity / 2f);
		}
		p.set("u_SunScreen", sp == null ? 0f : sp[0], sp == null ? 0f : sp[1], vis);
		fs.draw();
	}

	/** FXAA + upscale into the output framebuffer. */
	public void present(int outFbo, int outW, int outH, Fullscreen fs, boolean antialias) {
		GL.fullscreen();
		GL.bindFramebuffer(outFbo);
		GL.viewport(0, 0, outW, outH);
		ShaderProgram f = fxaa.get();
		f.use();
		f.set("u_Source", 0);
		f.set("u_SourceTexel", 1f / ldr.width(), 1f / ldr.height());
		f.set("u_Enabled", antialias ? 1f : 0f);
		ldr.color(0).bind(0);
		fs.draw();
	}

	/** Blurs the final image for UI glass panels; returns the texture id. */
	public int uiBlur(Fullscreen fs) {
		GL.fullscreen();
		ShaderProgram d = down.get();
		d.use();
		d.set("u_Source", 0);
		d.set("u_Threshold", -1f);
		d.set("u_Karis", 0f);
		blurA.bind();
		ldr.color(0).bind(0);
		d.set("u_SourceTexel", 1f / ldr.width() * 2f, 1f / ldr.height() * 2f);
		fs.draw();
		blurB.bind();
		blurA.color(0).bind(0);
		d.set("u_SourceTexel", 1f / blurA.width(), 1f / blurA.height());
		fs.draw();
		ShaderProgram u = up.get();
		u.use();
		u.set("u_Source", 0);
		u.set("u_Radius", 1.5f);
		u.set("u_Strength", 1f);
		blurOut.bind();
		blurB.color(0).bind(0);
		u.set("u_SourceTexel", 1f / blurB.width(), 1f / blurB.height());
		fs.draw();
		return blurOut.color(0).id();
	}

	public Texture ldr() {
		return ldr.color(0);
	}

	public void dispose() {
		for (Framebuffer f : bloom) f.dispose();
		bloom.clear();
		if (luminance != null) luminance.dispose();
		for (Framebuffer f : exposure) if (f != null) f.dispose();
		if (ldr != null) ldr.dispose();
		if (blurA != null) {
			blurA.dispose();
			blurB.dispose();
			blurOut.dispose();
		}
	}
}
