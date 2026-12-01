package team.korscripterdev.mineofduty.engine.renderer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import team.korscripterdev.mineofduty.engine.atmosphere.Environment;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.gl.Framebuffer;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.GpuCaps;
import team.korscripterdev.mineofduty.engine.gl.InstanceBuffer;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.material.MaterialLibrary;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.engine.reflection.EnvironmentProbe;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.engine.shadow.ShadowRenderer;
import team.korscripterdev.mineofduty.engine.texture.TextureSet;

import java.util.List;

/**
 * Frame orchestration for the 3D world (a fixed render graph):
 *
 * <ol>
 * <li>shadow cascades</li>
 * <li>depth prepass → depth copy → SSAO + blur</li>
 * <li>lit pass (MRT: HDR color, normal/roughness, material extras) and sky</li>
 * <li>scene copy → water → depth copy</li>
 * <li>screen-space reflections and composite</li>
 * <li>height fog and volumetric light</li>
 * <li>particles and rain</li>
 * <li>bloom, eye adaptation, tone mapping/grading, FXAA upscale to the window</li>
 * </ol>
 *
 * Every optional pass can be toggled through {@link RenderSettings}; safe mode keeps only the lit pass,
 * sky and a plain tone map.
 */
public final class WorldRenderer {
	// texture unit layout for the lit pass (vanilla's state cache tracks units 0..11)
	private static final int U_ALBEDO = 0, U_DETAIL = 1, U_ENV = 2, U_SSAO = 3, U_SHADOW = 4, U_DEPTHPRE = 7;

	private final ShaderLibrary shaders;
	private final GpuCaps caps;
	private final MaterialLibrary materials;
	private final TextureSet textures;
	private RenderSettings settings;
	private final FrameUniforms uniforms = new FrameUniforms();
	private final Fullscreen fs = new Fullscreen();
	private final ShadowRenderer shadows = new ShadowRenderer();
	private final EnvironmentProbe probe = new EnvironmentProbe();
	private final PostProcessor post = new PostProcessor();
	private final ParticleSystem particles = new ParticleSystem();
	private final DebugLines debugLines = new DebugLines();
	private final RenderQueue queue;
	private final RenderStats stats = new RenderStats();
	private final GpuTimers timers;
	public final PostParams postParams = new PostParams();

	private Framebuffer main, hdrB, sceneCopy, depthCopy, ssaoA, ssaoB, ssr;
	private ShaderLibrary.Handle opaque, foliage, terrain, depthPre, depthFoliage, sky, water, ssao, ssaoBlur, ssrShader, ssrComposite, fog, rain;
	private Mesh waterQuad;
	private final InstanceBuffer waterInstances = new InstanceBuffer(64);
	private int width, height, windowW, windowH;
	private int frameIndex;
	private int uiBlurTexture;
	private int[] terrainMats = new int[4];

	public WorldRenderer(ShaderLibrary shaders, GpuCaps caps, MaterialLibrary materials, TextureSet textures, RenderSettings settings) {
		this.shaders = shaders;
		this.caps = caps;
		this.materials = materials;
		this.textures = textures;
		this.settings = settings;
		this.queue = new RenderQueue(caps.instancedArrays);
		this.timers = new GpuTimers(caps.timerQuery);
	}

