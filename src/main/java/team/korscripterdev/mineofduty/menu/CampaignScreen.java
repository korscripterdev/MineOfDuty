package team.korscripterdev.mineofduty.menu;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.mission.MissionDef;
import team.korscripterdev.mineofduty.save.SaveData;
import team.korscripterdev.mineofduty.save.SaveManager;
import team.korscripterdev.mineofduty.screens.OverlayScreen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;

import java.util.HashSet;
import java.util.Set;

/** Campaign overview: the chapters of the main story with progress from the most recent save. */
public final class CampaignScreen extends OverlayScreen {
	public CampaignScreen() {
		panelWidth = 900;
		panelHeight = 720;
	}

	@Override
	protected String titleKey() {
		return "menu.campaign";
	}

	@Override
	protected void buildBody(Widget body) {
		boolean ko = engine.lang().isKorean();
		Set<String> done = new HashSet<>();
		SaveManager.SlotInfo latest = engine.saves().latest();
		if (latest != null) {
			try {
				SaveData d = engine.saves().load(latest.slot());
				done.addAll(d.missionsCompleted);
			} catch (SaveManager.SaveException ignored) {
				// progress simply shows as not started
			}
		}
		Widget col = new Widget().layout(FlexLayout.column(8));
		int chapter = 1;
		for (MissionDef d : engine.gameData().missions) {
			if (d.kind != MissionDef.Kind.MAIN) continue;
			boolean complete = done.contains(d.id);
			Widget row = new Widget().layout(FlexLayout.column(2));
			row.padding(12, 8);
			row.add(new Label(ui.tr("campaign.chapter", chapter++) + "  " + d.title(ko) + (complete ? "  ✓" : "")).style(FontWeight.BOLD, 18).color(complete ? ui.theme().success : ui.theme().textPrimary));
			row.add(new Label(d.summary(ko)).wrapping().color(ui.theme().textSecondary));
			col.add(row);
		}
		ScrollView sv = new ScrollView(col);
		sv.grow = 1;
		Widget layout = new Widget().layout(FlexLayout.column(12));
		layout.fill(0);
		layout.add(sv);
		Widget actions = new Widget().layout(FlexLayout.row(10).justify(FlexLayout.Justify.END));
		actions.prefH = 44;
		Button cont = new Button(ui.tr("menu.continue"), () -> {
			if (latest != null) engine.loadGame(latest.slot());
		}).style(Button.Style.PRIMARY);
		cont.enabled = latest != null;
		actions.add(cont);
		actions.add(new Button(ui.tr("menu.new_game"), engine::newGame));
		layout.add(actions);
		body.add(layout);
	}
}
