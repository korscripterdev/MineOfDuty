package team.korscripterdev.mineofduty.integration;

/** Raw GLFW-level input forwarded from Minecraft's window callbacks. Coordinates are in window (screen) units. */
public interface InputSink {
	void onKey(int key, int scancode, int action, int mods);

	void onChar(int codepoint, int mods);

	void onMouseButton(int button, int action, int mods);

	void onCursorPos(double x, double y);

	void onScroll(double dx, double dy);
}
