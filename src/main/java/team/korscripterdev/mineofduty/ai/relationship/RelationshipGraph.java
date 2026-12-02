package team.korscripterdev.mineofduty.ai.relationship;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Directed relationships between characters (including "player"). Each edge stores how much A likes,
 * trusts, knows and competes with B; the relationship type is derived from those numbers so it changes
 * naturally as events happen.
 */
public final class RelationshipGraph {
	public enum Type { FRIEND, COMPANION, ACQUAINTANCE, TRUSTED, RIVAL, DISTRUST, NEUTRAL }

	public static final class Relation {
		public float affinity;
		public float trust = 0.4f;
		public float familiarity;
		public float rivalry;
		public boolean companions;

		public Type type() {
			if (rivalry > 0.5f) return Type.RIVAL;
			if (trust < 0.22f && familiarity > 0.2f) return Type.DISTRUST;
			if (companions) return Type.COMPANION;
			if (affinity > 0.5f && familiarity > 0.4f) return Type.FRIEND;
			if (trust > 0.72f) return Type.TRUSTED;
			if (familiarity > 0.15f) return Type.ACQUAINTANCE;
			return Type.NEUTRAL;
		}
	}

	private final Map<String, Map<String, Relation>> edges = new HashMap<>();

	public Relation get(String from, String to) {
		return edges.computeIfAbsent(from, k -> new HashMap<>()).computeIfAbsent(to, k -> new Relation());
	}

	public boolean has(String from, String to) {
		Map<String, Relation> m = edges.get(from);
		return m != null && m.containsKey(to);
	}

	/** Applies an interaction; values are clamped. */
	public void adjust(String from, String to, float affinity, float trust, float familiarity, float rivalry) {
		Relation r = get(from, to);
		r.affinity = clamp(r.affinity + affinity, -1f, 1f);
		r.trust = clamp(r.trust + trust, 0f, 1f);
		r.familiarity = clamp(r.familiarity + familiarity, 0f, 1f);
		r.rivalry = clamp(r.rivalry + rivalry, 0f, 1f);
	}

	/** Symmetric convenience for shared experiences. */
	public void adjustMutual(String a, String b, float affinity, float trust, float familiarity) {
		adjust(a, b, affinity, trust, familiarity, 0);
		adjust(b, a, affinity, trust, familiarity, 0);
	}

	public void setCompanions(String a, String b, boolean value) {
		get(a, b).companions = value;
		get(b, a).companions = value;
	}

	public Type type(String from, String to) {
		return has(from, to) ? get(from, to).type() : Type.NEUTRAL;
	}

	public List<String> knownBy(String from) {
		Map<String, Relation> m = edges.get(from);
		return m == null ? List.of() : new ArrayList<>(m.keySet());
	}

	public Map<String, Map<String, Relation>> raw() {
		return edges;
	}

	public void remove(String id) {
		edges.remove(id);
		for (Map<String, Relation> m : edges.values()) m.remove(id);
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
