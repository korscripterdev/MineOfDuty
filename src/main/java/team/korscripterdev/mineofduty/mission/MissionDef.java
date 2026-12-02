package team.korscripterdev.mineofduty.mission;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Parsed mission definition from {@code missions/*.json}. */
public final class MissionDef {
	public enum Kind { MAIN, SIDE, HIDDEN, COMPANION, RESCUE }

	/** An action executed by the story (set a flag, give an item, start a mission, ...). */
	public record Action(String type, Map<String, String> args) {
		public String arg(String k, String def) {
			return args.getOrDefault(k, def);
		}
	}

	public record Objective(String id, String type, Map<String, String> params, int count, boolean optional, String textKo, String textEn) {
		public String param(String k, String def) {
			return params.getOrDefault(k, def);
		}

		public String text(boolean korean) {
			return korean ? textKo : textEn;
		}
	}

	public record Stage(String id, boolean any, List<Objective> objectives, List<Action> onComplete) {
	}

	public final String id;
	public final Kind kind;
	public final String titleKo, titleEn, summaryKo, summaryEn;
	public final boolean autoStart;
	public final List<String> requires = new ArrayList<>();
	public final List<Stage> stages = new ArrayList<>();
	public final List<Action> onStart = new ArrayList<>();
	public final List<Action> onComplete = new ArrayList<>();
	public final List<Map<String, String>> failIf = new ArrayList<>();
	public final int order;

	public MissionDef(JsonObject o, int order) {
		this.order = order;
		id = Json.str(o, "id", "");
		if (id.isEmpty()) throw new IllegalArgumentException("mission without id");
		kind = Kind.valueOf(Json.str(o, "kind", "SIDE"));
		JsonObject t = Json.obj(o, "title"), s = Json.obj(o, "summary");
		titleKo = Json.str(t, "ko", id);
		titleEn = Json.str(t, "en", id);
		summaryKo = Json.str(s, "ko", "");
		summaryEn = Json.str(s, "en", "");
		autoStart = Json.bool(o, "autoStart", false);
		requires.addAll(Json.strings(o, "requires"));
		onStart.addAll(actions(Json.arr(o, "onStart")));
		onComplete.addAll(actions(Json.arr(o, "onComplete")));
		for (JsonElement f : Json.arr(o, "failIf")) failIf.add(map(f.getAsJsonObject()));
		int si = 0;
		for (JsonElement se : Json.arr(o, "stages")) {
			JsonObject so = se.getAsJsonObject();
			List<Objective> objs = new ArrayList<>();
			int oi = 0;
			for (JsonElement oe : Json.arr(so, "objectives")) {
				JsonObject ob = oe.getAsJsonObject();
				Map<String, String> params = map(ob);
				JsonObject text = Json.obj(ob, "text");
				objs.add(new Objective(Json.str(ob, "id", "o" + oi), Json.str(ob, "type", "flag"), params, Json.integer(ob, "count", 1), Json.bool(ob, "optional", false),
						Json.str(text, "ko", ""), Json.str(text, "en", "")));
				oi++;
			}
			if (objs.isEmpty()) throw new IllegalArgumentException("mission " + id + " stage " + si + " has no objectives");
			stages.add(new Stage(Json.str(so, "id", "s" + si), "any".equals(Json.str(so, "mode", "all")), objs, actions(Json.arr(so, "onComplete"))));
			si++;
		}
		if (stages.isEmpty()) throw new IllegalArgumentException("mission " + id + " has no stages");
	}

	private static Map<String, String> map(JsonObject o) {
		Map<String, String> m = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : o.entrySet()) {
			if (e.getValue().isJsonPrimitive()) m.put(e.getKey(), e.getValue().getAsString());
		}
		return m;
	}

	private static List<Action> actions(com.google.gson.JsonArray arr) {
		List<Action> out = new ArrayList<>();
		for (JsonElement e : arr) {
			JsonObject o = e.getAsJsonObject();
			out.add(new Action(Json.str(o, "do", ""), map(o)));
		}
		return out;
	}

	public String title(boolean korean) {
		return korean ? titleKo : titleEn;
	}

	public String summary(boolean korean) {
		return korean ? summaryKo : summaryEn;
	}
}
