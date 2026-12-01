package team.korscripterdev.mineofduty.engine.collision;

import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Static and dynamic collision geometry. Broad phase is a uniform XZ hash grid of box colliders; the
 * terrain is queried analytically through {@link Ground}. Provides ground height, horizontal push-out for
 * characters and ray casts against boxes, terrain and character capsules.
 */
public final class CollisionWorld {
	public interface Ground {
		float height(float x, float z);
	}

	public record RayHit(float distance, Vec3 point, Vec3 normal, BoxCollider box, CapsuleBody body, boolean terrain) {
	}

	private static final float CELL = 8f;
	private final Map<Long, List<BoxCollider>> grid = new HashMap<>();
	private final List<CapsuleBody> bodies = new ArrayList<>();
	private final Ground ground;
	private int boxCount;

	public CollisionWorld(Ground ground) {
		this.ground = ground;
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	public void add(BoxCollider b) {
		int x0 = (int) Math.floor(b.bounds.minX / CELL), x1 = (int) Math.floor(b.bounds.maxX / CELL);
		int z0 = (int) Math.floor(b.bounds.minZ / CELL), z1 = (int) Math.floor(b.bounds.maxZ / CELL);
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) grid.computeIfAbsent(key(x, z), k -> new ArrayList<>()).add(b);
		boxCount++;
	}

