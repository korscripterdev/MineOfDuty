package team.korscripterdev.mineofduty.ai;

import org.junit.jupiter.api.Test;
import team.korscripterdev.mineofduty.ai.decision.GoapPlanner;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GoapPlannerTest {
	private static final List<GoapPlanner.Action> ACTIONS = List.of(
			GoapPlanner.Action.of("find_syringe", 3f, "", "has_syringe", ""),
			GoapPlanner.Action.of("down_target", 2f, "armed", "target_down", ""),
			GoapPlanner.Action.of("inject", 1f, "has_syringe,target_down", "target_cured", "has_syringe"),
			GoapPlanner.Action.of("pick_up_rifle", 1f, "", "armed", ""));

	@Test
	void findsOrderedPlan() {
		List<String> plan = GoapPlanner.plan(Set.of(), Set.of("target_cured"), ACTIONS, 500);
		assertEquals("inject", plan.get(plan.size() - 1));
		assertTrue(plan.containsAll(List.of("find_syringe", "down_target", "pick_up_rifle")));
		assertTrue(plan.indexOf("pick_up_rifle") < plan.indexOf("down_target"));
	}

	@Test
	void emptyWhenAlreadySatisfiedOrImpossible() {
		assertTrue(GoapPlanner.plan(Set.of("target_cured"), Set.of("target_cured"), ACTIONS, 500).isEmpty());
		assertTrue(GoapPlanner.plan(Set.of(), Set.of("flying"), ACTIONS, 500).isEmpty());
	}
}
