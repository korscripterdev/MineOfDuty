package team.korscripterdev.mineofduty.world.region;

import java.util.ArrayList;
import java.util.List;

/**
 * The hand-designed macro layout of the world: regions, road network, river course and landmarks. The
 * procedural generators fill in detail inside this frame, so the world is both authored (story places are
 * always where the campaign expects them) and varied.
 *
 * <p>Coordinates: +X east, -Z north. The Spire stands 2.6 km north of the camp and is visible from
 * everywhere.
 */
public final class WorldLayout {
	public static final float HALF_SIZE = 3000f;
	public static final float SEA_LEVEL = -2f;

	public final List<Region> regions = new ArrayList<>();
	public final List<Road> roads = new ArrayList<>();
	/** River centerline (x, z) from the mountains down to the lake. */
	public final List<float[]> river = new ArrayList<>();
	public final float riverWidth = 18f;
	/** Top of the Spire where the Earth orb rests. */
	public final float[] towerTop = {0f, 430f, -2600f};
	public final float[] towerBase = {0f, 30f, -2600f};
	public final float[] playerStart = {6f, 0f, 8f};

	public WorldLayout() {
		// id, kind, x, z, radius, base height, flatten strength, coldness, music, ambience
		regions.add(new Region("camp", Region.Kind.CAMP, 0, 0, 70, 6, 1f, 0f, "camp", "forest_day"));
		regions.add(new Region("sunken_avenue", Region.Kind.CITY, 300, -300, 300, 4, 1f, 0f, "ruins", "city"));
		regions.add(new Region("mossback_woods", Region.Kind.FOREST, -460, -80, 330, 14, 0.15f, 0f, "nature", "forest_day"));
		regions.add(new Region("mirror_lake", Region.Kind.LAKE, -320, 420, 210, -10, 0.6f, 0f, "nature", "lake"));
		regions.add(new Region("helix_institute", Region.Kind.LAB, 690, 140, 95, 10, 1f, 0f, "lab", "lab"));
		regions.add(new Region("st_aurora", Region.Kind.HOSPITAL, 460, -560, 70, 4, 1f, 0f, "ruins", "city"));
		regions.add(new Region("ninefold_station", Region.Kind.POWER_PLANT, 820, -820, 130, 8, 1f, 0f, "boss_conductor", "industrial"));
		regions.add(new Region("halden_ridge", Region.Kind.MOUNTAIN, -760, -980, 480, 120, 0f, 0.85f, "mountain", "wind"));
		regions.add(new Region("halden_observatory", Region.Kind.OBSERVATORY, -700, -1040, 60, 165, 1f, 0.9f, "mountain", "wind"));
		regions.add(new Region("broken_crossing", Region.Kind.BRIDGE, 90, -1150, 120, 6, 0.8f, 0.1f, "ruins", "river"));
		regions.add(new Region("the_spire", Region.Kind.TOWER, 0, -2600, 260, 30, 1f, 0.2f, "spire", "spire"));
		regions.add(new Region("eastern_fields", Region.Kind.FARMLAND, 420, 420, 260, 3, 0.7f, 0f, "nature", "fields"));
		regions.add(new Region("northern_wilds", Region.Kind.WILDS, 160, -1800, 520, 20, 0.1f, 0.25f, "nature", "wind"));
		regions.add(new Region("lumen_line", Region.Kind.SUBWAY, 180, -150, 36, 4, 1f, 0f, "ruins", "subway"));

		roads.add(new Road("camp_road", List.of(new float[] {0, 30}, new float[] {40, -40}, new float[] {120, -110}, new float[] {150, -150}), 9, false));
		roads.add(new Road("avenue_ns", List.of(new float[] {150, -60}, new float[] {150, -620}), 14, false));
		roads.add(new Road("avenue_ns2", List.of(new float[] {300, -40}, new float[] {300, -620}), 14, false));
		roads.add(new Road("avenue_ns3", List.of(new float[] {450, -40}, new float[] {450, -620}), 14, false));
		roads.add(new Road("street_ew1", List.of(new float[] {100, -150}, new float[] {560, -150}), 11, false));
		roads.add(new Road("street_ew2", List.of(new float[] {100, -300}, new float[] {560, -300}), 11, false));
		roads.add(new Road("street_ew3", List.of(new float[] {100, -450}, new float[] {560, -450}), 11, false));
		roads.add(new Road("street_ew4", List.of(new float[] {100, -600}, new float[] {560, -600}), 11, false));
		roads.add(new Road("lab_road", List.of(new float[] {450, -150}, new float[] {560, -40}, new float[] {640, 90}), 9, false));
		roads.add(new Road("plant_road", List.of(new float[] {450, -600}, new float[] {600, -700}, new float[] {760, -780}), 10, false));
		roads.add(new Road("north_highway", List.of(new float[] {150, -620}, new float[] {130, -900}, new float[] {90, -1150}, new float[] {60, -1500}, new float[] {20, -2000}, new float[] {0, -2380}), 16, true));
		roads.add(new Road("lake_road", List.of(new float[] {0, 30}, new float[] {-120, 160}, new float[] {-220, 260}), 8, false));
		roads.add(new Road("ridge_trail", List.of(new float[] {-120, -60}, new float[] {-380, -420}, new float[] {-560, -800}, new float[] {-690, -1000}), 6, false));

		river.add(new float[] {-900, -1400});
		river.add(new float[] {-500, -1250});
		river.add(new float[] {-100, -1160});
		river.add(new float[] {90, -1150});
		river.add(new float[] {300, -1120});
		river.add(new float[] {520, -1000});
		river.add(new float[] {600, -700});
		river.add(new float[] {640, -300});
		river.add(new float[] {560, 160});
		river.add(new float[] {300, 360});
		river.add(new float[] {-120, 420});
		river.add(new float[] {-260, 420});
	}

