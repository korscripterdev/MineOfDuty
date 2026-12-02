package team.korscripterdev.mineofduty.map;

import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;
import team.korscripterdev.mineofduty.engine.gl.Texture;
import team.korscripterdev.mineofduty.world.generation.Terrain;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.region.WorldLayout;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;

/**
 * Cartographic image of the world for the map screen: hill-shaded terrain colored by region, water,
 * roads and the river. Generated once on a worker thread and uploaded as a texture.
 */
public final class WorldMapImage {
	public static final int SIZE = 512;
	/** World extent covered by the map (meters, centered on the origin's map frame). */
	public static final float MIN_X = -1400, MAX_X = 1400, MIN_Z = -2900, MAX_Z = 900;
	private CompletableFuture<byte[]> pending;
	private Texture texture;

	public void begin(Terrain terrain) {
		if (pending != null || texture != null) return;
		pending = CompletableFuture.supplyAsync(() -> generate(terrain));
	}

	public static float u(float x) {
		return (x - MIN_X) / (MAX_X - MIN_X);
	}

	public static float v(float z) {
		return (z - MIN_Z) / (MAX_Z - MIN_Z);
	}

	static byte[] generate(Terrain terrain) {
		WorldLayout layout = terrain.layout();
		byte[] px = new byte[SIZE * SIZE * 4];
		float[] h = new float[SIZE * SIZE];
		for (int j = 0; j < SIZE; j++) {
			for (int i = 0; i < SIZE; i++) {
				float x = MIN_X + (i + 0.5f) / SIZE * (MAX_X - MIN_X), z = MIN_Z + (j + 0.5f) / SIZE * (MAX_Z - MIN_Z);
				h[j * SIZE + i] = terrain.naturalHeight(x, z);
			}
		}
		for (int j = 0; j < SIZE; j++) {
			for (int i = 0; i < SIZE; i++) {
				float x = MIN_X + (i + 0.5f) / SIZE * (MAX_X - MIN_X), z = MIN_Z + (j + 0.5f) / SIZE * (MAX_Z - MIN_Z);
				float hh = h[j * SIZE + i];
				float hl = h[j * SIZE + Math.max(0, i - 1)], hu = h[Math.max(0, j - 1) * SIZE + i];
				float shade = 0.85f + Math.max(-0.35f, Math.min(0.35f, (hl - hh + hu - hh) * 0.06f));
				float r, g, b;
				if (hh < Terrain.WATER_LEVEL) {
					float d = Math.min(1f, (Terrain.WATER_LEVEL - hh) / 6f);
					r = 0.16f - d * 0.06f;
					g = 0.3f - d * 0.08f;
					b = 0.38f - d * 0.06f;
					shade = 1f;
				} else {
					Region reg = layout.regionAt(x, z);
					switch (reg.kind()) {
						case CITY, HOSPITAL, SUBWAY, POWER_PLANT -> {
							r = 0.42f;
							g = 0.42f;
							b = 0.4f;
						}
						case MOUNTAIN, OBSERVATORY -> {
							float snow = Math.min(1f, Math.max(0f, (hh - 120f) / 80f));
							r = 0.45f + snow * 0.4f;
							g = 0.44f + snow * 0.42f;
							b = 0.4f + snow * 0.48f;
						}
						case FARMLAND -> {
							r = 0.52f;
							g = 0.5f;
							b = 0.3f;
						}
						case TOWER -> {
							r = 0.38f;
							g = 0.32f;
							b = 0.42f;
						}
						default -> {
							r = 0.27f;
							g = 0.38f;
							b = 0.24f;
						}
					}
					float road = terrain.roadMask(x, z);
					r = r + (0.75f - r) * road;
					g = g + (0.7f - g) * road;
					b = b + (0.6f - b) * road;
				}
				int k = (j * SIZE + i) * 4;
				px[k] = (byte) Math.min(255, (int) (r * shade * 255));
				px[k + 1] = (byte) Math.min(255, (int) (g * shade * 255));
				px[k + 2] = (byte) Math.min(255, (int) (b * shade * 255));
				px[k + 3] = (byte) 255;
			}
		}
		return px;
	}

	/** Returns the texture once ready (uploads on first call after generation). Render thread only. */
	public Texture texture() {
		if (texture == null && pending != null && pending.isDone()) {
			byte[] px = pending.join();
			ByteBuffer buf = MemoryUtil.memAlloc(px.length);
			buf.put(px).flip();
			texture = Texture.create2D("world-map", SIZE, SIZE, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf, true, false, true);
			MemoryUtil.memFree(buf);
			pending = null;
		}
		return texture;
	}

	public void dispose() {
		if (texture != null) texture.dispose();
		texture = null;
	}
}
