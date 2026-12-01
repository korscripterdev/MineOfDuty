package team.korscripterdev.mineofduty.font;

/**
 * A rasterized SDF glyph in the atlas. Offsets and sizes are in "base pixels" (the SDF bake size) and
 * are scaled by {@code fontSize / FontSystem.BASE_SIZE} at draw time.
 */
public final class Glyph {
	public final int codepoint;
	public final FontFace face;
	public final int glyphIndex;
	public final float advance;
	public float x0, y0, w, h;
	public float u0, v0, u1, v1;
	public boolean empty;
	volatile boolean ready;
	int generation;

	Glyph(int codepoint, FontFace face, int glyphIndex, float advance) {
		this.codepoint = codepoint;
		this.face = face;
		this.glyphIndex = glyphIndex;
		this.advance = advance;
	}

	public boolean ready() {
		return ready;
	}
}
