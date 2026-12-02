package team.korscripterdev.mineofduty.npc;

import team.korscripterdev.mineofduty.ai.personality.Personality;
import team.korscripterdev.mineofduty.engine.animation.CharacterModel;

import java.util.ArrayList;
import java.util.List;

/** Who a person is: name, age, story, looks, personality, abilities and tastes. Persists across infection and cure. */
public final class NpcIdentity {
	public String id;
	public String nameKo;
	public String nameEn;
	public int age;
	public String backstoryKo;
	public String backstoryEn;
	public String occupationKey;
	public Personality personality = new Personality();
	/** Skill levels 0..1. */
	public float medic, scout, engineer, fighter, cook, researcher;
	public List<String> likes = new ArrayList<>();
	public List<String> dislikes = new ArrayList<>();
	public int skin = 0xC69C7E, hair = 0x2B2421, shirt = 0x5C6B73, pants = 0x3A3F44, shoes = 0x2A2522;
	public float height = 1.74f;
	public boolean longHair;
	public float voicePitch = 1f;
	/** 0..4 for the original five companions, -1 otherwise. */
	public int companionIndex = -1;
	public String personalMission = "";
	/** Long-term personal goal key (e.g. "find_family", "rebuild", "understand_infection"). */
	public String lifeGoal = "survive";

	public String name(boolean korean) {
		return korean ? nameKo : nameEn;
	}

	public String backstory(boolean korean) {
		return korean ? backstoryKo : backstoryEn;
	}

	public boolean isOriginalCompanion() {
		return companionIndex >= 0;
	}

	public CharacterModel.Appearance appearance() {
		return new CharacterModel.Appearance(skin, hair, shirt, pants, shoes, height, longHair, companionIndex >= 0);
	}

	/** Best skill name for role assignment. */
	public String bestSkill() {
		float[] v = {medic, scout, engineer, fighter, cook, researcher};
		String[] n = {"medic", "scout", "engineer", "fighter", "cook", "researcher"};
		int b = 0;
		for (int i = 1; i < v.length; i++) if (v[i] > v[b]) b = i;
		return n[b];
	}
}
