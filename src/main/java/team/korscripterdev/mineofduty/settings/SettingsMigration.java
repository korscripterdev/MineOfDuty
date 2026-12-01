package team.korscripterdev.mineofduty.settings;

import com.google.gson.JsonObject;

/** Upgrades settings JSON from older versions in place before it is deserialized. */
public final class SettingsMigration {
	private SettingsMigration() {
	}

	/** Returns the version the JSON was migrated to. */
	public static int migrate(JsonObject root) {
		int v = root.has("version") && root.get("version").isJsonPrimitive() ? root.get("version").getAsInt() : 1;
		if (v < 2) {
			// v1 stored a single "volume" and "sensitivity" at the root.
			JsonObject audio = root.has("audio") && root.get("audio").isJsonObject() ? root.getAsJsonObject("audio") : new JsonObject();
			if (root.has("volume")) audio.addProperty("master", root.get("volume").getAsFloat());
			root.add("audio", audio);
			JsonObject controls = root.has("controls") && root.get("controls").isJsonObject() ? root.getAsJsonObject("controls") : new JsonObject();
			if (root.has("sensitivity")) controls.addProperty("mouseSensitivity", root.get("sensitivity").getAsFloat());
			root.add("controls", controls);
			root.remove("volume");
			root.remove("sensitivity");
			v = 2;
		}
		if (v < 3) {
			// v2 kept FOV in radians.
			if (root.has("controls") && root.get("controls").isJsonObject()) {
				JsonObject c = root.getAsJsonObject("controls");
				if (c.has("fov")) {
					float f = c.get("fov").getAsFloat();
					if (f < 4f) c.addProperty("fov", (float) Math.toDegrees(f));
				}
			}
			v = 3;
		}
		root.addProperty("version", v);
		return v;
	}
}
