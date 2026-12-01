package team.korscripterdev.mineofduty.localization;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.util.Json;
import team.korscripterdev.mineofduty.util.Resources;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Localized strings from {@code assets/mineofduty/lang/<code>.json}. Keys missing in the active language
 * fall back to English, then to the key itself, so untranslated text never crashes the UI. Adding a
 * language only requires a new JSON file and an entry in {@code lang/languages.json}.
 */
public final class Lang {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Lang");
	public static final String FALLBACK = "en_us";

	public record Language(String code, String name) {
	}

	private final Map<String, String> active = new HashMap<>();
	private final Map<String, String> fallback = new HashMap<>();
	private String code = FALLBACK;
	private List<Language> languages = List.of(new Language("ko_kr", "한국어"), new Language("en_us", "English"));

	public void load(String languageCode) {
		try {
			JsonObject idx = Json.parse(Resources.open("lang/languages.json")).getAsJsonObject();
			languages = Json.arr(idx, "languages").asList().stream()
					.map(JsonElement::getAsJsonObject)
					.map(o -> new Language(Json.str(o, "code", "en_us"), Json.str(o, "name", "English")))
					.toList();
		} catch (IOException | RuntimeException e) {
			LOG.warn("Language index unreadable, using built-in list: {}", e.getMessage());
		}
		fallback.clear();
		read(FALLBACK, fallback);
		active.clear();
		code = languages.stream().anyMatch(l -> l.code().equals(languageCode)) ? languageCode : FALLBACK;
		if (!code.equals(FALLBACK)) read(code, active);
	}

	private static void read(String code, Map<String, String> into) {
		try {
			JsonObject o = Json.parse(Resources.open("lang/" + code + ".json")).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : o.entrySet()) {
				if (e.getValue().isJsonPrimitive()) into.put(e.getKey(), e.getValue().getAsString());
			}
		} catch (IOException | RuntimeException e) {
			LOG.error("Failed to load language {}: {}", code, e.getMessage());
		}
	}

	public String code() {
		return code;
	}

	public boolean isKorean() {
		return code.startsWith("ko");
	}

	public List<Language> languages() {
		return languages;
	}

	public boolean has(String key) {
		return active.containsKey(key) || fallback.containsKey(key);
	}

	public String get(String key) {
		String s = active.get(key);
		if (s == null) s = fallback.get(key);
		return s == null ? key : s;
	}

	/** Formats {@code {0}}, {@code {1}}... placeholders. */
	public String get(String key, Object... args) {
		String s = get(key);
		for (int i = 0; i < args.length; i++) s = s.replace("{" + i + "}", String.valueOf(args[i]));
		return s;
	}

	/** Every string of the active language (used to prewarm glyphs during loading). */
	public String allText() {
		StringBuilder sb = new StringBuilder();
		for (String v : active.values()) sb.append(v);
		for (String v : fallback.values()) sb.append(v);
		return sb.toString();
	}
}
