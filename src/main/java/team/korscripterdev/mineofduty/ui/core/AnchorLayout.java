package team.korscripterdev.mineofduty.ui.core;

/**
 * Anchor layout: each child is placed by anchor fractions of the parent content box plus offsets.
 * A child whose two horizontal anchors are equal uses its preferred width centered on the anchor point
 * (shifted by the offsets), which gives "pin to corner/center" behavior for responsive layouts.
 */
public final class AnchorLayout implements Layout {
	@Override
	public void apply(Widget container, UiContext ctx) {
		for (Widget c : container.children) {
			if (c.visible) place(container, c, ctx);
		}
	}

	static void place(Widget p, Widget c) {
		place(p, c, null);
	}

	static void place(Widget p, Widget c, UiContext ctx) {
		float px = p.contentX(), py = p.contentY(), pw = p.contentW(), ph = p.contentH();
		float x0, x1, y0, y1;
		if (c.anchorX0 == c.anchorX1) {
			float cw = c.prefW >= 0 ? c.prefW : (ctx != null ? c.preferredWidth(ctx) : c.w);
			float ax = px + pw * c.anchorX0;
			float pivot = c.anchorX0;
			x0 = ax - cw * pivot + c.offX0;
			x1 = x0 + cw;
		} else {
			x0 = px + pw * c.anchorX0 + c.offX0;
			x1 = px + pw * c.anchorX1 + c.offX1;
		}
		float width = x1 - x0;
		if (c.anchorY0 == c.anchorY1) {
			float ch = c.prefH >= 0 ? c.prefH : (ctx != null ? c.preferredHeight(ctx, width) : c.h);
			float ay = py + ph * c.anchorY0;
			float pivot = c.anchorY0;
			y0 = ay - ch * pivot + c.offY0;
			y1 = y0 + ch;
		} else {
			y0 = py + ph * c.anchorY0 + c.offY0;
			y1 = py + ph * c.anchorY1 + c.offY1;
		}
		c.setBounds(x0, y0, x1 - x0, y1 - y0);
	}

	@Override
	public float measureWidth(Widget container, UiContext ctx) {
		float m = 0;
		for (Widget c : container.children) if (c.visible) m = Math.max(m, c.preferredWidth(ctx));
		return m + container.padL + container.padR;
	}

	@Override
	public float measureHeight(Widget container, UiContext ctx, float width) {
		float m = 0;
		for (Widget c : container.children) if (c.visible) m = Math.max(m, c.preferredHeight(ctx, width));
		return m + container.padT + container.padB;
	}
}
