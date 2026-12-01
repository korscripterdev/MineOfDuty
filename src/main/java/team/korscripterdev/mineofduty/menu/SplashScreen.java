package team.korscripterdev.mineofduty.menu;

import team.korscripterdev.mineofduty.MineOfDuty;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

/**
 * Studio card followed by the title and a loading bar that reflects real engine loading progress.
 * Replaces both Minecraft's Mojang splash and its resource loading overlay.
 */
public final class SplashScreen extends Screen {
	private float time;
	private float shownProgress;

	@Override
	protected void build() {
	}

	@Override
	public void tick(float dt) {
		time += dt;
		float target = engine.loader().progress();
		shownProgress += (target - shownProgress) * MathUtil.damp(6f, dt);
	}

	@Override
	public boolean onBack() {
		return false;
	}

	@Override
	public boolean showsWorld() {
		return false;
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		Theme t = ui.theme();
		float w = r.width(), h = r.height();
		r.gradient(0, 0, w, h, 0, 0xFF060908, 0xFF0D1311);
		// drifting dust motes
		for (int i = 0; i < 40; i++) {
			float px = (float) ((i * 97.13 + time * (6 + i % 5)) % (w + 40)) - 20;
			float py = (float) ((i * 53.7 + Math.sin(time * 0.3 + i) * 30) % h);
			r.circle(px, py, 1.2f + (i % 3) * 0.6f, Theme.withAlpha(0xFFE8D9B5, 0.06f + (i % 4) * 0.02f));
		}
		float studio = MathUtil.smoothstep(0.2f, 0.9f, time) * (1f - MathUtil.smoothstep(2.0f, 2.6f, time));
		if (studio > 0.01f) {
			r.pushAlpha(studio);
			r.text(MineOfDuty.AUTHOR, w / 2, h / 2 - 30, FontWeight.EXTRA_BOLD, 40, t.textPrimary, UiRenderer.Align.CENTER);
			r.text(ui.tr("splash.presents"), w / 2, h / 2 + 22, FontWeight.LIGHT, 16, t.textSecondary, UiRenderer.Align.CENTER);
			r.popAlpha();
		}
		float title = MathUtil.smoothstep(2.4f, 3.3f, time);
		if (title > 0.01f) {
			r.pushAlpha(title);
			float ty = h * 0.40f + (1 - title) * 16;
			r.text("MINE OF DUTY", w / 2, ty, FontWeight.BLACK, 72, t.textPrimary, UiRenderer.Align.CENTER);
			r.text(ui.tr("game.tagline"), w / 2, ty + 96, FontWeight.REGULAR, 18, t.textSecondary, UiRenderer.Align.CENTER);
			float bw = Math.min(520, w * 0.5f), bx = (w - bw) / 2, by = h * 0.72f;
			r.roundRect(bx, by, bw, 4, 2, 0x22FFFFFF);
			r.roundRect(bx, by, bw * shownProgress, 4, 2, t.accent);
			r.text(ui.tr(engine.loader().currentLabel()), bx, by + 14, FontWeight.MEDIUM, 14, t.textMuted);
			r.text(Math.round(shownProgress * 100) + "%", bx + bw, by + 14, FontWeight.SEMI_BOLD, 14, t.textSecondary, UiRenderer.Align.RIGHT);
			r.popAlpha();
		}
	}
}
