package team.korscripterdev.mineofduty.ai.memory;

/**
 * One remembered event. {@code valence} is how the NPC felt about it (-1 bad .. 1 good); {@code core}
 * memories (being cured, first meeting, betrayal) never fade.
 */
public final class Memory {
	public enum Type { CONVERSATION, HELPED_BY, HARMED_BY, MET, DISCOVERED_PLACE, SHARED_MISSION, CURED, PROMISE, PROMISE_BROKEN, COMMUNITY_CHANGE, STORY, RESCUED, GIFT, LOST_SOMEONE, BITTEN }

	public Type type;
	/** Who or what the memory is about (npc id, "player", place id, mission id). */
	public String subject;
	/** Localization key or free text describing the event. */
	public String detail;
	public float importance;
	public float valence;
	public double hour;
	public boolean core;
	/** Number of times this memory was reinforced by similar events. */
	public int count = 1;

	public Memory() {
	}

	public Memory(Type type, String subject, String detail, float importance, float valence, double hour, boolean core) {
		this.type = type;
		this.subject = subject;
		this.detail = detail;
		this.importance = importance;
		this.valence = valence;
		this.hour = hour;
		this.core = core;
	}

	/** Current salience: importance decaying over in-game time (half-life grows with importance). */
	public float strength(double nowHours) {
		if (core) return importance;
		double age = Math.max(0, nowHours - hour);
		double halfLife = 24.0 + importance * 24.0 * 14.0;
		return (float) (importance * Math.pow(0.5, age / halfLife)) * (1f + Math.min(count - 1, 5) * 0.15f);
	}
}
