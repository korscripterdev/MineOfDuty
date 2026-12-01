package team.korscripterdev.mineofduty.settings;

import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;

/** Rebindable game actions. Mouse buttons are stored as {@code MOUSE_BASE + button}. */
public final class Keybinds {
	public static final int MOUSE_BASE = 1000;

	public enum Action {
		MOVE_FORWARD(GLFW.GLFW_KEY_W), MOVE_BACK(GLFW.GLFW_KEY_S), MOVE_LEFT(GLFW.GLFW_KEY_A), MOVE_RIGHT(GLFW.GLFW_KEY_D),
		SPRINT(GLFW.GLFW_KEY_LEFT_SHIFT), CROUCH(GLFW.GLFW_KEY_LEFT_CONTROL), JUMP(GLFW.GLFW_KEY_SPACE),
		INTERACT(GLFW.GLFW_KEY_E), INVENTORY(GLFW.GLFW_KEY_TAB), CHAT(GLFW.GLFW_KEY_ENTER), MAP(GLFW.GLFW_KEY_M),
		PAUSE(GLFW.GLFW_KEY_ESCAPE), TOGGLE_HUD(GLFW.GLFW_KEY_F1), DEBUG(GLFW.GLFW_KEY_F3), SCREENSHOT(GLFW.GLFW_KEY_F2),
		FIRE(MOUSE_BASE + GLFW.GLFW_MOUSE_BUTTON_LEFT), AIM(MOUSE_BASE + GLFW.GLFW_MOUSE_BUTTON_RIGHT),
		RELOAD(GLFW.GLFW_KEY_R), USE_SYRINGE(GLFW.GLFW_KEY_Q), FLASHLIGHT(GLFW.GLFW_KEY_F),
		QUICK_1(GLFW.GLFW_KEY_1), QUICK_2(GLFW.GLFW_KEY_2), QUICK_3(GLFW.GLFW_KEY_3), QUICK_4(GLFW.GLFW_KEY_4),
		COMMAND_COMPANIONS(GLFW.GLFW_KEY_G), JOURNAL(GLFW.GLFW_KEY_J), FULLSCREEN(GLFW.GLFW_KEY_F11);

		public final int defaultKey;

		Action(int defaultKey) {
			this.defaultKey = defaultKey;
		}

		public String langKey() {
			return "key." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	private Keybinds() {
	}

	/** Adds defaults for actions that have no binding yet (keeps user bindings). */
	public static void applyDefaults(Map<String, Integer> keys) {
		for (Action a : Action.values()) keys.putIfAbsent(a.name(), a.defaultKey);
	}

	public static Map<String, Integer> defaults() {
		Map<String, Integer> m = new LinkedHashMap<>();
		applyDefaults(m);
		return m;
	}

	public static String keyName(int code) {
		if (code >= MOUSE_BASE) {
			int b = code - MOUSE_BASE;
			return switch (b) {
				case 0 -> "LMB";
				case 1 -> "RMB";
				case 2 -> "MMB";
				default -> "Mouse " + (b + 1);
			};
		}
		return switch (code) {
			case GLFW.GLFW_KEY_SPACE -> "Space";
			case GLFW.GLFW_KEY_LEFT_SHIFT -> "L-Shift";
			case GLFW.GLFW_KEY_RIGHT_SHIFT -> "R-Shift";
			case GLFW.GLFW_KEY_LEFT_CONTROL -> "L-Ctrl";
			case GLFW.GLFW_KEY_RIGHT_CONTROL -> "R-Ctrl";
			case GLFW.GLFW_KEY_LEFT_ALT -> "L-Alt";
			case GLFW.GLFW_KEY_RIGHT_ALT -> "R-Alt";
			case GLFW.GLFW_KEY_TAB -> "Tab";
			case GLFW.GLFW_KEY_ENTER -> "Enter";
			case GLFW.GLFW_KEY_ESCAPE -> "Esc";
			case GLFW.GLFW_KEY_BACKSPACE -> "Backspace";
			case GLFW.GLFW_KEY_UP -> "Up";
			case GLFW.GLFW_KEY_DOWN -> "Down";
			case GLFW.GLFW_KEY_LEFT -> "Left";
			case GLFW.GLFW_KEY_RIGHT -> "Right";
			default -> {
				if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F25) yield "F" + (code - GLFW.GLFW_KEY_F1 + 1);
				String n = GLFW.glfwGetKeyName(code, 0);
				yield n != null ? n.toUpperCase(java.util.Locale.ROOT) : ("Key " + code);
			}
		};
	}
}
