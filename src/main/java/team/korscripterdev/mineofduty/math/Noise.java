package team.korscripterdev.mineofduty.math;

/**
 * Deterministic seeded gradient noise (2D/3D simplex-style lattice noise) with fractal helpers. The
 * same seed always yields the same world, which keeps generated terrain consistent across saves.
 */
public final class Noise {
	private final short[] perm = new short[512];
	private static final float[] GRAD2 = {1, 1, -1, 1, 1, -1, -1, -1, 1, 0, -1, 0, 0, 1, 0, -1};
	private static final float[] GRAD3 = {1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1, 0, 1, 0, 1, -1, 0, 1, 1, 0, -1, -1, 0, -1, 0, 1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1};
	private static final float F2 = 0.5f * ((float) Math.sqrt(3.0) - 1f);
	private static final float G2 = (3f - (float) Math.sqrt(3.0)) / 6f;
	private static final float F3 = 1f / 3f;
	private static final float G3 = 1f / 6f;

	public Noise(long seed) {
		short[] p = new short[256];
		for (short i = 0; i < 256; i++) p[i] = i;
		Rng rng = new Rng(seed);
		for (int i = 255; i > 0; i--) {
			int j = rng.nextInt(i + 1);
			short t = p[i];
			p[i] = p[j];
			p[j] = t;
		}
		for (int i = 0; i < 512; i++) perm[i] = p[i & 255];
	}

	/** 2D simplex noise in roughly [-1, 1]. */
	public float noise(float xin, float yin) {
		float s = (xin + yin) * F2;
		int i = MathUtil.fastFloor(xin + s);
		int j = MathUtil.fastFloor(yin + s);
		float t = (i + j) * G2;
		float x0 = xin - (i - t), y0 = yin - (j - t);
		int i1 = x0 > y0 ? 1 : 0, j1 = x0 > y0 ? 0 : 1;
		float x1 = x0 - i1 + G2, y1 = y0 - j1 + G2;
		float x2 = x0 - 1f + 2f * G2, y2 = y0 - 1f + 2f * G2;
		int ii = i & 255, jj = j & 255;
		float n = corner2(perm[ii + perm[jj]] & 7, x0, y0) + corner2(perm[ii + i1 + perm[jj + j1]] & 7, x1, y1) + corner2(perm[ii + 1 + perm[jj + 1]] & 7, x2, y2);
		return 70f * n;
	}

	private static float corner2(int g, float x, float y) {
		float t = 0.5f - x * x - y * y;
		if (t < 0) return 0f;
		t *= t;
		return t * t * (GRAD2[g * 2] * x + GRAD2[g * 2 + 1] * y);
	}

	/** 3D simplex noise in roughly [-1, 1]. */
	public float noise(float xin, float yin, float zin) {
		float s = (xin + yin + zin) * F3;
		int i = MathUtil.fastFloor(xin + s), j = MathUtil.fastFloor(yin + s), k = MathUtil.fastFloor(zin + s);
		float t = (i + j + k) * G3;
		float x0 = xin - (i - t), y0 = yin - (j - t), z0 = zin - (k - t);
		int i1, j1, k1, i2, j2, k2;
		if (x0 >= y0) {
			if (y0 >= z0) { i1 = 1; j1 = 0; k1 = 0; i2 = 1; j2 = 1; k2 = 0; }
			else if (x0 >= z0) { i1 = 1; j1 = 0; k1 = 0; i2 = 1; j2 = 0; k2 = 1; }
			else { i1 = 0; j1 = 0; k1 = 1; i2 = 1; j2 = 0; k2 = 1; }
		} else {
			if (y0 < z0) { i1 = 0; j1 = 0; k1 = 1; i2 = 0; j2 = 1; k2 = 1; }
			else if (x0 < z0) { i1 = 0; j1 = 1; k1 = 0; i2 = 0; j2 = 1; k2 = 1; }
			else { i1 = 0; j1 = 1; k1 = 0; i2 = 1; j2 = 1; k2 = 0; }
		}
		float x1 = x0 - i1 + G3, y1 = y0 - j1 + G3, z1 = z0 - k1 + G3;
		float x2 = x0 - i2 + 2f * G3, y2 = y0 - j2 + 2f * G3, z2 = z0 - k2 + 2f * G3;
		float x3 = x0 - 1f + 3f * G3, y3 = y0 - 1f + 3f * G3, z3 = z0 - 1f + 3f * G3;
		int ii = i & 255, jj = j & 255, kk = k & 255;
		float n = corner3(perm[ii + perm[jj + perm[kk]]] % 12, x0, y0, z0)
				+ corner3(perm[ii + i1 + perm[jj + j1 + perm[kk + k1]]] % 12, x1, y1, z1)
				+ corner3(perm[ii + i2 + perm[jj + j2 + perm[kk + k2]]] % 12, x2, y2, z2)
				+ corner3(perm[ii + 1 + perm[jj + 1 + perm[kk + 1]]] % 12, x3, y3, z3);
		return 32f * n;
	}

	private static float corner3(int g, float x, float y, float z) {
		float t = 0.6f - x * x - y * y - z * z;
		if (t < 0) return 0f;
		t *= t;
		return t * t * (GRAD3[g * 3] * x + GRAD3[g * 3 + 1] * y + GRAD3[g * 3 + 2] * z);
	}

	/** Fractal Brownian motion, normalized to roughly [-1, 1]. */
	public float fbm(float x, float y, int octaves, float lacunarity, float gain) {
		float sum = 0f, amp = 1f, norm = 0f;
		for (int o = 0; o < octaves; o++) {
			sum += noise(x, y) * amp;
			norm += amp;
			amp *= gain;
			x *= lacunarity;
			y *= lacunarity;
		}
		return sum / norm;
	}

	/** Ridged multifractal noise in [0, 1], used for mountain ranges. */
	public float ridged(float x, float y, int octaves) {
		float sum = 0f, amp = 0.5f, norm = 0f;
		for (int o = 0; o < octaves; o++) {
			float n = 1f - Math.abs(noise(x, y));
			sum += n * n * amp;
			norm += amp;
			amp *= 0.5f;
			x *= 2.03f;
			y *= 2.03f;
		}
		return sum / norm;
	}
}
