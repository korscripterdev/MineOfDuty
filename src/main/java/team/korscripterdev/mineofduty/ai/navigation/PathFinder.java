package team.korscripterdev.mineofduty.ai.navigation;

import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * A* over the navigation grid (8-connected, no corner cutting, step-height limits, slope cost), followed
 * by string pulling: waypoints are removed while the straight line between neighbours stays walkable.
 */
public final class PathFinder {
	public record Result(List<Vec3> points, boolean complete, int expanded) {
	}

	private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
	private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};
	private final NavGrid grid;
	public int maxNodes = 12_000;

	public PathFinder(NavGrid grid) {
		this.grid = grid;
	}

	private record Node(int x, int z, float g, float f) {
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	public Result find(Vec3 from, Vec3 to, int level) {
		int sx = NavGrid.cell(from.x), sz = NavGrid.cell(from.z);
		int gx = NavGrid.cell(to.x), gz = NavGrid.cell(to.z);
		float refY = from.y;
		if (!grid.walkable(sx, sz, level, refY)) {
			int[] alt = nearestWalkable(sx, sz, level, refY, 3);
			if (alt == null) return new Result(List.of(), false, 0);
			sx = alt[0];
			sz = alt[1];
		}
		if (!grid.walkable(gx, gz, level, refY)) {
			int[] alt = nearestWalkable(gx, gz, level, refY, 6);
			if (alt != null) {
				gx = alt[0];
				gz = alt[1];
			}
		}
		PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Float.compare(a.f, b.f));
		Map<Long, Float> gScore = new HashMap<>();
		Map<Long, Long> cameFrom = new HashMap<>();
		open.add(new Node(sx, sz, 0, heuristic(sx, sz, gx, gz)));
		gScore.put(key(sx, sz), 0f);
		long bestKey = key(sx, sz);
		float bestH = heuristic(sx, sz, gx, gz);
		int expanded = 0;
		boolean found = false;
		while (!open.isEmpty() && expanded < maxNodes) {
			Node n = open.poll();
			long nk = key(n.x, n.z);
			Float known = gScore.get(nk);
			if (known != null && n.g > known + 1e-4f) continue;
			expanded++;
			if (n.x == gx && n.z == gz) {
				bestKey = nk;
				found = true;
				break;
			}
			float h = heuristic(n.x, n.z, gx, gz);
			if (h < bestH) {
				bestH = h;
				bestKey = nk;
			}
			float hereY = grid.height(n.x, n.z, level, refY);
			for (int d = 0; d < 8; d++) {
				int nx = n.x + DX[d], nz = n.z + DZ[d];
				float ny = grid.height(nx, nz, level, refY);
				if (Float.isNaN(ny) || Math.abs(ny - hereY) > NavGrid.MAX_STEP) continue;
				if (d >= 4 && (!grid.walkable(n.x + DX[d], n.z, level, refY) || !grid.walkable(n.x, n.z + DZ[d], level, refY))) continue;
				float step = d >= 4 ? 1.4142f : 1f;
				float cost = n.g + step + Math.abs(ny - hereY) * 2f;
				long k = key(nx, nz);
				Float old = gScore.get(k);
				if (old == null || cost < old) {
					gScore.put(k, cost);
					cameFrom.put(k, nk);
					open.add(new Node(nx, nz, cost, cost + heuristic(nx, nz, gx, gz)));
				}
			}
		}
		List<int[]> cells = new ArrayList<>();
		long cur = bestKey;
		cells.add(new int[] {(int) (cur >> 32), (int) cur});
		while (cameFrom.containsKey(cur)) {
			cur = cameFrom.get(cur);
			cells.add(new int[] {(int) (cur >> 32), (int) cur});
		}
		Collections.reverse(cells);
		List<int[]> smooth = smooth(cells, level, refY);
		List<Vec3> pts = new ArrayList<>();
		for (int[] c : smooth) {
			float y = grid.height(c[0], c[1], level, refY);
			pts.add(new Vec3((c[0] + 0.5f) * NavGrid.CELL, Float.isNaN(y) ? refY : y, (c[1] + 0.5f) * NavGrid.CELL));
		}
		if (found && !pts.isEmpty()) pts.set(pts.size() - 1, new Vec3(to.x, pts.get(pts.size() - 1).y, to.z));
		return new Result(pts, found, expanded);
	}

	private int[] nearestWalkable(int x, int z, int level, float refY, int radius) {
		for (int r = 1; r <= radius; r++) {
			for (int dz = -r; dz <= r; dz++) {
				for (int dx = -r; dx <= r; dx++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					if (grid.walkable(x + dx, z + dz, level, refY)) return new int[] {x + dx, z + dz};
				}
			}
		}
		return null;
	}

	private static float heuristic(int x, int z, int gx, int gz) {
		int dx = Math.abs(x - gx), dz = Math.abs(z - gz);
		return (dx + dz) + (1.4142f - 2f) * Math.min(dx, dz);
	}

	/** String pulling with a grid line walk. */
	private List<int[]> smooth(List<int[]> cells, int level, float refY) {
		if (cells.size() <= 2) return cells;
		List<int[]> out = new ArrayList<>();
		int anchor = 0;
		out.add(cells.get(0));
		while (anchor < cells.size() - 1) {
			int far = anchor + 1;
			for (int j = cells.size() - 1; j > anchor + 1; j--) {
				if (clearLine(cells.get(anchor), cells.get(j), level, refY)) {
					far = j;
					break;
				}
			}
			out.add(cells.get(far));
			anchor = far;
		}
		return out;
	}

	private boolean clearLine(int[] a, int[] b, int level, float refY) {
		int x0 = a[0], z0 = a[1], x1 = b[0], z1 = b[1];
		int dx = Math.abs(x1 - x0), dz = Math.abs(z1 - z0);
		int sx = x0 < x1 ? 1 : -1, sz = z0 < z1 ? 1 : -1;
		int err = dx - dz;
		float prevY = grid.height(x0, z0, level, refY);
		int steps = 0;
		while (true) {
			float y = grid.height(x0, z0, level, refY);
			if (Float.isNaN(y) || Math.abs(y - prevY) > NavGrid.MAX_STEP) return false;
			prevY = y;
			if (x0 == x1 && z0 == z1) return true;
			if (++steps > 256) return false;
			int e2 = 2 * err;
			if (e2 > -dz) {
				err -= dz;
				x0 += sx;
			}
			if (e2 < dx) {
				err += dx;
				z0 += sz;
			}
		}
	}
}
