package team.korscripterdev.mineofduty.survivor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.ai.personality.Personality;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.npc.NpcIdentity;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates identities for people cured from infection or found in the world. Names, occupations,
 * hometowns and backstory fragments come from {@code characters/survivor_pool.json}; personality, skills,
 * looks and life goals are rolled deterministically from a seed, so a given infected person always turns
 * out to be the same individual.
 */
public final class SurvivorFactory {
	public record Occupation(String key, String ko, String en, String skill) {
	}

	private final List<String> surnamesKo = new ArrayList<>(), surnamesEn = new ArrayList<>();
	private final List<String> givenKo = new ArrayList<>(), givenEn = new ArrayList<>();
	private final List<Occupation> occupations = new ArrayList<>();
	private final List<String[]> hometowns = new ArrayList<>();
	private final List<String[]> lastMemories = new ArrayList<>();
	private final List<String> goals = new ArrayList<>();
	private final List<String> tastes = new ArrayList<>();

	public SurvivorFactory(JsonObject pool) {
		for (JsonElement e : Json.arr(pool, "surnames")) {
			JsonObject o = e.getAsJsonObject();
			surnamesKo.add(Json.str(o, "ko", "김"));
			surnamesEn.add(Json.str(o, "en", "Kim"));
		}
		for (JsonElement e : Json.arr(pool, "given")) {
			JsonObject o = e.getAsJsonObject();
			givenKo.add(Json.str(o, "ko", "민"));
			givenEn.add(Json.str(o, "en", "Min"));
		}
		for (JsonElement e : Json.arr(pool, "occupations")) {
			JsonObject o = e.getAsJsonObject();
			occupations.add(new Occupation(Json.str(o, "key", "worker"), Json.str(o, "ko", "직장인"), Json.str(o, "en", "office worker"), Json.str(o, "skill", "scout")));
		}
		for (JsonElement e : Json.arr(pool, "hometowns")) {
			JsonObject o = e.getAsJsonObject();
			hometowns.add(new String[] {Json.str(o, "ko", ""), Json.str(o, "en", "")});
		}
		for (JsonElement e : Json.arr(pool, "lastMemories")) {
			JsonObject o = e.getAsJsonObject();
			lastMemories.add(new String[] {Json.str(o, "ko", ""), Json.str(o, "en", "")});
		}
		goals.addAll(Json.strings(pool, "lifeGoals"));
		tastes.addAll(Json.strings(pool, "tastes"));
		if (surnamesKo.isEmpty() || givenKo.isEmpty() || occupations.isEmpty() || hometowns.isEmpty() || lastMemories.isEmpty() || goals.isEmpty()) {
			throw new IllegalArgumentException("survivor pool is incomplete");
		}
	}

	public NpcIdentity create(String id, long seed) {
		Rng rng = new Rng(seed);
		NpcIdentity n = new NpcIdentity();
		n.id = id;
		int si = rng.nextInt(surnamesKo.size()), gi = rng.nextInt(givenKo.size());
		n.nameKo = surnamesKo.get(si) + givenKo.get(gi);
		n.nameEn = givenEn.get(gi) + " " + surnamesEn.get(si);
		n.age = rng.range(17, 68);
		Occupation occ = occupations.get(rng.nextInt(occupations.size()));
		n.occupationKey = occ.key();
		String[] town = hometowns.get(rng.nextInt(hometowns.size()));
		String[] last = lastMemories.get(rng.nextInt(lastMemories.size()));
		n.backstoryKo = n.age + "세. " + town[0] + " 출신의 " + occ.ko() + ". " + last[0];
		n.backstoryEn = n.age + ", a " + occ.en() + " from " + town[1] + ". " + last[1];
		n.personality = Personality.random(rng);
		float base = 0.15f;
		n.medic = base + rng.nextFloat() * 0.3f;
		n.scout = base + rng.nextFloat() * 0.3f;
		n.engineer = base + rng.nextFloat() * 0.3f;
		n.fighter = base + rng.nextFloat() * 0.3f;
		n.cook = base + rng.nextFloat() * 0.3f;
		n.researcher = base + rng.nextFloat() * 0.3f;
		switch (occ.skill()) {
			case "medic" -> n.medic += 0.5f;
			case "engineer" -> n.engineer += 0.5f;
			case "fighter" -> n.fighter += 0.5f;
			case "cook" -> n.cook += 0.5f;
			case "researcher" -> n.researcher += 0.5f;
			default -> n.scout += 0.5f;
		}
		n.lifeGoal = goals.get(rng.nextInt(goals.size()));
		if (!tastes.isEmpty()) {
			n.likes.add(tastes.get(rng.nextInt(tastes.size())));
			String dislike = tastes.get(rng.nextInt(tastes.size()));
			if (!n.likes.contains(dislike)) n.dislikes.add(dislike);
		}
		int[] skins = {0xF1D3BC, 0xE2B896, 0xC69C7E, 0xA77A58, 0x7C5639, 0x5A3B28};
		int[] hairs = {0x1E1A18, 0x2B2421, 0x4A3426, 0x6B4A31, 0x9A9590, 0xC7A06A, 0x3B2E2A};
		int[] shirts = {0x5C6B73, 0x7A4E3F, 0x4E5D47, 0x8A8578, 0x3E4C66, 0x6E3B4A, 0xA7865A, 0x2F3B3A};
		int[] pants = {0x3A3F44, 0x2C3140, 0x4D4438, 0x2A2A2A, 0x55503F};
		n.skin = skins[rng.nextInt(skins.length)];
		n.hair = n.age > 60 ? 0xB8B4AE : hairs[rng.nextInt(hairs.length)];
		n.shirt = shirts[rng.nextInt(shirts.length)];
		n.pants = pants[rng.nextInt(pants.length)];
		n.shoes = rng.chance(0.5f) ? 0x2A2522 : 0x5A4A3A;
		n.height = rng.range(1.58f, 1.9f);
		n.longHair = rng.chance(0.45f);
		n.voicePitch = rng.range(0.8f, 1.25f);
		return n;
	}

	public int poolSize() {
		return surnamesKo.size() * givenKo.size();
	}
}
