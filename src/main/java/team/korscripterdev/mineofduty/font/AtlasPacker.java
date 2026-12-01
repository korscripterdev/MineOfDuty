package team.korscripterdev.mineofduty.font;

/** Shelf rectangle packer used by the glyph atlas. */
public final class AtlasPacker {
	private final int width, height, padding;
	private int shelfX, shelfY, shelfH;

	public AtlasPacker(int width, int height, int padding) {
		this.width = width;
		this.height = height;
		this.padding = padding;
	}

	/** Returns {x, y} or null when the atlas is full. */
	public int[] pack(int w, int h) {
		if (w + padding > width) return null;
		if (shelfX + w + padding > width) {
			shelfY += shelfH + padding;
			shelfX = 0;
			shelfH = 0;
		}
		if (shelfY + h + padding > height) return null;
		int[] r = {shelfX + padding, shelfY + padding};
		shelfX += w + padding;
		shelfH = Math.max(shelfH, h);
		return r;
	}

	public void reset() {
		shelfX = shelfY = shelfH = 0;
	}

	public float fillRatio() {
		return Math.min(1f, (shelfY + shelfH) / (float) height);
	}
}
