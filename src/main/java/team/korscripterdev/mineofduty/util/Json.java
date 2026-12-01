package team.korscripterdev.mineofduty.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Gson helpers with defensive accessors so malformed data files degrade gracefully. */
public final class Json {
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeSpecialFloatingPointValues().create();

	private Json() {
	}

	public static JsonElement parse(InputStream in) throws IOException {
		try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(r);
		} catch (RuntimeException e) {
			throw new IOException("Invalid JSON: " + e.getMessage(), e);
		}
	}

	public static JsonObject parseObject(String text) {
		return JsonParser.parseString(text).getAsJsonObject();
	}

	public static String str(JsonObject o, String key, String def) {
		JsonElement e = o == null ? null : o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
	}

	public static float num(JsonObject o, String key, float def) {
		JsonElement e = o == null ? null : o.get(key);
		try {
			return e != null && e.isJsonPrimitive() ? e.getAsFloat() : def;
		} catch (NumberFormatException ex) {
			return def;
		}
	}

	public static int integer(JsonObject o, String key, int def) {
		JsonElement e = o == null ? null : o.get(key);
		try {
			return e != null && e.isJsonPrimitive() ? e.getAsInt() : def;
		} catch (NumberFormatException ex) {
			return def;
		}
	}

	public static boolean bool(JsonObject o, String key, boolean def) {
		JsonElement e = o == null ? null : o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : def;
	}

	public static JsonObject obj(JsonObject o, String key) {
		JsonElement e = o == null ? null : o.get(key);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
	}

	public static JsonArray arr(JsonObject o, String key) {
		JsonElement e = o == null ? null : o.get(key);
		return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
	}

	public static List<String> strings(JsonObject o, String key) {
		List<String> out = new ArrayList<>();
		for (JsonElement e : arr(o, key)) if (e.isJsonPrimitive()) out.add(e.getAsString());
		return out;
	}

	public static float[] floats(JsonObject o, String key, float[] def) {
		JsonArray a = arr(o, key);
		if (a.size() != def.length) return def.clone();
		float[] out = new float[a.size()];
		for (int i = 0; i < out.length; i++) {
			try {
				out[i] = a.get(i).getAsFloat();
			} catch (RuntimeException e) {
				return def.clone();
			}
		}
		return out;
	}
}
