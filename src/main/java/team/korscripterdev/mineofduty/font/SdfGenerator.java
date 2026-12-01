package team.korscripterdev.mineofduty.font;

/**
 * Converts an anti-aliased coverage bitmap into a signed distance field using the exact Euclidean
 * distance transform of Felzenszwalb &amp; Huttenlocher, evaluated separately for inside and outside
 * pixels. Coverage is used to place the edge with sub-pixel accuracy.
 */
public final class SdfGenerator {
	private static final float INF = 1e20f;

	private SdfGenerator() {
	}

	/**
	 * @param coverage glyph coverage 0..255, row-major, {@code w*h}
	 * @param spread   distance in pixels mapped to the full 0..255 range on each side of the edge
	 * @return SDF bytes where 128 is the edge, larger is inside
	 */
	public static byte[] generate(byte[] coverage, int w, int h, float spread) {
		int n = w * h;
		float[] outside = new float[n];
		float[] inside = new float[n];
		for (int i = 0; i < n; i++) {
			float a = (coverage[i] & 255) / 255f;
			if (a >= 1f) {
				outside[i] = 0f;
				inside[i] = INF;
			} else if (a <= 0f) {
				outside[i] = INF;
				inside[i] = 0f;
			} else {
				// partially covered pixel: approximate distance to the edge from coverage
				float d = 0.5f - a;
				outside[i] = Math.max(0f, d) * Math.max(0f, d);
				inside[i] = Math.max(0f, -d) * Math.max(0f, -d);
			}
		}
		edt(outside, w, h);
		edt(inside, w, h);
		byte[] out = new byte[n];
		for (int i = 0; i < n; i++) {
			float dist = (float) Math.sqrt(outside[i]) - (float) Math.sqrt(inside[i]);
			float v = 128f - dist / spread * 127f;
			out[i] = (byte) Math.max(0, Math.min(255, Math.round(v)));
		}
		return out;
	}

	/** Downsamples an SDF by 2 in each direction (box filter), improving edge quality of supersampled input. */
	public static byte[] downsample2x(byte[] src, int w, int h) {
		int ow = w / 2, oh = h / 2;
		byte[] out = new byte[ow * oh];
		for (int y = 0; y < oh; y++) {
			for (int x = 0; x < ow; x++) {
				int s = (src[(2 * y) * w + 2 * x] & 255) + (src[(2 * y) * w + 2 * x + 1] & 255) + (src[(2 * y + 1) * w + 2 * x] & 255) + (src[(2 * y + 1) * w + 2 * x + 1] & 255);
				out[y * ow + x] = (byte) ((s + 2) / 4);
			}
		}
		return out;
	}

	private static void edt(float[] grid, int w, int h) {
		int max = Math.max(w, h);
		float[] f = new float[max];
		float[] d = new float[max];
		int[] v = new int[max];
		float[] z = new float[max + 1];
		for (int x = 0; x < w; x++) {
			for (int y = 0; y < h; y++) f[y] = grid[y * w + x];
			edt1d(f, d, v, z, h);
			for (int y = 0; y < h; y++) grid[y * w + x] = d[y];
		}
		for (int y = 0; y < h; y++) {
			System.arraycopy(grid, y * w, f, 0, w);
			edt1d(f, d, v, z, w);
			System.arraycopy(d, 0, grid, y * w, w);
		}
	}

	private static void edt1d(float[] f, float[] d, int[] v, float[] z, int n) {
		int k = 0;
		v[0] = 0;
		z[0] = -INF;
		z[1] = INF;
		for (int q = 1; q < n; q++) {
			float s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * q - 2f * v[k]);
			while (s <= z[k]) {
				k--;
				s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * q - 2f * v[k]);
			}
			k++;
			v[k] = q;
			z[k] = s;
			z[k + 1] = INF;
		}
		k = 0;
		for (int q = 0; q < n; q++) {
			while (z[k + 1] < q) k++;
			float dq = q - v[k];
			d[q] = dq * dq + f[v[k]];
		}
	}
}
