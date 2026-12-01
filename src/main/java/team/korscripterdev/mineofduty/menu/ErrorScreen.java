package team.korscripterdev.mineofduty.menu;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.Panel;

/** Shown when a frame or the loader fails. Offers safe mode, returning to the menu, or quitting. */
public final class ErrorScreen extends Screen {
	private final String summary;
	private final String reportPath;

	public ErrorScreen(String summary, String reportPath) {
		this.summary = summary;
		this.reportPath = reportPath;
	}

	@Override
	public boolean showsWorld() {
		return false;
	}

	@Override
	public boolean onBack() {
		return false;
	}

	@Override
	protected void build() {
		Panel p = new Panel(Panel.Look.SOLID);
		p.anchor(0.5f, 0.5f, 0.5f, 0.5f, 0, 0, 0, 0);
		p.prefW = 760;
		p.padding(32);
		p.layout(FlexLayout.column(14));
		Label title = new Label(ui.tr("error.title")).style(FontWeight.BOLD, 28);
		p.add(title);
		p.add(new Label(ui.tr("error.body")).wrapping().color(ui.theme().textSecondary));
		Label detail = new Label(summary).wrapping().color(ui.theme().danger);
		detail.size = 14;
		p.add(detail);
		if (!reportPath.isEmpty()) {
			Label path = new Label(ui.tr("error.report", reportPath)).wrapping().color(ui.theme().textMuted);
			path.size = 13;
			p.add(path);
		}
		Widget row = new Widget().layout(FlexLayout.row(10).justify(FlexLayout.Justify.END));
		row.prefH = 44;
		row.add(new Button(ui.tr("error.safe_mode"), () -> {
			engine.settings().developer.safeMode = true;
			engine.settingsStore().save();
			engine.screens().replaceAll(new MainMenuScreen(), true);
		}).icon(Icons.Icon.WARNING));
		row.add(new Button(ui.tr("error.menu"), () -> engine.screens().replaceAll(new MainMenuScreen(), true)));
		row.add(new Button(ui.tr("menu.quit"), () -> engine.host().requestQuit()).style(Button.Style.DANGER));
		p.add(row);
		add(p);
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		r.gradient(0, 0, r.width(), r.height(), 0, 0xFF140A0A, 0xFF080606);
	}
}
