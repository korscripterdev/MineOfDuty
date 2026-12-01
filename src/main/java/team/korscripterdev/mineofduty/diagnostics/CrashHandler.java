package team.korscripterdev.mineofduty.diagnostics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.platform.GamePaths;
import team.korscripterdev.mineofduty.platform.Platform;
import team.korscripterdev.mineofduty.util.AtomicFiles;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

/**
 * Writes crash reports and tracks unclean shutdowns. A sentinel file exists while the game runs; if it
 * is still present at the next launch the previous session ended abnormally and safe mode is offered.
 */
public final class CrashHandler {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Crash");
	private final GamePaths paths;
	private boolean previousSessionCrashed;
	private Supplier<String> contextProvider = () -> "";

	public CrashHandler(GamePaths paths) {
		this.paths = paths;
	}

	public void setContextProvider(Supplier<String> p) {
		contextProvider = p;
	}

	public void markSessionStart() {
		Path s = paths.runningSentinel();
		previousSessionCrashed = Files.exists(s);
		try {
			AtomicFiles.writeString(s, LocalDateTime.now().toString());
		} catch (IOException e) {
			LOG.warn("Cannot write session sentinel: {}", e.getMessage());
		}
	}

	public void markCleanShutdown() {
		try {
			Files.deleteIfExists(paths.runningSentinel());
		} catch (IOException e) {
			LOG.warn("Cannot remove session sentinel: {}", e.getMessage());
		}
	}

	public boolean previousSessionCrashed() {
		return previousSessionCrashed;
	}

	/** Writes a report and returns its path (or null when writing failed). */
	public Path report(String where, Throwable t) {
		String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
		Path file = paths.logs().resolve("crash-" + stamp + ".txt");
		StringWriter sw = new StringWriter();
		PrintWriter pw = new PrintWriter(sw);
		pw.println("Mine of Duty crash report");
		pw.println("Time: " + LocalDateTime.now());
		pw.println("Where: " + where);
		pw.println("Platform: " + Platform.describe());
		String ctx;
		try {
			ctx = contextProvider.get();
		} catch (RuntimeException e) {
			ctx = "(context unavailable: " + e + ")";
		}
		pw.println(ctx);
		pw.println();
		t.printStackTrace(pw);
		pw.flush();
		LOG.error("Crash in {}", where, t);
		try {
			Files.createDirectories(paths.logs());
			AtomicFiles.writeString(file, sw.toString());
			return file;
		} catch (IOException e) {
			LOG.error("Cannot write crash report: {}", e.getMessage());
			return null;
		}
	}

	public static String summary(Throwable t) {
		StringBuilder sb = new StringBuilder();
		Throwable c = t;
		int depth = 0;
		while (c != null && depth < 4) {
			if (depth > 0) sb.append("\n← ");
			sb.append(c.getClass().getSimpleName()).append(": ").append(c.getMessage());
			c = c.getCause();
			depth++;
		}
		return sb.toString();
	}
}
