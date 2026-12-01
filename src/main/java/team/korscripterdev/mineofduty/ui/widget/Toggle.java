package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Anim;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Labeled on/off switch (the UI's checkbox). */
public class Toggle extends Widget {
	private final Supplier<String> label;
	private final Supplier<Boolean> getter;
	private final Consumer<Boolean> setter;
	private final Anim knob = new Anim(0, 20);

	public Toggle(Supplier<String> label, Supplier<Boolean> getter, Consumer<Boolean> setter) {
		this.label = label;
		this.getter = getter;
		this.setter = setter;
		this.focusable = true;
		this.prefH = 40;
		knob.set(getter.get() ? 1 : 0);
	}

	public boolean value() {
		return getter.get();
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		return button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
	}

	@Override
	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		if (contains(mx, my)) activate(ctx);
		return true;
	}

	@Override
	public void activate(UiContext ctx) {
		ctx.playClick();
		setter.accept(!getter.get());
	}

	@Override
	public void update(UiContext ctx, float dt) {
		super.update(ctx, dt);
		knob.target(getter.get() ? 1 : 0);
		knob.update(dt, ctx.reduceMotion());
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		if (hoverAnim.get() > 0.01f) r.roundRect(x, y, w, h, t.radiusSmall, Theme.withAlpha(0xFFFFFFFF, 0.04f * hoverAnim.get()));
		r.text(label.get(), x + 12, y + (h - r.lineHeight(15)) / 2, FontWeight.MEDIUM, 15, enabled ? t.textPrimary : t.textMuted);
		float sw = 44, sh = 24;
		float sx = x + w - sw - 12, sy = y + (h - sh) / 2;
		float k = knob.get();
		r.roundRect(sx, sy, sw, sh, sh / 2, Theme.lerpColor(0xFF39423F, t.accent, k));
		float kx = sx + 3 + k * (sw - sh);
		r.shadow(kx, sy + 3, sh - 6, sh - 6, (sh - 6) / 2, 4, 0x55000000);
		r.circle(kx + (sh - 6) / 2, sy + sh / 2, (sh - 6) / 2, 0xFFF8F6F0);
	}
}
