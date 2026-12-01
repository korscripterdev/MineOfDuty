package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.font.TextLayout;
import team.korscripterdev.mineofduty.ime.TextEditBuffer;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.List;
import java.util.function.Consumer;

/**
 * Single- or multi-line text input with Hangul composition display (underlined preedit), selection,
 * clipboard, undo/redo, mouse cursor placement and horizontal/vertical scrolling.
 */
public class TextField extends Widget {
	private final TextEditBuffer buffer;
	private String placeholder = "";
	private Consumer<String> onSubmit;
	private Consumer<String> onChange;
	private float scrollX, scrollY;
	private float blink;
	public float fontSize = 15f;
	private String lastText = "";

	public TextField(int maxLength, boolean multiline) {
		buffer = new TextEditBuffer(maxLength, multiline);
		focusable = true;
		prefH = multiline ? 120 : 40;
	}

	public TextField placeholder(String p) {
		placeholder = p;
		return this;
	}

	public TextField onSubmit(Consumer<String> c) {
		onSubmit = c;
		return this;
	}

	public TextField onChange(Consumer<String> c) {
		onChange = c;
		return this;
	}

	public TextEditBuffer buffer() {
		return buffer;
	}

	public String text() {
		return buffer.text();
	}

	public void setText(String s) {
		buffer.setText(s);
		lastText = buffer.text();
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	@Override
	public void onFocusChanged(UiContext ctx, boolean focused) {
		if (focused) ctx.text().attach(buffer);
		else if (ctx.text().buffer() == buffer) ctx.text().detach();
		blink = 0;
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
		ctx.text().finishComposition();
		buffer.setCursor(indexAt(ctx, mx, my), shiftHeld);
		return true;
	}

	/** Shift state from the last key event, used for shift+click selection. */
	private boolean shiftHeld;

	@Override
	public void onMouseDrag(UiContext ctx, float mx, float my) {
		buffer.setCursor(indexAt(ctx, mx, my), true);
	}

	private int indexAt(UiContext ctx, float mx, float my) {
		UiRenderer r = ctx.renderer();
		String t = buffer.text();
		if (!buffer.isMultiline()) return hitLine(r, t, 0, t.length(), mx - (x + 12 - scrollX));
		float lh = r.lineHeight(fontSize);
		List<TextLayout.Line> lines = lines(r, t);
		int li = (int) Math.floor((my - (y + 10 - scrollY)) / lh);
		li = Math.max(0, Math.min(lines.size() - 1, li));
		TextLayout.Line l = lines.get(li);
		return hitLine(r, t, l.start(), l.end(), mx - (x + 12));
	}

	private int hitLine(UiRenderer r, String t, int start, int end, float localX) {
		int best = start;
		float bestD = Float.MAX_VALUE;
		for (int i = start; i <= end; ) {
			float px = r.measure(t, start, i, FontWeight.REGULAR, fontSize);
			float d = Math.abs(px - localX);
			if (d < bestD) {
				bestD = d;
				best = i;
			}
			if (i >= end) break;
			i += Character.charCount(t.codePointAt(i));
		}
		return best;
	}

	private List<TextLayout.Line> lines(UiRenderer r, String t) {
		return TextLayout.wrap(t, w - 24, (s, a, b) -> r.measure(s, a, b, FontWeight.REGULAR, fontSize));
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		shiftHeld = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
		if (action == GLFW.GLFW_RELEASE) return false;
		blink = 0;
		if (ctx.text().buffer() != buffer) ctx.text().attach(buffer);
		if (ctx.text().onKey(key, scancode, action, mods)) {
			changed();
			return true;
		}
		if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && onSubmit != null) {
			ctx.text().finishComposition();
			onSubmit.accept(buffer.text());
			changed();
			return true;
		}
		// swallow printable keys so they do not trigger game bindings while typing
		return key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_GRAVE_ACCENT;
	}

	@Override
	public boolean onChar(UiContext ctx, int codepoint) {
		if (ctx.text().buffer() != buffer) ctx.text().attach(buffer);
		boolean r = ctx.text().onChar(codepoint);
		changed();
		return r;
	}

	private void changed() {
		String now = buffer.text();
		if (!now.equals(lastText)) {
			lastText = now;
			if (onChange != null) onChange.accept(now);
		}
	}

