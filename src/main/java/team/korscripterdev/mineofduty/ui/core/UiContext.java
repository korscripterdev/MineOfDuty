package team.korscripterdev.mineofduty.ui.core;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ime.ImeState;
import team.korscripterdev.mineofduty.ime.TextEditBuffer;
import team.korscripterdev.mineofduty.ime.TextInputController;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.localization.Lang;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Per-frame UI state shared by all widgets: theme, localization, pointer/focus tracking, overlays
 * (dropdowns, context menus), tooltips, drag and drop and the text input controller.
 */
public final class UiContext {
	public interface Sounds {
		void hover();

		void click();

		void back();
	}

	private final UiRenderer renderer;
	private final Lang lang;
	private Theme theme;
	private final ImeState ime = new ImeState();
	private final TextInputController text;
	private Widget hovered, pressed, focused;
	private final List<Widget> overlays = new ArrayList<>();
	private float mouseX, mouseY;
	private boolean keyboardNavigation;
	private boolean reduceMotion;
	private float time;
	private float tooltipTimer;
	private Widget tooltipOwner;
	private Object dragPayload;
	private Consumer<UiRenderer> dragGhost;
	private float dragStartX, dragStartY;
	private boolean dragging;
	private Sounds sounds;
	private Widget lastHoverForSound;

	public UiContext(UiRenderer renderer, Lang lang, Theme theme, TextEditBuffer.Clipboard clipboard) {
		this.renderer = renderer;
		this.lang = lang;
		this.theme = theme;
		this.text = new TextInputController(ime, clipboard);
	}

	public UiRenderer renderer() {
		return renderer;
	}

	public Lang lang() {
		return lang;
	}

	public String tr(String key) {
		return lang.get(key);
	}

	public String tr(String key, Object... args) {
		return lang.get(key, args);
	}

	public Theme theme() {
		return theme;
	}

	public void setTheme(Theme t) {
		theme = t;
	}

	public ImeState ime() {
		return ime;
	}

	public TextInputController text() {
		return text;
	}

	public void setSounds(Sounds s) {
		sounds = s;
	}

	public void playClick() {
		if (sounds != null) sounds.click();
	}

	public void playBack() {
		if (sounds != null) sounds.back();
	}

	public Widget hovered() {
		return hovered;
	}

	public Widget pressed() {
		return pressed;
	}

	public Widget focused() {
		return focused;
	}

	public boolean keyboardNavigation() {
		return keyboardNavigation;
	}

	public boolean reduceMotion() {
		return reduceMotion;
	}

	public void setReduceMotion(boolean r) {
		reduceMotion = r;
	}

	public float time() {
		return time;
	}

	public float mouseX() {
		return mouseX;
	}

	public float mouseY() {
		return mouseY;
	}

	public void setFocus(Widget w) {
		if (w == focused) return;
		Widget old = focused;
		focused = w;
		if (old != null) old.onFocusChanged(this, false);
		if (w != null) w.onFocusChanged(this, true);
	}

	public void openOverlay(Widget w) {
		if (!overlays.contains(w)) overlays.add(w);
	}

	public void closeOverlay(Widget w) {
		overlays.remove(w);
	}

	public boolean hasOverlay() {
		return !overlays.isEmpty();
	}

	public void closeAllOverlays() {
		overlays.clear();
	}

	/** Starts dragging {@code payload}; the ghost renderer draws it under the cursor. */
	public void beginDrag(Object payload, Consumer<UiRenderer> ghost) {
		dragPayload = payload;
		dragGhost = ghost;
		dragStartX = mouseX;
		dragStartY = mouseY;
		dragging = false;
	}

	public Object dragPayload() {
		return dragging ? dragPayload : null;
	}

	/** Called by the screen manager when the active screen changes. */
	public void resetForScreen() {
		hovered = pressed = null;
		setFocus(null);
		text.detach();
		overlays.clear();
		dragPayload = null;
		dragging = false;
	}

	// ---------------------------------------------------------------- frame

	public void update(Widget root, float dt, float logicalMouseX, float logicalMouseY, boolean pointerActive) {
		time += dt;
		mouseX = logicalMouseX;
		mouseY = logicalMouseY;
		Widget h = pointerActive ? hitAll(root, mouseX, mouseY) : null;
		if (h != hovered) {
			hovered = h;
			tooltipTimer = 0;
			if (h != null && h != lastHoverForSound && h.enabled && (h instanceof team.korscripterdev.mineofduty.ui.widget.Button) && sounds != null) sounds.hover();
			lastHoverForSound = h;
		}
		tooltipTimer += dt;
		tooltipOwner = null;
		for (Widget w = hovered; w != null; w = w.parent) {
			if (w.tooltip != null && !w.tooltip.isEmpty()) {
				tooltipOwner = w;
				break;
			}
		}
		if (dragPayload != null && !dragging) {
			float dx = mouseX - dragStartX, dy = mouseY - dragStartY;
			if (dx * dx + dy * dy > 36) dragging = true;
		}
		root.update(this, dt);
		for (Widget o : new ArrayList<>(overlays)) o.update(this, dt);
	}

	private Widget hitAll(Widget root, float px, float py) {
		for (int i = overlays.size() - 1; i >= 0; i--) {
			Widget hit = overlays.get(i).hitTest(px, py);
			if (hit != null) return hit;
		}
		return root.hitTest(px, py);
	}

