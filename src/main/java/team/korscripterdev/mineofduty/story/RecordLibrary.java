package team.korscripterdev.mineofduty.story;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.util.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** Research logs, terminals and recorded messages found in the world ({@code story/records.json}). */
public final class RecordLibrary {
	public record Record(String id, String titleKo, String titleEn, String authorKo, String authorEn, String bodyKo, String bodyEn, String flag) {
		public String title(boolean korean) {
			return korean ? titleKo : titleEn;
		}

		public String author(boolean korean) {
			return korean ? authorKo : authorEn;
		}

		public String body(boolean korean) {
			return korean ? bodyKo : bodyEn;
		}
	}

	private final Map<String, Record> records = new LinkedHashMap<>();

	public RecordLibrary(JsonObject root) {
		for (JsonElement e : Json.arr(root, "records")) {
			JsonObject o = e.getAsJsonObject();
			JsonObject t = Json.obj(o, "title"), a = Json.obj(o, "author"), b = Json.obj(o, "body");
			Record r = new Record(Json.str(o, "id", ""), Json.str(t, "ko", ""), Json.str(t, "en", ""), Json.str(a, "ko", ""), Json.str(a, "en", ""),
					Json.str(b, "ko", ""), Json.str(b, "en", ""), Json.str(o, "flag", ""));
			if (r.id().isEmpty()) throw new IllegalArgumentException("record without id");
			records.put(r.id(), r);
		}
	}

	public Record get(String id) {
		return records.get(id);
	}

	public Map<String, Record> all() {
		return records;
	}
}
