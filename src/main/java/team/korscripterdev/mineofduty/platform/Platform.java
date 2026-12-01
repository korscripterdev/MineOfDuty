package team.korscripterdev.mineofduty.platform;

import java.util.Locale;

/** Operating-system and CPU detection used by the platform abstraction layer. */
public final class Platform {
	public enum Os { WINDOWS, MACOS, LINUX, OTHER }

	public enum Arch { X86_64, ARM64, X86, ARM32, OTHER }

	public enum SessionType { WIN32, COCOA, X11, WAYLAND, UNKNOWN }

	private static final Os OS = detectOs(System.getProperty("os.name", ""));
	private static final Arch ARCH = detectArch(System.getProperty("os.arch", ""));

	private Platform() {
	}

	public static Os os() {
		return OS;
	}

	public static Arch arch() {
		return ARCH;
	}

	public static Os detectOs(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.contains("win")) return Os.WINDOWS;
		if (n.contains("mac") || n.contains("darwin")) return Os.MACOS;
		if (n.contains("linux") || n.contains("nux") || n.contains("bsd")) return Os.LINUX;
		return Os.OTHER;
	}

	public static Arch detectArch(String arch) {
		String a = arch.toLowerCase(Locale.ROOT);
		if (a.equals("amd64") || a.equals("x86_64") || a.equals("x64")) return Arch.X86_64;
		if (a.equals("aarch64") || a.equals("arm64")) return Arch.ARM64;
		if (a.equals("x86") || a.equals("i386") || a.equals("i686")) return Arch.X86;
		if (a.startsWith("arm")) return Arch.ARM32;
		return Arch.OTHER;
	}

	/** Linux display server; GLFW 3.3 in Minecraft 1.20.1 runs through X11/XWayland. */
	public static SessionType sessionType() {
		return switch (OS) {
			case WINDOWS -> SessionType.WIN32;
			case MACOS -> SessionType.COCOA;
			case LINUX -> {
				String t = System.getenv("XDG_SESSION_TYPE");
				if (t != null && t.equalsIgnoreCase("wayland")) yield SessionType.WAYLAND;
				if (System.getenv("WAYLAND_DISPLAY") != null && System.getenv("DISPLAY") == null) yield SessionType.WAYLAND;
				yield System.getenv("DISPLAY") != null ? SessionType.X11 : SessionType.UNKNOWN;
			}
			default -> SessionType.UNKNOWN;
		};
	}

	/** macOS caps core contexts at 4.1 and has no compute or timer-query guarantees. */
	public static boolean isMac() {
		return OS == Os.MACOS;
	}

	public static String describe() {
		return OS + "/" + ARCH + " (" + System.getProperty("os.name") + " " + System.getProperty("os.version") + ", Java " + System.getProperty("java.version") + ")";
	}
}