	@Override
	public void update(UiContext ctx, float dt) {
		super.update(ctx, dt);
		blink += dt;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		boolean focused = ctx.focused() == this;
		r.roundRect(x, y, w, h, t.radiusSmall, focused ? 0xFF1B2220 : Theme.lerpColor(0xFF171D1B, 0xFF1D2522, hoverAnim.get()));
		r.border(x, y, w, h, t.radiusSmall, focused ? 1.5f : 1f, focused ? Theme.withAlpha(t.accent, 0.85f) : t.panelBorder);
		String display = buffer.displayText();
		String comp = buffer.composition();
		int cursor = buffer.cursor();
		float lh = r.lineHeight(fontSize);
		r.pushClip(x + 4, y + 2, w - 8, h - 4);
		if (display.isEmpty() && !focused) {
			r.text(placeholder, x + 12, buffer.isMultiline() ? y + 10 : y + (h - lh) / 2, FontWeight.REGULAR, fontSize, t.textMuted);
		} else if (!buffer.isMultiline()) {
			float caretX = r.measure(display, 0, cursor + comp.length(), FontWeight.REGULAR, fontSize);
			float visible = w - 24;
			if (caretX - scrollX > visible) scrollX = caretX - visible;
			if (caretX - scrollX < 0) scrollX = caretX;
			float tx = x + 12 - scrollX, ty = y + (h - lh) / 2;
			if (buffer.hasSelection() && comp.isEmpty()) {
				float sx = r.measure(display, 0, buffer.selectionStart(), FontWeight.REGULAR, fontSize);
				float ex = r.measure(display, 0, buffer.selectionEnd(), FontWeight.REGULAR, fontSize);
				r.rect(tx + sx, ty + 2, ex - sx, lh - 4, Theme.withAlpha(t.accent, 0.35f));
			}
			r.text(display, tx, ty, FontWeight.REGULAR, fontSize, t.textPrimary);
			if (!comp.isEmpty()) {
				float cx0 = r.measure(display, 0, cursor, FontWeight.REGULAR, fontSize);
				float cx1 = r.measure(display, 0, cursor + comp.length(), FontWeight.REGULAR, fontSize);
				r.rect(tx + cx0, ty + lh - 4, cx1 - cx0, 2, t.accent);
				r.rect(tx + cx0, ty + 3, cx1 - cx0, lh - 6, Theme.withAlpha(t.accent, 0.18f));
			}
			if (focused && (blink % 1.0f) < 0.6f && comp.isEmpty()) r.rect(tx + caretX, ty + 3, 1.6f, lh - 6, t.textPrimary);
		} else {
			List<TextLayout.Line> lines = lines(r, display);
			int caretIndex = cursor + comp.length();
			float ty0 = y + 10 - scrollY;
			int caretLine = 0;
			for (int i = 0; i < lines.size(); i++) {
				TextLayout.Line l = lines.get(i);
				if (caretIndex >= l.start() && caretIndex <= l.end()) caretLine = i;
			}
			float caretY = caretLine * lh;
			if (caretY - scrollY > h - 20 - lh) scrollY = caretY - (h - 20 - lh);
			if (caretY - scrollY < 0) scrollY = caretY;
			for (int i = 0; i < lines.size(); i++) {
				TextLayout.Line l = lines.get(i);
				float ly = ty0 + i * lh;
				if (buffer.hasSelection() && comp.isEmpty()) {
					int a = Math.max(l.start(), buffer.selectionStart()), b = Math.min(l.end(), buffer.selectionEnd());
					if (a < b) {
						float sx = r.measure(display, l.start(), a, FontWeight.REGULAR, fontSize);
						float ex = r.measure(display, l.start(), b, FontWeight.REGULAR, fontSize);
						r.rect(x + 12 + sx, ly + 2, ex - sx, lh - 4, Theme.withAlpha(t.accent, 0.35f));
					}
				}
				r.text(display, l.start(), l.end(), x + 12, ly, FontWeight.REGULAR, fontSize, t.textPrimary, 0f);
				if (!comp.isEmpty() && cursor >= l.start() && cursor <= l.end()) {
					float cx0 = r.measure(display, l.start(), cursor, FontWeight.REGULAR, fontSize);
					float cx1 = r.measure(display, l.start(), Math.min(l.end(), cursor + comp.length()), FontWeight.REGULAR, fontSize);
					r.rect(x + 12 + cx0, ly + lh - 4, cx1 - cx0, 2, t.accent);
				}
			}
			if (focused && (blink % 1.0f) < 0.6f && comp.isEmpty() && !lines.isEmpty()) {
				TextLayout.Line l = lines.get(caretLine);
				float cx = r.measure(display, l.start(), Math.min(caretIndex, l.end()), FontWeight.REGULAR, fontSize);
				r.rect(x + 12 + cx, ty0 + caretLine * lh + 3, 1.6f, lh - 6, t.textPrimary);
			}
		}
		r.popClip();
		if (focused) {
			String mode = ctx.ime().isKorean() ? "한" : "EN";
			float bw = r.measure(mode, FontWeight.BOLD, 11) + 10;
			r.roundRect(x + w - bw - 6, y + 6, bw, 18, 4, ctx.ime().isKorean() ? Theme.withAlpha(t.accent, 0.9f) : 0x55FFFFFF);
			r.text(mode, x + w - bw / 2 - 6, y + 6 + (18 - r.lineHeight(11)) / 2, FontWeight.BOLD, 11, ctx.ime().isKorean() ? t.accentText : t.textPrimary, UiRenderer.Align.CENTER);
		}
	}
}