	public Region region(String id) {
		for (Region r : regions) if (r.id().equals(id)) return r;
		throw new IllegalArgumentException("Unknown region " + id);
	}

	/** The region with the strongest influence at the point (wilds when none). */
	public Region regionAt(float x, float z) {
		Region best = null;
		float bestScore = 0f;
		for (Region r : regions) {
			float dx = x - r.x(), dz = z - r.z();
			float d = (float) Math.sqrt(dx * dx + dz * dz);
			if (d > r.radius()) continue;
			// smaller, more specific regions win over large ones
			float score = (1f - d / r.radius()) + 200f / r.radius();
			if (score > bestScore) {
				bestScore = score;
				best = r;
			}
		}
		return best != null ? best : regions.stream().filter(r -> r.kind() == Region.Kind.WILDS).findFirst().orElse(regions.get(0));
	}

	/** Distance to the river centerline. */
	public float riverDistance(float x, float z) {
		float best = Float.MAX_VALUE;
		for (int i = 0; i + 1 < river.size(); i++) {
			float[] a = river.get(i), b = river.get(i + 1);
			float abx = b[0] - a[0], abz = b[1] - a[1];
			float t = ((x - a[0]) * abx + (z - a[1]) * abz) / (abx * abx + abz * abz);
			t = Math.max(0, Math.min(1, t));
			float px = a[0] + abx * t, pz = a[1] + abz * t;
			best = Math.min(best, (float) Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz)));
		}
		return best;
	}

	/** Distance to the closest road and that road, or null when farther than {@code maxDist}. */
	public Object[] nearestRoad(float x, float z, float maxDist) {
		Road bestRoad = null;
		float[] best = null;
		for (Road r : roads) {
			if (x < r.minX() - maxDist || x > r.maxX() + maxDist || z < r.minZ() - maxDist || z > r.maxZ() + maxDist) continue;
			float[] c = r.closest(x, z);
			if (c[0] <= maxDist && (best == null || c[0] < best[0])) {
				best = c;
				bestRoad = r;
			}
		}
		return bestRoad == null ? null : new Object[] {bestRoad, best};
	}
}
