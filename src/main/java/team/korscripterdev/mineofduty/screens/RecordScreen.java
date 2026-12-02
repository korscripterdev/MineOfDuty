package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.story.RecordLibrary;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;

/** Reads a research log, terminal entry or recorded message. */
public final class RecordScreen extends OverlayScreen {
	private final String recordId;

	public RecordScreen(String recordId) {
		this.recordId = recordId;
		panelWidth = 820;
		panelHeight = 640;
	}

	@Override
	protected String titleKey() {
		return "record.title";
	}

	@Override
	protected void buildBody(Widget body) {
		RecordLibrary.Record r = engine.gameData().records.get(recordId);
		boolean ko = engine.lang().isKorean();
		Widget col = new Widget().layout(FlexLayout.column(10));
		col.padding(4, 6);
		if (r == null) {
			col.add(new Label(ui.tr("record.missing")).wrapping());
		} else {
			col.add(new Label(r.title(ko)).style(FontWeight.BOLD, 26).wrapping());
			col.add(new Label(r.author(ko)).style(FontWeight.MEDIUM, 14).color(ui.theme().textMuted));
			Label text = new Label(r.body(ko)).style(FontWeight.REGULAR, 17).wrapping();
			text.lineSpacing = 1.3f;
			text.color = ui.theme().textSecondary;
			col.add(text);
		}
		ScrollView sv = new ScrollView(col);
		sv.fill(0);
		body.add(sv);
	}
}
