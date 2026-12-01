package team.korscripterdev.mineofduty.world.generation;

import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.region.Road;
import team.korscripterdev.mineofduty.world.region.WorldLayout;
import team.korscripterdev.mineofduty.world.structure.BuildingGenerator;
import team.korscripterdev.mineofduty.world.structure.ContentSink;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.world.structure.Prop;

import java.util.ArrayList;
import java.util.List;

/**
 * Fills the Sunken Avenue district: city blocks between the street grid are split into lots holding
 * ruined buildings or overgrown pocket parks; streets get lamps, traffic lights, abandoned cars,
 * barriers, debris and loot. Also places small houses along rural roads.
 */
public final class CityGenerator {
	private final Terrain terrain;
	private final long seed;

	public CityGenerator(Terrain terrain, long seed) {
		this.terrain = terrain;
		this.seed = seed;
	}

	/** Footprints reserved by special structures (hospital, subway) so the city does not overlap them. */
	public void generate(ContentSink sink, List<float[]> reserved) {
		WorldLayout layout = terrain.layout();
		Rng rng = new Rng(seed ^ 0xC17CL);
		float[] xs = {100, 150, 300, 450, 560};
		float[] zs = {-60, -150, -300, -450, -600};
		int lot = 0;
		for (int i = 0; i + 1 < xs.length; i++) {
			for (int j = 0; j + 1 < zs.length; j++) {
				float bx0 = xs[i] + 10, bx1 = xs[i + 1] - 10;
				float bz0 = zs[j + 1] + 9, bz1 = zs[j] - 9;
				if (bx1 - bx0 < 14 || bz1 - bz0 < 14) continue;
				int nx = Math.max(1, (int) ((bx1 - bx0) / 42));
				int nz = Math.max(1, (int) ((bz1 - bz0) / 46));
				float lw = (bx1 - bx0) / nx, ld = (bz1 - bz0) / nz;
				for (int a = 0; a < nx; a++) {
					for (int b = 0; b < nz; b++) {
						float cx = bx0 + lw * (a + 0.5f), cz = bz0 + ld * (b + 0.5f);
						if (isReserved(reserved, cx, cz, Math.max(lw, ld) / 2)) continue;
						float y = terrain.height(cx, cz);
						Region r = layout.regionAt(cx, cz);
						float distCenter = (float) Math.hypot(cx - 300, cz + 300);
						if (rng.chance(0.18f)) {
							park(sink, rng, cx, cz, lw - 6, ld - 6);
							continue;
						}
						int floors = Math.max(2, Math.round((14 - distCenter / 30f) * rng.range(0.5f, 1.2f)));
						String facade = rng.pick(new String[] {"facade", "facade_warm", "facade_dark", "facade"});
						float ruin = r.kind() == Region.Kind.CITY ? rng.range(0.3f, 0.95f) : 0.2f;
						BuildingGenerator.build(new BuildingGenerator.Spec(cx, y, cz, lw - rng.range(4, 9), ld - rng.range(4, 9), floors, 0f, facade, ruin, seed + lot * 7919L), sink);
						// loot at the base of some buildings
						if (rng.chance(0.35f)) {
							float lx = cx + (lw / 2 - 2) * (rng.chance(0.5f) ? 1 : -1), lz = cz + rng.range(-ld / 3, ld / 3);
							sink.prop("crate", lx, terrain.height(lx, lz), lz, rng.nextFloat() * 6.28f);
							sink.poi("city_loot_" + lot, PointOfInterest.Type.LOOT, lx, terrain.height(lx, lz) + 0.6f, lz, 0).with("table", rng.chance(0.25f) ? "medical" : "urban");
						}
						lot++;
					}
				}
			}
		}
		for (Road road : layout.roads) {
			if (road.highway() || road.id().startsWith("lake") || road.id().startsWith("ridge")) continue;
			streetFurniture(sink, rng, road);
		}
		// zombie groups roam the district
		for (int k = 0; k < 14; k++) {
			float x = rng.range(130, 540), z = rng.range(-600, -80);
			sink.poi("city_horde_" + k, PointOfInterest.Type.ZOMBIE_SPAWN, x, terrain.height(x, z), z, 0)
					.with("count", String.valueOf(rng.range(2, 5))).with("types", k % 4 == 0 ? "walker,runner" : (k % 5 == 1 ? "walker,bloater" : "walker"));
		}
	}

