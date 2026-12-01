package team.korscripterdev.mineofduty.ui.render;

/**
 * Resolution-independent vector icons drawn from SDF primitives (lines, circles, rings, rounded boxes),
 * so they stay sharp at any UI scale without bitmap assets.
 */
public final class Icons {
	public enum Icon {
		PLAY, CONTINUE, BOOK, FOLDER, MAP, EDIT, GEAR, USERS, USER, POWER, SAVE, HEART, SYRINGE, BIOHAZARD, COMPASS, CHECK, CLOSE,
		SEARCH, STAR, CHEVRON_DOWN, CHEVRON_RIGHT, BACK, TRASH, COPY, PLUS, SUN, RAIN, MOON, CLOCK, BOX, FLAG, WARNING, INFO,
		KEYBOARD, SOUND, MONITOR, SPARKLE, LOCK, CLOUD, SNOW, FOG, GRID, LAYERS, CUBE, LIGHT, MOVE, ROTATE, SCALE, UNDO, REDO,
		WEAPON, AMMO, FOOD, TOOL, DOCUMENT, CHAT
	}

	private Icons() {
	}

	public static void draw(UiRenderer r, Icon icon, float cx, float cy, float size, int c) {
		float s = size / 2f;
		float t = Math.max(1.4f, size * 0.10f);
		switch (icon) {
			case PLAY -> {
				r.line(cx - s * 0.45f, cy - s * 0.7f, cx - s * 0.45f, cy + s * 0.7f, t, c);
				r.line(cx - s * 0.45f, cy - s * 0.7f, cx + s * 0.7f, cy, t, c);
				r.line(cx - s * 0.45f, cy + s * 0.7f, cx + s * 0.7f, cy, t, c);
			}
			case CONTINUE, CHEVRON_RIGHT -> {
				r.line(cx - s * 0.3f, cy - s * 0.6f, cx + s * 0.35f, cy, t, c);
				r.line(cx - s * 0.3f, cy + s * 0.6f, cx + s * 0.35f, cy, t, c);
				if (icon == Icon.CONTINUE) r.line(cx - s * 0.8f, cy, cx + s * 0.3f, cy, t, c);
			}
			case BACK -> {
				r.line(cx + s * 0.3f, cy - s * 0.6f, cx - s * 0.35f, cy, t, c);
				r.line(cx + s * 0.3f, cy + s * 0.6f, cx - s * 0.35f, cy, t, c);
			}
			case CHEVRON_DOWN -> {
				r.line(cx - s * 0.6f, cy - s * 0.25f, cx, cy + s * 0.35f, t, c);
				r.line(cx + s * 0.6f, cy - s * 0.25f, cx, cy + s * 0.35f, t, c);
			}
			case BOOK, DOCUMENT -> {
				r.border(cx - s * 0.65f, cy - s * 0.8f, s * 1.3f, s * 1.6f, s * 0.12f, t, c);
				r.line(cx - s * 0.35f, cy - s * 0.35f, cx + s * 0.35f, cy - s * 0.35f, t * 0.8f, c);
				r.line(cx - s * 0.35f, cy, cx + s * 0.35f, cy, t * 0.8f, c);
				r.line(cx - s * 0.35f, cy + s * 0.35f, cx + s * 0.1f, cy + s * 0.35f, t * 0.8f, c);
			}
			case FOLDER -> {
				r.border(cx - s * 0.8f, cy - s * 0.45f, s * 1.6f, s * 1.2f, s * 0.15f, t, c);
				r.line(cx - s * 0.8f, cy - s * 0.45f, cx - s * 0.75f, cy - s * 0.7f, t, c);
				r.line(cx - s * 0.75f, cy - s * 0.7f, cx - s * 0.15f, cy - s * 0.7f, t, c);
				r.line(cx - s * 0.15f, cy - s * 0.7f, cx, cy - s * 0.45f, t, c);
			}
			case MAP -> {
				r.line(cx - s * 0.8f, cy - s * 0.55f, cx - s * 0.27f, cy - s * 0.75f, t, c);
				r.line(cx - s * 0.27f, cy - s * 0.75f, cx + s * 0.27f, cy - s * 0.55f, t, c);
				r.line(cx + s * 0.27f, cy - s * 0.55f, cx + s * 0.8f, cy - s * 0.75f, t, c);
				r.line(cx - s * 0.8f, cy + s * 0.75f, cx - s * 0.27f, cy + s * 0.55f, t, c);
				r.line(cx - s * 0.27f, cy + s * 0.55f, cx + s * 0.27f, cy + s * 0.75f, t, c);
				r.line(cx + s * 0.27f, cy + s * 0.75f, cx + s * 0.8f, cy + s * 0.55f, t, c);
				r.line(cx - s * 0.8f, cy - s * 0.55f, cx - s * 0.8f, cy + s * 0.75f, t, c);
				r.line(cx + s * 0.8f, cy - s * 0.75f, cx + s * 0.8f, cy + s * 0.55f, t, c);
				r.line(cx - s * 0.27f, cy - s * 0.75f, cx - s * 0.27f, cy + s * 0.55f, t * 0.7f, c);
				r.line(cx + s * 0.27f, cy - s * 0.55f, cx + s * 0.27f, cy + s * 0.75f, t * 0.7f, c);
			}
			case EDIT -> {
				r.line(cx - s * 0.6f, cy + s * 0.6f, cx + s * 0.5f, cy - s * 0.5f, t * 1.6f, c);
				r.line(cx - s * 0.75f, cy + s * 0.75f, cx - s * 0.55f, cy + s * 0.55f, t, c);
				r.line(cx - s * 0.7f, cy + s * 0.85f, cx + s * 0.8f, cy + s * 0.85f, t * 0.7f, c);
			}
			case GEAR -> {
				r.ring(cx, cy, s * 0.45f, t, c);
				for (int i = 0; i < 8; i++) {
					double a = i * Math.PI / 4;
					float ox = (float) Math.cos(a), oy = (float) Math.sin(a);
					r.line(cx + ox * s * 0.55f, cy + oy * s * 0.55f, cx + ox * s * 0.85f, cy + oy * s * 0.85f, t * 1.5f, c);
				}
				r.circle(cx, cy, s * 0.15f, c);
			}
			case USERS -> {
				r.ring(cx - s * 0.25f, cy - s * 0.35f, s * 0.28f, t, c);
				r.ring(cx + s * 0.38f, cy - s * 0.25f, s * 0.22f, t, c);
				r.line(cx - s * 0.8f, cy + s * 0.7f, cx - s * 0.6f, cy + s * 0.15f, t, c);
				r.line(cx - s * 0.6f, cy + s * 0.15f, cx + s * 0.1f, cy + s * 0.15f, t, c);
				r.line(cx + s * 0.1f, cy + s * 0.15f, cx + s * 0.3f, cy + s * 0.7f, t, c);
				r.line(cx + s * 0.3f, cy + s * 0.2f, cx + s * 0.7f, cy + s * 0.2f, t, c);
				r.line(cx + s * 0.7f, cy + s * 0.2f, cx + s * 0.85f, cy + s * 0.6f, t, c);
			}
			case USER -> {
				r.ring(cx, cy - s * 0.35f, s * 0.32f, t, c);
				r.line(cx - s * 0.65f, cy + s * 0.75f, cx - s * 0.45f, cy + s * 0.15f, t, c);
				r.line(cx - s * 0.45f, cy + s * 0.15f, cx + s * 0.45f, cy + s * 0.15f, t, c);
				r.line(cx + s * 0.45f, cy + s * 0.15f, cx + s * 0.65f, cy + s * 0.75f, t, c);
			}
			case POWER -> {
				r.ring(cx, cy + s * 0.1f, s * 0.65f, t, c);
				r.line(cx, cy - s * 0.85f, cx, cy + s * 0.05f, t * 1.2f, c);
			}
			case SAVE -> {
				r.border(cx - s * 0.75f, cy - s * 0.75f, s * 1.5f, s * 1.5f, s * 0.15f, t, c);
				r.rect(cx - s * 0.4f, cy - s * 0.75f, s * 0.8f, s * 0.45f, c);
				r.border(cx - s * 0.45f, cy + s * 0.1f, s * 0.9f, s * 0.55f, 2, t * 0.7f, c);
			}
			case HEART -> {
				r.circle(cx - s * 0.33f, cy - s * 0.2f, s * 0.38f, c);
				r.circle(cx + s * 0.33f, cy - s * 0.2f, s * 0.38f, c);
				r.line(cx - s * 0.62f, cy + s * 0.05f, cx, cy + s * 0.75f, s * 0.42f, c);
				r.line(cx + s * 0.62f, cy + s * 0.05f, cx, cy + s * 0.75f, s * 0.42f, c);
			}
			case SYRINGE -> {
				r.line(cx - s * 0.45f, cy + s * 0.45f, cx + s * 0.4f, cy - s * 0.4f, t * 2.6f, c);
				r.line(cx + s * 0.4f, cy - s * 0.4f, cx + s * 0.75f, cy - s * 0.75f, t, c);
				r.line(cx + s * 0.25f, cy - s * 0.7f, cx + s * 0.7f, cy - s * 0.25f, t, c);
				r.line(cx - s * 0.45f, cy + s * 0.45f, cx - s * 0.85f, cy + s * 0.85f, t * 0.7f, c);
			}
			case BIOHAZARD -> {
				r.ring(cx, cy, s * 0.22f, t, c);
				for (int i = 0; i < 3; i++) {
					double a = -Math.PI / 2 + i * Math.PI * 2 / 3;
					float ox = (float) Math.cos(a), oy = (float) Math.sin(a);
					r.ring(cx + ox * s * 0.45f, cy + oy * s * 0.45f, s * 0.36f, t, c);
				}
			}
			case COMPASS -> {
				r.ring(cx, cy, s * 0.8f, t, c);
				r.line(cx - s * 0.3f, cy + s * 0.3f, cx + s * 0.35f, cy - s * 0.35f, t * 2, c);
				r.circle(cx, cy, t, c);
			}
			case CHECK -> {
				r.line(cx - s * 0.6f, cy, cx - s * 0.15f, cy + s * 0.45f, t * 1.3f, c);
				r.line(cx - s * 0.15f, cy + s * 0.45f, cx + s * 0.65f, cy - s * 0.5f, t * 1.3f, c);
			}
			case CLOSE -> {
				r.line(cx - s * 0.55f, cy - s * 0.55f, cx + s * 0.55f, cy + s * 0.55f, t * 1.2f, c);
				r.line(cx + s * 0.55f, cy - s * 0.55f, cx - s * 0.55f, cy + s * 0.55f, t * 1.2f, c);
			}
			case SEARCH -> {
				r.ring(cx - s * 0.15f, cy - s * 0.15f, s * 0.5f, t, c);
				r.line(cx + s * 0.22f, cy + s * 0.22f, cx + s * 0.75f, cy + s * 0.75f, t * 1.3f, c);
			}
			case STAR -> {
				float[] px = new float[10], py = new float[10];
				for (int i = 0; i < 10; i++) {
					double a = -Math.PI / 2 + i * Math.PI / 5;
					float rad = (i % 2 == 0 ? 0.85f : 0.38f) * s;
					px[i] = cx + (float) Math.cos(a) * rad;
					py[i] = cy + (float) Math.sin(a) * rad;
				}
				for (int i = 0; i < 10; i++) r.line(px[i], py[i], px[(i + 1) % 10], py[(i + 1) % 10], t, c);
			}
			case TRASH -> {
				r.line(cx - s * 0.75f, cy - s * 0.55f, cx + s * 0.75f, cy - s * 0.55f, t, c);
				r.line(cx - s * 0.2f, cy - s * 0.75f, cx + s * 0.2f, cy - s * 0.75f, t, c);
				r.border(cx - s * 0.55f, cy - s * 0.45f, s * 1.1f, s * 1.25f, s * 0.12f, t, c);
				r.line(cx - s * 0.2f, cy - s * 0.2f, cx - s * 0.2f, cy + s * 0.55f, t * 0.8f, c);
				r.line(cx + s * 0.2f, cy - s * 0.2f, cx + s * 0.2f, cy + s * 0.55f, t * 0.8f, c);
			}
			case COPY -> {
				r.border(cx - s * 0.7f, cy - s * 0.4f, s * 1.0f, s * 1.1f, s * 0.12f, t, c);
				r.border(cx - s * 0.3f, cy - s * 0.75f, s * 1.0f, s * 1.1f, s * 0.12f, t, c);
			}
			case PLUS -> {
				r.line(cx - s * 0.6f, cy, cx + s * 0.6f, cy, t * 1.2f, c);
				r.line(cx, cy - s * 0.6f, cx, cy + s * 0.6f, t * 1.2f, c);
			}
			case SUN, LIGHT -> {
				r.circle(cx, cy, s * 0.35f, c);
				for (int i = 0; i < 8; i++) {
					double a = i * Math.PI / 4;
					float ox = (float) Math.cos(a), oy = (float) Math.sin(a);
					r.line(cx + ox * s * 0.55f, cy + oy * s * 0.55f, cx + ox * s * 0.85f, cy + oy * s * 0.85f, t, c);
				}
			}
			case MOON -> {
				r.circle(cx, cy, s * 0.7f, c);
				r.circle(cx + s * 0.35f, cy - s * 0.25f, s * 0.55f, 0xFF0B0F0E);
			}
			case CLOUD, RAIN, SNOW, FOG -> {
				r.circle(cx - s * 0.3f, cy - s * 0.05f, s * 0.38f, c);
				r.circle(cx + s * 0.2f, cy - s * 0.25f, s * 0.48f, c);
				r.roundRect(cx - s * 0.75f, cy - s * 0.05f, s * 1.5f, s * 0.45f, s * 0.22f, c);
				if (icon == Icon.RAIN) {
					for (int i = -1; i <= 1; i++) r.line(cx + i * s * 0.4f, cy + s * 0.55f, cx + i * s * 0.4f - s * 0.12f, cy + s * 0.9f, t * 0.8f, c);
				} else if (icon == Icon.SNOW) {
					for (int i = -1; i <= 1; i++) r.circle(cx + i * s * 0.4f, cy + s * 0.72f, t * 0.9f, c);
				} else if (icon == Icon.FOG) {
					r.line(cx - s * 0.8f, cy + s * 0.65f, cx + s * 0.8f, cy + s * 0.65f, t * 0.8f, c);
					r.line(cx - s * 0.6f, cy + s * 0.9f, cx + s * 0.6f, cy + s * 0.9f, t * 0.8f, c);
				}
			}
			case CLOCK -> {
				r.ring(cx, cy, s * 0.8f, t, c);
				r.line(cx, cy, cx, cy - s * 0.5f, t, c);
				r.line(cx, cy, cx + s * 0.35f, cy + s * 0.15f, t, c);
			}
			case BOX, CUBE -> {
				r.border(cx - s * 0.65f, cy - s * 0.5f, s * 1.3f, s * 1.2f, s * 0.1f, t, c);
				r.line(cx - s * 0.65f, cy - s * 0.15f, cx + s * 0.65f, cy - s * 0.15f, t, c);
				r.line(cx - s * 0.15f, cy - s * 0.15f, cx + s * 0.15f, cy - s * 0.15f, t * 2, c);
			}
			case FLAG -> {
				r.line(cx - s * 0.55f, cy - s * 0.8f, cx - s * 0.55f, cy + s * 0.85f, t, c);
				r.roundRect(cx - s * 0.55f, cy - s * 0.8f, s * 1.2f, s * 0.8f, 2, c);
			}
			case WARNING -> {
				r.line(cx, cy - s * 0.8f, cx - s * 0.8f, cy + s * 0.7f, t, c);
				r.line(cx, cy - s * 0.8f, cx + s * 0.8f, cy + s * 0.7f, t, c);
				r.line(cx - s * 0.8f, cy + s * 0.7f, cx + s * 0.8f, cy + s * 0.7f, t, c);
				r.line(cx, cy - s * 0.25f, cx, cy + s * 0.2f, t, c);
				r.circle(cx, cy + s * 0.45f, t * 0.7f, c);
			}
			case INFO -> {
				r.ring(cx, cy, s * 0.8f, t, c);
				r.line(cx, cy - s * 0.05f, cx, cy + s * 0.45f, t, c);
				r.circle(cx, cy - s * 0.35f, t * 0.7f, c);
			}
			case KEYBOARD -> {
				r.border(cx - s * 0.85f, cy - s * 0.5f, s * 1.7f, s * 1.0f, s * 0.12f, t, c);
				for (int i = -2; i <= 2; i++) r.circle(cx + i * s * 0.3f, cy - s * 0.15f, t * 0.6f, c);
				r.line(cx - s * 0.45f, cy + s * 0.22f, cx + s * 0.45f, cy + s * 0.22f, t, c);
			}
			case SOUND -> {
				r.roundRect(cx - s * 0.8f, cy - s * 0.25f, s * 0.4f, s * 0.5f, 1, c);
				r.line(cx - s * 0.4f, cy - s * 0.25f, cx, cy - s * 0.65f, t, c);
				r.line(cx - s * 0.4f, cy + s * 0.25f, cx, cy + s * 0.65f, t, c);
				r.line(cx, cy - s * 0.65f, cx, cy + s * 0.65f, t, c);
				r.line(cx + s * 0.3f, cy - s * 0.3f, cx + s * 0.45f, cy, t * 0.8f, c);
				r.line(cx + s * 0.45f, cy, cx + s * 0.3f, cy + s * 0.3f, t * 0.8f, c);
			}
			case MONITOR -> {
				r.border(cx - s * 0.85f, cy - s * 0.65f, s * 1.7f, s * 1.1f, s * 0.12f, t, c);
				r.line(cx, cy + s * 0.45f, cx, cy + s * 0.75f, t, c);
				r.line(cx - s * 0.4f, cy + s * 0.8f, cx + s * 0.4f, cy + s * 0.8f, t, c);
			}
			case SPARKLE -> {
				r.line(cx, cy - s * 0.85f, cx, cy + s * 0.85f, t, c);
				r.line(cx - s * 0.85f, cy, cx + s * 0.85f, cy, t, c);
				r.line(cx - s * 0.4f, cy - s * 0.4f, cx + s * 0.4f, cy + s * 0.4f, t * 0.7f, c);
				r.line(cx + s * 0.4f, cy - s * 0.4f, cx - s * 0.4f, cy + s * 0.4f, t * 0.7f, c);
				r.circle(cx, cy, s * 0.18f, c);
			}
			case LOCK -> {
				r.roundRect(cx - s * 0.6f, cy - s * 0.1f, s * 1.2f, s * 0.9f, s * 0.12f, c);
				r.ring(cx, cy - s * 0.25f, s * 0.38f, t, c);
			}
			case GRID -> {
				for (int i = -1; i <= 1; i += 2) {
					r.line(cx + i * s * 0.3f, cy - s * 0.8f, cx + i * s * 0.3f, cy + s * 0.8f, t * 0.8f, c);
					r.line(cx - s * 0.8f, cy + i * s * 0.3f, cx + s * 0.8f, cy + i * s * 0.3f, t * 0.8f, c);
				}
			}
			case LAYERS -> {
				for (int i = 0; i < 3; i++) r.border(cx - s * 0.7f, cy - s * 0.65f + i * s * 0.4f, s * 1.4f, s * 0.5f, 3, t * 0.8f, c);
			}
			case MOVE -> {
				r.line(cx - s * 0.8f, cy, cx + s * 0.8f, cy, t, c);
				r.line(cx, cy - s * 0.8f, cx, cy + s * 0.8f, t, c);
				r.circle(cx, cy, t * 1.3f, c);
			}
			case ROTATE, UNDO, REDO -> {
				r.ring(cx, cy, s * 0.6f, t, c);
				float dir = icon == Icon.UNDO ? -1 : 1;
				r.line(cx + dir * s * 0.6f, cy - s * 0.1f, cx + dir * s * 0.85f, cy - s * 0.45f, t, c);
				r.line(cx + dir * s * 0.6f, cy - s * 0.1f, cx + dir * s * 0.25f, cy - s * 0.3f, t, c);
			}
			case SCALE -> {
				r.border(cx - s * 0.8f, cy - s * 0.1f, s * 0.9f, s * 0.9f, 2, t, c);
				r.line(cx - s * 0.1f, cy + s * 0.1f, cx + s * 0.75f, cy - s * 0.75f, t, c);
				r.line(cx + s * 0.35f, cy - s * 0.75f, cx + s * 0.75f, cy - s * 0.75f, t, c);
				r.line(cx + s * 0.75f, cy - s * 0.75f, cx + s * 0.75f, cy - s * 0.35f, t, c);
			}
			case WEAPON -> {
				r.roundRect(cx - s * 0.85f, cy - s * 0.35f, s * 1.5f, s * 0.35f, 2, c);
				r.roundRect(cx - s * 0.55f, cy - s * 0.05f, s * 0.3f, s * 0.65f, 2, c);
				r.line(cx + s * 0.65f, cy - s * 0.2f, cx + s * 0.9f, cy - s * 0.2f, t, c);
			}
			case AMMO -> {
				for (int i = -1; i <= 1; i++) r.roundRect(cx + i * s * 0.45f - s * 0.15f, cy - s * 0.6f, s * 0.3f, s * 1.3f, s * 0.15f, c);
			}
			case FOOD -> {
				r.ring(cx, cy + s * 0.1f, s * 0.6f, t, c);
				r.line(cx - s * 0.1f, cy - s * 0.5f, cx + s * 0.25f, cy - s * 0.85f, t, c);
			}
			case TOOL -> {
				r.line(cx - s * 0.6f, cy + s * 0.6f, cx + s * 0.3f, cy - s * 0.3f, t * 1.5f, c);
				r.ring(cx + s * 0.45f, cy - s * 0.45f, s * 0.3f, t, c);
			}
			case CHAT -> {
				r.border(cx - s * 0.8f, cy - s * 0.65f, s * 1.6f, s * 1.1f, s * 0.3f, t, c);
				r.line(cx - s * 0.35f, cy + s * 0.45f, cx - s * 0.55f, cy + s * 0.85f, t, c);
			}
		}
	}
}
