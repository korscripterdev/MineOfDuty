package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.ai.relationship.RelationshipGraph;
import team.korscripterdev.mineofduty.community.Community;
import team.korscripterdev.mineofduty.dialogue.DialogueDirector;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.mission.MissionDef;
import team.korscripterdev.mineofduty.mission.MissionEngine;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.story.RecordLibrary;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.TabBar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Journal: missions (with tracking), research records, people and relationships, communities, dialogue history. */
public final class JournalScreen extends OverlayScreen {
	private int tab;
	private String selected;

	public JournalScreen() {
		panelWidth = 1180;
		panelHeight = 740;
	}

	@Override
	protected String titleKey() {
		return "journal.title";
	}

	@Override
	public boolean onUnhandledEvent(team.korscripterdev.mineofduty.input.InputSystem.Event e) {
		if (engine.input().matches(e, Keybinds.Action.JOURNAL)) {
			engine.screens().pop();
			return true;
		}
		return false;
	}

	private boolean ko() {
		return engine.lang().isKorean();
	}

	@Override
	protected void buildBody(Widget body) {
		Widget col = new Widget().layout(FlexLayout.column(12));
		col.fill(0);
		List<Supplier<String>> tabs = List.of(() -> ui.tr("journal.missions"), () -> ui.tr("journal.records"), () -> ui.tr("journal.people"), () -> ui.tr("journal.communities"),
				() -> ui.tr("journal.log"));
		TabBar bar = new TabBar(tabs, i -> {
			tab = i;
			selected = null;
			invalidate();
		});
		bar.select(tab);
		col.add(bar);
		Widget split = new Widget().layout(FlexLayout.row(20));
		split.grow = 1;
		Widget list = new Widget().layout(FlexLayout.column(4));
		ScrollView lsv = new ScrollView(list);
		lsv.prefW = 380;
		Widget detail = new Widget().layout(FlexLayout.column(10));
		ScrollView dsv = new ScrollView(detail);
		dsv.grow = 1;
		split.add(lsv);
		split.add(dsv);
		col.add(split);
		body.add(col);
		GameSession s = engine.session();
		switch (tab) {
			case 0 -> missions(s, list, detail);
			case 1 -> records(s, list, detail);
			case 2 -> people(s, list, detail);
			case 3 -> communities(s, list, detail);
			default -> log(s, list, detail, split, lsv);
		}
	}

	private Button entry(String text, String id) {
		Button b = new Button(text, () -> {
			selected = id;
			invalidate();
		});
		b.selected = id.equals(selected);
		b.prefH = 44;
		return b;
	}

	private void missions(GameSession s, Widget list, Widget detail) {
		MissionEngine me = s.missions();
		List<MissionDef> shown = new ArrayList<>();
		for (MissionEngine.Active a : me.active().values()) shown.add(a.def);
		for (MissionDef d : me.all()) if (me.isCompleted(d.id) && d.kind != MissionDef.Kind.HIDDEN) shown.add(d);
		for (MissionDef d : me.all()) if (me.failed().contains(d.id)) shown.add(d);
		if (selected == null && !shown.isEmpty()) selected = me.tracked() != null ? me.tracked() : shown.get(0).id;
		for (MissionDef d : shown) {
			String mark = me.isCompleted(d.id) ? "✓ " : (me.failed().contains(d.id) ? "✕ " : (d.id.equals(me.tracked()) ? "◆ " : ""));
			list.add(entry(mark + d.title(ko()), d.id));
		}
		MissionDef d = me.def(selected == null ? "" : selected);
		if (d == null) {
			detail.add(new Label(ui.tr("journal.no_missions")).color(ui.theme().textMuted));
			return;
		}
		detail.add(new Label(d.title(ko())).style(FontWeight.BOLD, 24).wrapping());
		detail.add(new Label(ui.tr("mission.kind." + d.kind.name().toLowerCase(java.util.Locale.ROOT))).color(ui.theme().accent));
		detail.add(new Label(d.summary(ko())).wrapping().color(ui.theme().textSecondary));
		MissionEngine.Active a = me.active().get(d.id);
		if (a != null) {
			for (MissionDef.Objective o : a.currentStage().objectives()) {
				String prog = o.count() > 1 ? "  " + Math.min(o.count(), a.progress(o)) + "/" + o.count() : "";
				detail.add(new Label((a.done(o) ? "✓ " : "• ") + o.text(ko()) + prog).wrapping().color(a.done(o) ? ui.theme().textMuted : ui.theme().textPrimary));
			}
			Button track = new Button(ui.tr("journal.track"), () -> me.track(d.id)).style(Button.Style.PRIMARY);
			track.prefW = 220;
			detail.add(track);
		} else if (me.failed().contains(d.id)) {
			Button retry = new Button(ui.tr("journal.retry"), () -> {
				me.retry(d.id);
				invalidate();
			}).style(Button.Style.PRIMARY);
			retry.prefW = 220;
			detail.add(retry);
		}
	}

