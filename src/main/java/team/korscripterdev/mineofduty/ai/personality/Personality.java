package team.korscripterdev.mineofduty.ai.personality;

import team.korscripterdev.mineofduty.math.Rng;

/**
 * Stable character traits (all 0..1) and values that weight every decision an NPC makes. Traits follow
 * a five-factor style model extended with bravery and humor; values describe what the person cares about.
 */
public final class Personality {
	public float curiosity = 0.5f;
	public float caution = 0.5f;
	public float sociability = 0.5f;
	public float kindness = 0.5f;
	public float anxiety = 0.5f;
	public float bravery = 0.5f;
	public float humor = 0.5f;
	public float independence = 0.5f;

	/** Values: protecting others, knowledge, freedom, safety, community. */
	public float valueProtect = 0.5f;
	public float valueKnowledge = 0.5f;
	public float valueFreedom = 0.5f;
	public float valueSafety = 0.5f;
	public float valueCommunity = 0.5f;

	public static Personality random(Rng rng) {
		Personality p = new Personality();
		p.curiosity = rng.nextFloat();
		p.caution = rng.nextFloat();
		p.sociability = rng.nextFloat();
		p.kindness = 0.2f + rng.nextFloat() * 0.8f;
		p.anxiety = rng.nextFloat();
		p.bravery = rng.nextFloat();
		p.humor = rng.nextFloat();
		p.independence = rng.nextFloat();
		p.valueProtect = rng.nextFloat();
		p.valueKnowledge = rng.nextFloat();
		p.valueFreedom = rng.nextFloat();
		p.valueSafety = rng.nextFloat();
		p.valueCommunity = rng.nextFloat();
		return p;
	}

	/** Short descriptor key used by dialogue conditions and the relationship screen. */
	public String dominantTrait() {
		float[] v = {curiosity, caution, sociability, kindness, anxiety, bravery, humor, independence};
		String[] n = {"curious", "cautious", "sociable", "kind", "anxious", "brave", "playful", "independent"};
		int best = 0;
		for (int i = 1; i < v.length; i++) if (v[i] > v[best]) best = i;
		return n[best];
	}

	public boolean has(String trait, float threshold) {
		float v = switch (trait) {
			case "curious" -> curiosity;
			case "cautious" -> caution;
			case "sociable" -> sociability;
			case "kind" -> kindness;
			case "anxious" -> anxiety;
			case "brave" -> bravery;
			case "playful" -> humor;
			case "independent" -> independence;
			case "protective" -> valueProtect;
			case "scholarly" -> valueKnowledge;
			case "free" -> valueFreedom;
			case "safe" -> valueSafety;
			case "communal" -> valueCommunity;
			default -> 0f;
		};
		return v >= threshold;
	}
}
