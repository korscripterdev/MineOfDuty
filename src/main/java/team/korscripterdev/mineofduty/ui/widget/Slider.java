package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Labeled horizontal slider with keyboard control (arrows, Home/End) and value formatting. */
public class Slider extends Widget {
	private final Supplier<String> label;
	private final float min, max, step;
	private final Supplier<Float> getter;
	private final Consumer<Float> setter;
	private Function<Float, String> format = v -> String.format(java.util.Locale.ROOT, "%.0f%%", v * 100);
	private boolean dragging;

	public Slider(Supplier<String> label, float min, float max, float step, Supplier<Float> getter, Consumer<Float> setter) {
		this.label = label;
		this.min = min;
		this.max = max;
		this.step = step;
		this.getter = getter;
		this.setter = setter;
		this.focusable = true;
		this.prefH = 48;
	}

	public Slider format(Function<Float, String> f) {
		format = f;
		return this;
	}

	private float trackX() {
		return x + w * 0.45f;
	}

	private float trackW() {
		return w * 0.55f - 72;
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	private void setFromMouse(float mx) {
		float t = (mx - trackX()) / trackW();
		set(min + Math.max(0, Math.min(1, t)) * (max - min));
	}

	private void set(float v) {
		if (step > 0) v = Math.round((v - min) / step) * step + min;
		v = Math.max(min, Math.min(max, v));
		if (v != getter.get()) setter.accept(v);
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
		dragging = true;
		setFromMouse(mx);
		return true;
	}

	@Override
	public void onMouseDrag(UiContext ctx, float mx, float my) {
		if (dragging) setFromMouse(mx);
	}

	@Override
	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		dragging = false;
		return true;
	}

	@Override
	public boolean onScroll(UiContext ctx, float amount) {
		if (!hovered) return false;
		set(getter.get() + Math.signum(amount) * (step > 0 ? step : (max - min) / 50));
		return true;
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_RELEASE) return false;
		float s = step > 0 ? step : (max - min) / 50;
		if ((mods & GLFW.GLFW_MOD_SHIFT) != 0) s *= 5;
		switch (key) {
			case GLFW.GLFW_KEY_LEFT -> set(getter.get() - s);
			case GLFW.GLFW_KEY_RIGHT -> set(getter.get() + s);
			case GLFW.GLFW_KEY_HOME -> set(min);
			case GLFW.GLFW_KEY_END -> set(max);
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		if (hoverAnim.get() > 0.01f) r.roundRect(x, y, w, h, t.radiusSmall, Theme.withAlpha(0xFFFFFFFF, 0.04f * hoverAnim.get()));
		r.text(label.get(), x + 12, y + (h - r.lineHeight(15)) / 2, FontWeight.MEDIUM, 15, enabled ? t.textPrimary : t.textMuted);
		float v = getter.get();
		float k = (v - min) / (max - min);
		float tx = trackX(), tw = trackW(), ty = y + h / 2;
		r.roundRect(tx, ty - 3, tw, 6, 3, 0xFF323B38);
		r.roundRect(tx, ty - 3, tw * k, 6, 3, t.accent);
		float knobR = 8 + hoverAnim.get() * 2 + (dragging ? 1 : 0);
		r.shadow(tx + tw * k - knobR, ty - knobR + 2, knobR * 2, knobR * 2, knobR, 5, 0x66000000);
		r.circle(tx + tw * k, ty, knobR, 0xFFF8F6F0);
		r.text(format.apply(v), x + w - 12, y + (h - r.lineHeight(14)) / 2, FontWeight.SEMI_BOLD, 14, t.textSecondary, UiRenderer.Align.RIGHT);
	}
}
