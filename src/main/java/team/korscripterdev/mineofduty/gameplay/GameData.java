package team.korscripterdev.mineofduty.gameplay;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.companion.CompanionRoster;
import team.korscripterdev.mineofduty.item.ItemRegistry;
import team.korscripterdev.mineofduty.item.LootTables;
import team.korscripterdev.mineofduty.mission.MissionDef;
import team.korscripterdev.mineofduty.npc.NpcIdentity;
import team.korscripterdev.mineofduty.story.RecordLibrary;
import team.korscripterdev.mineofduty.survivor.SurvivorFactory;
import team.korscripterdev.mineofduty.util.Json;
import team.korscripterdev.mineofduty.util.Resources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Immutable game content loaded once from the bundled data files. */
public final class GameData {
	public static final String[] MISSION_FILES = {"missions/campaign.json", "missions/side.json"};
	public final ItemRegistry items;
	public final LootTables loot;
	public final RecordLibrary records;
	public final JsonObject barks;
	public final JsonObject conversations;
	public final List<MissionDef> missions = new ArrayList<>();
	public final SurvivorFactory survivors;
	public final List<NpcIdentity> companions;

	public GameData() throws IOException {
		items = new ItemRegistry(load("items/items.json"));
		loot = new LootTables(load("items/loot.json"), items);
		records = new RecordLibrary(load("story/records.json"));
		barks = load("dialogue/barks.json");
		conversations = load("dialogue/conversations.json");
		int order = 0;
		for (String f : MISSION_FILES) {
			for (JsonElement e : Json.arr(load(f), "missions")) missions.add(new MissionDef(e.getAsJsonObject(), order++));
		}
		survivors = new SurvivorFactory(load("characters/survivor_pool.json"));
		companions = CompanionRoster.load(load("characters/companions.json"));
	}

	private static JsonObject load(String path) throws IOException {
		return Json.parse(Resources.open(path)).getAsJsonObject();
	}

	/** Fresh copies of the companion identities (sessions mutate identities). */
	public List<NpcIdentity> companionCopies() throws IOException {
		return CompanionRoster.load(load("characters/companions.json"));
	}
}
