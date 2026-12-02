package team.korscripterdev.mineofduty.screens;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.ai.relationship.RelationshipGraph;
import team.korscripterdev.mineofduty.community.Community;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.survivor.SurvivorDecision;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.List;

/**
 * Talking to someone. The menu offers small talk (answers depend on mood and memories), their story
 * (revealed as trust grows), orders, gifts, recruitment, trade, and authored conversations from
 * {@code dialogue/conversations.json} whose conditions match. The NPC may refuse requests.
 */
public final class TalkScreen extends OverlayScreen {
	private final Npc npc;
	private String npcLine = "";
	private JsonObject conversation;
	private String node;
	private boolean giftMode;

	public TalkScreen(Npc npc) {
		this.npc = npc;
		panelWidth = 900;
		panelHeight = 600;
	}

	@Override
	protected String titleKey() {
		return "talk.title";
	}

	@Override
	public void onOpen() {
		GameSession s = engine.session();
		s.events().post(new GameEvents.NpcTalked(npc.id, "greet"));
		s.relations().adjust(npc.id, "player", 0.005f, 0, 0.02f, 0);
		npcLine = greeting();
	}

	private boolean ko() {
		return engine.lang().isKorean();
	}

	private String greeting() {
		GameSession s = engine.session();
		RelationshipGraph.Relation r = s.relations().get(npc.id, "player");
		if (npc.status == Npc.Status.STRANDED) return ui.tr("talk.greet_stranded");
		if (r.trust < 0.2f) return ui.tr("talk.greet_cold");
		if (npc.infection.isInfected()) return ui.tr("talk.greet_sick");
		if (npc.mood < -0.3f) return ui.tr("talk.greet_down");
		return ui.tr(npc.isCompanion() ? "talk.greet_friend" : "talk.greet");
	}

	@Override
	protected void buildBody(Widget body) {
		GameSession s = engine.session();
		Widget layout = new Widget().layout(FlexLayout.row(24));
		layout.fill(0);
		Widget left = new Widget().layout(FlexLayout.column(10));
		left.prefW = 340;
		left.add(new Label(npc.displayName(ko())).style(FontWeight.BOLD, 26));
		if (npc.identity != null) {
			RelationshipGraph.Relation r = s.relations().get(npc.id, "player");
			left.add(new Label(ui.tr("talk.relation", ui.tr("relation." + r.type().name().toLowerCase(java.util.Locale.ROOT)), Math.round(r.trust * 100))).color(ui.theme().textMuted));
			left.add(new Label(ui.tr("talk.trait", ui.tr("trait." + npc.identity.personality.dominantTrait()), ui.tr("skill." + npc.identity.bestSkill()))).color(ui.theme().textMuted));
			left.add(new Label(ui.tr("talk.mood." + (npc.mood > 0.3f ? "good" : npc.mood < -0.3f ? "bad" : "okay"))).color(ui.theme().textSecondary));
		}
		Label line = new Label(() -> "“" + npcLine + "”").style(FontWeight.MEDIUM, 18).wrapping();
		line.lineSpacing = 1.25f;
		line.margin(0);
		line.marginT = 18;
		left.add(line);
		layout.add(left);
		Widget options = new Widget().layout(FlexLayout.column(6));
		if (conversation != null) conversationOptions(options);
		else if (giftMode) giftOptions(options);
		else mainOptions(options);
		ScrollView sv = new ScrollView(options);
		sv.grow = 1;
		layout.add(sv);
		body.add(layout);
	}

	private Button opt(String text, Runnable r) {
		Button b = new Button(text, r);
		b.prefH = 46;
		return b;
	}

