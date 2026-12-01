package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Horizontal set of mutually exclusive options (radio buttons rendered as a segmented control). */
public class RadioGroup<T> extends Widget {
	private final Supplier<String> label;
	private final List<T> options;
	private final java.util.function.Function<T, String> display;
	private final Supplier<T> getter;
	private final Consumer<T> setter;

	public RadioGroup(Supplier<String> label, List<T> options, java.util.function.Function<T, String> display, Supplier<T> getter, Consumer<T> setter) {
		this.label = label;
		this.options = options;
		this.display = display;
		this.getter = getter;
		this.setter = setter;
		focusable = true;
		prefH = 48;
	}

	private float segX() {
		return x + w * 0.45f;
	}

	private float segW() {
		return (w * 0.55f - 12) / options.size();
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
	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		int i = (int) ((mx - segX()) / segW());
		if (mx >= segX() && i >= 0 && i < options.size()) {
			ctx.playClick();
			setter.accept(options.get(i));
		}
		return true;
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_RELEASE) return false;
		int i = options.indexOf(getter.get());
		if (key == GLFW.GLFW_KEY_LEFT) {
			setter.accept(options.get(Math.floorMod(i - 1, options.size())));
			return true;
		}
		if (key == GLFW.GLFW_KEY_RIGHT) {
			setter.accept(options.get(Math.floorMod(i + 1, options.size())));
			return true;
		}
		return false;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		if (hoverAnim.get() > 0.01f) r.roundRect(x, y, w, h, t.radiusSmall, Theme.withAlpha(0xFFFFFFFF, 0.04f * hoverAnim.get()));
		r.text(label.get(), x + 12, y + (h - r.lineHeight(15)) / 2, FontWeight.MEDIUM, 15, t.textPrimary);
		float sx = segX(), sw = segW(), sh = 34, sy = y + (h - sh) / 2;
		r.roundRect(sx, sy, sw * options.size(), sh, t.radiusSmall, 0xFF1B2220);
		T cur = getter.get();
		for (int i = 0; i < options.size(); i++) {
			boolean sel = options.get(i).equals(cur);
			if (sel) r.roundRect(sx + i * sw + 2, sy + 2, sw - 4, sh - 4, t.radiusSmall - 1, t.accent);
			r.text(display.apply(options.get(i)), sx + i * sw + sw / 2, sy + (sh - r.lineHeight(13)) / 2, FontWeight.SEMI_BOLD, 13, sel ? t.accentText : t.textSecondary, UiRenderer.Align.CENTER);
		}
	}
}
