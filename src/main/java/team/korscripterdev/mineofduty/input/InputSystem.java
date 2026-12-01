package team.korscripterdev.mineofduty.input;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.integration.InputSink;
import team.korscripterdev.mineofduty.settings.Keybinds;

import java.util.ArrayDeque;
import java.util.Map;

/**
 * Collects raw window events and turns them into per-frame state: held keys, edge-triggered presses,
 * mouse position/delta and wheel. Events are queued as they arrive and processed at the start of the
 * next frame, so every system sees a consistent snapshot.
 */
public final class InputSystem implements InputSink {
	public enum Type { KEY, CHAR, BUTTON, MOVE, SCROLL }

	public record Event(Type type, int key, int scancode, int action, int mods, int codepoint, double x, double y) {
	}

	public interface Listener {
		void onEvent(Event e);
	}

	private final ArrayDeque<Event> queue = new ArrayDeque<>();
	private final boolean[] down = new boolean[GLFW.GLFW_KEY_LAST + 1];
	private final boolean[] pressed = new boolean[GLFW.GLFW_KEY_LAST + 1];
	private final boolean[] buttons = new boolean[8];
	private final boolean[] buttonsPressed = new boolean[8];
	private double mouseX, mouseY;
	private double lastX = Double.NaN, lastY = Double.NaN;
	private double deltaX, deltaY;
	private double scroll;
	private int mods;
	private Map<String, Integer> bindings = Keybinds.defaults();
	private int captureForBinding = -1;

	@Override
	public synchronized void onKey(int key, int scancode, int action, int mods) {
		queue.add(new Event(Type.KEY, key, scancode, action, mods, 0, 0, 0));
	}

	@Override
	public synchronized void onChar(int codepoint, int mods) {
		queue.add(new Event(Type.CHAR, 0, 0, 0, mods, codepoint, 0, 0));
	}

	@Override
	public synchronized void onMouseButton(int button, int action, int mods) {
		queue.add(new Event(Type.BUTTON, button, 0, action, mods, 0, 0, 0));
	}

	@Override
	public synchronized void onCursorPos(double x, double y) {
		queue.add(new Event(Type.MOVE, 0, 0, 0, 0, 0, x, y));
	}

	@Override
	public synchronized void onScroll(double dx, double dy) {
		queue.add(new Event(Type.SCROLL, 0, 0, 0, 0, 0, dx, dy));
	}

	/** Injects a synthetic event (used by the self-test driver to type and click). */
	public synchronized void inject(Event e) {
		queue.add(e);
	}

	public void setBindings(Map<String, Integer> b) {
		bindings = b;
	}

	/** Processes queued events, updating state and forwarding each to {@code listener}. */
	public void beginFrame(Listener listener) {
		java.util.Arrays.fill(pressed, false);
		java.util.Arrays.fill(buttonsPressed, false);
		deltaX = deltaY = 0;
		scroll = 0;
		Event[] events;
		synchronized (this) {
			events = queue.toArray(new Event[0]);
			queue.clear();
		}
		for (Event e : events) {
			switch (e.type()) {
				case KEY -> {
					mods = e.mods();
					if (e.key() >= 0 && e.key() < down.length) {
						if (e.action() == GLFW.GLFW_PRESS) {
							down[e.key()] = true;
							pressed[e.key()] = true;
						} else if (e.action() == GLFW.GLFW_RELEASE) {
							down[e.key()] = false;
						}
					}
				}
				case BUTTON -> {
					mods = e.mods();
					if (e.key() >= 0 && e.key() < buttons.length) {
						buttons[e.key()] = e.action() == GLFW.GLFW_PRESS;
						if (e.action() == GLFW.GLFW_PRESS) buttonsPressed[e.key()] = true;
					}
				}
				case MOVE -> {
					if (!Double.isNaN(lastX)) {
						deltaX += e.x() - lastX;
						deltaY += e.y() - lastY;
					}
					lastX = e.x();
					lastY = e.y();
					mouseX = e.x();
					mouseY = e.y();
				}
				case SCROLL -> scroll += e.y();
				default -> {
				}
			}
			if (listener != null) listener.onEvent(e);
		}
	}

	/** Releases every held key (on focus loss or when a menu opens) so movement does not stick. */
	public void releaseAll() {
		java.util.Arrays.fill(down, false);
		java.util.Arrays.fill(buttons, false);
	}

	/** Forgets the last cursor position so the next move after (un)grabbing does not produce a jump. */
	public void resetMouseDelta() {
		lastX = lastY = Double.NaN;
		deltaX = deltaY = 0;
	}

	private boolean codeDown(int code) {
		if (code >= Keybinds.MOUSE_BASE) {
			int b = code - Keybinds.MOUSE_BASE;
			return b >= 0 && b < buttons.length && buttons[b];
		}
		return code >= 0 && code < down.length && down[code];
	}

	private boolean codePressed(int code) {
		if (code >= Keybinds.MOUSE_BASE) {
			int b = code - Keybinds.MOUSE_BASE;
			return b >= 0 && b < buttonsPressed.length && buttonsPressed[b];
		}
		return code >= 0 && code < pressed.length && pressed[code];
	}

	public int binding(Keybinds.Action a) {
		Integer v = bindings.get(a.name());
		return v == null ? a.defaultKey : v;
	}

	public boolean isDown(Keybinds.Action a) {
		return codeDown(binding(a));
	}

	public boolean wasPressed(Keybinds.Action a) {
		return codePressed(binding(a));
	}

	/** True when {@code e} is the press (not repeat) of the key bound to {@code a}. */
	public boolean matches(Event e, Keybinds.Action a) {
		int code = binding(a);
		if (e.type() == Type.KEY) return e.action() == GLFW.GLFW_PRESS && e.key() == code;
		if (e.type() == Type.BUTTON) return e.action() == GLFW.GLFW_PRESS && code == Keybinds.MOUSE_BASE + e.key();
		return false;
	}

	public boolean keyDown(int glfwKey) {
		return codeDown(glfwKey);
	}

	public boolean mouseDown(int button) {
		return button >= 0 && button < buttons.length && buttons[button];
	}

	public double mouseX() {
		return mouseX;
	}

	public double mouseY() {
		return mouseY;
	}

	public double deltaX() {
		return deltaX;
	}

	public double deltaY() {
		return deltaY;
	}

	public double scroll() {
		return scroll;
	}

	public int mods() {
		return mods;
	}

	public boolean ctrl() {
		return (mods & GLFW.GLFW_MOD_CONTROL) != 0;
	}

	public boolean shift() {
		return (mods & GLFW.GLFW_MOD_SHIFT) != 0;
	}

	public void setCaptureForBinding(int actionOrdinal) {
		captureForBinding = actionOrdinal;
	}

	public int captureForBinding() {
		return captureForBinding;
	}
}