	private void mainOptions(Widget o) {
		GameSession s = engine.session();
		if (npc.identity == null) {
			o.add(opt(ui.tr("talk.bye"), this::onBack));
			return;
		}
		for (JsonObject conv : availableConversations()) {
			o.add(opt("◆ " + Json.str(Json.obj(conv, "prompt"), ko() ? "ko" : "en", "..."), () -> {
				conversation = conv;
				node = Json.str(conv, "start", "start");
				npcLine = nodeText();
				invalidate();
			}));
		}
		o.add(opt(ui.tr("talk.how_are_you"), () -> {
			npcLine = howAreYou();
			s.relations().adjust(npc.id, "player", 0.02f, 0.01f, 0.02f, 0);
			npc.memories.remember(Memory.Type.CONVERSATION, "player", "memory.asked_wellbeing", 0.3f, 0.4f, s.hours(), false);
			s.events().post(new GameEvents.NpcTalked(npc.id, "how_are_you"));
		}));
		o.add(opt(ui.tr("talk.about_you"), () -> {
			RelationshipGraph.Relation r = s.relations().get(npc.id, "player");
			npcLine = r.trust > 0.45f || npc.isCompanion() ? npc.identity.backstory(ko()) : ui.tr("talk.not_yet");
			s.relations().adjust(npc.id, "player", 0.01f, 0.02f, 0.04f, 0);
			s.events().post(new GameEvents.NpcTalked(npc.id, "about"));
		}));
		if (npc.status == Npc.Status.PARTY) {
			o.add(opt(ui.tr(npc.orderedToWait ? "talk.follow" : "talk.wait"), () -> {
				npc.orderedToWait = !npc.orderedToWait;
				npcLine = ui.tr(npc.orderedToWait ? "talk.ok_wait" : "talk.ok_follow");
				invalidate();
			}));
			o.add(opt(ui.tr("talk.go_home"), () -> {
				npc.status = Npc.Status.HOME;
				npc.orderedToWait = false;
				npcLine = ui.tr("talk.ok_home");
				invalidate();
			}));
		} else if (npc.isHuman() && npc.status != Npc.Status.STRANDED) {
			o.add(opt(ui.tr("talk.join_me"), this::askToJoin));
		}
		if (npc.status == Npc.Status.STRANDED) {
			o.add(opt(ui.tr("talk.rescue"), () -> {
				RelationshipGraph.Relation r = s.relations().get(npc.id, "player");
				s.relations().adjust(npc.id, "player", 0.25f, 0.3f, 0.2f, 0);
				npc.memories.remember(Memory.Type.RESCUED, "player", "memory.rescued_by", 0.95f, 1f, s.hours(), true);
				Community haven = s.communities().get("haven");
				npc.status = Npc.Status.HOME;
				if (haven != null) s.communities().join(haven, npc);
				s.events().post(new GameEvents.SurvivorRescued(npc.id, "player"));
				npcLine = ui.tr("talk.rescued");
				invalidate();
			}));
		}
		o.add(opt(ui.tr("talk.give"), () -> {
			giftMode = true;
			invalidate();
		}));
		if ("meadowlight".equals(npc.community)) {
			o.add(opt(ui.tr("talk.trade"), () -> {
				Community c = s.communities().get("meadowlight");
				if (s.player().inventory.has("scrap", 4) && c != null && c.food >= 3) {
					s.player().inventory.remove("scrap", 4, false);
					s.player().inventory.add("ration", 2);
					c.scrap += 4;
					c.food -= 3;
					c.trustPlayer = Math.min(1f, c.trustPlayer + 0.03f);
					npcLine = ui.tr("talk.trade_done");
				} else {
					npcLine = ui.tr("talk.trade_no");
				}
			}));
		}
		o.add(opt(ui.tr("talk.bye"), this::onBack));
	}

	private void askToJoin() {
		GameSession s = engine.session();
		SurvivorDecision.Choice c = s.decide(npc);
		boolean accepts = c == SurvivorDecision.Choice.JOIN_PARTY || (c == SurvivorDecision.Choice.JOIN_PLAYER_COMMUNITY && s.relations().get(npc.id, "player").trust > 0.5f)
				|| (npc.isCompanion() && npc.isHuman());
		if (accepts && s.party().size() < 6) {
			s.applyDecision(npc, SurvivorDecision.Choice.JOIN_PARTY);
			npcLine = ui.tr("talk.join_yes");
		} else {
			npcLine = ui.tr(c == SurvivorDecision.Choice.INDEPENDENT ? "talk.join_no_free" : "talk.join_no");
			npc.memories.remember(Memory.Type.CONVERSATION, "player", "memory.asked_to_join", 0.3f, 0f, s.hours(), false);
		}
		invalidate();
	}

	private String howAreYou() {
		GameSession s = engine.session();
		if (npc.infection.isInfected()) return ui.tr("talk.feel_sick");
		if (npc.fatigue > 0.75f) return ui.tr("talk.feel_tired");
		for (Memory m : npc.memories.strongest(6, s.hours())) {
			if (m.type == Memory.Type.CURED && "player".equals(m.subject)) return ui.tr("talk.feel_grateful");
			if (m.type == Memory.Type.LOST_SOMEONE) return ui.tr("talk.feel_grief");
		}
		if (npc.stress > 0.7f) return ui.tr("talk.feel_stressed");
		if (s.world().environment.rain > 0.3f && npc.identity.likes.contains("rain")) return ui.tr("talk.feel_rain");
		return ui.tr(npc.mood > 0.3f ? "talk.feel_good" : "talk.feel_okay");
	}

