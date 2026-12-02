package team.korscripterdev.mineofduty.companion;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.ai.personality.Personality;
import team.korscripterdev.mineofduty.npc.NpcIdentity;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.List;

/** Loads the five original companions from {@code characters/companions.json}. */
public final class CompanionRoster {
	private CompanionRoster() {
	}

	public static List<NpcIdentity> load(JsonObject root) {
		List<NpcIdentity> out = new ArrayList<>();
		int index = 0;
		for (JsonElement e : Json.arr(root, "companions")) {
			JsonObject o = e.getAsJsonObject();
			NpcIdentity n = new NpcIdentity();
			n.id = Json.str(o, "id", "companion" + index);
			JsonObject name = Json.obj(o, "name"), story = Json.obj(o, "backstory");
			n.nameKo = Json.str(name, "ko", n.id);
			n.nameEn = Json.str(name, "en", n.id);
			n.age = Json.integer(o, "age", 30);
			n.occupationKey = Json.str(o, "occupation", "");
			n.backstoryKo = Json.str(story, "ko", "");
			n.backstoryEn = Json.str(story, "en", "");
			JsonObject p = Json.obj(o, "personality");
			Personality pe = new Personality();
			pe.curiosity = Json.num(p, "curiosity", 0.5f);
			pe.caution = Json.num(p, "caution", 0.5f);
			pe.sociability = Json.num(p, "sociability", 0.5f);
			pe.kindness = Json.num(p, "kindness", 0.5f);
			pe.anxiety = Json.num(p, "anxiety", 0.5f);
			pe.bravery = Json.num(p, "bravery", 0.5f);
			pe.humor = Json.num(p, "humor", 0.5f);
			pe.independence = Json.num(p, "independence", 0.5f);
			pe.valueProtect = Json.num(p, "protect", 0.5f);
			pe.valueKnowledge = Json.num(p, "knowledge", 0.5f);
			pe.valueFreedom = Json.num(p, "freedom", 0.5f);
			pe.valueSafety = Json.num(p, "safety", 0.5f);
			pe.valueCommunity = Json.num(p, "community", 0.5f);
			n.personality = pe;
			JsonObject s = Json.obj(o, "skills");
			n.medic = Json.num(s, "medic", 0.3f);
			n.scout = Json.num(s, "scout", 0.3f);
			n.engineer = Json.num(s, "engineer", 0.3f);
			n.fighter = Json.num(s, "fighter", 0.3f);
			n.cook = Json.num(s, "cook", 0.3f);
			n.researcher = Json.num(s, "researcher", 0.3f);
			n.likes.addAll(Json.strings(o, "likes"));
			n.dislikes.addAll(Json.strings(o, "dislikes"));
			JsonObject look = Json.obj(o, "look");
			n.skin = hex(Json.str(look, "skin", "C69C7E"));
			n.hair = hex(Json.str(look, "hair", "2B2421"));
			n.shirt = hex(Json.str(look, "shirt", "5C6B73"));
			n.pants = hex(Json.str(look, "pants", "3A3F44"));
			n.shoes = hex(Json.str(look, "shoes", "2A2522"));
			n.height = Json.num(look, "height", 1.74f);
			n.longHair = Json.bool(look, "longHair", false);
			n.voicePitch = Json.num(o, "voicePitch", 1f);
			n.lifeGoal = Json.str(o, "lifeGoal", "survive");
			n.personalMission = Json.str(o, "personalMission", "");
			n.companionIndex = index++;
			out.add(n);
		}
		if (out.size() != 5) throw new IllegalArgumentException("Expected 5 original companions, found " + out.size());
		return out;
	}

	private static int hex(String s) {
		try {
			return Integer.parseInt(s, 16);
		} catch (NumberFormatException e) {
			return 0x808080;
		}
	}
}
