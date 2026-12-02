package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Panel;

/**
 * Base for in-game and menu sub-screens: a dimmed, blurred view of what is behind and a glass panel with
 * a title bar and close button. Subclasses fill {@link #body}.
 */
public abstract class OverlayScreen extends Screen {
	protected Panel panel;
	protected Widget body;
	protected float panelWidth = 980, panelHeight = 680;

	protected abstract String titleKey();

	protected abstract void buildBody(Widget body);

	@Override
	public boolean isOverlay() {
		return true;
	}

	@Override
	protected final void build() {
		float w = Math.min(panelWidth, engine.uiRenderer().width() - 60), h = Math.min(panelHeight, engine.uiRenderer().height() - 60);
		panel = new Panel(Panel.Look.GLASS);
		panel.anchor(0.5f, 0.5f, 0.5f, 0.5f, 0, 0, 0, 0);
		panel.size(w, h);
		panel.padding(26, 22);
		panel.padT = 74;
		body = new Widget();
		body.fill(0);
		panel.add(body);
		Button close = new Button("", this::onBack).style(Button.Style.GHOST).icon(Icons.Icon.CLOSE);
		// anchors are relative to the padded content box: pull the button back into the title bar corner
		close.anchor(1, 0, 1, 0, panel.padR - 14, -panel.padT + 12, 0, 0);
		close.size(40, 40);
		close.tooltip = ui.tr("common.close");
		panel.add(close);
		add(panel);
		buildBody(body);
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		r.rect(0, 0, r.width(), r.height(), 0x88000000);
	}

	@Override
	public void renderExtra(UiRenderer r) {
		if (panel == null) return;
		r.text(ui.tr(titleKey()), panel.x + 28, panel.y + 22, FontWeight.BOLD, 24, ui.theme().textPrimary);
		r.rect(panel.x + 28, panel.y + 60, panel.w - 56, 1, 0x1FFFFFFF);
	}

	protected static Widget column(float gap) {
		return new Widget().layout(FlexLayout.column(gap));
	}

	protected static Widget row(float gap) {
		return new Widget().layout(FlexLayout.row(gap));
	}
}
