package team.korscripterdev.mineofduty.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import team.korscripterdev.mineofduty.TestResources;
import team.korscripterdev.mineofduty.item.ItemRegistry;
import team.korscripterdev.mineofduty.mission.MissionDef;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that the shipped data files are well formed and reference each other consistently. */
class ContentIntegrityTest {
	private static final Set<String> MISSION_ACTIONS = Set.of("set_flag", "give_item", "take_item", "start_mission", "bark", "subtitle", "notice", "infect",
			"spawn_infected", "weather", "time", "npc_status", "relation", "community_trust", "give_npc_syringes", "checkpoint");
	private static final Set<String> CONVERSATION_EFFECTS = Set.of("trust", "flag", "give", "memory", "mission", "mood");

	@Test
	void everyJsonFileParses() throws IOException {
		try (Stream<Path> s = Files.walk(TestResources.root())) {
			for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
				JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
			}
		}
	}

	@Test
	void languagesHaveTheSameKeys() {
		Set<String> ko = TestResources.json("lang/ko_kr.json").keySet();
		Set<String> en = TestResources.json("lang/en_us.json").keySet();
		Set<String> onlyKo = new TreeSet<>(ko), onlyEn = new TreeSet<>(en);
		onlyKo.removeAll(en);
		onlyEn.removeAll(ko);
		assertTrue(onlyKo.isEmpty() && onlyEn.isEmpty(), "ko-only " + onlyKo + " en-only " + onlyEn);
	}

	@Test
	void literalKeysUsedInCodeExist() throws IOException {
		Set<String> lang = TestResources.json("lang/en_us.json").keySet();
		Pattern p = Pattern.compile("(?:tr|t|get|step|waitFor|menu|item|section|confirm)\\(\"([a-z_]+(?:\\.[a-z0-9_]+)+)\"");
		Path src = TestResources.root().getParent().resolve("java");
		Set<String> missing = new TreeSet<>();
		try (Stream<Path> s = Files.walk(src)) {
			for (Path f : s.filter(x -> x.toString().endsWith(".java")).toList()) {
				Matcher m = p.matcher(Files.readString(f, StandardCharsets.UTF_8));
				while (m.find()) {
					String key = m.group(1);
					if (key.contains(".json") || key.endsWith(".frag") || key.endsWith(".vert") || key.startsWith("os.")) continue;
					if (!lang.contains(key)) missing.add(key + " (" + f.getFileName() + ")");
				}
			}
		}
		assertTrue(missing.isEmpty(), "missing translations: " + missing);
	}

	@Test
	void missionsReferenceKnownItemsActionsAndMissions() {
		ItemRegistry items = new ItemRegistry(TestResources.json("items/items.json"));
		List<MissionDef> all = new ArrayList<>();
		for (String file : List.of("missions/campaign.json", "missions/side.json")) {
			int i = 0;
			for (JsonElement e : TestResources.json(file).getAsJsonArray("missions")) all.add(new MissionDef(e.getAsJsonObject(), i++));
		}
		Set<String> ids = new HashSet<>();
		for (MissionDef d : all) assertTrue(ids.add(d.id), "duplicate mission " + d.id);
		for (MissionDef d : all) {
			for (String r : d.requires) if (r.startsWith("mission:")) assertTrue(ids.contains(r.substring(8)), d.id + " requires unknown " + r);
			List<MissionDef.Action> acts = new ArrayList<>(d.onStart);
			acts.addAll(d.onComplete);
			for (MissionDef.Stage s : d.stages) {
				acts.addAll(s.onComplete());
				for (MissionDef.Objective o : s.objectives()) {
					String item = o.param("item", "");
					if (!item.isEmpty()) assertTrue(items.has(item), d.id + " objective uses unknown item " + item);
				}
			}
			for (MissionDef.Action a : acts) {
				assertTrue(MISSION_ACTIONS.contains(a.type()), d.id + " uses unknown action " + a.type());
				String item = a.args().getOrDefault("item", "");
				if (!item.isEmpty()) assertTrue(items.has(item), d.id + " action uses unknown item " + item);
				if (a.type().equals("start_mission")) assertTrue(ids.contains(a.args().get("mission")), d.id + " starts unknown mission");
			}
		}
		assertEquals(12, all.stream().filter(d -> d.kind == MissionDef.Kind.MAIN).count(), "the campaign has twelve main missions");
	}

	@Test
	void conversationsAreWellFormed() {
		ItemRegistry items = new ItemRegistry(TestResources.json("items/items.json"));
		Set<String> lang = TestResources.json("lang/en_us.json").keySet();
		for (JsonElement ce : TestResources.json("dialogue/conversations.json").getAsJsonArray("conversations")) {
			JsonObject c = ce.getAsJsonObject();
			String id = c.get("id").getAsString();
			JsonObject nodes = c.getAsJsonObject("nodes");
			assertTrue(nodes.has(c.get("start").getAsString()), id + " start node");
			for (var ne : nodes.entrySet()) {
				JsonObject n = ne.getValue().getAsJsonObject();
				assertTrue(n.getAsJsonObject("text").has("ko") && n.getAsJsonObject("text").has("en"), id + "/" + ne.getKey() + " text");
				List<JsonObject> effects = new ArrayList<>();
				if (n.has("effects")) n.getAsJsonArray("effects").forEach(x -> effects.add(x.getAsJsonObject()));
				if (n.has("next") && !n.get("next").getAsString().isEmpty()) assertTrue(nodes.has(n.get("next").getAsString()), id + " next");
				if (n.has("choices")) for (JsonElement ch : n.getAsJsonArray("choices")) {
					JsonObject o = ch.getAsJsonObject();
					String next = o.has("next") ? o.get("next").getAsString() : "";
					assertTrue(next.isEmpty() || nodes.has(next), id + " choice " + o.get("id") + " -> " + next);
					if (o.has("effects")) o.getAsJsonArray("effects").forEach(x -> effects.add(x.getAsJsonObject()));
				}
				for (JsonObject f : effects) {
					String type = f.get("do").getAsString();
					assertTrue(CONVERSATION_EFFECTS.contains(type), id + " effect " + type);
					if (type.equals("give")) assertTrue(items.has(f.get("item").getAsString()), id + " gives unknown item");
					if (type.equals("memory")) assertTrue(lang.contains(f.get("detail").getAsString()), id + " memory text");
				}
			}
		}
	}

	@Test
	void barksHaveBothLanguagesAndUniqueIds() {
		Set<String> ids = new HashSet<>();
		for (JsonElement e : TestResources.json("dialogue/barks.json").getAsJsonArray("lines")) {
			JsonObject o = e.getAsJsonObject();
			assertTrue(ids.add(o.get("id").getAsString()), "duplicate bark " + o.get("id"));
			assertTrue(o.has("ko") && o.has("en") && o.has("trigger"), o.get("id").getAsString());
		}
	}

	@Test
	void recordsHaveBothLanguages() {
		for (JsonElement e : TestResources.json("story/records.json").getAsJsonArray("records")) {
			JsonObject o = e.getAsJsonObject();
			for (String part : List.of("title", "author", "body")) {
				JsonObject t = o.getAsJsonObject(part);
				assertTrue(t.has("ko") && t.has("en"), o.get("id") + " " + part);
			}
		}
	}
}
