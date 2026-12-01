package team.korscripterdev.mineofduty.engine.texture;

import team.korscripterdev.mineofduty.math.Rng;

/** Periodic value/cellular noise for seamlessly tiling procedural textures. */
public final class TileNoise {
	private final long seed;

	public TileNoise(long seed) {
		this.seed = seed;
	}

	private float lattice(int x, int y, int period) {
		x = Math.floorMod(x, period);
		y = Math.floorMod(y, period);
		long h = Rng.hash(seed, x, y);
		return (h >>> 40) / (float) (1L << 24);
	}

	/** Smooth value noise in [0,1] that tiles every {@code period} units. */
	public float value(float x, float y, int period) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
		float fx = x - ix, fy = y - iy;
		float ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
		float a = lattice(ix, iy, period), b = lattice(ix + 1, iy, period);
		float c = lattice(ix, iy + 1, period), d = lattice(ix + 1, iy + 1, period);
		return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy;
	}

	/** Fractal sum of tiling value noise; u,v in [0,1). */
	public float fbm(float u, float v, int basePeriod, int octaves) {
		float sum = 0, amp = 0.5f, norm = 0;
		int p = basePeriod;
		for (int o = 0; o < octaves; o++) {
			sum += value(u * p, v * p, p) * amp;
			norm += amp;
			amp *= 0.5f;
			p *= 2;
		}
		return sum / norm;
	}

	/** Ridged variant highlighting crack-like lines. */
	public float ridged(float u, float v, int basePeriod, int octaves) {
		float sum = 0, amp = 0.5f, norm = 0;
		int p = basePeriod;
		for (int o = 0; o < octaves; o++) {
			float n = 1f - Math.abs(value(u * p, v * p, p) * 2f - 1f);
			sum += n * n * amp;
			norm += amp;
			amp *= 0.5f;
			p *= 2;
		}
		return sum / norm;
	}

	/** Distance to the nearest feature point (cellular / Worley), tiling with {@code period} cells. Returns {F1, F2, cellHash}. */
	public float[] cellular(float u, float v, int period) {
		float x = u * period, y = v * period;
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
		float f1 = 9, f2 = 9, id = 0;
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				int cx = ix + dx, cy = iy + dy;
				long h = Rng.hash(seed ^ 0x5bd1e995L, Math.floorMod(cx, period), Math.floorMod(cy, period));
				float px = cx + ((h >>> 8) & 0xFFFF) / 65535f;
				float py = cy + ((h >>> 24) & 0xFFFF) / 65535f;
				float d = (float) Math.sqrt((px - x) * (px - x) + (py - y) * (py - y));
				if (d < f1) {
					f2 = f1;
					f1 = d;
					id = ((h >>> 40) & 0xFFFF) / 65535f;
				} else if (d < f2) {
					f2 = d;
				}
			}
		}
		return new float[] {f1, f2, id};
	}

	public float hash(int x, int y) {
		return (Rng.hash(seed ^ 0x27d4eb2fL, x, y) >>> 40) / (float) (1L << 24);
	}
}
