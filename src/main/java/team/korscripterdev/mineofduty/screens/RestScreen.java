package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.save.SaveManager;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;

/** Resting at a bed or campfire: pass time (only when no infected are near), heal and save. */
public final class RestScreen extends OverlayScreen {
	private final String poi;
	private Label status;

	public RestScreen(String poi) {
		this.poi = poi;
		panelWidth = 560;
		panelHeight = 340;
	}

	@Override
	protected String titleKey() {
		return poi.contains("campfire") ? "rest.campfire" : "rest.title";
	}

	@Override
	protected void buildBody(Widget body) {
		Widget col = new Widget().layout(FlexLayout.column(14));
		col.fill(0);
		col.add(new Label(ui.tr("rest.body")).wrapping().color(ui.theme().textSecondary));
		Widget row = new Widget().layout(FlexLayout.row(10));
		row.prefH = 44;
		row.add(new Button(ui.tr("rest.one_hour"), () -> rest(1f)).grow(1));
		row.add(new Button(ui.tr("rest.four_hours"), () -> rest(4f)).grow(1));
		row.add(new Button(ui.tr("rest.until_morning"), () -> {
			float now = engine.world().timeOfDay();
			rest(now < 7f ? 7f - now : 31f - now);
		}).style(Button.Style.PRIMARY).grow(1));
		col.add(row);
		status = new Label("");
		status.color = ui.theme().warning;
		col.add(status);
		body.add(col);
	}

	private void rest(float hours) {
		var s = engine.session();
		if (s == null) return;
		if (!s.rest(hours)) {
			status.setText(ui.tr("rest.unsafe"));
			return;
		}
		engine.saveGame(SaveManager.AUTOSAVE);
		s.notice("휴식을 취했다 (" + Math.round(hours) + "시간)", "Rested for " + Math.round(hours) + " hours", "MOON");
		engine.screens().pop();
	}
}
