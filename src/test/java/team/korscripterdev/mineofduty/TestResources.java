package team.korscripterdev.mineofduty;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads the game's real resource files during tests. */
public final class TestResources {
	private TestResources() {
	}

	public static Path root() {
		return Path.of(System.getProperty("mineofduty.resources", "src/main/resources"));
	}

	public static Path asset(String rel) {
		return root().resolve("assets/mineofduty").resolve(rel);
	}

	public static String text(String rel) {
		try {
			return Files.readString(asset(rel), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public static JsonObject json(String rel) {
		return JsonParser.parseString(text(rel)).getAsJsonObject();
	}
}
