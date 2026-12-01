package team.korscripterdev.mineofduty.ui.core;

/**
 * Design tokens for the whole UI. The palette is a deep moss/slate base with a warm sodium-amber
 * accent (survivor lanterns) and a cyan "restoration" color used for curing and the Earth orb.
 */
public final class Theme {
	public int background = 0xFF0B0F0E;
	public int panel = 0xC0141A18;
	public int panelSolid = 0xFF161D1B;
	public int panelRaised = 0xFF1E2724;
	public int panelBorder = 0x26FFFFFF;
	public int hover = 0x1FFFFFFF;
	public int pressed = 0x33FFFFFF;
	public int textPrimary = 0xFFF1EEE6;
	public int textSecondary = 0xB3E6E2D6;
	public int textMuted = 0x80DAD5C7;
	public int accent = 0xFFE8A64A;
	public int accentText = 0xFF1A1206;
	public int restore = 0xFF5CD6E6;
	public int danger = 0xFFE5574F;
	public int warning = 0xFFF0C24E;
	public int success = 0xFF7BCB7A;
	public int infection = 0xFFB86BE0;
	public int scrim = 0x99000000;
	public int focusRing = 0xFFF5C77E;

	public float radiusSmall = 6f;
	public float radius = 10f;
	public float radiusLarge = 16f;
	public float spacing = 8f;

	public float fontCaption = 13f;
	public float fontBody = 16f;
	public float fontLarge = 20f;
	public float fontTitle = 30f;
	public float fontDisplay = 64f;

	/** Swaps colors that are hard to tell apart for the selected color-vision deficiency. */
	public static Theme create(String colorBlindMode, boolean highContrast) {
		Theme t = new Theme();
		switch (colorBlindMode == null ? "NONE" : colorBlindMode) {
			case "PROTANOPIA", "DEUTERANOPIA" -> {
				t.danger = 0xFFE07B39;
				t.success = 0xFF4FA3E0;
				t.infection = 0xFFD9C14A;
			}
			case "TRITANOPIA" -> {
				t.restore = 0xFF52D6A1;
				t.accent = 0xFFE86A8C;
				t.warning = 0xFFF08A6E;
			}
			default -> {
			}
		}
		if (highContrast) {
			t.panel = 0xF0000000;
			t.panelSolid = 0xFF000000;
			t.panelBorder = 0xCCFFFFFF;
			t.textSecondary = 0xFFFFFFFF;
			t.textMuted = 0xE0FFFFFF;
		}
		return t;
	}

	public static int withAlpha(int argb, float a) {
		int alpha = Math.round(((argb >>> 24) & 255) * Math.max(0, Math.min(1, a)));
		return (alpha << 24) | (argb & 0xFFFFFF);
	}

	public static int lerpColor(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
		int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
		return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
	}
}
