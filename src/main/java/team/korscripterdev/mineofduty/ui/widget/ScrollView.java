package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.ui.core.Anim;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

/**
 * Vertical scrolling container with clipping, smooth wheel scrolling and a draggable scrollbar. Its single
 * content child is laid out at full width and its preferred height. Focused descendants are scrolled
 * into view for keyboard navigation.
 */
public class ScrollView extends Widget {
	private final Widget content;
	private final Anim scroll = new Anim(0, 22);
	private float contentHeight;
	private boolean draggingBar;
	private float dragOffset;

	public ScrollView(Widget content) {
		this.content = content;
		add(content);
	}

	public Widget content() {
		return content;
	}

	public float maxScroll() {
		return Math.max(0, contentHeight - h);
	}

	public void scrollTo(float v) {
		scroll.target(Math.max(0, Math.min(maxScroll(), v)));
	}

	public void scrollToEnd() {
		scroll.set(maxScroll());
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	@Override
	public void doLayout(UiContext ctx) {
		float cw = w - 14;
		contentHeight = content.preferredHeight(ctx, cw);
		float s = scroll.get();
		content.setBounds(x, y - s, cw, Math.max(contentHeight, h));
		content.doLayout(ctx);
	}

	@Override
	public Widget hitTest(float px, float py) {
		if (!visible || !contains(px, py)) return null;
		if (maxScroll() > 0 && px > x + w - 14) return this;
		Widget hit = content.hitTest(px, py);
		return hit != null ? hit : this;
	}

	@Override
	public boolean onScroll(UiContext ctx, float amount) {
		if (maxScroll() <= 0) return false;
		scrollTo(scroll.target() - amount * 60);
		return true;
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || maxScroll() <= 0 || mx < x + w - 14) return false;
		float[] bar = bar();
		if (my >= bar[0] && my <= bar[0] + bar[1]) dragOffset = my - bar[0];
		else dragOffset = bar[1] / 2;
		draggingBar = true;
		onMouseDrag(ctx, mx, my);
		return true;
	}

	@Override
	public void onMouseDrag(UiContext ctx, float mx, float my) {
		if (!draggingBar) return;
		float[] bar = bar();
		float t = (my - dragOffset - y) / Math.max(1, h - bar[1]);
		scroll.set(Math.max(0, Math.min(maxScroll(), t * maxScroll())));
	}

	@Override
	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		draggingBar = false;
		return true;
	}

	private float[] bar() {
		float ratio = h / Math.max(h, contentHeight);
		float bh = Math.max(30, h * ratio);
		float by = y + (h - bh) * (scroll.get() / Math.max(1, maxScroll()));
		return new float[] {by, bh};
	}

	@Override
	public void update(UiContext ctx, float dt) {
		Widget f = ctx.focused();
		if (f != null && ctx.keyboardNavigation() && isDescendant(f)) {
			if (f.y < y) scrollTo(scroll.target() - (y - f.y) - 8);
			else if (f.y + f.h > y + h) scrollTo(scroll.target() + (f.y + f.h - (y + h)) + 8);
		}
		scroll.target(Math.max(0, Math.min(maxScroll(), scroll.target())));
		scroll.update(dt, ctx.reduceMotion());
		super.update(ctx, dt);
	}

	private boolean isDescendant(Widget w) {
		for (Widget p = w; p != null; p = p.parent()) if (p == this) return true;
		return false;
	}

	@Override
	public void render(UiContext ctx, UiRenderer r) {
		r.pushClip(x, y, w, h);
		content.render(ctx, r);
		r.popClip();
		if (maxScroll() > 0) {
			float[] bar = bar();
			Theme t = ctx.theme();
			r.roundRect(x + w - 8, y, 4, h, 2, 0x18FFFFFF);
			r.roundRect(x + w - 9, bar[0], 6, bar[1], 3, Theme.withAlpha(t.textSecondary, draggingBar ? 0.8f : 0.45f + hoverAnim.get() * 0.2f));
		}
	}
}
