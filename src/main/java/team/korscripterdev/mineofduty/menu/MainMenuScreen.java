package team.korscripterdev.mineofduty.menu;

import team.korscripterdev.mineofduty.MineOfDuty;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Modal;

/** Title menu. The live 3D scene behind it is drawn by the world renderer. */
public final class MainMenuScreen extends Screen {
	private float time;

	@Override
	public boolean onBack() {
		return false;
	}

	@Override
	public void onOpen() {
		if (engine.world() != null) {
			engine.setCameraDriver(new MenuScene(engine.world(), engine.world().infection() < 0.5f));
			engine.setWorldTimeScale(0.15f);
		}
	}

	@Override
	public void tick(float dt) {
		time += dt;
	}

	@Override
	protected void build() {
		Widget column = new Widget().layout(FlexLayout.column(2));
		column.anchor(0, 0.5f, 0, 0.5f, 84, 70, 0, 0);
		column.prefW = 380;
		column.add(menu("menu.new_game", Icons.Icon.PLAY, this::newGame));
		column.add(menu("menu.continue", Icons.Icon.CONTINUE, this::continueGame));
		column.add(menu("menu.campaign", Icons.Icon.BOOK, () -> engine.screens().push(new CampaignScreen())));
		column.add(menu("menu.saves", Icons.Icon.FOLDER, () -> engine.screens().push(new team.korscripterdev.mineofduty.screens.SavesScreen(team.korscripterdev.mineofduty.screens.SavesScreen.Mode.MANAGE))));
		column.add(menu("menu.user_maps", Icons.Icon.MAP, () -> engine.screens().push(new team.korscripterdev.mineofduty.editor.UserMapsScreen())));
		column.add(menu("menu.editor", Icons.Icon.EDIT, this::newMapInEditor));
		column.add(menu("menu.settings", Icons.Icon.GEAR, () -> engine.screens().push(new SettingsScreen())));
		column.add(menu("menu.credits", Icons.Icon.USERS, () -> engine.screens().push(new CreditsScreen(false))));
		column.add(menu("menu.quit", Icons.Icon.POWER, this::confirmQuit));
		add(column);
	}

	private Button menu(String key, Icons.Icon icon, Runnable action) {
		Button b = new Button(ui.tr(key), action).style(Button.Style.MENU).icon(icon);
		b.prefH = 54;
		return b;
	}

	private void newGame() {
		if (engine.saves().latest() == null) {
			engine.newGame();
			return;
		}
		Modal m = new Modal(ui.tr("menu.new_game"));
		m.text(ui, ui.tr("menu.new_game_confirm"));
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("menu.new_game"), Button.Style.PRIMARY, () -> {
			m.close(ui);
			engine.newGame();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	private void continueGame() {
		var latest = engine.saves().latest();
		if (latest != null) engine.loadGame(latest.slot());
	}

	/** Opens the editor on a fresh, unsaved map. */
	private void newMapInEditor() {
		team.korscripterdev.mineofduty.editor.MapDocument d = new team.korscripterdev.mineofduty.editor.MapDocument();
		d.name = ui.tr("maps.untitled");
		d.author = MineOfDuty.AUTHOR;
		engine.openEditor(engine.maps().freeId(d.name), d);
	}

	private void confirmQuit() {
		Modal m = new Modal(ui.tr("menu.quit_confirm_title"));
		m.text(ui, ui.tr("menu.quit_confirm_body"));
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("menu.quit"), Button.Style.DANGER, () -> engine.host().requestQuit());
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		float w = r.width(), h = r.height();
		// left-side scrim keeps the menu readable over the live scene
		r.gradientH(0, 0, w * 0.32f, h, 0xD0050807, 0x9A050807);
		r.gradientH(w * 0.32f, 0, w * 0.3f, h, 0x9A050807, 0x00050807);
		r.gradient(0, h * 0.7f, w, h * 0.3f, 0, 0x00000000, 0x99000000);
	}

	@Override
	public void renderExtra(UiRenderer r) {
		Theme t = ui.theme();
		float h = r.height();
		float ty = h * 0.5f - 300;
		r.text("MINE OF DUTY", 84, ty, FontWeight.BLACK, 60, t.textPrimary);
		r.text(ui.tr("game.tagline"), 88, ty + 78, FontWeight.MEDIUM, 17, t.textSecondary);
		r.rect(88, ty + 116, 56, 3, t.accent);
		r.text(MineOfDuty.TITLE + " " + engine.version() + " · Minecraft 1.20.1", 84, h - 64, FontWeight.MEDIUM, 13, t.textMuted);
		r.text(ui.tr("menu.made_by", MineOfDuty.AUTHOR), 84, h - 42, FontWeight.SEMI_BOLD, 13, t.textSecondary);
	}
}
