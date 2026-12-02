package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.save.SaveManager;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;

/** Shown when the player went down with nobody near to help. Reload from the last checkpoint or quit to the menu. */
public final class GameOverScreen extends Screen {
	private float time;

	@Override
	public boolean isOverlay() {
		return true;
	}

	@Override
	public boolean onBack() {
		return false;
	}

	@Override
	public void tick(float dt) {
		time += dt;
	}

	@Override
	protected void build() {
		Widget row = new Widget().layout(FlexLayout.row(12).justify(FlexLayout.Justify.CENTER));
		row.anchor(0, 0.62f, 1, 0.62f, 0, 0, 0, 0);
		row.prefH = 48;
		if (engine.playingUserMap()) {
			row.add(new Button(ui.tr("pause.restart_map"), engine::restartMap).style(Button.Style.PRIMARY));
			if (engine.playingFromEditor()) row.add(new Button(ui.tr("pause.return_editor"), engine::returnToEditor));
		} else {
			boolean hasCheckpoint = engine.saves().exists(SaveManager.CHECKPOINT);
			Button load = new Button(ui.tr("gameover.checkpoint"), () -> {
				if (!engine.loadGame(SaveManager.CHECKPOINT)) engine.returnToMenu();
			}).style(Button.Style.PRIMARY);
			load.enabled = hasCheckpoint;
			row.add(load);
		}
		row.add(new Button(ui.tr("pause.main_menu"), engine::returnToMenu));
		add(row);
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		r.rect(0, 0, r.width(), r.height(), ((int) (Math.min(1f, time) * 200) << 24) | 0x0A0404);
	}

	@Override
	public void renderExtra(UiRenderer r) {
		r.text(ui.tr("gameover.title"), r.width() / 2, r.height() * 0.38f, FontWeight.BLACK, 56, 0xFFE8D6D0, UiRenderer.Align.CENTER);
		r.text(ui.tr("gameover.body"), r.width() / 2, r.height() * 0.38f + 80, FontWeight.MEDIUM, 17, ui.theme().textSecondary, UiRenderer.Align.CENTER);
	}
}
