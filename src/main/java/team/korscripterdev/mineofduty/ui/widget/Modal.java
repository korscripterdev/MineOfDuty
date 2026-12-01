package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Anim;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

/**
 * Dialog shown in the overlay layer over a dimmed screen. Content is a column of widgets followed by a
 * row of buttons. Escape triggers the cancel action when one is set.
 */
public class Modal extends Widget {
	private final String title;
	private final Widget body;
	private final Widget buttons;
	private Runnable onCancel;
	private final Anim appear = new Anim(0, 14);
	public float dialogWidth = 520;

	public Modal(String title) {
		this.title = title;
		body = new Widget().layout(FlexLayout.column(10));
		buttons = new Widget().layout(FlexLayout.row(10).justify(FlexLayout.Justify.END));
		buttons.prefH = 44;
		add(body);
		add(buttons);
	}

	public Modal text(UiContext ctx, String message) {
		Label l = new Label(message).wrapping();
		l.color = ctx.theme().textSecondary;
		l.size = 15;
		l.lineSpacing = 1.15f;
		body.add(l);
		return this;
	}

	public Modal content(Widget w) {
		body.add(w);
		return this;
	}

	public Modal button(String label, Button.Style style, Runnable action) {
		buttons.add(new Button(label, action).style(style));
		return this;
	}

	public Modal onCancel(Runnable r) {
		onCancel = r;
		return this;
	}

	public void open(UiContext ctx) {
		appear.set(0);
		appear.target(1);
		ctx.openOverlay(this);
		java.util.List<Widget> f = new java.util.ArrayList<>();
		collectFocusable(f);
		if (!f.isEmpty()) ctx.setFocus(f.get(f.size() - 1));
	}

	public void close(UiContext ctx) {
		ctx.closeOverlay(this);
	}

	@Override
	public Widget hitTest(float px, float py) {
		Widget hit = super.hitTest(px, py);
		return hit != null ? hit : this;
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		return true;
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_PRESS && key == GLFW.GLFW_KEY_ESCAPE && onCancel != null) {
			ctx.playBack();
			onCancel.run();
			return true;
		}
		return false;
	}

	@Override
	public void doLayout(UiContext ctx) {
		UiRenderer r = ctx.renderer();
		setBounds(0, 0, r.width(), r.height());
		float dw = Math.min(dialogWidth, r.width() - 40);
		float inner = dw - 56;
		float bodyH = body.preferredHeight(ctx, inner);
		float dh = 28 + 40 + bodyH + 24 + buttons.prefH + 28;
		float dx = (r.width() - dw) / 2, dy = (r.height() - dh) / 2 + (1 - appear.get()) * 24;
		body.setBounds(dx + 28, dy + 28 + 40, inner, bodyH);
		buttons.setBounds(dx + 28, dy + dh - 28 - buttons.prefH, inner, buttons.prefH);
		body.doLayout(ctx);
		buttons.doLayout(ctx);
	}

	@Override
	public void update(UiContext ctx, float dt) {
		appear.update(dt, ctx.reduceMotion());
		super.update(ctx, dt);
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		float a = appear.get();
		r.rect(0, 0, r.width(), r.height(), Theme.withAlpha(t.scrim, a));
		float dx = body.x - 28, dy = body.y - 68, dw = body.w + 56, dh = buttons.y + buttons.h + 28 - dy;
		r.pushAlpha(a);
		r.shadow(dx, dy + 10, dw, dh, t.radiusLarge, 36, 0x99000000);
		r.roundRect(dx, dy, dw, dh, t.radiusLarge, t.panelSolid);
		r.border(dx, dy, dw, dh, t.radiusLarge, 1, t.panelBorder);
		r.text(title, dx + 28, dy + 26, FontWeight.BOLD, 22, t.textPrimary);
	}

	@Override
	protected void renderChildren(UiContext ctx, UiRenderer r) {
		super.renderChildren(ctx, r);
		r.popAlpha();
	}
}
