package team.korscripterdev.mineofduty.survivor;

import team.korscripterdev.mineofduty.ai.personality.Personality;
import team.korscripterdev.mineofduty.math.Rng;

/**
 * Decides where a survivor's life goes next — after being cured, rescued, or during the periodic
 * re-evaluation of how they feel about their group. Gratitude does not guarantee loyalty: personality,
 * trust, memories and the state of the communities all weigh in.
 */
public final class SurvivorDecision {
	public enum Choice { JOIN_PARTY, JOIN_PLAYER_COMMUNITY, JOIN_OTHER_COMMUNITY, INDEPENDENT, LEAVE_FOR_A_WHILE, STAY, BETRAY }

	/** Inputs describing the survivor's situation. All feelings in -1..1, others 0..1. */
	public record Situation(Personality personality, float trustPlayer, float affinityPlayer, float memoryFeeling, boolean curedByPlayer,
			boolean inPlayerCommunity, float playerCommunityMorale, float playerCommunityFood, float otherCommunityMorale, boolean otherCommunityExists,
			int partySize, boolean recentlyCured) {
	}

	private SurvivorDecision() {
	}

	public static Choice decide(Situation s, Rng rng) {
		Personality p = s.personality();
		float gratitude = (s.curedByPlayer() ? 0.35f : 0f) + s.memoryFeeling() * 0.3f;
		float bond = s.trustPlayer() * 0.5f + s.affinityPlayer() * 0.4f + gratitude;
		float[] score = new float[Choice.values().length];
		score[Choice.JOIN_PARTY.ordinal()] = bond * 0.7f + p.bravery * 0.25f + p.valueProtect * 0.15f - p.independence * 0.3f - (s.partySize() >= 4 ? 0.6f : 0f) - (s.recentlyCured() ? 0.15f : 0f);
		score[Choice.JOIN_PLAYER_COMMUNITY.ordinal()] = bond * 0.6f + p.valueCommunity * 0.35f + p.valueSafety * 0.2f + s.playerCommunityMorale() * 0.25f
				+ Math.min(1f, s.playerCommunityFood()) * 0.1f - p.independence * 0.2f;
		score[Choice.JOIN_OTHER_COMMUNITY.ordinal()] = s.otherCommunityExists() ? s.otherCommunityMorale() * 0.45f + p.valueCommunity * 0.25f - bond * 0.3f + 0.05f : -1f;
		score[Choice.INDEPENDENT.ordinal()] = p.independence * 0.55f + p.valueFreedom * 0.35f - p.valueSafety * 0.15f - bond * 0.25f;
		score[Choice.LEAVE_FOR_A_WHILE.ordinal()] = s.recentlyCured() ? p.anxiety * 0.35f + p.independence * 0.2f + 0.05f : p.curiosity * 0.15f;
		score[Choice.STAY.ordinal()] = s.inPlayerCommunity() ? 0.35f + s.playerCommunityMorale() * 0.3f + bond * 0.2f : -1f;
		// betrayal only grows from real grievances: low trust, bad memories, a struggling group and a selfish streak
		float grievance = Math.max(0, -s.memoryFeeling()) * 0.5f + Math.max(0, 0.3f - s.trustPlayer()) + Math.max(0, 0.35f - s.playerCommunityMorale());
		score[Choice.BETRAY.ordinal()] = s.inPlayerCommunity() ? grievance * (1.2f - p.kindness) * (0.5f + p.independence) - 0.25f : -1f;
		if (s.inPlayerCommunity()) {
			score[Choice.JOIN_PLAYER_COMMUNITY.ordinal()] = -1f;
		}
		// a little noise so identical personalities do not behave identically
		Choice best = Choice.INDEPENDENT;
		float bestScore = -9;
		for (Choice c : Choice.values()) {
			float v = score[c.ordinal()] + (rng.nextFloat() - 0.5f) * 0.08f;
			if (v > bestScore) {
				bestScore = v;
				best = c;
			}
		}
		return best;
	}
}
