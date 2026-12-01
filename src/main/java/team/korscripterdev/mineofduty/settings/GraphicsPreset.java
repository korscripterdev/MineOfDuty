package team.korscripterdev.mineofduty.settings;

/** Graphics quality presets. CUSTOM marks hand-tuned settings and changes nothing. */
public enum GraphicsPreset {
	LOW, MEDIUM, HIGH, ULTRA, CUSTOM;

	public void applyTo(GameSettings.Graphics g) {
		if (this == CUSTOM) {
			g.preset = name();
			return;
		}
		int q = switch (this) {
			case LOW -> 0;
			case MEDIUM -> 1;
			case HIGH -> 2;
			default -> 3;
		};
		g.preset = name();
		g.textureQuality = Math.min(q, 3);
		g.shadowQuality = q;
		g.reflectionQuality = q;
		g.lightingQuality = q;
		g.waterQuality = q;
		g.fogQuality = q;
		g.vegetationQuality = q;
		g.particleQuality = q;
		g.viewDistance = q;
		g.antiAliasing = q == 0 ? "OFF" : "FXAA";
		g.anisotropy = q == 0 ? 1f : (q == 1 ? 4f : (q == 2 ? 8f : 16f));
		g.ssao = q >= 1;
		g.ssr = q >= 2;
		g.bloom = q >= 1;
		g.volumetricFog = q >= 1;
		g.volumetricLight = q >= 2;
		g.depthOfField = q >= 2;
		g.lensFlare = q >= 1;
		g.contactShadows = q >= 2;
		g.motionBlur = false;
		g.filmGrain = q >= 1;
	}

	public static GraphicsPreset parse(String s) {
		try {
			return valueOf(s);
		} catch (IllegalArgumentException | NullPointerException e) {
			return HIGH;
		}
	}
}
