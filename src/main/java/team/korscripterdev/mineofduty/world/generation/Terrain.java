package team.korscripterdev.mineofduty.world.generation;

import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Noise;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.region.Road;
import team.korscripterdev.mineofduty.world.region.WorldLayout;

/**
 * Analytic terrain height function shaped by the world layout: rolling noise hills, a ridged mountain
 * range, flattened settlements, a carved river gorge and lake basin, and roads graded into the slope.
 * Thread-safe (pure function of the seed), so chunks can be meshed on worker threads.
 */
public final class Terrain {
	public static final float WATER_LEVEL = -1.5f;
	private final WorldLayout layout;
	private final Noise noise;
	private final Noise detail;

	public Terrain(WorldLayout layout, long seed) {
		this.layout = layout;
		this.noise = new Noise(seed);
		this.detail = new Noise(seed ^ 0x51ab5eedL);
	}

	public WorldLayout layout() {
		return layout;
	}

	/** Height without road grading. */
	public float naturalHeight(float x, float z) {
		float h = 6f + noise.fbm(x * 0.0016f, z * 0.0016f, 4, 2f, 0.5f) * 22f;
		h += noise.fbm(x * 0.006f + 31f, z * 0.006f - 17f, 3, 2f, 0.5f) * 5f;
		for (Region r : layout.regions) {
			float inf = r.influence(x, z);
			if (inf <= 0f) continue;
			switch (r.kind()) {
				case MOUNTAIN -> {
					float ridge = noise.ridged(x * 0.0035f, z * 0.0035f, 5);
					h += inf * (ridge * 260f + 40f);
				}
				case WILDS -> h += inf * noise.ridged(x * 0.002f + 7f, z * 0.002f, 4) * 60f;
				case LAKE -> h = MathUtil.lerp(h, r.baseHeight(), MathUtil.smoothstep(0f, 0.55f, inf));
				default -> {
				}
			}
		}
		// settlements and landmarks are flattened (strongest influence wins)
		for (Region r : layout.regions) {
			if (r.flatten() <= 0f || r.kind() == Region.Kind.LAKE) continue;
			float inf = r.influence(x, z);
			if (inf <= 0f) continue;
			float k = MathUtil.smoothstep(0f, 0.45f, inf) * r.flatten();
			float target = r.baseHeight() + detail.noise(x * 0.02f, z * 0.02f) * 0.3f * (1f - r.flatten());
			h = MathUtil.lerp(h, target, k);
		}
		// river gorge
		float rd = layout.riverDistance(x, z);
		float w = layout.riverWidth;
		if (rd < w * 3f) {
			float carve = MathUtil.smoothstep(w * 3f, w * 0.6f, rd);
			float bed = -4.5f + MathUtil.smoothstep(0f, w * 0.6f, rd) * 2.5f;
			h = MathUtil.lerp(h, Math.min(h, bed), carve);
		}
		return h;
	}

	/** Final ground height including roads. */
	public float height(float x, float z) {
		float h = naturalHeight(x, z);
		Object[] near = layout.nearestRoad(x, z, 40f);
		if (near != null) {
			Road road = (Road) near[0];
			float[] c = (float[]) near[1];
			float d = c[0];
			float half = road.width() * 0.5f;
			if (d < half * 2.6f) {
				// do not grade roads down into the river; bridges span it
				if (layout.riverDistance(x, z) > layout.riverWidth * 1.2f) {
					float[] a = road.points().get((int) c[1]), b = road.points().get(Math.min((int) c[1] + 1, road.points().size() - 1));
					float px = a[0] + (b[0] - a[0]) * c[2], pz = a[1] + (b[1] - a[1]) * c[2];
					float roadH = Math.max(naturalHeight(px, pz), WATER_LEVEL + 1.2f) + 0.05f;
					float k = MathUtil.smoothstep(half * 2.6f, half * 1.05f, d);
					h = MathUtil.lerp(h, roadH, k);
				}
			}
		}
		return h;
	}

	public Vec3 normal(float x, float z, Vec3 out) {
		float e = 0.75f;
		float hl = height(x - e, z), hr = height(x + e, z), hd = height(x, z - e), hu = height(x, z + e);
		return out.set(hl - hr, 2f * e, hd - hu).normalize();
	}

	/** Road coverage at a point (0..1), used for terrain splatting and puddles. */
	public float roadMask(float x, float z) {
		Object[] near = layout.nearestRoad(x, z, 30f);
		if (near == null) return 0f;
		Road road = (Road) near[0];
		float d = ((float[]) near[1])[0];
		float half = road.width() * 0.5f;
		float edge = detail.noise(x * 0.3f, z * 0.3f) * 0.8f;
		return MathUtil.smoothstep(half + 0.6f + edge, half - 0.6f + edge, d);
	}

	/**
	 * Splat weights (grass, rock, dirt, road) for vertex colors. City regions are paved, slopes become
	 * rock, river banks and fields become dirt.
	 */
	public float[] splat(float x, float z, float h, float slopeY) {
		float road = roadMask(x, z);
		Region reg = layout.regionAt(x, z);
		float rock = MathUtil.smoothstep(0.82f, 0.62f, slopeY);
		if (reg.kind() == Region.Kind.MOUNTAIN || reg.kind() == Region.Kind.OBSERVATORY) rock = Math.max(rock, MathUtil.smoothstep(60f, 140f, h) * 0.8f);
		float dirt = MathUtil.smoothstep(WATER_LEVEL + 2.2f, WATER_LEVEL + 0.3f, h);
		float n = detail.noise(x * 0.05f, z * 0.05f) * 0.5f + 0.5f;
		dirt = Math.max(dirt, MathUtil.smoothstep(0.68f, 0.85f, n) * 0.7f);
		if (reg.kind() == Region.Kind.FARMLAND) dirt = Math.max(dirt, ((int) Math.floor(x / 22f) % 2 == 0) ? 0.55f : 0.1f);
		float paved = 0f;
		if (reg.kind() == Region.Kind.CITY || reg.kind() == Region.Kind.HOSPITAL || reg.kind() == Region.Kind.POWER_PLANT || reg.kind() == Region.Kind.SUBWAY) {
			float inf = reg.influence(x, z);
			paved = MathUtil.smoothstep(0.05f, 0.3f, inf) * (0.55f + 0.45f * MathUtil.smoothstep(0.35f, 0.55f, n));
		}
		road = Math.max(road, paved * 0.85f);
		float grass = Math.max(0.05f, 1f - rock - dirt * 0.8f - road);
		return new float[] {grass, rock, dirt * (1f - road), road};
	}

	public boolean isUnderwater(float x, float z) {
		return height(x, z) < WATER_LEVEL;
	}
}
