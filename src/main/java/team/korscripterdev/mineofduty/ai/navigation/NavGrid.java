package team.korscripterdev.mineofduty.ai.navigation;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Walkability grid used for path finding (1 m cells, built lazily in 32 m tiles and cached). Each cell
 * stores the walkable surface height and whether a standing character fits. Tiles are keyed by level so
 * underground interiors (reached by elevators) have their own navigation layer.
 *
 * <p>This is a grid-based navigation representation rather than a polygon NavMesh; the path finder
 * smooths grid paths with line-of-sight checks so agents still walk natural straight lines.
 */
public final class NavGrid {
	public static final int TILE = 32;
	public static final float CELL = 1f;
	public static final float MAX_STEP = 0.6f;
	public static final float AGENT_HEIGHT = 1.7f;
	public static final float AGENT_RADIUS = 0.35f;
	private static final float BLOCKED = Float.NaN;

	public static final class Tile {
		final float[] height = new float[TILE * TILE];
		final int tx, tz, level;
		long builtAt;

		Tile(int tx, int tz, int level) {
			this.tx = tx;
			this.tz = tz;
			this.level = level;
		}
	}

	private final CollisionWorld world;
	private final float waterLevel;
	private final Map<Long, Tile> tiles = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Tile> e) {
			return size() > 400;
		}
	};
	private int tilesBuilt;

	public NavGrid(CollisionWorld world, float waterLevel) {
		this.world = world;
		this.waterLevel = waterLevel;
	}

	/** Level 0 is the surface; level 1 is anything far below ground (instanced interiors). */
	public static int levelFor(float y, float terrainHeight) {
		return y < terrainHeight - 8f ? 1 : 0;
	}

	private static long key(int tx, int tz, int level) {
		return ((long) (tx & 0x1FFFFF) << 22) | ((long) (tz & 0x1FFFFF) << 1) | level;
	}

	public Tile tile(int tx, int tz, int level, float refY) {
		long k = key(tx, tz, level);
		Tile t = tiles.get(k);
		if (t == null) {
			t = build(tx, tz, level, refY);
			tiles.put(k, t);
		}
		return t;
	}

	/** Forces rebuilding tiles overlapping an area (after structures or doors change). */
	public void invalidate(float x0, float z0, float x1, float z1) {
		tiles.values().removeIf(t -> (t.tx + 1) * TILE >= x0 && t.tx * TILE <= x1 && (t.tz + 1) * TILE >= z0 && t.tz * TILE <= z1);
	}

	private Tile build(int tx, int tz, int level, float refY) {
		Tile t = new Tile(tx, tz, level);
		float ox = tx * TILE, oz = tz * TILE;
		List<BoxCollider> boxes = world.near(ox + TILE / 2f, oz + TILE / 2f, TILE * 0.75f);
		for (int z = 0; z < TILE; z++) {
			for (int x = 0; x < TILE; x++) {
				float wx = ox + (x + 0.5f) * CELL, wz = oz + (z + 0.5f) * CELL;
				float probe = level == 0 ? 10_000f : refY + 2.5f;
				float g = groundAt(wx, wz, probe, boxes, level);
				if (Float.isNaN(g) || (level == 0 && g < waterLevel - 0.5f)) {
					t.height[z * TILE + x] = BLOCKED;
					continue;
				}
				// is there head room? any solid box between g + step and g + agent height blocks the cell
				boolean blocked = false;
				for (BoxCollider b : boxes) {
					if (!b.solid) continue;
					float top = b.topAtClamped(wx, wz), bottom = b.cy - b.hy;
					if (top <= g + MAX_STEP || bottom >= g + AGENT_HEIGHT) continue;
					if (b.containsXZ(wx, wz, AGENT_RADIUS)) {
						blocked = true;
						break;
					}
				}
				t.height[z * TILE + x] = blocked ? BLOCKED : g;
			}
		}
		tilesBuilt++;
		return t;
	}

	private float groundAt(float x, float z, float maxY, List<BoxCollider> boxes, int level) {
		float h = level == 0 ? world.terrainHeight(x, z) : -10_000f;
		for (BoxCollider b : boxes) {
			if (!b.solid) continue;
			float top = b.topAt(x, z);
			if (Float.isNaN(top) || top > maxY) continue;
			if (top > h) h = top;
		}
		if (level == 1 && h < -9_000f) return Float.NaN;
		// slope check on terrain
		if (level == 0) {
			float e = 0.6f;
			float dx = world.terrainHeight(x + e, z) - world.terrainHeight(x - e, z);
			float dz = world.terrainHeight(x, z + e) - world.terrainHeight(x, z - e);
			if (h <= world.terrainHeight(x, z) + 0.01f && (Math.abs(dx) > 1.6f || Math.abs(dz) > 1.6f)) return Float.NaN;
		}
		return h;
	}

	/** Surface height of the cell containing (x, z), or NaN when unwalkable. */
	public float height(int cx, int cz, int level, float refY) {
		int tx = Math.floorDiv(cx, TILE), tz = Math.floorDiv(cz, TILE);
		Tile t = tile(tx, tz, level, refY);
		return t.height[Math.floorMod(cz, TILE) * TILE + Math.floorMod(cx, TILE)];
	}

	public boolean walkable(int cx, int cz, int level, float refY) {
		return !Float.isNaN(height(cx, cz, level, refY));
	}

	public static int cell(float coord) {
		return (int) Math.floor(coord / CELL);
	}

	public int tilesBuilt() {
		return tilesBuilt;
	}

	public int cachedTiles() {
		return tiles.size();
	}

	public void clear() {
		tiles.clear();
	}
}
