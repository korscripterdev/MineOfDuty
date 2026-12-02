package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.menu.SettingsScreen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Modal;

/** In-game pause menu. */
public final class PauseScreen extends Screen {
	@Override
	public boolean isOverlay() {
		return true;
	}

	@Override
	protected void build() {
		Widget col = new Widget().layout(FlexLayout.column(2));
		col.anchor(0, 0.5f, 0, 0.5f, 84, 40, 0, 0);
		col.prefW = 360;
		col.add(item("pause.resume", Icons.Icon.PLAY, () -> engine.screens().pop()));
		if (!engine.playingUserMap()) {
			col.add(item("pause.save", Icons.Icon.SAVE, () -> engine.screens().push(new SavesScreen(SavesScreen.Mode.SAVE))));
			col.add(item("pause.load", Icons.Icon.FOLDER, () -> engine.screens().push(new SavesScreen(SavesScreen.Mode.LOAD))));
		} else {
			col.add(item("pause.restart_map", Icons.Icon.UNDO, engine::restartMap));
		}
		if (engine.playingFromEditor()) col.add(item("pause.return_editor", Icons.Icon.EDIT, engine::returnToEditor));
		col.add(item("pause.journal", Icons.Icon.BOOK, () -> engine.screens().push(new JournalScreen())));
		col.add(item("pause.map", Icons.Icon.MAP, () -> engine.screens().push(new MapScreen())));
		col.add(item("menu.settings", Icons.Icon.GEAR, () -> engine.screens().push(new SettingsScreen())));
		col.add(item("pause.main_menu", Icons.Icon.BACK, () -> confirm("pause.main_menu_confirm", engine::returnToMenu)));
		col.add(item("menu.quit", Icons.Icon.POWER, () -> confirm("menu.quit_confirm_body", () -> engine.host().requestQuit())));
		add(col);
	}

	private Button item(String key, Icons.Icon icon, Runnable r) {
		Button b = new Button(ui.tr(key), r).style(Button.Style.MENU).icon(icon);
		b.prefH = 52;
		return b;
	}

	private void confirm(String bodyKey, Runnable action) {
		Modal m = new Modal(ui.tr("common.confirm"));
		m.text(ui, ui.tr(bodyKey));
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("common.ok"), Button.Style.DANGER, () -> {
			m.close(ui);
			action.run();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		r.gradientH(0, 0, r.width() * 0.45f, r.height(), 0xD0050807, 0x40050807);
		r.rect(0, 0, r.width(), r.height(), 0x55000000);
	}

	@Override
	public void renderExtra(UiRenderer r) {
		r.text(ui.tr("pause.title"), 84, r.height() * 0.5f - 300, FontWeight.BLACK, 46, ui.theme().textPrimary);
		var s = engine.session();
		if (s != null) {
			long sec = (long) s.playSeconds;
			r.text(ui.tr("pause.playtime", sec / 3600, (sec / 60) % 60), 88, r.height() * 0.5f - 238, FontWeight.MEDIUM, 15, ui.theme().textMuted);
		}
	}
}
