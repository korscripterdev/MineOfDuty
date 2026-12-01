package team.korscripterdev.mineofduty.world.generation;

import team.korscripterdev.mineofduty.engine.mesh.MeshData;

/**
 * Builds terrain chunk meshes. Heights are sampled on a grid with a one-cell border so normals are
 * continuous across chunks; skirts hang below the edges to hide cracks between LOD levels. Vertex colors
 * carry the four splat weights (grass, rock, dirt, road).
 */
public final class TerrainMesher {
	public static final float CHUNK = 64f;

	private TerrainMesher() {
	}

	public static int resolution(int lod) {
		return switch (lod) {
			case 0 -> 32;
			case 1 -> 16;
			default -> 8;
		};
	}

	public static MeshData build(Terrain terrain, int cx, int cz, int lod) {
		int n = resolution(lod);
		float step = CHUNK / n;
		float ox = cx * CHUNK, oz = cz * CHUNK;
		float[] hs = new float[(n + 3) * (n + 3)];
		for (int z = -1; z <= n + 1; z++) {
			for (int x = -1; x <= n + 1; x++) {
				hs[(z + 1) * (n + 3) + (x + 1)] = terrain.height(ox + x * step, oz + z * step);
			}
		}
		MeshData m = new MeshData();
		for (int z = 0; z <= n; z++) {
			for (int x = 0; x <= n; x++) {
				float h = hs[(z + 1) * (n + 3) + (x + 1)];
				float hl = hs[(z + 1) * (n + 3) + x], hr = hs[(z + 1) * (n + 3) + (x + 2)];
				float hd = hs[z * (n + 3) + (x + 1)], hu = hs[(z + 2) * (n + 3) + (x + 1)];
				float nx = hl - hr, ny = 2f * step, nz = hd - hu;
				float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
				nx /= len;
				ny /= len;
				nz /= len;
				float wx = ox + x * step, wz = oz + z * step;
				float[] s = terrain.splat(wx, wz, h, ny);
				m.vertex(wx, h, wz, nx, ny, nz, wx, wz, MeshData.rgba(s[0], s[1], s[2], s[3]));
			}
		}
		for (int z = 0; z < n; z++) {
			for (int x = 0; x < n; x++) {
				int i0 = z * (n + 1) + x, i1 = i0 + 1, i2 = i0 + n + 1, i3 = i2 + 1;
				// alternate the diagonal for a less regular look
				if (((x + z) & 1) == 0) {
					m.triangle(i2, i3, i1);
					m.triangle(i2, i1, i0);
				} else {
					m.triangle(i2, i3, i0);
					m.triangle(i3, i1, i0);
				}
			}
		}
		skirts(m, n);
		return m;
	}

	private static void skirts(MeshData m, int n) {
		int row = n + 1;
		int[][] edges = new int[4][row];
		for (int i = 0; i <= n; i++) {
			edges[0][i] = i; // z = 0
			edges[1][i] = n * row + i; // z = n
			edges[2][i] = i * row; // x = 0
			edges[3][i] = i * row + n; // x = n
		}
		for (int e = 0; e < 4; e++) {
			int[] idx = edges[e];
			int base = m.vertexCount();
			for (int i = 0; i <= n; i++) {
				int v = idx[i];
				m.vertex(m.px(v), m.py(v) - 3f, m.pz(v), 0, 1, 0, m.px(v), m.pz(v), m.color(v));
			}
			for (int i = 0; i < n; i++) {
				int a = idx[i], b = idx[i + 1], c = base + i, d = base + i + 1;
				// two-sided via both windings so skirts are visible from either side
				m.triangle(a, b, d);
				m.triangle(a, d, c);
				m.triangle(a, d, b);
				m.triangle(a, c, d);
			}
		}
	}
}