	public void init() {
		fs.init();
		opaque = shaders.get("world/standard.vert", "world/standard.frag");
		foliage = shaders.get("world/standard.vert", "world/standard.frag", "FOLIAGE");
		terrain = shaders.get("world/standard.vert", "world/standard.frag", "TERRAIN");
		depthPre = shaders.get("world/standard.vert", "world/standard.frag", "DEPTH_ONLY");
		depthFoliage = shaders.get("world/standard.vert", "world/standard.frag", "DEPTH_ONLY", "FOLIAGE");
		sky = shaders.get("world/sky.vert", "world/sky.frag");
		water = shaders.get("world/water.vert", "world/water.frag");
		ssao = shaders.get("post/fullscreen.vert", "post/ssao.frag");
		ssaoBlur = shaders.get("post/fullscreen.vert", "post/ssao_blur.frag");
		ssrShader = shaders.get("post/fullscreen.vert", "post/ssr.frag");
		ssrComposite = shaders.get("post/fullscreen.vert", "post/ssr_composite.frag");
		fog = shaders.get("post/fullscreen.vert", "post/fog.frag");
		rain = shaders.get("world/rain.vert", "world/rain.frag");
		shadows.init(shaders, settings.shadowSize, caps.instancedArrays);
		probe.init(shaders, settings.envProbeSize);
		post.init(shaders);
		particles.init(shaders);
		particles.setBudget(settings.particleBudget);
		debugLines.init(shaders);
		MeshData wq = new MeshData();
		int a = wq.vertex(0, 0, 1, 0, 1, 0, 0, 1, -1);
		int b = wq.vertex(1, 0, 1, 0, 1, 0, 1, 1, -1);
		int c = wq.vertex(1, 0, 0, 0, 1, 0, 1, 0, -1);
		int d = wq.vertex(0, 0, 0, 0, 1, 0, 0, 0, -1);
		wq.quad(a, b, c, d);
		// subdivided water plane so the swell displacement has vertices to move
		MeshData grid = new MeshData();
		int n = 32;
		for (int z = 0; z <= n; z++) for (int x = 0; x <= n; x++) grid.vertex(x / (float) n, 0, z / (float) n, 0, 1, 0, x / (float) n, z / (float) n, -1);
		for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
			int i0 = z * (n + 1) + x, i1 = i0 + 1, i2 = i0 + n + 1, i3 = i2 + 1;
			grid.quad(i2, i3, i1, i0);
		}
		waterQuad = new Mesh("water-grid", grid);
		terrainMats = new int[] {materials.id("terrain_grass"), materials.id("terrain_rock"), materials.id("terrain_dirt"), materials.id("terrain_road")};
	}

	public void applySettings(RenderSettings s) {
		boolean shadowChanged = s.shadowSize != settings.shadowSize;
		boolean probeChanged = s.envProbeSize != settings.envProbeSize;
		settings = s;
		particles.setBudget(s.particleBudget);
		if (shadowChanged) {
			shadows.dispose();
			shadows.init(shaders, s.shadowSize, caps.instancedArrays);
		}
		if (probeChanged) {
			probe.dispose();
			probe.init(shaders, s.envProbeSize);
		}
		width = -1;
		post.resetExposure();
	}

	public RenderSettings settings() {
		return settings;
	}

	public ParticleSystem particles() {
		return particles;
	}

	public DebugLines debugLines() {
		return debugLines;
	}

	public RenderStats stats() {
		return stats;
	}

	public EnvironmentProbe probe() {
		return probe;
	}

	public int uiBlurTexture() {
		return uiBlurTexture;
	}

	private void ensureTargets(int w, int h, int ww, int wh) {
		if (w == width && h == height && ww == windowW && wh == windowH) return;
		width = w;
		height = h;
		windowW = ww;
		windowH = wh;
		for (Framebuffer f : new Framebuffer[] {main, hdrB, sceneCopy, depthCopy, ssaoA, ssaoB, ssr}) if (f != null) f.dispose();
		main = new Framebuffer("main", w, h, List.of(Framebuffer.ColorFormat.RGBA16F, Framebuffer.ColorFormat.RGBA16F, Framebuffer.ColorFormat.RGBA8), true);
		hdrB = new Framebuffer("hdr-b", w, h, List.of(Framebuffer.ColorFormat.RGBA16F), false);
		sceneCopy = new Framebuffer("scene-copy", w, h, List.of(Framebuffer.ColorFormat.RGBA16F), false);
		depthCopy = new Framebuffer("depth-copy", w, h, List.of(), true);
		ssaoA = new Framebuffer("ssao-a", Math.max(1, w / 2), Math.max(1, h / 2), List.of(Framebuffer.ColorFormat.R8), false);
		ssaoB = new Framebuffer("ssao-b", Math.max(1, w / 2), Math.max(1, h / 2), List.of(Framebuffer.ColorFormat.R8), false);
		ssr = new Framebuffer("ssr", Math.max(1, w / 2), Math.max(1, h / 2), List.of(Framebuffer.ColorFormat.RGBA16F), false);
		post.resize(w, h, ww, wh);
	}

	/**
	 * Renders the scene into {@code outFbo} at window resolution.
	 *
	 * @param withUiBlur produce the blurred backdrop texture for UI glass panels
	 */
	public void render(Scene scene, Camera cam, Environment env, float time, float dt, int outFbo, int outW, int outH, boolean withUiBlur) {
		long cpuStart = System.nanoTime();
		stats.reset();
		timers.beginFrame();
		timers.collect(stats.passMillis);
		frameIndex++;
		int w = Math.max(16, Math.round(outW * settings.renderScale));
		int h = Math.max(16, Math.round(outH * settings.renderScale));
		ensureTargets(w, h, outW, outH);
		stats.width = w;
		stats.height = h;
		cam.update(w / (float) h);

		uniforms.writeFrame(cam, env, time, w, h, frameIndex, probe.maxLod());
		stats.activeLights = uniforms.writeLights(scene.lights(), cam.position, time, cam.frustum).size();
		materials.bind();
		uniforms.bindAll();

		// environment probe (sky only)
		timers.begin("probe");
		probe.update(dt, fs);
		timers.end();

		// visibility
		queue.build(scene, cam.position, cam.frustum, settings.viewDistance, null);
		stats.visibleObjects = queue.visible();
		stats.culledObjects = queue.culled();

		// shadows
		boolean shadowsOn = settings.shadows && env.sunIntensity > 0.02f;
		if (shadowsOn) {
			timers.begin("shadows");
			shadows.setup(cam, env.sunDir, settings.shadowDistance);
			shadows.render(scene, cam.position, stats);
			timers.end();
		}
		uniforms.writeShadows(shadows.matrices, shadows.splits, shadowsOn, 1f / shadows.size(), 0.0008f, 1.6f);

		textures.bind(U_ALBEDO, U_DETAIL);

		// depth prepass
		timers.begin("prepass");
		main.bind();
		GL.clearColor(0, 0, 0, 1);
		GL.clear(true, true);
		GL.opaque3d();
		GL.colorMask(false, false, false, false);
		drawGeometry(depthPre, depthFoliage, depthPre, true);
		GL.colorMask(true, true, true, true);
		timers.end();
		blitDepth(main, depthCopy);

		// SSAO
		if (settings.ssao) {
			timers.begin("ssao");
			GL.fullscreen();
			ssaoA.bind();
			ShaderProgram p = ssao.get();
			p.use();
			p.set("u_Depth", 0);
			p.set("u_Radius", 0.7f);
			p.set("u_Intensity", 1.25f);
			depthCopy.depth().bind(0);
			fs.draw();
			ShaderProgram bl = ssaoBlur.get();
			bl.use();
			bl.set("u_Source", 0);
			bl.set("u_Depth", 1);
			depthCopy.depth().bind(1);
			ssaoB.bind();
			ssaoA.color(0).bind(0);
			bl.set("u_Direction", 1f, 0f);
			fs.draw();
			ssaoA.bind();
			ssaoB.color(0).bind(0);
			bl.set("u_Direction", 0f, 1f);
			fs.draw();
			timers.end();
		}

		// lit pass
		timers.begin("opaque");
		main.bind();
		GL.opaque3d();
		GL.wireframe(settings.wireframe);
		bindLitTextures();
		drawGeometry(opaque, foliage, terrain, false);
		GL.wireframe(false);
		timers.end();

		// sky where nothing was drawn
		timers.begin("sky");
		GL.depthTest(true);
		GL.depthMask(false);
		GL.depthFunc(GL11.GL_LEQUAL);
		GL.cull(false);
		sky.get().use();
		sky.get().set("u_CubeFace", 0f);
		fs.draw();
		GL.depthMask(true);
		timers.end();

		// water
		if (!scene.water().isEmpty()) {
			timers.begin("water");
			blitColor(main, sceneCopy);
			blitDepth(main, depthCopy);
			main.bind();
			drawWater(scene);
			timers.end();
		}
		blitDepth(main, depthCopy);

		var color = main.color(0);
		boolean inB = false;

		// screen-space reflections
		if (settings.ssr) {
			timers.begin("ssr");
			GL.fullscreen();
			ssr.bind();
			GL.clearColor(0, 0, 0, 0);
			GL.clear(true, false);
			ShaderProgram p = ssrShader.get();
			p.use();
			p.set("u_Color", 0);
			p.set("u_Depth", 1);
			p.set("u_Normal", 2);
			p.set("u_Extra", 3);
			p.set("u_Steps", settings.ssrSteps);
			p.set("u_MaxDistance", 60f);
			color.bind(0);
			depthCopy.depth().bind(1);
			main.color(1).bind(2);
			main.color(2).bind(3);
			fs.draw();
			hdrB.bind();
			ShaderProgram c = ssrComposite.get();
			c.use();
			c.set("u_Color", 0);
			c.set("u_Reflection", 1);
			c.set("u_ReflTexel", 1f / ssr.width(), 1f / ssr.height());
			color.bind(0);
			ssr.color(0).bind(1);
			fs.draw();
			color = hdrB.color(0);
			inB = true;
			timers.end();
		}

		// fog + volumetric light
		if (settings.fog) {
			timers.begin("fog");
			GL.fullscreen();
			Framebuffer target = inB ? main : hdrB;
			if (inB) {
				target.bind();
				target.drawBuffers(0);
			} else {
				target.bind();
			}
			ShaderProgram p = fog.get();
			p.use();
			p.set("u_Color", 0);
			p.set("u_Depth", 1);
			p.set("u_ShadowMap", 4);
			color.bind(0);
			depthCopy.depth().bind(1);
			if (shadowsOn) shadows.map(1).bind(4);
			else GL.bindTexture(4, GL11.GL_TEXTURE_2D, 0);
			p.set("u_ShadowMatrix", shadows.matrices[1]);
			p.set("u_VolumetricSteps", settings.volumetric && shadowsOn ? settings.volumetricSteps : 0);
			fs.draw();
			if (inB) main.restoreDrawBuffers();
			color = target.color(0);
			inB = !inB;
			timers.end();
		}

		// transparent effects on top of the final HDR target
		Framebuffer hdrTarget = inB ? hdrB : main;
		timers.begin("particles");
		bindHdrTargetWithDepth(hdrTarget);
		depthCopy.depth().bind(8);
		stats.particles = particles.render(8);
		if (env.rain > 0.02f || env.snow > 0.02f) drawRain(env);
		debugLines.flush(false);
		if (hdrTarget == hdrB) hdrB.attachExternalDepth(null);
		else main.restoreDrawBuffers();
		timers.end();

		// post
		timers.begin("post");
		if (settings.bloom) post.bloom(color, fs, 1.0f);
		post.exposure(color, fs, dt, settings.autoExposure, settings.exposureBias + 0.2f);
		post.composite(color, depthCopy.depth(), fs, settings, postParams, cam, env);
		post.present(outFbo, outW, outH, fs, settings.fxaa);
		if (withUiBlur) uiBlurTexture = post.uiBlur(fs);
		timers.end();

		GL.bindFramebuffer(outFbo);
		GL.viewport(0, 0, outW, outH);
		stats.cpuMillis.put("render", (System.nanoTime() - cpuStart) / 1e6f);
	}

	private void bindLitTextures() {
		probe.cube().bind(U_ENV);
		if (settings.ssao) ssaoA.color(0).bind(U_SSAO);
		shadows.bind(U_SHADOW);
		depthCopy.depth().bind(U_DEPTHPRE);
	}

	private void setLitUniforms(ShaderProgram p) {
		p.set("u_Albedo", U_ALBEDO);
		p.set("u_Detail", U_DETAIL);
		p.set("u_EnvMap", U_ENV);
		p.set("u_SSAO", U_SSAO);
		p.set("u_ShadowMap0", U_SHADOW);
		p.set("u_ShadowMap1", U_SHADOW + 1);
		p.set("u_ShadowMap2", U_SHADOW + 2);
		p.set("u_DepthPre", U_DEPTHPRE);
		p.set("u_SsaoEnabled", settings.ssao ? 1f : 0f);
		p.set("u_ContactShadows", settings.contactShadows ? 1f : 0f);
		p.set("u_TerrainMats", terrainMats[0], terrainMats[1], terrainMats[2], terrainMats[3]);
	}

	private void drawGeometry(ShaderLibrary.Handle opaqueH, ShaderLibrary.Handle foliageH, ShaderLibrary.Handle terrainH, boolean depthOnly) {
		ShaderProgram p = opaqueH.get();
		p.use();
		if (depthOnly) p.set("u_Albedo", U_ALBEDO);
		else setLitUniforms(p);
		GL.cull(true);
		queue.draw(RenderObject.Pass.OPAQUE, depthOnly ? null : stats);
		if (!queue.isEmpty(RenderObject.Pass.TERRAIN)) {
			ShaderProgram t = terrainH.get();
			t.use();
			if (depthOnly) t.set("u_Albedo", U_ALBEDO);
			else setLitUniforms(t);
			queue.draw(RenderObject.Pass.TERRAIN, depthOnly ? null : stats);
		}
		if (!queue.isEmpty(RenderObject.Pass.FOLIAGE)) {
			ShaderProgram f = foliageH.get();
			f.use();
			if (depthOnly) f.set("u_Albedo", U_ALBEDO);
			else setLitUniforms(f);
			GL.cull(false);
			queue.draw(RenderObject.Pass.FOLIAGE, depthOnly ? null : stats);
			GL.cull(true);
		}
	}

	private void drawWater(Scene scene) {
		ShaderProgram p = water.get();
		p.use();
		p.set("u_SceneColor", 8);
		p.set("u_SceneDepth", 9);
		p.set("u_EnvMap", U_ENV);
		sceneCopy.color(0).bind(8);
		depthCopy.depth().bind(9);
		probe.cube().bind(U_ENV);
		waterInstances.clear();
		float[] m = new float[16];
		for (Scene.WaterBody wb : scene.water()) {
			java.util.Arrays.fill(m, 0f);
			m[0] = wb.maxX() - wb.minX();
			m[5] = 1f;
			m[10] = wb.maxZ() - wb.minZ();
			m[12] = wb.minX();
			m[13] = wb.height();
			m[14] = wb.minZ();
			m[15] = 1f;
			waterInstances.add(m, wb.flow(), wb.waves(), wb.murk(), wb.infection());
		}
		waterInstances.upload();
		GL.opaque3d();
		GL.cull(false);
		if (caps.instancedArrays) {
			waterQuad.bindInstanced(waterInstances, 0);
			waterQuad.drawInstanced(waterInstances.count());
		} else {
			waterQuad.bindSingle();
			for (Scene.WaterBody wb : scene.water()) {
				org.lwjgl.opengl.GL20.glVertexAttrib4f(4, wb.maxX() - wb.minX(), 0, 0, wb.minX());
				org.lwjgl.opengl.GL20.glVertexAttrib4f(5, 0, 1, 0, wb.height());
				org.lwjgl.opengl.GL20.glVertexAttrib4f(6, 0, 0, wb.maxZ() - wb.minZ(), wb.minZ());
				org.lwjgl.opengl.GL20.glVertexAttrib4f(7, wb.flow(), wb.waves(), wb.murk(), wb.infection());
				waterQuad.draw();
			}
		}
		Mesh.unbind();
		GL.cull(true);
		stats.drawCalls++;
	}

	private void drawRain(Environment env) {
		ShaderProgram p = rain.get();
		p.use();
		boolean snow = env.snow > env.rain;
		p.set("u_Radius", 22f);
		p.set("u_Height", 16f);
		p.set("u_Snow", snow ? 1f : 0f);
		p.set("u_Intensity", Math.max(env.rain, env.snow));
		p.set("u_SceneDepth", 8);
		GL.depthTest(true);
		GL.depthMask(false);
		GL.cull(false);
		GL.blend(true);
		GL.blendAlpha();
		int drops = Math.round(settings.rainDrops * Math.max(env.rain, env.snow));
		fs.drawInstancedQuads(drops);
		GL.blend(false);
		GL.depthMask(true);
		GL.cull(true);
		stats.drawCalls++;
	}

	/** Binds an HDR target for forward transparent passes, sharing the scene depth for depth testing. */
	private void bindHdrTargetWithDepth(Framebuffer target) {
		if (target == hdrB) {
			hdrB.attachExternalDepth(main.depth());
			hdrB.bind();
		} else {
			main.bind();
			main.drawBuffers(0);
		}
	}

	private void blitDepth(Framebuffer from, Framebuffer to) {
		GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.id());
		GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.id());
		GL30.glBlitFramebuffer(0, 0, from.width(), from.height(), 0, 0, to.width(), to.height(), GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
		GL.bindFramebuffer(from.id());
	}

	private void blitColor(Framebuffer from, Framebuffer to) {
		GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.id());
		GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
		GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.id());
		GL30.glBlitFramebuffer(0, 0, from.width(), from.height(), 0, 0, to.width(), to.height(), GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
		GL.bindFramebuffer(from.id());
	}

	public void dispose() {
		for (Framebuffer f : new Framebuffer[] {main, hdrB, sceneCopy, depthCopy, ssaoA, ssaoB, ssr}) if (f != null) f.dispose();
		shadows.dispose();
		probe.dispose();
		post.dispose();
		particles.dispose();
		debugLines.dispose();
		queue.dispose();
		uniforms.dispose();
		timers.dispose();
		fs.dispose();
		if (waterQuad != null) waterQuad.dispose();
		waterInstances.dispose();
	}
}