	public void renderOverlays(UiRenderer r) {
		for (Widget o : new ArrayList<>(overlays)) {
			o.doLayout(this);
			o.render(this, r);
		}
		if (dragging && dragGhost != null) dragGhost.accept(r);
		if (tooltipOwner != null && tooltipTimer > 0.45f && pressed == null && !dragging) {
			String t = tooltipOwner.tooltip;
			float maxW = 320;
			float tw = Math.min(maxW, r.measure(t, FontWeight.REGULAR, theme.fontCaption + 1)) + 20;
			float th = r.measureBox(t, tw - 20, FontWeight.REGULAR, theme.fontCaption + 1, 1f) + 14;
			float tx = Math.min(mouseX + 14, r.width() - tw - 6);
			float ty = Math.min(mouseY + 20, r.height() - th - 6);
			r.shadow(tx, ty, tw, th, 8, 10, 0x66000000);
			r.roundRect(tx, ty, tw, th, 8, 0xF0202826);
			r.border(tx, ty, tw, th, 8, 1, theme.panelBorder);
			r.textBox(t, tx + 10, ty + 7, tw - 20, FontWeight.REGULAR, theme.fontCaption + 1, theme.textPrimary, UiRenderer.Align.LEFT, 1f);
		}
	}

	// ---------------------------------------------------------------- input routing

	/** Routes one input event into the widget tree. Returns true when the UI consumed it. */
	public boolean handle(Widget root, InputSystem.Event e, float logicalX, float logicalY) {
		switch (e.type()) {
			case MOVE -> {
				mouseX = logicalX;
				mouseY = logicalY;
				keyboardNavigation = false;
				if (pressed != null) pressed.onMouseDrag(this, mouseX, mouseY);
				return hovered != null;
			}
			case BUTTON -> {
				keyboardNavigation = false;
				if (e.action() == GLFW.GLFW_PRESS) {
					Widget target = hitAll(root, mouseX, mouseY);
					if (!overlays.isEmpty()) {
						boolean insideOverlay = false;
						for (Widget o : overlays) if (o.hitTest(mouseX, mouseY) != null) insideOverlay = true;
						if (!insideOverlay) {
							overlays.clear();
							return true;
						}
					}
					Widget focusTarget = target;
					while (focusTarget != null && !focusTarget.focusable) focusTarget = focusTarget.parent;
					setFocus(focusTarget);
					pressed = target;
					for (Widget w = target; w != null; w = w.parent) {
						if (w.enabled && w.onMouseDown(this, mouseX, mouseY, e.key())) {
							pressed = w;
							return true;
						}
					}
					return target != null;
				} else if (e.action() == GLFW.GLFW_RELEASE) {
					Widget p = pressed;
					pressed = null;
					boolean consumed = false;
					if (dragPayload != null) {
						if (dragging) {
							Widget over = hitAll(root, mouseX, mouseY);
							for (Widget w = over; w != null; w = w.parent) {
								if (w.acceptsDrop(dragPayload)) {
									w.onDrop(this, dragPayload);
									break;
								}
							}
							consumed = true;
						}
						dragPayload = null;
						dragGhost = null;
						boolean wasDragging = dragging;
						dragging = false;
						if (wasDragging) return true;
					}
					if (p != null && p.enabled) consumed = p.onMouseUp(this, mouseX, mouseY, e.key());
					return consumed || p != null;
				}
				return false;
			}
			case SCROLL -> {
				for (Widget w = hitAll(root, mouseX, mouseY); w != null; w = w.parent) {
					if (w.onScroll(this, (float) e.y())) return true;
				}
				return false;
			}
			case KEY -> {
				if (focused != null) {
					for (Widget w = focused; w != null; w = w.parent) {
						if (w.enabled && w.onKey(this, e.key(), e.scancode(), e.action(), e.mods())) return true;
					}
				}
				if (e.action() == GLFW.GLFW_RELEASE) return false;
				if (e.key() == GLFW.GLFW_KEY_TAB) {
					keyboardNavigation = true;
					moveFocus(root, (e.mods() & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1);
					return true;
				}
				if (e.key() == GLFW.GLFW_KEY_DOWN || e.key() == GLFW.GLFW_KEY_UP) {
					keyboardNavigation = true;
					moveFocus(root, e.key() == GLFW.GLFW_KEY_UP ? -1 : 1);
					return true;
				}
				if ((e.key() == GLFW.GLFW_KEY_ENTER || e.key() == GLFW.GLFW_KEY_SPACE || e.key() == GLFW.GLFW_KEY_KP_ENTER) && focused != null && e.action() == GLFW.GLFW_PRESS) {
					focused.activate(this);
					return true;
				}
				return false;
			}
			case CHAR -> {
				if (focused != null) {
					for (Widget w = focused; w != null; w = w.parent) {
						if (w.enabled && w.onChar(this, e.codepoint())) return true;
					}
				}
				return false;
			}
			default -> {
				return false;
			}
		}
	}

	public void moveFocus(Widget root, int dir) {
		List<Widget> list = new ArrayList<>();
		if (!overlays.isEmpty()) overlays.get(overlays.size() - 1).collectFocusable(list);
		else root.collectFocusable(list);
		if (list.isEmpty()) return;
		int i = list.indexOf(focused);
		int next = i < 0 ? (dir > 0 ? 0 : list.size() - 1) : Math.floorMod(i + dir, list.size());
		setFocus(list.get(next));
	}
}
