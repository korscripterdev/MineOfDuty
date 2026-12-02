package team.korscripterdev.mineofduty.ai.memory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * An NPC's memories. Similar recent memories are merged (reinforced) instead of duplicated; weak, old
 * memories are forgotten when the store is full. Queries return the most salient memories first.
 */
public final class MemoryStore {
	public static final int CAPACITY = 80;
	private final List<Memory> memories = new ArrayList<>();

	public Memory remember(Memory.Type type, String subject, String detail, float importance, float valence, double now, boolean core) {
		for (Memory m : memories) {
			if (m.type == type && eq(m.subject, subject) && eq(m.detail, detail) && now - m.hour < 48) {
				m.count++;
				m.importance = Math.min(1f, Math.max(m.importance, importance) + 0.05f);
				m.valence = (m.valence * (m.count - 1) + valence) / m.count;
				m.hour = now;
				m.core |= core;
				return m;
			}
		}
		Memory m = new Memory(type, subject, detail, Math.max(0f, Math.min(1f, importance)), Math.max(-1f, Math.min(1f, valence)), now, core);
		memories.add(m);
		if (memories.size() > CAPACITY) forget(now);
		return m;
	}

	private static boolean eq(String a, String b) {
		return a == null ? b == null : a.equals(b);
	}

	/** Removes the weakest non-core memory. */
	private void forget(double now) {
		Memory weakest = null;
		for (Memory m : memories) {
			if (m.core) continue;
			if (weakest == null || m.strength(now) < weakest.strength(now)) weakest = m;
		}
		if (weakest != null) memories.remove(weakest);
		else memories.remove(0);
	}

	public List<Memory> about(String subject, double now) {
		List<Memory> out = new ArrayList<>();
		for (Memory m : memories) if (eq(m.subject, subject)) out.add(m);
		out.sort(Comparator.comparingDouble((Memory m) -> -m.strength(now)));
		return out;
	}

	public List<Memory> strongest(int n, double now) {
		List<Memory> out = new ArrayList<>(memories);
		out.sort(Comparator.comparingDouble((Memory m) -> -m.strength(now)));
		return out.subList(0, Math.min(n, out.size()));
	}

	public boolean has(Memory.Type type, String subject) {
		for (Memory m : memories) if (m.type == type && eq(m.subject, subject)) return true;
		return false;
	}

	/** Net feeling about a subject: salience-weighted valence (-1..1). */
	public float feelingAbout(String subject, double now) {
		float sum = 0, weight = 0;
		for (Memory m : memories) {
			if (!eq(m.subject, subject)) continue;
			float s = m.strength(now);
			sum += m.valence * s;
			weight += s;
		}
		return weight <= 0 ? 0 : Math.max(-1f, Math.min(1f, sum / Math.max(weight, 0.5f)));
	}

	public List<Memory> all() {
		return memories;
	}

	public int size() {
		return memories.size();
	}

	public void clear() {
		memories.clear();
	}
}
