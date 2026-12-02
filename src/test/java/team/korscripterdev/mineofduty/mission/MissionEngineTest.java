package team.korscripterdev.mineofduty.mission;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import team.korscripterdev.mineofduty.core.EventBus;
import team.korscripterdev.mineofduty.gameplay.GameEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionEngineTest {
	private static final String MISSIONS = """
			{"missions": [
			  {"id": "a", "kind": "MAIN", "autoStart": true,
			   "stages": [
			     {"objectives": [{"id": "go", "type": "reach", "area": "camp"}, {"id": "talk", "type": "talk", "npc": "any"}],
			      "onComplete": [{"do": "set_flag", "flag": "a_stage1"}]},
			     {"objectives": [{"id": "cure", "type": "cure", "npc": "stranger", "count": 2}]}
			   ],
			   "onComplete": [{"do": "give_item", "item": "medkit", "count": "1"}]},
			  {"id": "b", "kind": "SIDE", "autoStart": true, "requires": ["mission:a"],
			   "stages": [{"objectives": [{"id": "parts", "type": "collect", "item": "radio_part", "count": 2}]}]},
			  {"id": "c", "kind": "SIDE", "autoStart": true, "requires": ["flag:never"],
			   "failIf": [{"type": "npc_dead", "npc": "jia"}],
			   "stages": [{"objectives": [{"id": "x", "type": "flag", "flag": "x"}]}]}
			]}
			""";

	private static final class Fake implements MissionEngine.Conditions, MissionEngine.ActionRunner {
		final Set<String> flags = new HashSet<>();
		final Map<String, Integer> items = new HashMap<>();
		final List<String> actions = new ArrayList<>();
		boolean jiaAlive = true;

		@Override
		public void run(MissionDef.Action action, MissionDef mission) {
			actions.add(action.type() + ":" + mission.id);
			if (action.type().equals("set_flag")) flags.add(action.args().get("flag"));
		}

		@Override
		public boolean flag(String flag) {
			return flags.contains(flag);
		}

		@Override
		public int itemCount(String item) {
			return items.getOrDefault(item, 0);
		}

		@Override
		public boolean playerInArea(String area) {
			return false;
		}

		@Override
		public int communitySize(String community) {
			return 0;
		}

		@Override
		public double hours() {
			return 10;
		}

		@Override
		public boolean npcAlive(String npc) {
			return !npc.equals("jia") || jiaAlive;
		}

		@Override
		public boolean npcAt(String npc, String area) {
			return false;
		}

		@Override
		public boolean npcInfected(String npc) {
			return false;
		}
	}

	private static List<MissionDef> defs(String json) {
		List<MissionDef> out = new ArrayList<>();
		int i = 0;
		for (JsonElement e : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("missions")) out.add(new MissionDef((JsonObject) e, i++));
		return out;
	}

	@Test
	void stagesAdvanceFromEventsAndChainMissions() {
		EventBus bus = new EventBus();
		Fake f = new Fake();
		MissionEngine m = new MissionEngine(defs(MISSIONS), bus, f, f);
		m.startAvailable();
		assertTrue(m.isActive("a"));
		assertFalse(m.isActive("b"), "b requires a");
		assertFalse(m.isActive("c"), "c requires a flag");

		bus.post(new GameEvents.AreaEntered("camp", "player"));
		assertEquals(0, m.active().get("a").stage);
		bus.post(new GameEvents.NpcTalked("dohyun", ""));
		assertEquals(1, m.active().get("a").stage);
		assertTrue(f.flags.contains("a_stage1"));

		bus.post(new GameEvents.NpcCured("inf_1", "player", true));
		bus.post(new GameEvents.NpcCured("seoyun", "player", false));
		assertTrue(m.isActive("a"), "a cured companion is not a stranger");
		bus.post(new GameEvents.NpcCured("inf_2", "player", true));
		assertTrue(m.isCompleted("a"));
		assertTrue(f.actions.contains("give_item:a"));
		assertTrue(m.isActive("b"), "b starts once a completes");

		f.items.put("radio_part", 2);
		m.update();
		assertTrue(m.isCompleted("b"));
	}

	@Test
	void failureAndRetry() {
		EventBus bus = new EventBus();
		Fake f = new Fake();
		f.flags.add("never");
		MissionEngine m = new MissionEngine(defs(MISSIONS), bus, f, f);
		m.startAvailable();
		assertTrue(m.isActive("c"));
		f.jiaAlive = false;
		m.update();
		assertTrue(m.failed().contains("c"));
		assertFalse(m.isActive("c"), "failed missions do not auto-restart");
		f.jiaAlive = true;
		assertTrue(m.retry("c"));
		assertTrue(m.isActive("c"));
	}

	@Test
	void saveAndLoadKeepProgress() {
		EventBus bus = new EventBus();
		Fake f = new Fake();
		MissionEngine m = new MissionEngine(defs(MISSIONS), bus, f, f);
		m.startAvailable();
		bus.post(new GameEvents.AreaEntered("camp", "player"));
		bus.post(new GameEvents.NpcTalked("dohyun", ""));
		bus.post(new GameEvents.NpcCured("inf_1", "player", true));
		var saved = m.saveActive();

		EventBus bus2 = new EventBus();
		MissionEngine m2 = new MissionEngine(defs(MISSIONS), bus2, f, f);
		m2.load(saved, m.completed(), m.failed(), "a");
		assertEquals(1, m2.active().get("a").stage);
		bus2.post(new GameEvents.NpcCured("inf_2", "player", true));
		assertTrue(m2.isCompleted("a"));
	}
}
