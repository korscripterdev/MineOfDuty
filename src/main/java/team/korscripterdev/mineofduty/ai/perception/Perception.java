package team.korscripterdev.mineofduty.ai.perception;

import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.entity.Actor;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Sight and hearing for one NPC. Sight uses a view cone, range scaled by light and weather, and a
 * line-of-sight ray against static geometry; hearing picks up noise events within their radius. The most
 * relevant hostile and the last place it was seen or heard are remembered for a while.
 */
public final class Perception {
	public final List<Actor> visible = new ArrayList<>();
	public Actor target;
	public final Vec3 lastKnown = new Vec3();
	public float lastKnownAge = 999f;
	public final Vec3 heardAt = new Vec3();
	public float heardAge = 999f;
	private float timer;

	public interface Filter {
		boolean hostile(Actor other);
	}

	/**
	 * @param fovCos     cosine of the half view angle
	 * @param range      sight range in meters (already adjusted for light)
	 * @param hearing    multiplier for noise radii
	 */
	public void update(float dt, Actor self, float facing, List<? extends Actor> candidates, CollisionWorld world, float fovCos, float range, float hearing,
			List<GameEvents.Noise> noises, Filter filter) {
		lastKnownAge += dt;
		heardAge += dt;
		timer -= dt;
		if (timer > 0) return;
		timer = 0.2f;
		visible.clear();
		Vec3 eye = self.eyePosition(new Vec3());
		float fx = -(float) Math.sin(facing), fz = -(float) Math.cos(facing);
		Actor best = null;
		float bestScore = Float.MAX_VALUE;
		Vec3 tmp = new Vec3();
		for (Actor a : candidates) {
			if (a == self || !a.alive()) continue;
			float d = a.position().distance(self.position());
			if (d > range) continue;
			float dx = a.position().x - self.position().x, dz = a.position().z - self.position().z;
			float len = (float) Math.sqrt(dx * dx + dz * dz);
			boolean inCone = len < 1e-3f || (dx * fx + dz * fz) / len >= fovCos || d < 2.5f;
			if (!inCone) continue;
			if (!world.lineOfSight(eye, a.eyePosition(tmp))) continue;
			visible.add(a);
			if (filter != null && filter.hostile(a) && d < bestScore) {
				bestScore = d;
				best = a;
			}
		}
		if (best != null) {
			target = best;
			lastKnown.set(best.position());
			lastKnownAge = 0;
		} else if (lastKnownAge > 8f) {
			target = null;
		}
		for (GameEvents.Noise n : noises) {
			float d = (float) Math.sqrt((n.x() - self.position().x) * (n.x() - self.position().x) + (n.z() - self.position().z) * (n.z() - self.position().z));
			if (d <= n.radius() * hearing) {
				heardAt.set(n.x(), n.y(), n.z());
				heardAge = 0;
			}
		}
	}

	public boolean sees(Actor a) {
		return visible.contains(a);
	}

	public void forget() {
		visible.clear();
		target = null;
		lastKnownAge = 999f;
		heardAge = 999f;
	}
}
