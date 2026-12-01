package team.korscripterdev.mineofduty.ime;

import org.lwjgl.glfw.GLFW;

/** Korean/English input mode shared by every text field. */
public final class ImeState {
	private boolean korean;
	private boolean osImeDetected;

	public boolean isKorean() {
		return korean;
	}

	public void setKorean(boolean k) {
		korean = k;
	}

	public void toggle() {
		korean = !korean;
		osImeDetected = false;
	}

	public boolean osImeDetected() {
		return osImeDetected;
	}

	public void markOsImeDetected() {
		osImeDetected = true;
	}

	/**
	 * The Hangul/English key. On most Korean keyboards GLFW reports it as Right Alt; on Windows it can also
	 * arrive as an unknown key with scan code 0x72 / 0x1F2. Shift+Space is accepted as an alternative.
	 */
	public static boolean isToggleKey(int key, int scancode, int mods) {
		if (key == GLFW.GLFW_KEY_RIGHT_ALT && (mods & GLFW.GLFW_MOD_CONTROL) == 0) return true;
		if (key == GLFW.GLFW_KEY_UNKNOWN && (scancode == 0x72 || scancode == 0x1F2)) return true;
		return key == GLFW.GLFW_KEY_SPACE && (mods & GLFW.GLFW_MOD_SHIFT) != 0 && (mods & ~(GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CAPS_LOCK | GLFW.GLFW_MOD_NUM_LOCK)) == 0;
	}
}
