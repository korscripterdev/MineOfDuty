package team.korscripterdev.mineofduty.util;

import java.nio.file.Path;
import java.util.regex.Pattern;

/** Validation for user-supplied names and paths (map imports, save slot names, asset references). */
public final class SafePaths {
	private static final Pattern SAFE_NAME = Pattern.compile("[\\p{L}\\p{N} _\\-.()]{1,64}");
	private static final Pattern RESOURCE_REF = Pattern.compile("[a-z0-9_\\-./]{1,128}");

	private SafePaths() {
	}

	/** True for a single file-name component without separators, traversal or reserved device names. */
	public static boolean isSafeName(String name) {
		if (name == null || !SAFE_NAME.matcher(name).matches()) return false;
		if (name.equals(".") || name.equals("..") || name.startsWith(".") || name.endsWith(".") || name.endsWith(" ")) return false;
		String upper = name.toUpperCase(java.util.Locale.ROOT);
		int dot = upper.indexOf('.');
		String base = dot >= 0 ? upper.substring(0, dot) : upper;
		return !base.matches("CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9]");
	}

	/** Converts arbitrary display text into a safe file name. */
	public static String sanitize(String name) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < name.length() && sb.length() < 48; i++) {
			char c = name.charAt(i);
			sb.append(Character.isLetterOrDigit(c) || c == '-' || c == '_' ? c : '_');
		}
		String s = sb.toString();
		return s.isEmpty() || !isSafeName(s) ? "unnamed" : s;
	}

	/** Resolves {@code child} under {@code base}, refusing anything that escapes {@code base}. */
	public static Path resolveInside(Path base, String child) {
		Path b = base.toAbsolutePath().normalize();
		Path r = b.resolve(child).normalize();
		if (!r.startsWith(b) || r.equals(b)) throw new IllegalArgumentException("Path escapes its directory: " + child);
		return r;
	}

	/** Asset references inside map files must be relative lowercase resource paths without traversal. */
	public static boolean isSafeResourceRef(String ref) {
		return ref != null && RESOURCE_REF.matcher(ref).matches() && !ref.contains("..") && !ref.startsWith("/");
	}
}
