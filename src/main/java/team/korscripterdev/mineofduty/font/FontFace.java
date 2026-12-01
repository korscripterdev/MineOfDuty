package team.korscripterdev.mineofduty.font;

import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/** One loaded TrueType face. The font data buffer must outlive the {@link STBTTFontinfo}. */
public final class FontFace implements AutoCloseable {
	public final String name;
	private ByteBuffer data;
	private final STBTTFontinfo info;
	/** Font units → pixels for a 1px em. */
	private final float unitScale;
	public final float ascent, descent, lineGap;

	public FontFace(String name, ByteBuffer nativeData, int fontIndex) {
		this.name = name;
		this.data = nativeData;
		this.info = STBTTFontinfo.malloc();
		int offset = STBTruetype.stbtt_GetFontOffsetForIndex(nativeData, fontIndex);
		if (offset < 0 || !STBTruetype.stbtt_InitFont(info, nativeData, offset)) {
			info.free();
			MemoryUtil.memFree(nativeData);
			throw new IllegalArgumentException("Not a usable TrueType font: " + name);
		}
		unitScale = STBTruetype.stbtt_ScaleForMappingEmToPixels(info, 1f);
		int[] a = new int[1], d = new int[1], g = new int[1];
		STBTruetype.stbtt_GetFontVMetrics(info, a, d, g);
		ascent = a[0] * unitScale;
		descent = d[0] * unitScale;
		lineGap = g[0] * unitScale;
	}

	public STBTTFontinfo info() {
		return info;
	}

	public int glyphIndex(int codepoint) {
		return STBTruetype.stbtt_FindGlyphIndex(info, codepoint);
	}

	/** Advance width for a 1px em. */
	public float advance(int glyph) {
		int[] adv = new int[1], lsb = new int[1];
		STBTruetype.stbtt_GetGlyphHMetrics(info, glyph, adv, lsb);
		return adv[0] * unitScale;
	}

	/** Kerning between two glyphs for a 1px em (GPOS pair adjustments and legacy kern table). */
	public float kern(int g1, int g2) {
		if (g1 == 0 || g2 == 0) return 0f;
		return STBTruetype.stbtt_GetGlyphKernAdvance(info, g1, g2) * unitScale;
	}

	public float unitScale() {
		return unitScale;
	}

	@Override
	public void close() {
		info.free();
		if (data != null) {
			MemoryUtil.memFree(data);
			data = null;
		}
	}
}
