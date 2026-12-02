package team.korscripterdev.mineofduty.ai.decision;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Goal-oriented action planning over symbolic facts. Actions have preconditions, added and removed
 * facts and a cost; A* finds the cheapest sequence of actions turning the current facts into a state
 * that satisfies the goal.
 */
public final class GoapPlanner {
	public record Action(String name, Set<String> pre, Set<String> add, Set<String> remove, float cost) {
		public static Action of(String name, float cost, String pre, String add, String remove) {
			return new Action(name, split(pre), split(add), split(remove), cost);
		}

		private static Set<String> split(String s) {
			Set<String> out = new HashSet<>();
			if (s != null) for (String t : s.split(",")) if (!t.isBlank()) out.add(t.trim());
			return out;
		}
	}

	private record Node(Set<String> state, float g, float f, Node parent, Action via) {
	}

	private GoapPlanner() {
	}

	/** Returns the action names of the cheapest plan, or an empty list when the goal is unreachable. */
	public static List<String> plan(Set<String> start, Set<String> goal, List<Action> actions, int maxExpansions) {
		if (start.containsAll(goal)) return List.of();
		PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Float.compare(a.f, b.f));
		Map<Set<String>, Float> best = new HashMap<>();
		open.add(new Node(Set.copyOf(start), 0, h(start, goal), null, null));
		best.put(Set.copyOf(start), 0f);
		int expansions = 0;
		while (!open.isEmpty() && expansions++ < maxExpansions) {
			Node n = open.poll();
			if (n.state.containsAll(goal)) {
				List<String> out = new ArrayList<>();
				for (Node c = n; c.via != null; c = c.parent) out.add(c.via.name());
				Collections.reverse(out);
				return out;
			}
			for (Action a : actions) {
				if (!n.state.containsAll(a.pre())) continue;
				Set<String> next = new HashSet<>(n.state);
				next.removeAll(a.remove());
				next.addAll(a.add());
				Set<String> key = Set.copyOf(next);
				float g = n.g + a.cost();
				Float old = best.get(key);
				if (old != null && old <= g) continue;
				best.put(key, g);
				open.add(new Node(key, g, g + h(next, goal), n, a));
			}
		}
		return List.of();
	}

	private static float h(Set<String> state, Set<String> goal) {
		int missing = 0;
		for (String g : goal) if (!state.contains(g)) missing++;
		return missing;
	}
}
