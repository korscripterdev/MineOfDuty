package team.korscripterdev.mineofduty.menu;

import team.korscripterdev.mineofduty.MineOfDuty;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.ArrayList;
import java.util.List;

/** Scrolling credits. After the ending it returns the player to the restored world. */
public final class CreditsScreen extends Screen {
	private final boolean afterEnding;
	private float scroll;
	private final List<String[]> lines = new ArrayList<>();

	public CreditsScreen(boolean afterEnding) {
		this.afterEnding = afterEnding;
	}

	@Override
	public void onOpen() {
		lines.clear();
		lines.add(new String[] {"H", "MINE OF DUTY"});
		lines.add(new String[] {"S", ui.tr("game.tagline")});
		lines.add(new String[] {"G", ""});
		lines.add(new String[] {"T", ui.tr("credits.created_by")});
		lines.add(new String[] {"N", MineOfDuty.AUTHOR});
		lines.add(new String[] {"T", ui.tr("credits.team")});
		lines.add(new String[] {"N", MineOfDuty.AUTHOR});
		for (String role : new String[] {"credits.design", "credits.engine", "credits.ai", "credits.story", "credits.audio", "credits.ui"}) {
			lines.add(new String[] {"T", ui.tr(role)});
			lines.add(new String[] {"N", MineOfDuty.AUTHOR});
		}
		lines.add(new String[] {"G", ""});
		lines.add(new String[] {"T", ui.tr("credits.cast")});
		if (engine.gameData() != null) {
			boolean ko = engine.lang().isKorean();
			for (var c : engine.gameData().companions) lines.add(new String[] {"N", c.name(ko)});
		}
		lines.add(new String[] {"G", ""});
		lines.add(new String[] {"T", ui.tr("credits.thirdparty")});
		lines.add(new String[] {"S", "Pretendard — Kil Hyung-jin, SIL Open Font License 1.1"});
		lines.add(new String[] {"S", "Minecraft 1.20.1 (Mojang Studios) · Fabric Loader · LWJGL 3 · Gson"});
		lines.add(new String[] {"G", ""});
		lines.add(new String[] {"S", ui.tr("credits.license")});
		lines.add(new String[] {"G", ""});
		lines.add(new String[] {"H", ui.tr(afterEnding ? "credits.thanks_ending" : "credits.thanks")});
	}

	@Override
	protected void build() {
	}

	@Override
	public boolean showsWorld() {
		return afterEnding;
	}

	@Override
	public void tick(float dt) {
		scroll += dt * 48f;
		if (scroll > lines.size() * 70f + engine.uiRenderer().height() + 100) onBack();
	}

	@Override
	public boolean onBack() {
		engine.screens().pop();
		return true;
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		r.rect(0, 0, r.width(), r.height(), afterEnding ? 0x99000000 : 0xFF07090A);
	}

	@Override
	public void renderExtra(UiRenderer r) {
		float y = r.height() - scroll;
		for (String[] l : lines) {
			switch (l[0]) {
				case "H" -> {
					r.text(l[1], r.width() / 2, y, FontWeight.BLACK, 44, ui.theme().textPrimary, UiRenderer.Align.CENTER);
					y += 80;
				}
				case "T" -> {
					r.text(l[1], r.width() / 2, y, FontWeight.MEDIUM, 15, ui.theme().accent, UiRenderer.Align.CENTER);
					y += 26;
				}
				case "N" -> {
					r.text(l[1], r.width() / 2, y, FontWeight.SEMI_BOLD, 22, ui.theme().textPrimary, UiRenderer.Align.CENTER);
					y += 48;
				}
				case "S" -> {
					r.text(l[1], r.width() / 2, y, FontWeight.REGULAR, 15, ui.theme().textSecondary, UiRenderer.Align.CENTER);
					y += 36;
				}
				default -> y += 70;
			}
		}
		r.text(ui.tr("credits.skip"), r.width() - 24, r.height() - 36, FontWeight.MEDIUM, 13, ui.theme().textMuted, UiRenderer.Align.RIGHT);
	}
}
