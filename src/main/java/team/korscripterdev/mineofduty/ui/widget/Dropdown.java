package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Labeled selection box that opens a popup list in the overlay layer. Arrow keys cycle without opening. */
public class Dropdown<T> extends Widget {
	private final Supplier<String> label;
	private final Supplier<List<T>> options;
	private final java.util.function.Function<T, String> display;
	private final Supplier<T> getter;
	private final Consumer<T> setter;
	private Popup popup;

	public Dropdown(Supplier<String> label, Supplier<List<T>> options, java.util.function.Function<T, String> display, Supplier<T> getter, Consumer<T> setter) {
		this.label = label;
		this.options = options;
		this.display = display;
		this.getter = getter;
		this.setter = setter;
		this.focusable = true;
		this.prefH = 48;
	}

	private float boxX() {
		return x + w * 0.45f;
	}

	private float boxW() {
		return w * 0.55f - 12;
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
		if (popup != null && ctx.hasOverlay()) {
			ctx.closeOverlay(popup);
			popup = null;
			return;
		}
		popup = new Popup(ctx);
		ctx.openOverlay(popup);
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_RELEASE) return false;
		List<T> opts = options.get();
		if (opts.isEmpty()) return false;
		int i = opts.indexOf(getter.get());
		if (key == GLFW.GLFW_KEY_LEFT) {
			setter.accept(opts.get(Math.floorMod(i - 1, opts.size())));
			return true;
		}
		if (key == GLFW.GLFW_KEY_RIGHT) {
			setter.accept(opts.get(Math.floorMod(i + 1, opts.size())));
			return true;
		}
		return false;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		if (hoverAnim.get() > 0.01f) r.roundRect(x, y, w, h, t.radiusSmall, Theme.withAlpha(0xFFFFFFFF, 0.04f * hoverAnim.get()));
		r.text(label.get(), x + 12, y + (h - r.lineHeight(15)) / 2, FontWeight.MEDIUM, 15, enabled ? t.textPrimary : t.textMuted);
		float bx = boxX(), bw = boxW(), bh = 34, by = y + (h - bh) / 2;
		r.roundRect(bx, by, bw, bh, t.radiusSmall, Theme.lerpColor(0xFF222A27, 0xFF2A3430, hoverAnim.get()));
		r.border(bx, by, bw, bh, t.radiusSmall, 1, t.panelBorder);
		T v = getter.get();
		r.text(v == null ? "-" : display.apply(v), bx + 12, by + (bh - r.lineHeight(14)) / 2, FontWeight.MEDIUM, 14, t.textPrimary);
		Icons.draw(r, Icons.Icon.CHEVRON_DOWN, bx + bw - 16, by + bh / 2, 12, t.textSecondary);
	}

	private final class Popup extends Widget {
		private final List<T> opts;
		private int keyIndex;

		Popup(UiContext ctx) {
			opts = options.get();
			keyIndex = Math.max(0, opts.indexOf(getter.get()));
			float bx = boxX(), bw = boxW();
			float itemH = 34;
			float ph = Math.min(opts.size() * itemH + 8, 320);
			float py = y + h - 6;
			if (py + ph > ctx.renderer().height() - 8) py = y - ph + 6;
			setBounds(bx, py, bw, ph);
			focusable = true;
		}

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public void doLayout(UiContext ctx) {
		}

		private int indexAt(float my) {
			return (int) ((my - y - 4) / 34);
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			return true;
		}

		@Override
		public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
			int i = indexAt(my);
			if (i >= 0 && i < opts.size()) {
				ctx.playClick();
				setter.accept(opts.get(i));
			}
			ctx.closeOverlay(this);
			popup = null;
			return true;
		}

		@Override
		public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
			if (action == GLFW.GLFW_RELEASE) return false;
			switch (key) {
				case GLFW.GLFW_KEY_UP -> keyIndex = Math.max(0, keyIndex - 1);
				case GLFW.GLFW_KEY_DOWN -> keyIndex = Math.min(opts.size() - 1, keyIndex + 1);
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_SPACE -> {
					if (!opts.isEmpty()) setter.accept(opts.get(keyIndex));
					ctx.closeOverlay(this);
					popup = null;
				}
				case GLFW.GLFW_KEY_ESCAPE -> {
					ctx.closeOverlay(this);
					popup = null;
				}
				default -> {
					return false;
				}
			}
			return true;
		}

		@Override
		protected void renderSelf(UiContext ctx, UiRenderer r) {
			Theme t = ctx.theme();
			r.shadow(x, y + 6, w, h, t.radiusSmall, 18, 0x88000000);
			r.roundRect(x, y, w, h, t.radiusSmall, 0xF81C2421);
			r.border(x, y, w, h, t.radiusSmall, 1, t.panelBorder);
			r.pushClip(x, y, w, h);
			T cur = getter.get();
			for (int i = 0; i < opts.size(); i++) {
				float iy = y + 4 + i * 34;
				boolean hov = ctx.mouseX() >= x && ctx.mouseX() < x + w && ctx.mouseY() >= iy && ctx.mouseY() < iy + 34;
				if (hov || (ctx.keyboardNavigation() && i == keyIndex)) r.roundRect(x + 4, iy, w - 8, 34, 6, 0x22FFFFFF);
				boolean sel = opts.get(i).equals(cur);
				r.text(display.apply(opts.get(i)), x + 14, iy + (34 - r.lineHeight(14)) / 2, sel ? FontWeight.BOLD : FontWeight.REGULAR, 14, sel ? t.accent : t.textPrimary);
			}
			r.popClip();
		}
	}
}
