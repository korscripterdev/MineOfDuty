package team.korscripterdev.mineofduty.ui.core;

/**
 * Single-axis flex layout. Children take their preferred main size; leftover space is distributed by
 * {@link Widget#grow}. Cross-axis alignment is START, CENTER, END or STRETCH.
 */
public final class FlexLayout implements Layout {
	public enum Direction { ROW, COLUMN }

	public enum Align { START, CENTER, END, STRETCH }

	public enum Justify { START, CENTER, END, SPACE_BETWEEN }

	private final Direction dir;
	private final float gap;
	private Align align = Align.STRETCH;
	private Justify justify = Justify.START;

	public FlexLayout(Direction dir, float gap) {
		this.dir = dir;
		this.gap = gap;
	}

	public static FlexLayout row(float gap) {
		return new FlexLayout(Direction.ROW, gap);
	}

	public static FlexLayout column(float gap) {
		return new FlexLayout(Direction.COLUMN, gap);
	}

	public FlexLayout align(Align a) {
		align = a;
		return this;
	}

	public FlexLayout justify(Justify j) {
		justify = j;
		return this;
	}

	@Override
	public void apply(Widget c, UiContext ctx) {
		boolean row = dir == Direction.ROW;
		float cx = c.contentX(), cy = c.contentY(), cw = c.contentW(), ch = c.contentH();
		float mainAvail = row ? cw : ch;
		int n = 0;
		float used = 0, growSum = 0;
		float[] sizes = new float[c.children.size()];
		for (int i = 0; i < c.children.size(); i++) {
			Widget k = c.children.get(i);
			if (!k.visible) continue;
			if (k.anchored) continue;
			float crossSize = row ? ch - k.marginT - k.marginB : cw - k.marginL - k.marginR;
			float s = row ? k.preferredWidth(ctx) : k.preferredHeight(ctx, crossSize);
			s = Math.max(s, row ? k.minW : k.minH);
			sizes[i] = s;
			used += s + (row ? k.marginL + k.marginR : k.marginT + k.marginB);
			growSum += k.grow;
			n++;
		}
		used += gap * Math.max(0, n - 1);
		float extra = mainAvail - used;
		float offset = 0, spacing = gap;
		if (growSum <= 0 && extra > 0) {
			switch (justify) {
				case CENTER -> offset = extra / 2;
				case END -> offset = extra;
				case SPACE_BETWEEN -> spacing = n > 1 ? gap + extra / (n - 1) : gap;
				default -> {
				}
			}
		}
		float pos = (row ? cx : cy) + offset;
		for (int i = 0; i < c.children.size(); i++) {
			Widget k = c.children.get(i);
			if (!k.visible) continue;
			if (k.anchored) {
				AnchorLayout.place(c, k, ctx);
				continue;
			}
			float s = sizes[i];
			if (growSum > 0 && extra > 0) s += extra * (k.grow / growSum);
			if (row) {
				pos += k.marginL;
				float availCross = ch - k.marginT - k.marginB;
				float kh = align == Align.STRETCH ? availCross : Math.min(availCross, k.preferredHeight(ctx, s));
				float ky = switch (align) {
					case CENTER -> cy + k.marginT + (availCross - kh) / 2;
					case END -> cy + ch - k.marginB - kh;
					default -> cy + k.marginT;
				};
				k.setBounds(pos, ky, s, kh);
				pos += s + k.marginR + spacing;
			} else {
				pos += k.marginT;
				float availCross = cw - k.marginL - k.marginR;
				float kw = align == Align.STRETCH ? availCross : Math.min(availCross, k.preferredWidth(ctx));
				float kx = switch (align) {
					case CENTER -> cx + k.marginL + (availCross - kw) / 2;
					case END -> cx + cw - k.marginR - kw;
					default -> cx + k.marginL;
				};
				k.setBounds(kx, pos, kw, s);
				pos += s + k.marginB + spacing;
			}
		}
	}

	@Override
	public float measureWidth(Widget c, UiContext ctx) {
		float total = 0;
		int n = 0;
		for (Widget k : c.children) {
			if (!k.visible || k.anchored) continue;
			float s = k.preferredWidth(ctx) + k.marginL + k.marginR;
			if (dir == Direction.ROW) total += s;
			else total = Math.max(total, s);
			n++;
		}
		if (dir == Direction.ROW) total += gap * Math.max(0, n - 1);
		return total + c.padL + c.padR;
	}

	@Override
	public float measureHeight(Widget c, UiContext ctx, float width) {
		float inner = width - c.padL - c.padR;
		float total = 0;
		int n = 0;
		for (Widget k : c.children) {
			if (!k.visible || k.anchored) continue;
			float kw = dir == Direction.ROW ? k.preferredWidth(ctx) : inner - k.marginL - k.marginR;
			float s = k.preferredHeight(ctx, kw) + k.marginT + k.marginB;
			if (dir == Direction.COLUMN) total += s;
			else total = Math.max(total, s);
			n++;
		}
		if (dir == Direction.COLUMN) total += gap * Math.max(0, n - 1);
		return total + c.padT + c.padB;
	}
}