	private void giftOptions(Widget o) {
		GameSession s = engine.session();
		var inv = s.player().inventory;
		List<String> seen = new ArrayList<>();
		for (int i = 0; i < inv.size(); i++) {
			var st = inv.slot(i);
			if (st == null || seen.contains(st.item)) continue;
			var def = s.data().items.get(st.item);
			if (def.storyProtected() || def.category() == team.korscripterdev.mineofduty.item.ItemRegistry.Category.WEAPON) continue;
			seen.add(st.item);
			o.add(opt(def.name(ko()) + "  ×" + inv.count(st.item), () -> {
				if (s.giveToNpc(npc, st.item)) npcLine = ui.tr("talk.thanks");
				giftMode = false;
				invalidate();
			}));
		}
		o.add(opt(ui.tr("common.back"), () -> {
			giftMode = false;
			invalidate();
		}));
	}

	// ---------------------------------------------------------------- authored conversations

	private List<JsonObject> availableConversations() {
		GameSession s = engine.session();
		List<JsonObject> out = new ArrayList<>();
		for (JsonElement e : Json.arr(s.data().conversations, "conversations")) {
			JsonObject c = e.getAsJsonObject();
			String speaker = Json.str(c, "npc", "");
			if (!speaker.equals(npc.id) && !(speaker.equals("companion") && npc.isCompanion()) && !(speaker.equals("any") && npc.identity != null)) continue;
			String once = "conv:" + Json.str(c, "id", "") + ":" + npc.id;
			if (Json.bool(c, "once", true) && s.flags().is(once)) continue;
			String req = Json.str(c, "requires", "");
			if (!req.isEmpty() && !s.flags().is(req)) continue;
			String missionReq = Json.str(c, "mission", "");
			if (!missionReq.isEmpty() && !s.missions().isActive(missionReq)) continue;
			out.add(c);
		}
		return out;
	}

	private JsonObject currentNode() {
		return Json.obj(Json.obj(conversation, "nodes"), node);
	}

	private String nodeText() {
		return Json.str(Json.obj(currentNode(), "text"), ko() ? "ko" : "en", "...");
	}

	private void conversationOptions(Widget o) {
		JsonObject n = currentNode();
		var choices = Json.arr(n, "choices");
		if (choices.isEmpty()) {
			o.add(opt(ui.tr("talk.continue"), () -> endConversation(Json.str(n, "next", ""))));
			return;
		}
		for (JsonElement e : choices) {
			JsonObject c = e.getAsJsonObject();
			o.add(opt(Json.str(Json.obj(c, "text"), ko() ? "ko" : "en", "..."), () -> {
				applyEffects(Json.arr(c, "effects"));
				engine.session().events().post(new GameEvents.DialogueChoice(Json.str(conversation, "id", ""), Json.str(c, "id", "")));
				endConversation(Json.str(c, "next", ""));
			}));
		}
	}

	private void endConversation(String next) {
		applyEffects(Json.arr(currentNode(), "effects"));
		if (!next.isEmpty() && Json.obj(conversation, "nodes").has(next)) {
			node = next;
			npcLine = nodeText();
		} else {
			GameSession s = engine.session();
			s.flags().set("conv:" + Json.str(conversation, "id", "") + ":" + npc.id, true);
			s.events().post(new GameEvents.NpcTalked(npc.id, Json.str(conversation, "id", "")));
			conversation = null;
			npcLine = greeting();
		}
		invalidate();
	}

	private void applyEffects(com.google.gson.JsonArray effects) {
		GameSession s = engine.session();
		for (JsonElement e : effects) {
			JsonObject f = e.getAsJsonObject();
			switch (Json.str(f, "do", "")) {
				case "trust" -> s.relations().adjust(npc.id, "player", Json.num(f, "affinity", 0), Json.num(f, "trust", 0), 0.05f, 0);
				case "flag" -> s.flags().set(Json.str(f, "flag", ""), Json.bool(f, "value", true));
				case "give" -> s.giveItem(Json.str(f, "item", ""), Json.integer(f, "count", 1));
				case "memory" -> npc.memories.remember(Memory.Type.valueOf(Json.str(f, "type", "CONVERSATION")), "player", Json.str(f, "detail", ""),
						Json.num(f, "importance", 0.5f), Json.num(f, "valence", 0.5f), s.hours(), Json.bool(f, "core", false));
				case "mission" -> s.missions().start(Json.str(f, "mission", ""));
				case "mood" -> npc.mood = Math.max(-1, Math.min(1, npc.mood + Json.num(f, "amount", 0.1f)));
				default -> {
				}
			}
		}
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		r.rect(0, 0, r.width(), r.height(), 0x66000000);
	}
}
