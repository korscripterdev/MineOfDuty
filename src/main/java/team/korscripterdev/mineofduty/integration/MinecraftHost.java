package team.korscripterdev.mineofduty.integration;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * The only place the game touches Minecraft's window object. Everything else in the engine works through
 * this narrow facade so the rest of the code base stays independent from vanilla classes.
 */
public final class MinecraftHost {
	public enum WindowMode { WINDOWED, FULLSCREEN, BORDERLESS }

	private WindowMode currentMode = WindowMode.WINDOWED;
	private int savedX, savedY, savedW = 1280, savedH = 720;
	private boolean cursorGrabbed;

	private static Window window() {
		return Minecraft.getInstance().getWindow();
	}

	public long handle() {
		return window().getWindow();
	}

	public int framebufferWidth() {
		return Math.max(1, window().getWidth());
	}

	public int framebufferHeight() {
		return Math.max(1, window().getHeight());
	}

	public int windowWidth() {
		return Math.max(1, window().getScreenWidth());
	}

	public int windowHeight() {
		return Math.max(1, window().getScreenHeight());
	}

	/** Ratio between framebuffer pixels and window coordinates (2.0 on Retina displays). */
	public float contentScale() {
		return framebufferWidth() / (float) windowWidth();
	}

	public boolean isFocused() {
		return Minecraft.getInstance().isWindowActive();
	}

	public void setCursorGrabbed(boolean grab) {
		if (grab == cursorGrabbed) return;
		cursorGrabbed = grab;
		long h = handle();
		GLFW.glfwSetInputMode(h, GLFW.GLFW_CURSOR, grab ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
		if (GLFW.glfwRawMouseMotionSupported()) {
			GLFW.glfwSetInputMode(h, GLFW.GLFW_RAW_MOUSE_MOTION, grab ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
		}
		if (!grab) GLFW.glfwSetCursorPos(h, windowWidth() / 2.0, windowHeight() / 2.0);
	}

	public boolean isCursorGrabbed() {
		return cursorGrabbed;
	}

	public String clipboard() {
		String s = GLFW.glfwGetClipboardString(handle());
		return s == null ? "" : s;
	}

	public void setClipboard(String text) {
		GLFW.glfwSetClipboardString(handle(), text);
	}

	public void requestQuit() {
		Minecraft.getInstance().stop();
	}

	public void setVsync(boolean vsync) {
		window().updateVsync(vsync);
	}

	public void setFramerateLimit(int fps) {
		window().setFramerateLimit(fps);
	}

	public WindowMode windowMode() {
		return currentMode;
	}

	public void setTitle(String title) {
		window().setTitle(title);
	}

	/** Lists monitor names for the display settings page. */
	public List<String> monitors() {
		List<String> out = new ArrayList<>();
		var ptr = GLFW.glfwGetMonitors();
		if (ptr == null) return out;
		for (int i = 0; i < ptr.limit(); i++) {
			String n = GLFW.glfwGetMonitorName(ptr.get(i));
			out.add((i + 1) + ": " + (n == null ? "Monitor" : n));
		}
		return out;
	}

	/** Applies a window mode on the given monitor index. Width/height are used for windowed and fullscreen modes. */
	public void applyWindowMode(WindowMode mode, int monitorIndex, int width, int height, int refreshRate) {
		long h = handle();
		var monitors = GLFW.glfwGetMonitors();
		long monitor = GLFW.glfwGetPrimaryMonitor();
		if (monitors != null && monitorIndex >= 0 && monitorIndex < monitors.limit()) monitor = monitors.get(monitorIndex);
		if (monitor == 0L) return;
		GLFWVidMode vid = GLFW.glfwGetVideoMode(monitor);
		if (vid == null) return;
		if (currentMode == WindowMode.WINDOWED) {
			try (MemoryStack st = MemoryStack.stackPush()) {
				var x = st.mallocInt(1);
				var y = st.mallocInt(1);
				GLFW.glfwGetWindowPos(h, x, y);
				savedX = x.get(0);
				savedY = y.get(0);
				var w = st.mallocInt(1);
				var hh = st.mallocInt(1);
				GLFW.glfwGetWindowSize(h, w, hh);
				savedW = w.get(0);
				savedH = hh.get(0);
			}
		}
		int[] mx = new int[1], my = new int[1];
		GLFW.glfwGetMonitorPos(monitor, mx, my);
		switch (mode) {
			case FULLSCREEN -> {
				int w = width > 0 ? width : vid.width();
				int hh = height > 0 ? height : vid.height();
				GLFW.glfwSetWindowMonitor(h, monitor, 0, 0, w, hh, refreshRate > 0 ? refreshRate : vid.refreshRate());
			}
			case BORDERLESS -> {
				GLFW.glfwSetWindowMonitor(h, 0L, mx[0], my[0], vid.width(), vid.height(), GLFW.GLFW_DONT_CARE);
				GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
				GLFW.glfwSetWindowPos(h, mx[0], my[0]);
				GLFW.glfwSetWindowSize(h, vid.width(), vid.height());
			}
			case WINDOWED -> {
				int w = width > 0 ? Math.min(width, vid.width()) : savedW;
				int hh = height > 0 ? Math.min(height, vid.height()) : savedH;
				GLFW.glfwSetWindowMonitor(h, 0L, mx[0] + (vid.width() - w) / 2, my[0] + (vid.height() - hh) / 2, w, hh, GLFW.GLFW_DONT_CARE);
				GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
			}
		}
		currentMode = mode;
	}

	/** Sets the window icon from RGBA pixel data (rows top to bottom). */
	public void setIcon(int size, ByteBuffer rgba) {
		try (GLFWImage.Buffer images = GLFWImage.malloc(1)) {
			images.position(0).width(size).height(size).pixels(rgba);
			GLFW.glfwSetWindowIcon(handle(), images);
		} catch (RuntimeException e) {
			// Some platforms (Wayland, macOS) do not support window icons; that is not an error.
		}
	}
}
