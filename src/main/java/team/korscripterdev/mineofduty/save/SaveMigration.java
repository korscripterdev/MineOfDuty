package team.korscripterdev.mineofduty.save;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Upgrades older save JSON to the current layout before deserialization. */
public final class SaveMigration {
	private SaveMigration() {
	}

	public static int migrate(JsonObject root) {
		int v = root.has("version") ? root.get("version").getAsInt() : 1;
		if (v < 2) {
			// v1 had no boss table and stored the dialogue log under "log"
			if (!root.has("bosses")) root.add("bosses", new JsonObject());
			if (root.has("log") && !root.has("dialogueLog")) {
				root.add("dialogueLog", root.get("log"));
				root.remove("log");
			}
			if (!root.has("dialogueLog")) root.add("dialogueLog", new JsonArray());
			v = 2;
		}
		root.addProperty("version", v);
		return v;
	}
}
