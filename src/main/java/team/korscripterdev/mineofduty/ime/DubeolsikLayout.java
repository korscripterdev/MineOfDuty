package team.korscripterdev.mineofduty.ime;

import org.lwjgl.glfw.GLFW;

/** Maps physical QWERTY key positions to Dubeolsik jamo (the standard Korean keyboard layout). */
public final class DubeolsikLayout {
	private static final String NORMAL = "ㅁㅠㅊㅇㄷㄹㅎㅗㅑㅓㅏㅣㅡㅜㅐㅔㅂㄱㄴㅅㅕㅍㅈㅌㅛㅋ";
	private static final String SHIFTED = "ㅁㅠㅊㅇㄸㄹㅎㅗㅑㅓㅏㅣㅡㅜㅒㅖㅃㄲㄴㅆㅕㅍㅉㅌㅛㅋ";

	private DubeolsikLayout() {
	}

	/** Returns the jamo for a GLFW letter key, or 0 when the key is not a letter. */
	public static char jamo(int glfwKey, boolean shift) {
		if (glfwKey < GLFW.GLFW_KEY_A || glfwKey > GLFW.GLFW_KEY_Z) return 0;
		int i = glfwKey - GLFW.GLFW_KEY_A;
		return (shift ? SHIFTED : NORMAL).charAt(i);
	}

	/** Same mapping from a typed ASCII letter. */
	public static char jamo(char letter) {
		if (letter >= 'a' && letter <= 'z') return NORMAL.charAt(letter - 'a');
		if (letter >= 'A' && letter <= 'Z') return SHIFTED.charAt(letter - 'A');
		return 0;
	}
}
