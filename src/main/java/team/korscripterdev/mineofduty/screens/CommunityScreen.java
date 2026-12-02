package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.community.Community;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;

/** A community's stash: resources, members and roles, recent events; donate supplies or draw medicine. */
public final class CommunityScreen extends OverlayScreen {
	private final String communityId;

	public CommunityScreen(String communityId) {
		this.communityId = communityId;
		panelWidth = 900;
		panelHeight = 680;
	}

	@Override
	protected String titleKey() {
		return "community.title";
	}

	@Override
	protected void buildBody(Widget body) {
		GameSession s = engine.session();
		Community c = s.communities().get(communityId);
		Widget col = new Widget().layout(FlexLayout.column(10));
		ScrollView sv = new ScrollView(col);
		sv.fill(0);
		body.add(sv);
		if (c == null) return;
		describe(ui, engine, c, col);
		Widget row = new Widget().layout(FlexLayout.row(10));
		row.prefH = 44;
		var inv = s.player().inventory;
		Button food = new Button(ui.tr("community.donate_food"), () -> {
			int n = inv.count("ration");
			inv.remove("ration", n, false);
			c.food += n * 3;
			c.trustPlayer = Math.min(1f, c.trustPlayer + n * 0.01f);
			invalidate();
		});
		food.enabled = inv.has("ration", 1);
		food.grow = 1;
		row.add(food);
		Button scrap = new Button(ui.tr("community.donate_scrap"), () -> {
			int n = inv.count("scrap");
			inv.remove("scrap", n, false);
			c.scrap += n;
			invalidate();
		});
		scrap.enabled = inv.has("scrap", 1);
		scrap.grow = 1;
		row.add(scrap);
		Button seeds = new Button(ui.tr("community.plant"), () -> {
			int n = inv.count("seed_packet");
			inv.remove("seed_packet", n, false);
			c.food += n * 4;
			c.morale = Math.min(1f, c.morale + 0.05f);
			s.flags().increment("seeds_planted", n);
			invalidate();
		});
		seeds.enabled = inv.has("seed_packet", 1) && c.playerHome;
		seeds.grow = 1;
		row.add(seeds);
		col.add(row);
		Widget row2 = new Widget().layout(FlexLayout.row(10));
		row2.prefH = 44;
		Button syr = new Button(ui.tr("community.donate_syringe"), () -> {
			inv.remove("cure_syringe", 1, false);
			c.medicine += 1;
			invalidate();
		});
		syr.enabled = inv.has("cure_syringe", 1);
		syr.grow = 1;
		row2.add(syr);
		Button take = new Button(ui.tr("community.take_syringe"), () -> {
			c.medicine -= 1;
			inv.add("cure_syringe", 1);
			c.trustPlayer = Math.max(0, c.trustPlayer - 0.02f);
			invalidate();
		});
		take.enabled = c.medicine >= 1 && (c.playerHome || c.trustPlayer > 0.6f);
		take.grow = 1;
		row2.add(take);
		col.add(row2);
	}

	/** Shared community summary (also used by the journal). */
	static void describe(UiContext ui, GameEngine engine, Community c, Widget into) {
		boolean ko = engine.lang().isKorean();
		GameSession s = engine.session();
		into.add(new Label(c.name(ko)).style(FontWeight.BOLD, 24));
		into.add(new Label(ui.tr("community.stats", c.size(), Math.round(c.food), Math.round(c.medicine), Math.round(c.scrap))).color(ui.theme().textSecondary));
		into.add(new Label(ui.tr("community.morale", Math.round(c.morale * 100), Math.round(c.trustPlayer * 100), c.development)).color(ui.theme().textSecondary));
		into.add(new Label(ui.tr("community.goal." + c.goal)).color(ui.theme().accent));
		into.add(new Label(ui.tr("community.members")).style(FontWeight.SEMI_BOLD, 16));
		for (String id : c.members) {
			Npc n = s.npc(id);
			if (n == null) continue;
			into.add(new Label("• " + n.displayName(ko) + " — " + ui.tr("skill." + c.roles.getOrDefault(id, "scout")) + " · " + ui.tr("status." + n.status.name().toLowerCase(java.util.Locale.ROOT)))
					.color(ui.theme().textSecondary));
		}
		into.add(new Label(ui.tr("community.recent")).style(FontWeight.SEMI_BOLD, 16));
		for (int i = c.log.size() - 1; i >= Math.max(0, c.log.size() - 8); i--) {
			String[] e = c.log.get(i).split(":", 2);
			String[] who = e.length > 1 ? e[1].split("\\|") : new String[] {""};
			String name = ko ? who[0] : (who.length > 1 ? who[1] : who[0]);
			into.add(new Label("• " + ui.tr(e[0], name)).wrapping().color(ui.theme().textMuted));
		}
	}
}
