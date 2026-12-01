package team.korscripterdev.mineofduty.engine.texture;

import team.korscripterdev.mineofduty.math.MathUtil;

/**
 * Generates every surface texture of the game procedurally (no bitmap assets): albedo with alpha
 * (sRGB) and a detail map holding a tangent-space normal (RG), roughness modulation (B, 0.5 = neutral)
 * and height/ambient occlusion (A). All patterns tile seamlessly.
 */
public final class ProceduralTextures {
	/** Output of one layer: {@code albedo} and {@code detail} are RGBA8, row-major. */
	public record LayerData(byte[] albedo, byte[] detail) {
	}

	private final int size;
	private final TileNoise n;

	// per-layer working buffers
	private final float[] h, r, g, b, a, rough;

	public ProceduralTextures(int size, long seed) {
		this.size = size;
		this.n = new TileNoise(seed);
		int px = size * size;
		h = new float[px];
		r = new float[px];
		g = new float[px];
		b = new float[px];
		a = new float[px];
		rough = new float[px];
	}

	public int size() {
		return size;
	}

	public LayerData generate(TextureLayer layer) {
		java.util.Arrays.fill(a, 1f);
		java.util.Arrays.fill(rough, 0.5f);
		java.util.Arrays.fill(h, 0.5f);
		float normalStrength = 2.5f;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				float u = x / (float) size, v = y / (float) size;
				switch (layer) {
					case PLAIN -> plain(i, u, v);
					case ASPHALT -> asphalt(i, u, v);
					case CONCRETE -> concrete(i, u, v);
					case BRICK -> brick(i, u, v);
					case GRASS -> grass(i, u, v);
					case DIRT -> dirt(i, u, v);
					case ROCK -> rock(i, u, v);
					case BARK -> bark(i, u, v);
					case LEAVES -> leaves(i, u, v, 0.18f, 0.32f, 0.10f);
					case METAL_RUST -> metalRust(i, u, v);
					case FACADE -> facade(i, u, v);
					case TILE -> tile(i, u, v);
					case WOOD -> wood(i, u, v);
					case MOSS -> moss(i, u, v);
					case SAND -> sand(i, u, v);
					case PAINTED_METAL -> painted(i, u, v);
					case FABRIC -> fabric(i, u, v);
					case FLESH -> flesh(i, u, v);
					case PLASTER -> plaster(i, u, v);
					case GRAVEL -> gravel(i, u, v);
					case IVY -> leaves(i, u, v, 0.12f, 0.26f, 0.08f);
					case ROOF -> roof(i, u, v);
					case SKIN -> skin(i, u, v);
					case HAIR -> hair(i, u, v);
					case SNOW -> snow(i, u, v);
					case GRASS_BLADES -> grassBlades(i, u, v);
					case ROAD_LINES -> roadLines(i, u, v);
					case SCREEN -> screen(i, u, v);
				}
			}
		}
		if (layer == TextureLayer.PAINTED_METAL || layer == TextureLayer.SKIN || layer == TextureLayer.SCREEN) normalStrength = 0.8f;
		return pack(normalStrength);
	}

	private void set(int i, float red, float green, float blue) {
		r[i] = red;
		g[i] = green;
		b[i] = blue;
	}

	private void plain(int i, float u, float v) {
		float t = 0.92f + n.fbm(u, v, 16, 3) * 0.08f;
		set(i, t, t, t);
		h[i] = 0.5f + (n.fbm(u, v, 32, 2) - 0.5f) * 0.1f;
	}

	private void asphalt(int i, float u, float v) {
		float grain = n.fbm(u, v, 64, 3);
		float coarse = n.fbm(u, v, 4, 4);
		float base = 0.16f + coarse * 0.08f + (grain - 0.5f) * 0.08f;
		float speck = n.hash((int) (u * size), (int) (v * size));
		if (speck > 0.985f) base += 0.12f;
		float crack = n.ridged(u, v, 3, 4);
		float c = MathUtil.smoothstep(0.88f, 0.97f, crack);
		base *= 1f - c * 0.6f;
		set(i, base, base * 1.01f, base * 1.04f);
		h[i] = 0.55f + (grain - 0.5f) * 0.35f - c * 0.45f;
		rough[i] = 0.55f + (grain - 0.5f) * 0.3f + c * 0.2f;
	}

	private void concrete(int i, float u, float v) {
		float mott = n.fbm(u, v, 4, 5);
		float pores = n.fbm(u, v, 128, 1);
		float stain = MathUtil.smoothstep(0.55f, 0.8f, n.fbm(u + 0.3f, v, 2, 4));
		float base = 0.5f + (mott - 0.5f) * 0.18f - stain * 0.12f;
		float seam = (u % 0.5f < 0.006f || v % 0.5f < 0.006f) ? 0.65f : 1f;
		base *= seam;
		set(i, base, base * 0.99f, base * 0.96f);
		h[i] = 0.55f + (pores - 0.5f) * 0.2f - (seam < 1f ? 0.4f : 0f);
		rough[i] = 0.55f + (mott - 0.5f) * 0.3f;
	}

	private void brick(int i, float u, float v) {
		int rows = 8;
		float ry = v * rows;
		int row = (int) ry;
		float offset = (row % 2) * 0.5f;
		float bx = u * 4 + offset;
		int col = (int) Math.floor(bx);
		float fx = bx - col, fy = ry - row;
		float mortar = Math.min(Math.min(fx, 1 - fx) * 4f / rows * 2f, Math.min(fy, 1 - fy));
		boolean isMortar = fx < 0.03f || fy < 0.08f;
		float var = n.hash(Math.floorMod(col, 4), row);
		float grain = n.fbm(u, v, 32, 3);
		if (isMortar) {
			float m = 0.55f + grain * 0.1f;
			set(i, m, m * 0.97f, m * 0.92f);
			h[i] = 0.2f;
			rough[i] = 0.8f;
		} else {
			float rr = 0.46f + var * 0.12f + (grain - 0.5f) * 0.12f;
			set(i, rr, rr * 0.48f, rr * 0.36f);
			h[i] = 0.7f + (grain - 0.5f) * 0.2f - MathUtil.smoothstep(0.08f, 0.0f, mortar) * 0.1f;
			rough[i] = 0.6f;
		}
	}

	private void grass(int i, float u, float v) {
		float big = n.fbm(u, v, 4, 4);
		float blades = n.fbm(u * 3f, v, 96, 2);
		float dry = MathUtil.smoothstep(0.55f, 0.75f, n.fbm(u + 0.7f, v + 0.2f, 3, 4));
		float gr = 0.20f + big * 0.08f, gg = 0.34f + big * 0.12f + (blades - 0.5f) * 0.1f, gb = 0.10f;
		gr = MathUtil.lerp(gr, 0.42f, dry * 0.6f);
		gg = MathUtil.lerp(gg, 0.38f, dry * 0.5f);
		set(i, gr, gg, gb + dry * 0.05f);
		h[i] = 0.5f + (blades - 0.5f) * 0.6f;
		rough[i] = 0.75f;
	}

	private void dirt(int i, float u, float v) {
		float big = n.fbm(u, v, 4, 5);
		float[] cell = n.cellular(u, v, 24);
		float pebble = MathUtil.smoothstep(0.32f, 0.18f, cell[0]) * (cell[2] > 0.6f ? 1 : 0);
		float base = 0.30f + (big - 0.5f) * 0.12f;
		set(i, base + pebble * 0.12f, base * 0.78f + pebble * 0.1f, base * 0.58f + pebble * 0.1f);
		h[i] = 0.45f + (big - 0.5f) * 0.3f + pebble * 0.35f;
		rough[i] = 0.85f;
	}

	private void rock(int i, float u, float v) {
		float layers = n.fbm(u * 0.5f, v * 3f, 4, 5);
		float crack = MathUtil.smoothstep(0.86f, 0.96f, n.ridged(u, v, 4, 4));
		float base = 0.38f + (layers - 0.5f) * 0.25f;
		base *= 1f - crack * 0.5f;
		float lichen = MathUtil.smoothstep(0.62f, 0.75f, n.fbm(u + 0.4f, v, 6, 3));
		set(i, MathUtil.lerp(base, 0.42f, lichen * 0.4f), MathUtil.lerp(base * 0.98f, 0.45f, lichen * 0.4f), MathUtil.lerp(base * 0.94f, 0.28f, lichen * 0.4f));
		h[i] = 0.5f + (layers - 0.5f) * 0.8f - crack * 0.5f;
		rough[i] = 0.7f;
	}

	private void bark(int i, float u, float v) {
		float grooves = n.fbm(u * 1f, v * 0.15f, 16, 4);
		float ridge = MathUtil.smoothstep(0.35f, 0.65f, grooves);
		float base = 0.20f + ridge * 0.12f;
		set(i, base * 1.1f, base * 0.85f, base * 0.65f);
		h[i] = 0.2f + ridge * 0.7f;
		rough[i] = 0.85f;
	}

	private void leaves(int i, float u, float v, float cr, float cg, float cb) {
		float alpha = 0;
		float shade = 0;
		// clusters of leaf ellipses from cellular noise
		for (int k = 0; k < 2; k++) {
			float[] cell = n.cellular(u + k * 0.37f, v + k * 0.61f, 7 + k * 5);
			float ang = cell[2] * 6.28f;
			float leaf = 1f - cell[0] * (1.4f + 0.6f * (float) Math.abs(Math.sin(ang + u * 8)));
			if (leaf > 0.2f) {
				alpha = 1;
				shade = Math.max(shade, leaf + cell[2] * 0.3f);
			}
		}
		float var = n.fbm(u, v, 8, 3);
		set(i, cr * (0.8f + shade * 0.4f) + var * 0.05f, cg * (0.75f + shade * 0.45f) + var * 0.08f, cb * (0.8f + shade * 0.3f));
		a[i] = alpha;
		h[i] = 0.4f + shade * 0.4f;
		rough[i] = 0.5f;
	}

	private void metalRust(int i, float u, float v) {
		float rust = MathUtil.smoothstep(0.42f, 0.7f, n.fbm(u, v, 4, 5));
		float grain = n.fbm(u, v, 64, 2);
		float mr = MathUtil.lerp(0.45f, 0.42f, rust), mg = MathUtil.lerp(0.46f, 0.20f, rust), mb = MathUtil.lerp(0.48f, 0.09f, rust);
		set(i, mr + grain * 0.05f, mg + grain * 0.04f, mb + grain * 0.03f);
		h[i] = 0.5f + rust * 0.25f + (grain - 0.5f) * 0.1f;
		rough[i] = 0.3f + rust * 0.6f;
	}

	/** Building facade: wall panels with a grid of window openings (2 windows per tile horizontally). */
	private void facade(int i, float u, float v) {
		float wx = (u * 2f) % 1f, wy = v;
		boolean window = wx > 0.18f && wx < 0.82f && wy > 0.22f && wy < 0.78f;
		boolean frame = !window && wx > 0.14f && wx < 0.86f && wy > 0.18f && wy < 0.82f;
		float grime = n.fbm(u, v, 4, 4);
		float streak = n.fbm(u * 6f, v * 0.3f, 8, 3);
		if (window) {
			float broken = n.hash((int) (u * 2), 7) > 0.7f ? 1 : 0;
			float glass = 0.05f + grime * 0.05f + broken * 0.03f;
			set(i, glass, glass * 1.05f, glass * 1.15f);
			h[i] = 0.25f;
			rough[i] = broken > 0 ? 0.6f : 0.08f;
		} else if (frame) {
			set(i, 0.22f, 0.22f, 0.23f);
			h[i] = 0.4f;
			rough[i] = 0.45f;
		} else {
			float base = 0.58f + (grime - 0.5f) * 0.2f - MathUtil.smoothstep(0.5f, 0.8f, streak) * 0.15f;
			set(i, base, base * 0.97f, base * 0.92f);
			h[i] = 0.65f + (grime - 0.5f) * 0.1f;
			rough[i] = 0.7f;
		}
	}

	private void tile(int i, float u, float v) {
		float tu = (u * 8) % 1f, tv = (v * 8) % 1f;
		boolean grout = tu < 0.05f || tv < 0.05f;
		float var = n.hash((int) (u * 8), (int) (v * 8));
		float dirt = n.fbm(u, v, 4, 4);
		float c = grout ? 0.35f : 0.78f + var * 0.08f - dirt * 0.2f;
		set(i, c, c, c * 0.98f);
		h[i] = grout ? 0.2f : 0.7f;
		rough[i] = grout ? 0.9f : 0.2f + dirt * 0.4f;
	}

	private void wood(int i, float u, float v) {
		int plank = (int) (u * 6);
		float var = n.hash(plank, 3);
		float grain = n.fbm(u * 0.2f + var, v * 4f, 16, 4);
		float rings = (float) Math.sin((grain * 20f + u * 30f)) * 0.5f + 0.5f;
		boolean gap = (u * 6) % 1f < 0.03f;
		float base = 0.36f + var * 0.1f + rings * 0.06f;
		set(i, base * (gap ? 0.4f : 1f), base * 0.7f * (gap ? 0.4f : 1f), base * 0.45f * (gap ? 0.4f : 1f));
		h[i] = gap ? 0.15f : 0.55f + rings * 0.1f;
		rough[i] = 0.65f;
	}

	private void moss(int i, float u, float v) {
		float f = n.fbm(u, v, 16, 4);
		float fine = n.fbm(u, v, 96, 2);
		set(i, 0.16f + f * 0.08f, 0.30f + f * 0.14f, 0.08f + fine * 0.04f);
		h[i] = 0.4f + fine * 0.5f;
		rough[i] = 0.9f;
	}

	private void sand(int i, float u, float v) {
		float ripple = (float) Math.sin((v + n.fbm(u, v, 4, 3) * 0.3f) * 40f) * 0.5f + 0.5f;
		float grain = n.fbm(u, v, 128, 1);
		float base = 0.62f + (grain - 0.5f) * 0.1f;
		set(i, base, base * 0.9f, base * 0.72f);
		h[i] = 0.45f + ripple * 0.15f + (grain - 0.5f) * 0.1f;
		rough[i] = 0.9f;
	}

	private void painted(int i, float u, float v) {
		float peel = MathUtil.smoothstep(0.7f, 0.78f, n.fbm(u, v, 6, 5));
		float dirt = n.fbm(u, v, 4, 3);
		float c = 0.8f - dirt * 0.15f;
		if (peel > 0.5f) set(i, 0.42f, 0.25f, 0.14f);
		else set(i, c, c, c);
		h[i] = peel > 0.5f ? 0.35f : 0.55f;
		rough[i] = peel > 0.5f ? 0.8f : 0.3f + dirt * 0.3f;
	}

	private void fabric(int i, float u, float v) {
		float wx = (float) Math.sin(u * size * 0.8f), wy = (float) Math.sin(v * size * 0.8f);
		float weave = (wx * wy) * 0.5f + 0.5f;
		float dirt = n.fbm(u, v, 4, 4);
		float c = 0.7f - dirt * 0.2f + weave * 0.05f;
		set(i, c, c, c);
		h[i] = 0.4f + weave * 0.3f;
		rough[i] = 0.9f;
	}

	private void flesh(int i, float u, float v) {
		float veins = MathUtil.smoothstep(0.85f, 0.97f, n.ridged(u, v, 5, 4));
		float base = n.fbm(u, v, 6, 4);
		set(i, 0.30f + base * 0.1f + veins * 0.25f, 0.22f + base * 0.06f, 0.30f + veins * 0.35f);
		h[i] = 0.45f + veins * 0.35f + (base - 0.5f) * 0.2f;
		rough[i] = 0.35f + (1 - veins) * 0.3f;
	}

	private void plaster(int i, float u, float v) {
		float mott = n.fbm(u, v, 3, 5);
		float crack = MathUtil.smoothstep(0.9f, 0.97f, n.ridged(u, v, 3, 3));
		float water = MathUtil.smoothstep(0.6f, 0.85f, n.fbm(u * 3f, v * 0.5f, 4, 3)) * MathUtil.smoothstep(0.4f, 1f, v);
		float base = 0.74f + (mott - 0.5f) * 0.12f - water * 0.2f - crack * 0.3f;
		set(i, base, base * 0.97f, base * 0.9f);
		h[i] = 0.6f - crack * 0.4f;
		rough[i] = 0.8f;
	}

	private void gravel(int i, float u, float v) {
		float[] c = n.cellular(u, v, 20);
		float stone = MathUtil.smoothstep(0.55f, 0.2f, c[0]);
		float tone = 0.35f + c[2] * 0.25f;
		set(i, tone * (0.6f + stone * 0.4f), tone * 0.97f * (0.6f + stone * 0.4f), tone * 0.92f * (0.6f + stone * 0.4f));
		h[i] = stone * 0.8f;
		rough[i] = 0.75f;
	}

	private void roof(int i, float u, float v) {
		float corr = (float) Math.sin(u * 3.14159f * 16f) * 0.5f + 0.5f;
		float rust = MathUtil.smoothstep(0.5f, 0.75f, n.fbm(u, v, 4, 4));
		set(i, MathUtil.lerp(0.42f, 0.45f, rust), MathUtil.lerp(0.44f, 0.24f, rust), MathUtil.lerp(0.46f, 0.12f, rust));
		h[i] = corr;
		rough[i] = 0.4f + rust * 0.5f;
	}

	private void skin(int i, float u, float v) {
		float f = n.fbm(u, v, 12, 3);
		set(i, 0.8f + f * 0.05f, 0.62f + f * 0.04f, 0.52f + f * 0.03f);
		h[i] = 0.5f + (f - 0.5f) * 0.1f;
		rough[i] = 0.55f;
	}

	private void hair(int i, float u, float v) {
		float strands = n.fbm(u * 0.1f, v * 4f, 32, 3);
		float c = 0.3f + strands * 0.4f;
		set(i, c, c, c);
		h[i] = strands;
		rough[i] = 0.5f;
	}

	private void snow(int i, float u, float v) {
		float f = n.fbm(u, v, 8, 4);
		float sparkle = n.hash((int) (u * size), (int) (v * size)) > 0.995f ? 1 : 0;
		float c = 0.88f + f * 0.08f;
		set(i, c, c, c + 0.02f);
		h[i] = 0.5f + (f - 0.5f) * 0.4f;
		rough[i] = sparkle > 0 ? 0.1f : 0.6f;
	}

	private void grassBlades(int i, float u, float v) {
		// vertical blades for grass cards: tall thin shapes narrowing to the top (v = 0 bottom)
		float bladeCount = 14;
		float bx = u * bladeCount;
		int blade = (int) bx;
		float fx = bx - blade;
		float height = 0.5f + n.hash(blade, 11) * 0.5f;
		float lean = (n.hash(blade, 5) - 0.5f) * 0.3f;
		float center = 0.5f + lean * v;
		float width = 0.35f * (1f - v / height);
		boolean inside = v < height && Math.abs(fx - center) < width;
		float var = n.hash(blade, 2);
		set(i, 0.22f + var * 0.1f + v * 0.1f, 0.36f + var * 0.12f + v * 0.12f, 0.1f);
		a[i] = inside ? 1 : 0;
		h[i] = inside ? 0.6f : 0.0f;
		rough[i] = 0.6f;
	}

	private void roadLines(int i, float u, float v) {
		asphalt(i, u, v);
		boolean dash = Math.abs(u - 0.5f) < 0.035f && (v % 0.5f) < 0.3f;
		if (dash) {
			float wear = n.fbm(u, v, 32, 3);
			if (wear > 0.35f) set(i, 0.78f, 0.72f, 0.5f);
		}
	}

	private void screen(int i, float u, float v) {
		float scan = (float) Math.sin(v * size * 1.5f) * 0.5f + 0.5f;
		float c = 0.05f + scan * 0.02f;
		set(i, c, c * 1.2f, c * 1.3f);
		h[i] = 0.5f;
		rough[i] = 0.1f;
	}

	private LayerData pack(float normalStrength) {
		int px = size * size;
		byte[] albedo = new byte[px * 4];
		byte[] detail = new byte[px * 4];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				albedo[i * 4] = toByte(r[i]);
				albedo[i * 4 + 1] = toByte(g[i]);
				albedo[i * 4 + 2] = toByte(b[i]);
				albedo[i * 4 + 3] = toByte(a[i]);
				float hl = h[y * size + Math.floorMod(x - 1, size)], hr = h[y * size + Math.floorMod(x + 1, size)];
				float hd = h[Math.floorMod(y - 1, size) * size + x], hu = h[Math.floorMod(y + 1, size) * size + x];
				float dx = (hr - hl) * normalStrength * size / 256f, dy = (hu - hd) * normalStrength * size / 256f;
				float nx = -dx, ny = -dy, nz = 1f;
				float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
				detail[i * 4] = toByte(nx / len * 0.5f + 0.5f);
				detail[i * 4 + 1] = toByte(ny / len * 0.5f + 0.5f);
				detail[i * 4 + 2] = toByte(rough[i]);
				detail[i * 4 + 3] = toByte(0.35f + MathUtil.saturate(h[i]) * 0.65f);
			}
		}
		return new LayerData(albedo, detail);
	}

	private static byte toByte(float v) {
		return (byte) Math.max(0, Math.min(255, Math.round(v * 255f)));
	}
}
