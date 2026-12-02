package team.korscripterdev.mineofduty.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.util.Json;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A user map: a layer of placed props and gameplay markers on top of the generated world, plus the
 * time of day and weather it starts with. Stored as JSON (see docs/MAP_FORMAT.md). Loading validates
 * every field so a hand-edited or hostile file cannot inject unknown assets or absurd values.
 */
public final class MapDocument {
	public static final String FORMAT = "mineofduty-map";
	public static final int VERSION = 1;
	public static final int MAX_OBJECTS = 4000;
	public static final int MAX_MARKERS = 400;
	public static final float WORLD_LIMIT = 4096f;
	public static final float MIN_SCALE = 0.25f, MAX_SCALE = 4f;
	public static final Set<String> MARKER_TYPES = Set.of("spawn", "survivor", "walker", "runner", "bloater", "lurker", "glimmer");
	public static final Set<String> WEATHERS = Set.of("CLEAR", "CLOUDY", "RAIN", "STORM", "FOG", "SNOW");

	public record Placement(String prop, float x, float y, float z, float yaw, float scale) {
	}

	public record Marker(String type, float x, float y, float z, float yaw) {
	}

	public String name = "";
	public String author = "";
	public String description = "";
	public float timeOfDay = 10f;
	public String weather = "CLEAR";
	public final List<Placement> objects = new ArrayList<>();
	public final List<Marker> markers = new ArrayList<>();

	/** The player spawn marker, if the map has one. */
	public Marker spawn() {
		for (Marker m : markers) if (m.type().equals("spawn")) return m;
		return null;
	}

	public JsonObject toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("format", FORMAT);
		o.addProperty("version", VERSION);
		o.addProperty("name", name);
		o.addProperty("author", author);
		o.addProperty("description", description);
		o.addProperty("timeOfDay", timeOfDay);
		o.addProperty("weather", weather);
		JsonArray objs = new JsonArray();
		for (Placement p : objects) {
			JsonObject j = new JsonObject();
			j.addProperty("prop", p.prop());
			j.addProperty("x", p.x());
			j.addProperty("y", p.y());
			j.addProperty("z", p.z());
			j.addProperty("yaw", p.yaw());
			j.addProperty("scale", p.scale());
			objs.add(j);
		}
		o.add("objects", objs);
		JsonArray mk = new JsonArray();
		for (Marker m : markers) {
			JsonObject j = new JsonObject();
			j.addProperty("type", m.type());
			j.addProperty("x", m.x());
			j.addProperty("y", m.y());
			j.addProperty("z", m.z());
			j.addProperty("yaw", m.yaw());
			mk.add(j);
		}
		o.add("markers", mk);
		return o;
	}

	/**
	 * Parses and validates a map. {@code knownProp} decides which prop names exist in this build.
	 * Throws with a readable message on the first problem.
	 */
	public static MapDocument fromJson(JsonObject o, Predicate<String> knownProp) throws IOException {
		if (!FORMAT.equals(Json.str(o, "format", ""))) throw new IOException("not a Mine of Duty map");
		int version = Json.integer(o, "version", 0);
		if (version < 1 || version > VERSION) throw new IOException("unsupported map version " + version);
		MapDocument d = new MapDocument();
		d.name = text(o, "name", 64);
		d.author = text(o, "author", 64);
		d.description = text(o, "description", 600);
		d.timeOfDay = finite(Json.num(o, "timeOfDay", 10f), "timeOfDay");
		if (d.timeOfDay < 0 || d.timeOfDay >= 24) throw new IOException("timeOfDay must be within 0..24");
		d.weather = Json.str(o, "weather", "CLEAR").toUpperCase(Locale.ROOT);
		if (!WEATHERS.contains(d.weather)) throw new IOException("unknown weather " + d.weather);
		JsonArray objs = Json.arr(o, "objects");
		if (objs.size() > MAX_OBJECTS) throw new IOException("too many objects (" + objs.size() + " > " + MAX_OBJECTS + ")");
		for (JsonElement e : objs) {
			JsonObject j = e.getAsJsonObject();
			String prop = Json.str(j, "prop", "");
			if (!knownProp.test(prop)) throw new IOException("unknown prop '" + prop + "'");
			float scale = finite(Json.num(j, "scale", 1f), "scale");
			if (scale < MIN_SCALE || scale > MAX_SCALE) throw new IOException("prop scale out of range: " + scale);
			d.objects.add(new Placement(prop, coord(j, "x"), coord(j, "y"), coord(j, "z"), finite(Json.num(j, "yaw", 0), "yaw"), scale));
		}
		JsonArray mk = Json.arr(o, "markers");
		if (mk.size() > MAX_MARKERS) throw new IOException("too many markers");
		int spawns = 0;
		for (JsonElement e : mk) {
			JsonObject j = e.getAsJsonObject();
			String type = Json.str(j, "type", "");
			if (!MARKER_TYPES.contains(type)) throw new IOException("unknown marker type '" + type + "'");
			if (type.equals("spawn") && ++spawns > 1) throw new IOException("a map can only have one spawn");
			d.markers.add(new Marker(type, coord(j, "x"), coord(j, "y"), coord(j, "z"), finite(Json.num(j, "yaw", 0), "yaw")));
		}
		return d;
	}

	private static String text(JsonObject o, String key, int max) throws IOException {
		String s = Json.str(o, key, "");
		if (s.length() > max) throw new IOException(key + " is longer than " + max + " characters");
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (Character.isISOControl(c) && c != '\n') throw new IOException(key + " contains control characters");
		}
		return s;
	}

	private static float coord(JsonObject j, String key) throws IOException {
		float v = finite(Json.num(j, key, Float.NaN), key);
		if (Math.abs(v) > WORLD_LIMIT) throw new IOException(key + " outside the world: " + v);
		return v;
	}

	private static float finite(float v, String what) throws IOException {
		if (!Float.isFinite(v)) throw new IOException(what + " is not a number");
		return v;
	}
}