	private static boolean isReserved(List<float[]> reserved, float x, float z, float r) {
		for (float[] f : reserved) {
			if (x + r > f[0] && x - r < f[2] && z + r > f[1] && z - r < f[3]) return true;
		}
		return false;
	}

	private void park(ContentSink sink, Rng rng, float cx, float cz, float w, float d) {
		int trees = rng.range(3, 7);
		for (int i = 0; i < trees; i++) {
			float x = cx + rng.range(-w / 2, w / 2), z = cz + rng.range(-d / 2, d / 2);
			sink.prop(sink.props().pick("tree", rng), x, terrain.height(x, z), z, rng.nextFloat() * 6.28f, rng.range(0.8f, 1.2f), 1f);
		}
		for (int i = 0; i < 10; i++) {
			float x = cx + rng.range(-w / 2, w / 2), z = cz + rng.range(-d / 2, d / 2);
			sink.prop(sink.props().pick(rng.chance(0.5f) ? "bush" : "grass", rng), x, terrain.height(x, z), z, rng.nextFloat() * 6.28f, rng.range(0.8f, 1.4f), 1f);
		}
		float bx = cx + rng.range(-w / 3, w / 3), bz = cz + rng.range(-d / 3, d / 3);
		sink.prop("bench", bx, terrain.height(bx, bz), bz, rng.nextFloat() * 6.28f);
	}

	private void streetFurniture(ContentSink sink, Rng rng, Road road) {
		for (int s = 0; s + 1 < road.points().size(); s++) {
			float[] a = road.points().get(s), b = road.points().get(s + 1);
			float len = (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
			float[] dir = road.direction(s);
			float nx = -dir[1], nz = dir[0];
			float yaw = (float) Math.atan2(dir[0], dir[1]);
			for (float t = 8; t < len - 8; t += 32) {
				float px = a[0] + dir[0] * t, pz = a[1] + dir[1] * t;
				for (int side = -1; side <= 1; side += 2) {
					float off = road.width() / 2 + 1.2f;
					float lx = px + nx * off * side, lz = pz + nz * off * side;
					if (rng.chance(0.75f)) {
						boolean lit = rng.chance(0.18f);
						Prop lamp = sink.props().get(lit ? "street_lamp_lit" : "street_lamp");
						float ly = terrain.height(lx, lz);
						sink.prop(lamp, lx, ly, lz, yaw + (side > 0 ? (float) Math.PI / 2 : (float) -Math.PI / 2), 1f, 1f);
						if (lit) {
							var light = sink.light(lx - nx * side * 1.3f, ly + 6.0f, lz - nz * side * 1.3f, 0xFFC078, 30f, 16f);
							light.tag = "street";
							light.flicker = rng.chance(0.4f) ? 0.6f : 0f;
							light.flickerSeed = rng.nextFloat() * 10f;
						}
					}
				}
				// abandoned cars, sometimes in clusters (traffic jams frozen in time)
				if (rng.chance(0.42f)) {
					float lane = (rng.chance(0.5f) ? 1 : -1) * road.width() * 0.22f;
					float cxp = px + nx * lane + dir[0] * rng.range(-6, 6), czp = pz + nz * lane + dir[1] * rng.range(-6, 6);
					float cyaw = yaw + rng.range(-0.35f, 0.35f) + (rng.chance(0.5f) ? (float) Math.PI : 0f);
					sink.prop(sink.props().pick("car", rng), cxp, terrain.height(cxp, czp), czp, cyaw, 1f, 1f);
				}
				if (rng.chance(0.2f)) {
					float dx = px + nx * rng.range(-3, 3), dz = pz + nz * rng.range(-3, 3);
					sink.prop(sink.props().pick(rng.chance(0.5f) ? "debris" : "barrier", rng), dx, terrain.height(dx, dz), dz, rng.nextFloat() * 6.28f, 1f, 1f);
				}
				if (rng.chance(0.25f)) {
					float gx = px + nx * (road.width() / 2 + 0.6f), gz = pz + nz * (road.width() / 2 + 0.6f);
					sink.prop(sink.props().pick("grass", rng), gx, terrain.height(gx, gz), gz, rng.nextFloat() * 6.28f, 1.3f, 1f);
				}
			}
		}
		List<float[]> ends = new ArrayList<>();
		ends.add(road.points().get(0));
		for (float[] e : ends) {
			float y = terrain.height(e[0] + 7, e[1] + 7);
			sink.prop("traffic_light", e[0] + road.width() / 2 + 1.5f, y, e[1] + 2f, 0f);
		}
	}
}
