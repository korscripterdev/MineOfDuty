package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.function.Supplier;

/** Push button with primary, secondary, ghost, danger and menu (large left-aligned) styles. */
public class Button extends Widget {
	public enum Style { PRIMARY, SECONDARY, GHOST, DANGER, MENU }

	private Supplier<String> label;
	private Runnable action;
	public Style style = Style.SECONDARY;
	public Icons.Icon icon;
	public float fontSize = 16f;
	public String subtitle;
	public boolean selected;

	public Button(String label, Runnable action) {
		this(() -> label, action);
	}

	public Button(Supplier<String> label, Runnable action) {
		this.label = label;
		this.action = action;
		this.focusable = true;
		this.minH = 40;
	}

	public Button style(Style s) {
		style = s;
		if (s == Style.MENU) {
			fontSize = 22f;
			minH = 54;
		}
		return this;
	}

	public Button icon(Icons.Icon i) {
		icon = i;
		return this;
	}

	public Button subtitle(String s) {
		subtitle = s;
		return this;
	}

	public void setAction(Runnable r) {
		action = r;
	}

	public String label() {
		return label.get();
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	@Override
	public float preferredWidth(UiContext ctx) {
		if (prefW >= 0) return prefW;
		float tw = ctx.renderer().measure(label(), FontWeight.SEMI_BOLD, fontSize);
		return tw + 40 + (icon != null ? fontSize + 10 : 0);
	}

	@Override
	public float preferredHeight(UiContext ctx, float width) {
		if (prefH >= 0) return prefH;
		return Math.max(minH, ctx.renderer().lineHeight(fontSize) + 16 + (subtitle != null ? 18 : 0));
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		return button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
	}

	@Override
	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && contains(mx, my)) {
			activate(ctx);
			return true;
		}
		return false;
	}

	@Override
	public void activate(UiContext ctx) {
		if (!enabled || action == null) return;
		ctx.playClick();
		action.run();
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		float hv = hoverAnim.get(), pr = pressAnim.get();
		float inset = pr * 1.5f;
		float bx = x + inset, by = y + inset, bw = w - inset * 2, bh = h - inset * 2;
		int textColor = t.textPrimary;
		switch (style) {
			case PRIMARY -> {
				r.shadow(bx, by + 3, bw, bh, t.radius, 12, Theme.withAlpha(0x66E8A64A, 0.35f + hv * 0.4f));
				r.gradient(bx, by, bw, bh, t.radius, Theme.lerpColor(t.accent, 0xFFF6C47C, hv * 0.6f), Theme.lerpColor(0xFFCF8A33, t.accent, hv * 0.5f));
				textColor = t.accentText;
			}
			case DANGER -> {
				r.roundRect(bx, by, bw, bh, t.radius, Theme.lerpColor(0xFF5A1E1B, t.danger, 0.35f + hv * 0.4f));
				r.border(bx, by, bw, bh, t.radius, 1, Theme.withAlpha(t.danger, 0.8f));
			}
			case GHOST -> r.roundRect(bx, by, bw, bh, t.radius, Theme.withAlpha(0xFFFFFFFF, hv * 0.10f + pr * 0.08f));
			case MENU -> {
				float slide = hv * 10;
				if (hv > 0.01f || selected) {
					r.roundRect(bx, by, bw * (0.35f + 0.65f * Math.max(hv, selected ? 1 : 0)), bh, t.radius, Theme.withAlpha(0xFFFFFFFF, 0.07f * Math.max(hv, selected ? 1 : 0)));
					r.roundRect(bx, by + bh * 0.22f, 3, bh * 0.56f * Math.max(hv, selected ? 1 : 0), 1.5f, t.accent);
				}
				float tx = bx + 18 + slide;
				float iconSize = fontSize * 0.95f;
				if (icon != null) {
					Icons.draw(r, icon, tx + iconSize / 2, by + bh / 2 - (subtitle != null ? 8 : 0), iconSize, Theme.lerpColor(t.textSecondary, t.accent, hv));
					tx += iconSize + 14;
				}
				int c = enabled ? Theme.lerpColor(t.textSecondary, t.textPrimary, Math.max(hv, selected ? 1 : 0)) : t.textMuted;
				float lh = r.lineHeight(fontSize);
				float ty = by + (bh - lh - (subtitle != null ? 18 : 0)) / 2;
				r.text(label(), tx, ty, FontWeight.SEMI_BOLD, fontSize, c);
				if (subtitle != null) r.text(subtitle, tx, ty + lh - 4, FontWeight.REGULAR, 13, t.textMuted);
				return;
			}
			default -> {
				r.roundRect(bx, by, bw, bh, t.radius, Theme.lerpColor(t.panelRaised, 0xFF2B3632, hv));
				r.border(bx, by, bw, bh, t.radius, 1, Theme.lerpColor(t.panelBorder, Theme.withAlpha(t.accent, 0.6f), hv * 0.7f + (selected ? 0.6f : 0)));
			}
		}
		if (!enabled) textColor = t.textMuted;
		float lh = r.lineHeight(fontSize);
		float tw = r.measure(label(), FontWeight.SEMI_BOLD, fontSize);
		float total = tw + (icon != null ? fontSize + 8 : 0);
		float tx = bx + (bw - total) / 2;
		if (icon != null) {
			Icons.draw(r, icon, tx + fontSize / 2, by + bh / 2, fontSize, textColor);
			tx += fontSize + 8;
		}
		r.text(label(), tx, by + (bh - lh) / 2, FontWeight.SEMI_BOLD, fontSize, textColor);
	}
}
