package team.korscripterdev.mineofduty.engine.texture;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL21;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.engine.gl.GpuCaps;
import team.korscripterdev.mineofduty.engine.gl.Texture;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;

/**
 * The material texture arrays (albedo + detail). Layers are generated on a worker thread during loading
 * and uploaded on the render thread. Lower texture quality settings generate smaller layers, and the
 * anisotropic filtering level follows the graphics settings.
 */
public final class TextureSet {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Textures");
	private Texture albedo, detail;
	private CompletableFuture<ProceduralTextures.LayerData[]> pending;
	private int size;

	/** Starts CPU generation in the background. */
	public void beginGenerate(int size, long seed) {
		this.size = size;
		pending = CompletableFuture.supplyAsync(() -> {
			long t0 = System.nanoTime();
			ProceduralTextures gen = new ProceduralTextures(size, seed);
			TextureLayer[] layers = TextureLayer.values();
			ProceduralTextures.LayerData[] out = new ProceduralTextures.LayerData[layers.length];
			for (int i = 0; i < layers.length; i++) out[i] = gen.generate(layers[i]);
			LOG.info("Generated {} texture layers at {}px in {} ms", layers.length, size, (System.nanoTime() - t0) / 1_000_000);
			return out;
		});
	}

	public boolean isGenerated() {
		return pending != null && pending.isDone();
	}

	/** Uploads generated layers. Render thread only. */
	public void upload(GpuCaps caps, float anisotropy) {
		ProceduralTextures.LayerData[] data = pending.join();
		int layers = data.length;
		int bytesPerLayer = size * size * 4;
		ByteBuffer a = MemoryUtil.memAlloc(bytesPerLayer * layers);
		ByteBuffer d = MemoryUtil.memAlloc(bytesPerLayer * layers);
		try {
			for (ProceduralTextures.LayerData l : data) {
				a.put(l.albedo());
				d.put(l.detail());
			}
			a.flip();
			d.flip();
			if (albedo != null) albedo.dispose();
			if (detail != null) detail.dispose();
			albedo = Texture.create2DArray("albedo-array", size, size, layers, a, GL21.GL_SRGB8_ALPHA8, true);
			detail = Texture.create2DArray("detail-array", size, size, layers, d, GL11.GL_RGBA8, true);
			albedo.setAnisotropy(caps, anisotropy);
			detail.setAnisotropy(caps, anisotropy);
		} finally {
			MemoryUtil.memFree(a);
			MemoryUtil.memFree(d);
		}
		pending = null;
	}

	public void bind(int albedoUnit, int detailUnit) {
		albedo.bind(albedoUnit);
		detail.bind(detailUnit);
	}

	public boolean ready() {
		return albedo != null;
	}

	public int size() {
		return size;
	}

	public void dispose() {
		if (albedo != null) albedo.dispose();
		if (detail != null) detail.dispose();
		albedo = detail = null;
	}
}
