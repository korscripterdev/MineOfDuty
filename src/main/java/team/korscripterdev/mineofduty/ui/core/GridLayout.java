package team.korscripterdev.mineofduty.ui.core;

/**
 * Uniform grid. With {@code cellWidth > 0} the column count adapts to the available width (responsive
 * inventories, save lists); otherwise a fixed column count divides the width.
 */
public final class GridLayout implements Layout {
	private final int fixedColumns;
	private final float cellWidth;
	private final float cellHeight;
	private final float gap;

	private GridLayout(int columns, float cellWidth, float cellHeight, float gap) {
		this.fixedColumns = columns;
		this.cellWidth = cellWidth;
		this.cellHeight = cellHeight;
		this.gap = gap;
	}

	public static GridLayout columns(int columns, float cellHeight, float gap) {
		return new GridLayout(columns, 0, cellHeight, gap);
	}

	public static GridLayout adaptive(float cellWidth, float cellHeight, float gap) {
		return new GridLayout(0, cellWidth, cellHeight, gap);
	}

	public int columnsFor(float width) {
		if (fixedColumns > 0) return fixedColumns;
		return Math.max(1, (int) ((width + gap) / (cellWidth + gap)));
	}

	@Override
	public void apply(Widget c, UiContext ctx) {
		float cw = c.contentW();
		int cols = columnsFor(cw);
		float colW = (cw - gap * (cols - 1)) / cols;
		int i = 0;
		for (Widget k : c.children) {
			if (!k.visible) continue;
			int col = i % cols, row = i / cols;
			k.setBounds(c.contentX() + col * (colW + gap), c.contentY() + row * (cellHeight + gap), colW, cellHeight);
			i++;
		}
	}

	@Override
	public float measureWidth(Widget c, UiContext ctx) {
		int cols = fixedColumns > 0 ? fixedColumns : 4;
		float w = fixedColumns > 0 ? 0 : cols * cellWidth + gap * (cols - 1);
		return w + c.padL + c.padR;
	}

	@Override
	public float measureHeight(Widget c, UiContext ctx, float width) {
		int n = 0;
		for (Widget k : c.children) if (k.visible) n++;
		int cols = columnsFor(width - c.padL - c.padR);
		int rows = (n + cols - 1) / cols;
		return rows * cellHeight + Math.max(0, rows - 1) * gap + c.padT + c.padB;
	}
}
