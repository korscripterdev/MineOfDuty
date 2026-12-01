package team.korscripterdev.mineofduty.font;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.Texture;
import team.korscripterdev.mineofduty.platform.Platform;
import team.korscripterdev.mineofduty.util.Resources;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pretendard text engine: loads every bundled weight, rasterizes signed-distance-field glyphs on a
 * worker thread and packs them into a single-channel atlas on the render thread. Glyphs missing from
 * Pretendard are taken from operating-system fallback fonts when available.
 */
public final class FontSystem implements AutoCloseable {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Font");
	public static final float BASE_SIZE = 48f;
	public static final int SDF_PADDING = 6;

	private final Map<FontWeight, FontFace> faces = new EnumMap<>(FontWeight.class);
	private final List<FontFace> fallbacks = new ArrayList<>();
	private final Map<Long, Glyph> glyphs = new HashMap<>();
	private final ConcurrentLinkedQueue<Raster> finished = new ConcurrentLinkedQueue<>();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "MineOfDuty-GlyphRaster");
		t.setDaemon(true);
		t.setPriority(Thread.NORM_PRIORITY - 1);
		return t;
	});
	private Texture atlas;
	private AtlasPacker packer;
	private int atlasSize;
	private int generation;
	private int pending;
	private int atlasResets;

	private record Raster(Glyph glyph, byte[] pixels, int w, int h, float xoff, float yoff, int generation) {
	}

	/** Loads font files. Safe to call off the render thread. */
	public void loadFaces() throws IOException {
		for (FontWeight w : FontWeight.values()) {
			ByteBuffer buf = Resources.readNative(w.resourcePath());
			faces.put(w, new FontFace("Pretendard " + w.fileSuffix, buf, 0));
		}
		for (Path p : fallbackCandidates()) {
			if (fallbacks.size() >= 2) break;
			try {
				if (!Files.isRegularFile(p) || Files.size(p) > 64L * 1024 * 1024) continue;
				byte[] bytes = Files.readAllBytes(p);
				ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
				buf.put(bytes).flip();
				fallbacks.add(new FontFace(p.getFileName().toString(), buf, 0));
				LOG.info("Fallback font: {}", p);
			} catch (IOException | IllegalArgumentException e) {
				LOG.debug("Skipping fallback font {}: {}", p, e.getMessage());
			}
		}
	}

	/** Operating-system fonts covering scripts Pretendard lacks (CJK ideographs, symbols). */
	static List<Path> fallbackCandidates() {
		List<String> c = switch (Platform.os()) {
			case WINDOWS -> List.of("C:/Windows/Fonts/malgun.ttf", "C:/Windows/Fonts/msyh.ttc", "C:/Windows/Fonts/seguisym.ttf", "C:/Windows/Fonts/arial.ttf");
			case MACOS -> List.of("/System/Library/Fonts/AppleSDGothicNeo.ttc", "/System/Library/Fonts/Supplemental/Arial Unicode.ttf", "/Library/Fonts/Arial Unicode.ttf");
			case LINUX -> List.of("/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc", "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
					"/usr/share/fonts/noto-cjk/NotoSansCJK-Regular.ttc", "/usr/share/fonts/truetype/nanum/NanumGothic.ttf",
					"/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "/usr/share/fonts/TTF/DejaVuSans.ttf");
			default -> List.of();
		};
		List<Path> out = new ArrayList<>();
		for (String s : c) out.add(Path.of(s));
		return out;
	}

	/** Creates the atlas texture. Render thread only. */
	public void initGpu(int maxTextureSize) {
		atlasSize = Math.min(4096, Math.max(1024, maxTextureSize));
		ByteBuffer zero = MemoryUtil.memCalloc(atlasSize * atlasSize);
		try {
			atlas = Texture.create2D("glyph-atlas", atlasSize, atlasSize, GL30.GL_R8, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, zero, true, false, false);
		} finally {
			MemoryUtil.memFree(zero);
		}
		packer = new AtlasPacker(atlasSize, atlasSize, 2);
	}

	public FontFace face(FontWeight w) {
		return faces.get(w);
	}

	public boolean isLoaded() {
		return faces.size() == FontWeight.values().length;
	}

	/** Looks up (and requests rasterization of) a glyph. The returned glyph may not be {@link Glyph#ready()} yet. */
	public Glyph glyph(FontWeight weight, int codepoint) {
		long key = ((long) weight.ordinal() << 32) | (codepoint & 0xFFFFFFFFL);
		Glyph g = glyphs.get(key);
		if (g == null) {
			FontFace primary = faces.get(weight);
			FontFace face = primary;
			int index = primary.glyphIndex(codepoint);
			if (index == 0) {
				for (FontFace fb : fallbacks) {
					int fi = fb.glyphIndex(codepoint);
					if (fi != 0) {
						face = fb;
						index = fi;
						break;
					}
				}
			}
			g = new Glyph(codepoint, face, index, face.advance(index));
			glyphs.put(key, g);
			request(g);
		} else if (!g.ready && g.generation != generation) {
			request(g);
		}
		return g;
	}

	private void request(Glyph g) {
		g.generation = generation;
		if (Character.isWhitespace(g.codepoint) || Character.isISOControl(g.codepoint)) {
			g.empty = true;
			g.ready = true;
			return;
		}
		final int gen = generation;
		pending++;
		worker.execute(() -> rasterize(g, gen));
	}

	private void rasterize(Glyph g, int gen) {
		FontFace f = g.face;
		try {
			byte[] coverage;
			int bw, bh, x0, y0;
			synchronized (f) {
				// rasterize at 2x with padding, then build the distance field and downsample
				float scale = STBTruetype.stbtt_ScaleForMappingEmToPixels(f.info(), BASE_SIZE * 2f);
				int[] ix0 = new int[1], iy0 = new int[1], ix1 = new int[1], iy1 = new int[1];
				STBTruetype.stbtt_GetGlyphBitmapBox(f.info(), g.glyphIndex, scale, scale, ix0, iy0, ix1, iy1);
				int gw = ix1[0] - ix0[0], gh = iy1[0] - iy0[0];
				if (gw <= 0 || gh <= 0 || gw > 1024 || gh > 1024) {
					finished.add(new Raster(g, null, 0, 0, 0, 0, gen));
					return;
				}
				int pad = SDF_PADDING * 2;
				bw = gw + pad * 2;
				bh = gh + pad * 2;
				bw += bw & 1;
				bh += bh & 1;
				ByteBuffer buf = MemoryUtil.memCalloc(bw * bh);
				try {
					ByteBuffer target = MemoryUtil.memSlice(buf, pad * bw + pad, buf.capacity() - (pad * bw + pad));
					STBTruetype.stbtt_MakeGlyphBitmap(f.info(), target, gw, gh, bw, scale, scale, g.glyphIndex);
					coverage = new byte[bw * bh];
					buf.get(0, coverage);
				} finally {
					MemoryUtil.memFree(buf);
				}
				x0 = ix0[0] - pad;
				y0 = iy0[0] - pad;
			}
			byte[] sdf2 = SdfGenerator.generate(coverage, bw, bh, SDF_PADDING * 2f);
			byte[] sdf = SdfGenerator.downsample2x(sdf2, bw, bh);
			finished.add(new Raster(g, sdf, bw / 2, bh / 2, x0 / 2f, y0 / 2f, gen));
		} catch (RuntimeException e) {
			LOG.warn("Glyph U+{} could not be rasterized: {}", Integer.toHexString(g.codepoint), e.toString());
			finished.add(new Raster(g, null, 0, 0, 0, 0, gen));
		}
	}

	/** Uploads finished glyphs into the atlas. Call once per frame on the render thread. */
	public void processUploads(int budget) {
		Raster r;
		int n = 0;
		while (n < budget && (r = finished.poll()) != null) {
			pending--;
			if (r.generation != generation) continue;
			Glyph g = r.glyph;
			if (r.pixels == null || r.w == 0 || r.h == 0) {
				g.empty = true;
				g.ready = true;
				continue;
			}
			int[] pos = packer.pack(r.w, r.h);
			if (pos == null) {
				resetAtlas();
				return;
			}
			ByteBuffer buf = MemoryUtil.memAlloc(r.pixels.length);
			try {
				buf.put(r.pixels).flip();
				GL.bindTexture(0, GL11.GL_TEXTURE_2D, atlas.id());
				GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
				GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, pos[0], pos[1], r.w, r.h, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, buf);
				GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
			} finally {
				MemoryUtil.memFree(buf);
			}
			g.x0 = r.xoff;
			g.y0 = r.yoff;
			g.w = r.w;
			g.h = r.h;
			g.u0 = pos[0] / (float) atlasSize;
			g.v0 = pos[1] / (float) atlasSize;
			g.u1 = (pos[0] + r.w) / (float) atlasSize;
			g.v1 = (pos[1] + r.h) / (float) atlasSize;
			g.empty = false;
			g.ready = true;
			n++;
		}
	}

	/** Atlas full: start over. Glyphs are re-requested lazily the next time they are drawn. */
	private void resetAtlas() {
		generation++;
		atlasResets++;
		packer.reset();
		for (Glyph g : glyphs.values()) if (!g.empty) g.ready = false;
		LOG.info("Glyph atlas full; recycled (reset #{})", atlasResets);
	}

	public void prewarm(FontWeight weight, CharSequence text) {
		for (int i = 0; i < text.length(); ) {
			int cp = Character.codePointAt(text, i);
			glyph(weight, cp);
			i += Character.charCount(cp);
		}
	}

	public Texture atlas() {
		return atlas;
	}

	public int pendingGlyphs() {
		return pending;
	}

	public int cachedGlyphs() {
		return glyphs.size();
	}

	public float atlasFill() {
		return packer == null ? 0 : packer.fillRatio();
	}

	public int fallbackCount() {
		return fallbacks.size();
	}

	/** Width of {@code text} at {@code size} px, including kerning. */
	public float measure(CharSequence text, FontWeight weight, float size) {
		FontFace face = faces.get(weight);
		float w = 0, maxW = 0;
		int prev = 0;
		for (int i = 0; i < text.length(); ) {
			int cp = Character.codePointAt(text, i);
			i += Character.charCount(cp);
			if (cp == '\n') {
				maxW = Math.max(maxW, w);
				w = 0;
				prev = 0;
				continue;
			}
			Glyph g = glyph(weight, cp);
			if (prev != 0 && g.face == face) w += face.kern(prev, g.glyphIndex) * size;
			w += g.advance * size;
			prev = g.face == face ? g.glyphIndex : 0;
		}
		return Math.max(maxW, w);
	}

	public float lineHeight(float size) {
		return size * 1.42f;
	}

	/** Distance from the top of a line box to the baseline. */
	public float baseline(FontWeight weight, float size) {
		FontFace f = faces.get(weight);
		float content = (f.ascent - f.descent) * size;
		return (lineHeight(size) - content) * 0.5f + f.ascent * size;
	}

	@Override
	public void close() {
		worker.shutdownNow();
		for (FontFace f : faces.values()) f.close();
		for (FontFace f : fallbacks) f.close();
		faces.clear();
		fallbacks.clear();
		if (atlas != null) atlas.dispose();
	}
}
