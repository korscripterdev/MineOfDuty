package team.korscripterdev.mineofduty.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.lwjgl.system.MemoryUtil;

/**
 * Reads bundled game resources from {@code assets/mineofduty/} inside the JAR. An optional override
 * directory (developer hot reload) is checked first so shaders and data can be edited without a rebuild.
 */
public final class Resources {
	private static final String ROOT = "/assets/mineofduty/";
	private static volatile Path overrideDir;

	private Resources() {
	}

	public static void setOverrideDir(Path dir) {
		overrideDir = dir;
	}

	public static Path overrideDir() {
		return overrideDir;
	}

	public static InputStream open(String path) throws IOException {
		Path o = overrideDir;
		if (o != null) {
			Path f = o.resolve(path).normalize();
			if (f.startsWith(o) && Files.isRegularFile(f)) return Files.newInputStream(f);
		}
		InputStream in = Resources.class.getResourceAsStream(ROOT + path);
		if (in == null) throw new IOException("Missing game resource: " + path);
		return in;
	}

	public static boolean exists(String path) {
		Path o = overrideDir;
		if (o != null && Files.isRegularFile(o.resolve(path))) return true;
		return Resources.class.getResource(ROOT + path) != null;
	}

	public static byte[] readBytes(String path) throws IOException {
		try (InputStream in = open(path)) {
			return in.readAllBytes();
		}
	}

	public static String readString(String path) throws IOException {
		return new String(readBytes(path), StandardCharsets.UTF_8);
	}

	/** Loads a resource into a native buffer. Caller must free with {@link MemoryUtil#memFree}. */
	public static ByteBuffer readNative(String path) throws IOException {
		byte[] data = readBytes(path);
		ByteBuffer buf = MemoryUtil.memAlloc(data.length);
		buf.put(data).flip();
		return buf;
	}

	/** Reads an index file listing resource names, one per line ('#' comments allowed). */
	public static List<String> readIndex(String path) throws IOException {
		List<String> out = new ArrayList<>();
		for (String line : readString(path).split("\\R")) {
			String t = line.trim();
			if (!t.isEmpty() && !t.startsWith("#")) out.add(t);
		}
		return out;
	}
}
