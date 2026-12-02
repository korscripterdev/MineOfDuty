package team.korscripterdev.mineofduty.ai;

import org.junit.jupiter.api.Test;
import team.korscripterdev.mineofduty.ai.navigation.NavGrid;
import team.korscripterdev.mineofduty.ai.navigation.PathFinder;
import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.math.Vec3;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathFinderTest {
	@Test
	void routesAroundAWall() {
		CollisionWorld world = new CollisionWorld((x, z) -> 0f);
		// a wall across x = 10 from z = -20 to z = 12; the open end is above z = 12
		world.add(BoxCollider.aabb(9.5f, 0f, -20f, 10.5f, 3f, 12f));
		NavGrid grid = new NavGrid(world, -100f);
		PathFinder pf = new PathFinder(grid);
		PathFinder.Result r = pf.find(new Vec3(2, 0, 0), new Vec3(18, 0, 0), 0);
		assertTrue(r.complete(), "path should reach the goal");
		Vec3 last = r.points().get(r.points().size() - 1);
		assertTrue(last.horizontalDistance(new Vec3(18, 0, 0)) < 1.5f);
		assertTrue(r.points().stream().anyMatch(p -> p.z > 11f), "path goes around the open end of the wall");
		for (Vec3 p : r.points()) assertFalse(p.x > 9.4f && p.x < 10.6f && p.z < 12f, "no waypoint inside the wall");
	}
}