	private void records(GameSession s, Widget list, Widget detail) {
		for (String id : s.recordsRead) {
			RecordLibrary.Record r = s.data().records.get(id);
			if (r != null) list.add(entry(r.title(ko()), id));
		}
		RecordLibrary.Record r = selected == null ? null : s.data().records.get(selected);
		if (r == null) {
			detail.add(new Label(ui.tr(s.recordsRead.isEmpty() ? "journal.no_records" : "journal.pick")).color(ui.theme().textMuted));
			return;
		}
		detail.add(new Label(r.title(ko())).style(FontWeight.BOLD, 24).wrapping());
		detail.add(new Label(r.author(ko())).color(ui.theme().textMuted));
		Label b = new Label(r.body(ko())).wrapping();
		b.lineSpacing = 1.3f;
		b.color = ui.theme().textSecondary;
		detail.add(b);
	}

	private void people(GameSession s, Widget list, Widget detail) {
		for (Npc n : s.npcs()) {
			if (n.identity == null) continue;
			if (!s.relations().has("player", n.id) && !s.relations().has(n.id, "player")) continue;
			list.add(entry(n.displayName(ko()) + (n.isTurned() ? " ⚠" : ""), n.id));
		}
		Npc n = selected == null ? null : s.npc(selected);
		if (n == null || n.identity == null) {
			detail.add(new Label(ui.tr("journal.pick")).color(ui.theme().textMuted));
			return;
		}
		RelationshipGraph.Relation r = s.relations().get(n.id, "player");
		detail.add(new Label(n.displayName(ko())).style(FontWeight.BOLD, 24));
		detail.add(new Label(ui.tr("journal.person_line", n.identity.age, ui.tr("status." + n.status.name().toLowerCase(java.util.Locale.ROOT)),
				ui.tr("relation." + r.type().name().toLowerCase(java.util.Locale.ROOT)))).color(ui.theme().accent));
		detail.add(new Label(ui.tr("journal.feelings", Math.round(r.trust * 100), Math.round(r.affinity * 100), Math.round(n.mood * 100), Math.round(n.stress * 100)))
				.color(ui.theme().textSecondary));
		detail.add(new Label(ui.tr("journal.infection", ui.tr(n.infection.labelKey()))).color(n.infection.isInfected() ? ui.theme().infection : ui.theme().textMuted));
		if (r.trust > 0.4f || n.isCompanion()) detail.add(new Label(n.identity.backstory(ko())).wrapping().color(ui.theme().textSecondary));
		detail.add(new Label(ui.tr("journal.memories")).style(FontWeight.SEMI_BOLD, 16));
		for (Memory m : n.memories.strongest(6, s.hours())) {
			String subject = m.subject == null ? "" : (m.subject.equals("player") ? ui.tr("journal.you") : nameOf(s, m.subject));
			String detailKey = m.detail == null ? "" : m.detail.split(":")[0];
			detail.add(new Label("• " + ui.tr(detailKey, subject)).wrapping().color(m.valence >= 0 ? ui.theme().textSecondary : ui.theme().danger));
		}
		detail.add(new Label(ui.tr("journal.relations")).style(FontWeight.SEMI_BOLD, 16));
		for (String other : s.relations().knownBy(n.id)) {
			if (other.equals("player")) continue;
			RelationshipGraph.Type t = s.relations().type(n.id, other);
			if (t == RelationshipGraph.Type.NEUTRAL) continue;
			detail.add(new Label("• " + nameOf(s, other) + " — " + ui.tr("relation." + t.name().toLowerCase(java.util.Locale.ROOT))).color(ui.theme().textSecondary));
		}
	}

	private String nameOf(GameSession s, String id) {
		Npc o = s.npc(id);
		if (o != null) return o.displayName(ko());
		return ui.tr("region." + id);
	}

	private void communities(GameSession s, Widget list, Widget detail) {
		for (Community c : s.communities().all()) list.add(entry(c.name(ko()), c.id));
		Community c = selected == null ? null : s.communities().get(selected);
		if (c == null) {
			detail.add(new Label(ui.tr("journal.pick")).color(ui.theme().textMuted));
			return;
		}
		CommunityScreen.describe(ui, engine, c, detail);
	}

	private void log(GameSession s, Widget list, Widget detail, Widget split, ScrollView lsv) {
		split.remove(lsv);
		List<DialogueDirector.LogEntry> log = s.dialogue().log();
		for (int i = log.size() - 1; i >= Math.max(0, log.size() - 120); i--) {
			DialogueDirector.LogEntry e = log.get(i);
			String speaker = ko() ? e.speakerKo() : e.speakerEn();
			String text = ko() ? e.ko() : e.en();
			int hh = (int) (e.hour() % 24), mm = (int) ((e.hour() % 1) * 60);
			detail.add(new Label(String.format("[%02d:%02d] ", hh, mm) + (speaker.isEmpty() ? "" : speaker + ": ") + text).wrapping().color(ui.theme().textSecondary));
		}
		if (log.isEmpty()) detail.add(new Label(ui.tr("journal.no_log")).color(ui.theme().textMuted));
	}
}
