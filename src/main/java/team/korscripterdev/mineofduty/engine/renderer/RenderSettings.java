package team.korscripterdev.mineofduty.engine.renderer;

import team.korscripterdev.mineofduty.settings.GameSettings;

/** Renderer feature switches derived from user settings, GPU capabilities and safe mode. */
public final class RenderSettings {
	public boolean safeMode;
	public float renderScale = 1f;
	public boolean shadows = true;
	public int shadowSize = 2048;
	public float shadowDistance = 140f;
	public boolean ssao = true;
	public boolean ssr = true;
	public int ssrSteps = 48;
	public boolean volumetric = true;
	public int volumetricSteps = 24;
	public boolean fog = true;
	public boolean bloom = true;
	public boolean autoExposure = true;
	public boolean fxaa = true;
	public boolean motionBlur;
	public boolean dof = true;
	public boolean lensFlare = true;
	public boolean filmGrain = true;
	public boolean chromatic;
	public boolean vignette = true;
	public boolean contactShadows = true;
	public float viewDistance = 700f;
	public float vegetationDensity = 1f;
	public int particleBudget = 3000;
	public int rainDrops = 9000;
	public int envProbeSize = 64;
	public float exposureBias;
	public int colorBlind;
	public float anisotropy = 8f;
	public int textureSize = 256;
	public boolean wireframe;

	public static RenderSettings from(GameSettings s, boolean safeMode) {
		RenderSettings r = new RenderSettings();
		GameSettings.Graphics g = s.graphics;
		r.safeMode = safeMode;
		r.renderScale = s.display.renderScale;
		r.shadows = g.shadowQuality > 0;
		r.shadowSize = switch (g.shadowQuality) {
			case 0, 1 -> 1024;
			case 2 -> 2048;
			default -> 4096;
		};
		r.shadowDistance = switch (g.shadowQuality) {
			case 0, 1 -> 70f;
			case 2 -> 140f;
			default -> 220f;
		};
		r.ssao = g.ssao;
		r.ssr = g.ssr && g.reflectionQuality > 0;
		r.ssrSteps = 24 + g.reflectionQuality * 16;
		r.volumetric = g.volumetricLight && g.fogQuality > 0;
		r.volumetricSteps = 12 + g.fogQuality * 8;
		r.fog = true;
		r.bloom = g.bloom;
		r.autoExposure = g.autoExposure;
		r.fxaa = "FXAA".equals(g.antiAliasing);
		r.motionBlur = g.motionBlur && !s.accessibility.reduceScreenEffects;
		r.dof = g.depthOfField;
		r.lensFlare = g.lensFlare && !s.accessibility.reduceScreenEffects;
		r.filmGrain = g.filmGrain && !s.accessibility.reduceScreenEffects;
		r.chromatic = g.chromaticAberration && !s.accessibility.reduceScreenEffects;
		r.vignette = g.vignette;
		r.contactShadows = g.contactShadows;
		r.viewDistance = 380f + g.viewDistance * 220f;
		r.vegetationDensity = 0.35f + g.vegetationQuality * 0.22f;
		r.particleBudget = 800 + g.particleQuality * 1200;
		r.rainDrops = 3000 + g.particleQuality * 3500;
		r.envProbeSize = g.reflectionQuality >= 2 ? 128 : 64;
		r.exposureBias = g.exposureBias;
		r.anisotropy = g.anisotropy;
		r.textureSize = switch (g.textureQuality) {
			case 0 -> 128;
			case 1, 2 -> 256;
			default -> 512;
		};
		r.colorBlind = switch (s.accessibility.colorBlindMode) {
			case "PROTANOPIA" -> 1;
			case "DEUTERANOPIA" -> 2;
			case "TRITANOPIA" -> 3;
			default -> 0;
		};
		r.wireframe = s.developer.enabled && s.developer.wireframe;
		if (safeMode) {
			r.shadows = false;
			r.ssao = false;
			r.ssr = false;
			r.volumetric = false;
			r.bloom = false;
			r.autoExposure = false;
			r.motionBlur = false;
			r.dof = false;
			r.lensFlare = false;
			r.filmGrain = false;
			r.chromatic = false;
			r.contactShadows = false;
			r.renderScale = Math.min(1f, r.renderScale);
			r.viewDistance = 400f;
			r.vegetationDensity = 0.3f;
			r.rainDrops = 2000;
			r.textureSize = 128;
		}
		return r;
	}
}