	public void remove(BoxCollider b) {
		int x0 = (int) Math.floor(b.bounds.minX / CELL), x1 = (int) Math.floor(b.bounds.maxX / CELL);
		int z0 = (int) Math.floor(b.bounds.minZ / CELL), z1 = (int) Math.floor(b.bounds.maxZ / CELL);
		boolean removed = false;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				List<BoxCollider> l = grid.get(key(x, z));
				if (l != null && l.remove(b)) removed = true;
			}
		}
		if (removed) boxCount--;
	}

	public void addBody(CapsuleBody b) {
		bodies.add(b);
	}

	public void removeBody(CapsuleBody b) {
		bodies.remove(b);
	}

	public List<CapsuleBody> bodies() {
		return bodies;
	}

	public int boxCount() {
		return boxCount;
	}

	public float terrainHeight(float x, float z) {
		return ground.height(x, z);
	}

	/** Collects boxes overlapping the XZ rectangle. */
	public void query(float x0, float z0, float x1, float z1, List<BoxCollider> out) {
		Set<BoxCollider> seen = new HashSet<>();
		int cx0 = (int) Math.floor(x0 / CELL), cx1 = (int) Math.floor(x1 / CELL);
		int cz0 = (int) Math.floor(z0 / CELL), cz1 = (int) Math.floor(z1 / CELL);
		for (int x = cx0; x <= cx1; x++) {
			for (int z = cz0; z <= cz1; z++) {
				List<BoxCollider> l = grid.get(key(x, z));
				if (l == null) continue;
				for (BoxCollider b : l) {
					if (b.bounds.maxX < x0 || b.bounds.minX > x1 || b.bounds.maxZ < z0 || b.bounds.minZ > z1) continue;
					if (seen.add(b)) out.add(b);
				}
			}
		}
	}

	/**
	 * Highest walkable surface under (x, z) that is not above {@code maxY} (terrain or the top of a
	 * box/ramp). Lets characters stand on floors, stairs and bridges while walking under roofs.
	 */
	public float groundHeight(float x, float z, float maxY, float radius) {
		float h = ground.height(x, z);
		// far below the terrain surface (underground interiors) the terrain is a ceiling, not a floor
		if (h > maxY + 3f) h = -10_000f;
		List<BoxCollider> near = new ArrayList<>();
		query(x - radius, z - radius, x + radius, z + radius, near);
		for (BoxCollider b : near) {
			if (!b.solid) continue;
			float top = b.topAt(x, z);
			if (Float.isNaN(top)) {
				// standing on an edge: sample the closest point within the radius
				if (!b.containsXZ(x, z, radius * 0.6f)) continue;
				top = b.isRamp() ? Float.NaN : b.cy + b.hy;
				if (Float.isNaN(top)) continue;
			}
			if (top <= maxY && top > h) h = top;
		}
		return h;
	}

	/**
	 * Resolves horizontal penetration of a character capsule against boxes whose vertical span overlaps
	 * the capsule above its step height. Returns true when the position was changed.
	 */
	public boolean resolveCharacter(Vec3 feet, float radius, float height, float stepHeight) {
		boolean moved = false;
		List<BoxCollider> near = new ArrayList<>();
		Vec3 push = new Vec3();
		for (int iter = 0; iter < 3; iter++) {
			near.clear();
			query(feet.x - radius, feet.z - radius, feet.x + radius, feet.z + radius, near);
			boolean any = false;
			for (BoxCollider b : near) {
				if (!b.solid) continue;
				// ramps block only where their surface is higher than a step (their sides), never at the low end
				float top = b.topAtClamped(feet.x, feet.z);
				float bottom = b.cy - b.hy;
				if (top <= feet.y + stepHeight || bottom >= feet.y + height) continue;
				if (b.pushOutCircle(feet.x, feet.z, radius, push)) {
					feet.x += push.x;
					feet.z += push.z;
					any = true;
					moved = true;
				}
			}
			if (!any) break;
		}
		return moved;
	}

	/** Casts a ray against terrain, boxes and (optionally) character capsules. */
	public RayHit raycast(Vec3 origin, Vec3 dir, float maxDist, boolean includeBodies, Object ignoreOwner) {
		Vec3 d = dir.copy().normalize();
		float best = maxDist;
		BoxCollider bestBox = null;
		CapsuleBody bestBody = null;
		Vec3 bestNormal = new Vec3(0, 1, 0);
		boolean terrainHit = false;
		// boxes along the ray: walk grid cells with a simple DDA over the XZ footprint
		List<BoxCollider> candidates = new ArrayList<>();
		float ex = origin.x + d.x * maxDist, ez = origin.z + d.z * maxDist;
		int steps = (int) Math.ceil(maxDist / CELL) + 1;
		Set<BoxCollider> seen = new HashSet<>();
		for (int i = 0; i <= steps; i++) {
			float t = i / (float) steps;
			float px = origin.x + (ex - origin.x) * t, pz = origin.z + (ez - origin.z) * t;
			int cx = (int) Math.floor(px / CELL), cz = (int) Math.floor(pz / CELL);
			for (int ox = -1; ox <= 1; ox++) {
				for (int oz = -1; oz <= 1; oz++) {
					List<BoxCollider> l = grid.get(key(cx + ox, cz + oz));
					if (l != null) for (BoxCollider b : l) if (seen.add(b)) candidates.add(b);
				}
			}
		}
		Vec3 n = new Vec3();
		for (BoxCollider b : candidates) {
			if (!b.blocksSight) continue;
			float t = b.raycast(origin, d, best, n);
			if (t >= 0 && t < best) {
				best = t;
				bestBox = b;
				bestNormal.set(n);
			}
		}
		if (includeBodies) {
			for (CapsuleBody c : bodies) {
				if (!c.enabled || c.owner == ignoreOwner) continue;
				float t = c.raycast(origin, d, best);
				if (t >= 0 && t < best) {
					best = t;
					bestBody = c;
					bestBox = null;
					Vec3 p = origin.copy().addScaled(d, t);
					bestNormal.set(p.x - c.position.x, 0, p.z - c.position.z).normalize();
				}
			}
		}
		// terrain: march then refine
		float stepLen = 1.0f;
		float prevT = 0;
		for (float t = 0; t < best; t += stepLen) {
			float px = origin.x + d.x * t, py = origin.y + d.y * t, pz = origin.z + d.z * t;
			if (py < ground.height(px, pz)) {
				float a = prevT, bnd = t;
				for (int k = 0; k < 10; k++) {
					float m = (a + bnd) / 2;
					float my = origin.y + d.y * m;
					if (my < ground.height(origin.x + d.x * m, origin.z + d.z * m)) bnd = m;
					else a = m;
				}
				if (bnd < best) {
					best = bnd;
					terrainHit = true;
					bestBox = null;
					bestBody = null;
					float hx = origin.x + d.x * bnd, hz = origin.z + d.z * bnd;
					float e = 0.5f;
					bestNormal.set(ground.height(hx - e, hz) - ground.height(hx + e, hz), 2 * e, ground.height(hx, hz - e) - ground.height(hx, hz + e)).normalize();
				}
				break;
			}
			prevT = t;
			stepLen = Math.min(4f, 0.5f + t * 0.02f);
		}
		if (bestBox == null && bestBody == null && !terrainHit) return null;
		return new RayHit(best, origin.copy().addScaled(d, best), bestNormal, bestBox, bestBody, terrainHit);
	}

	/** True when nothing static blocks the segment (line of sight for AI perception). */
	public boolean lineOfSight(Vec3 a, Vec3 b) {
		Vec3 d = b.copy().sub(a);
		float len = d.length();
		if (len < 1e-4f) return true;
		RayHit h = raycast(a, d, len - 0.05f, false, null);
		return h == null;
	}

	/** All boxes within a radius (debug visualization, AI cover search). */
	public List<BoxCollider> near(float x, float z, float radius) {
		List<BoxCollider> out = new ArrayList<>();
		query(x - radius, z - radius, x + radius, z + radius, out);
		return out;
	}

	public void clear() {
		grid.clear();
		bodies.clear();
		boxCount = 0;
	}
}
