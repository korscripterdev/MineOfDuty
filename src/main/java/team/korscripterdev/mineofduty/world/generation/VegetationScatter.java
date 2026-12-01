package team.korscripterdev.mineofduty.world.generation;

import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.structure.ContentSink;
import team.korscripterdev.mineofduty.world.structure.Prop;

/**
 * Deterministic per-chunk vegetation and natural props. Density depends on the region: dense woods,
 * alpine pines and boulders, sparse weeds pushing through the city, reeds by the water. Detail
 * (grass) is generated separately so it only exists near the player.
 */
public final class VegetationScatter {
	private final Terrain terrain;
	private final StaticFootprints footprints;
	private final long seed;

	public VegetationScatter(Terrain terrain, StaticFootprints footprints, long seed) {
		this.terrain = terrain;
		this.footprints = footprints;
		this.seed = seed;
	}

	private boolean usable(float x, float z, float maxRoad, float margin) {
		if (terrain.height(x, z) < Terrain.WATER_LEVEL + 0.4f) return false;
		if (terrain.roadMask(x, z) > maxRoad) return false;
		return !footprints.blocked(x, z, margin);
	}

	public void scatterLarge(ContentSink sink, int cx, int cz, float density) {
		Rng rng = new Rng(Rng.hash(seed, cx, cz));
		float ox = cx * TerrainMesher.CHUNK, oz = cz * TerrainMesher.CHUNK;
		Region region = terrain.layout().regionAt(ox + 32, oz + 32);
		int trees, pines, deads, rocks, bushes;
		switch (region.kind()) {
			case FOREST -> {
				trees = 26;
				pines = 6;
				deads = 1;
				rocks = 3;
				bushes = 14;
			}
			case MOUNTAIN, OBSERVATORY -> {
				trees = 0;
				pines = 9;
				deads = 1;
				rocks = 10;
				bushes = 2;
			}
			case WILDS -> {
				trees = 7;
				pines = region.coldness() > 0.2f ? 6 : 2;
				deads = 2;
				rocks = 5;
				bushes = 8;
			}
			case CITY, HOSPITAL, SUBWAY -> {
				trees = 2;
				pines = 0;
				deads = 1;
				rocks = 0;
				bushes = 5;
			}
			case TOWER -> {
				trees = 0;
				pines = 0;
				deads = 5;
				rocks = 4;
				bushes = 2;
			}
			case LAKE, FARMLAND -> {
				trees = 5;
				pines = 0;
				deads = 0;
				rocks = 2;
				bushes = 8;
			}
			default -> {
				trees = 10;
				pines = 2;
				deads = 1;
				rocks = 3;
				bushes = 8;
			}
		}
		place(sink, rng, ox, oz, "tree", Math.round(trees * density), 0.05f, 2.5f, 0.75f, 0.8f, 1.3f);
		place(sink, rng, ox, oz, "pine", Math.round(pines * density), 0.05f, 2.5f, 0.6f, 0.8f, 1.4f);
		place(sink, rng, ox, oz, "dead_tree", deads, 0.1f, 2f, 0.5f, 0.8f, 1.2f);
		place(sink, rng, ox, oz, "rock", rocks, 0.05f, 1f, 0f, 0.6f, 1.8f);
		place(sink, rng, ox, oz, "bush", Math.round(bushes * density), 0.2f, 0.5f, 0.6f, 0.7f, 1.4f);
	}

	private void place(ContentSink sink, Rng rng, float ox, float oz, String family, int count, float maxRoad, float margin, float minSlopeY, float s0, float s1) {
		for (int i = 0; i < count; i++) {
			float x = ox + rng.nextFloat() * TerrainMesher.CHUNK, z = oz + rng.nextFloat() * TerrainMesher.CHUNK;
			float scale = rng.range(s0, s1);
			float yaw = rng.nextFloat() * 6.28f;
			Prop p = sink.props().pick(family, rng);
			if (!usable(x, z, maxRoad, margin)) continue;
			if (minSlopeY > 0) {
				float e = 1f;
				float dx = terrain.height(x + e, z) - terrain.height(x - e, z), dz = terrain.height(x, z + e) - terrain.height(x, z - e);
				float ny = 2f * e / (float) Math.sqrt(dx * dx + dz * dz + 4f * e * e);
				if (ny < minSlopeY) continue;
			}
			sink.prop(p, x, terrain.height(x, z) - 0.05f, z, yaw, scale, 1f);
		}
	}

	/** Grass and small plants; only for chunks near the player. */
	public void scatterDetail(ContentSink sink, int cx, int cz, float density) {
		Rng rng = new Rng(Rng.hash(seed ^ 0xD37A11L, cx, cz));
		float ox = cx * TerrainMesher.CHUNK, oz = cz * TerrainMesher.CHUNK;
		Region region = terrain.layout().regionAt(ox + 32, oz + 32);
		int n = switch (region.kind()) {
			case CITY, HOSPITAL, SUBWAY, POWER_PLANT -> 25;
			case MOUNTAIN, OBSERVATORY, TOWER -> 18;
			default -> 70;
		};
		n = Math.round(n * density);
		for (int i = 0; i < n; i++) {
			float x = ox + rng.nextFloat() * TerrainMesher.CHUNK, z = oz + rng.nextFloat() * TerrainMesher.CHUNK;
			if (!usable(x, z, 0.35f, 0.3f)) continue;
			float[] s = terrain.splat(x, z, terrain.height(x, z), 0.95f);
			if (s[0] < 0.35f && region.kind() != Region.Kind.CITY) continue;
			sink.prop(sink.props().pick("grass", rng), x, terrain.height(x, z) - 0.02f, z, rng.nextFloat() * 6.28f, rng.range(0.8f, 1.5f), 1f);
		}
	}
}
