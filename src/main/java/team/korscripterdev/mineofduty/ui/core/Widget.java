package team.korscripterdev.mineofduty.ui.core;

import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base of the retained UI tree. Bounds are in logical UI units relative to the screen. A widget's
 * parent layout assigns its bounds; {@link #preferredWidth}/{@link #preferredHeight} feed that layout.
 */
public class Widget {
	public float x, y, w, h;
	protected Widget parent;
	protected final List<Widget> children = new ArrayList<>();
	protected Layout layout;

	// layout parameters
	public float prefW = -1, prefH = -1;
	public float minW, minH;
	public float grow;
	public float marginL, marginT, marginR, marginB;
	public float padL, padT, padR, padB;
	/** Anchor layout: fractions of the parent's content box plus pixel offsets. */
	public float anchorX0, anchorY0, anchorX1, anchorY1;
	public float offX0, offY0, offX1, offY1;
	public boolean anchored;

	public boolean visible = true;
	public boolean enabled = true;
	public boolean focusable;
	public String tooltip;
	public String id;

	protected final Anim hoverAnim = new Anim(0, 18);
	protected final Anim pressAnim = new Anim(0, 24);
	protected final Anim focusAnim = new Anim(0, 16);
	protected boolean hovered;

	public Widget add(Widget c) {
		c.parent = this;
		children.add(c);
		return this;
	}

	public <T extends Widget> T addChild(T c) {
		add(c);
		return c;
	}

	public void remove(Widget c) {
		children.remove(c);
		c.parent = null;
	}

	public void clearChildren() {
		for (Widget c : children) c.parent = null;
		children.clear();
	}

	public List<Widget> children() {
		return Collections.unmodifiableList(children);
	}

	public Widget parent() {
		return parent;
	}

	public Widget layout(Layout l) {
		this.layout = l;
		return this;
	}

	public Widget size(float pw, float ph) {
		prefW = pw;
		prefH = ph;
		return this;
	}

	public Widget padding(float all) {
		padL = padT = padR = padB = all;
		return this;
	}

	public Widget padding(float horizontal, float vertical) {
		padL = padR = horizontal;
		padT = padB = vertical;
		return this;
	}

	public Widget margin(float all) {
		marginL = marginT = marginR = marginB = all;
		return this;
	}

	public Widget grow(float g) {
		grow = g;
		return this;
	}

	/** Places this widget inside its parent by anchors (0..1) and offsets in logical units. */
	public Widget anchor(float ax0, float ay0, float ax1, float ay1, float ox0, float oy0, float ox1, float oy1) {
		anchored = true;
		anchorX0 = ax0;
		anchorY0 = ay0;
		anchorX1 = ax1;
		anchorY1 = ay1;
		offX0 = ox0;
		offY0 = oy0;
		offX1 = ox1;
		offY1 = oy1;
		return this;
	}

	/** Fill the parent with optional inset. */
	public Widget fill(float inset) {
		return anchor(0, 0, 1, 1, inset, inset, -inset, -inset);
	}

	public Widget tooltip(String t) {
		tooltip = t;
		return this;
	}

	public float preferredWidth(UiContext ctx) {
		if (prefW >= 0) return prefW;
		if (layout != null) return layout.measureWidth(this, ctx);
		return minW;
	}

	public float preferredHeight(UiContext ctx, float width) {
		if (prefH >= 0) return prefH;
		if (layout != null) return layout.measureHeight(this, ctx, width);
		return minH;
	}

	public void setBounds(float nx, float ny, float nw, float nh) {
		x = nx;
		y = ny;
		w = Math.max(0, nw);
		h = Math.max(0, nh);
	}

	/** Lays out children (recursively). */
	public void doLayout(UiContext ctx) {
		if (layout != null) layout.apply(this, ctx);
		else {
			for (Widget c : children) {
				if (c.anchored) AnchorLayout.place(this, c, ctx);
			}
		}
		for (Widget c : children) if (c.visible) c.doLayout(ctx);
	}

	public boolean contains(float px, float py) {
		return px >= x && py >= y && px < x + w && py < y + h;
	}

	/** Deepest visible widget under the point, honoring clipping containers. */
	public Widget hitTest(float px, float py) {
		if (!visible || !contains(px, py)) return null;
		for (int i = children.size() - 1; i >= 0; i--) {
			Widget hit = children.get(i).hitTest(px, py);
			if (hit != null) return hit;
		}
		return acceptsPointer() ? this : null;
	}

	/** Whether this widget itself (not just its children) receives pointer events. */
	protected boolean acceptsPointer() {
		return false;
	}

	public void update(UiContext ctx, float dt) {
		hovered = ctx.hovered() == this && enabled;
		hoverAnim.target(hovered ? 1 : 0);
		pressAnim.target(ctx.pressed() == this ? 1 : 0);
		focusAnim.target(ctx.focused() == this && ctx.keyboardNavigation() ? 1 : 0);
		boolean rm = ctx.reduceMotion();
		hoverAnim.update(dt, rm);
		pressAnim.update(dt, rm);
		focusAnim.update(dt, rm);
		for (int i = 0; i < children.size(); i++) {
			Widget c = children.get(i);
			if (c.visible) c.update(ctx, dt);
		}
	}

	public void render(UiContext ctx, UiRenderer r) {
		renderSelf(ctx, r);
		renderChildren(ctx, r);
		if (focusAnim.get() > 0.01f) {
			r.border(x - 3, y - 3, w + 6, h + 6, ctx.theme().radius + 3, 2f, Theme.withAlpha(ctx.theme().focusRing, focusAnim.get()));
		}
	}

	protected void renderSelf(UiContext ctx, UiRenderer r) {
	}

	protected void renderChildren(UiContext ctx, UiRenderer r) {
		for (Widget c : children) {
			if (c.visible && !r.isClipped(c.x, c.y, c.w, c.h)) c.render(ctx, r);
		}
	}

	// ---------------------------------------------------------------- events (return true to consume)

	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		return false;
	}

	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		return false;
	}

	/** Called on the widget that received the mouse-down while dragging. */
	public void onMouseDrag(UiContext ctx, float mx, float my) {
	}

	public boolean onScroll(UiContext ctx, float amount) {
		return false;
	}

	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		return false;
	}

	public boolean onChar(UiContext ctx, int codepoint) {
		return false;
	}

	public void onFocusChanged(UiContext ctx, boolean focused) {
	}

	/** Keyboard activation (Enter/Space while focused). */
	public void activate(UiContext ctx) {
	}

	// ---------------------------------------------------------------- drag & drop

	public boolean acceptsDrop(Object payload) {
		return false;
	}

	public void onDrop(UiContext ctx, Object payload) {
	}

	public void collectFocusable(List<Widget> out) {
		if (!visible || !enabled) return;
		if (focusable) out.add(this);
		for (Widget c : children) c.collectFocusable(out);
	}

	public float contentX() {
		return x + padL;
	}

	public float contentY() {
		return y + padT;
	}

	public float contentW() {
		return Math.max(0, w - padL - padR);
	}

	public float contentH() {
		return Math.max(0, h - padT - padB);
	}
}
