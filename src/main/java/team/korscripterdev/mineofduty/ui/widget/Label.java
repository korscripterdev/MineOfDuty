package team.korscripterdev.mineofduty.ui.widget;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.function.Supplier;

/** Text label. Wraps when {@link #wrap} is set; text may be dynamic through a supplier. */
public class Label extends Widget {
	private Supplier<String> text;
	public FontWeight weight = FontWeight.REGULAR;
	public float size = 16f;
	public Integer color;
	public UiRenderer.Align align = UiRenderer.Align.LEFT;
	public boolean wrap;
	public float lineSpacing = 1f;

	public Label(String text) {
		this.text = () -> text;
	}

	public Label(Supplier<String> text) {
		this.text = text;
	}

	public Label style(FontWeight weight, float size) {
		this.weight = weight;
		this.size = size;
		return this;
	}

	public Label color(int argb) {
		this.color = argb;
		return this;
	}

	public Label align(UiRenderer.Align a) {
		this.align = a;
		return this;
	}

	public Label wrapping() {
		wrap = true;
		return this;
	}

	public void setText(String t) {
		text = () -> t;
	}

	public String text() {
		String s = text.get();
		return s == null ? "" : s;
	}

	@Override
	public float preferredWidth(UiContext ctx) {
		if (prefW >= 0) return prefW;
		if (wrap) return 0;
		return ctx.renderer().measure(text(), weight, size) + padL + padR;
	}

	@Override
	public float preferredHeight(UiContext ctx, float width) {
		if (prefH >= 0) return prefH;
		if (wrap && width > 0) return ctx.renderer().measureBox(text(), width - padL - padR, weight, size, lineSpacing) + padT + padB;
		return ctx.renderer().lineHeight(size) + padT + padB;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		int c = color != null ? color : ctx.theme().textPrimary;
		if (!enabled) c = ctx.theme().textMuted;
		if (wrap) {
			r.textBox(text(), contentX(), contentY(), contentW(), weight, size, c, align, lineSpacing);
		} else {
			float ty = contentY() + (contentH() - r.lineHeight(size)) / 2;
			float tx = switch (align) {
				case LEFT -> contentX();
				case CENTER -> contentX() + contentW() / 2;
				case RIGHT -> contentX() + contentW();
			};
			r.text(text(), tx, ty, weight, size, c, align);
		}
	}
}
