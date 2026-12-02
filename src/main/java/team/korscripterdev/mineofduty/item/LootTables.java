package team.korscripterdev.mineofduty.item;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Weighted loot tables ({@code items/loot.json}). Rolls are deterministic per container id and seed. */
public final class LootTables {
	private record Entry(String item, int min, int max, float weight) {
	}

	private record Table(int rolls, List<Entry> entries) {
	}

	private final Map<String, Table> tables = new HashMap<>();

	public LootTables(JsonObject root, ItemRegistry items) {
		for (Map.Entry<String, JsonElement> e : Json.obj(root, "tables").entrySet()) {
			JsonObject t = e.getValue().getAsJsonObject();
			List<Entry> entries = new ArrayList<>();
			for (JsonElement ee : Json.arr(t, "entries")) {
				JsonObject o = ee.getAsJsonObject();
				String item = Json.str(o, "item", "");
				if (!items.has(item)) throw new IllegalArgumentException("loot table " + e.getKey() + " references unknown item " + item);
				entries.add(new Entry(item, Json.integer(o, "min", 1), Json.integer(o, "max", 1), Json.num(o, "weight", 1f)));
			}
			tables.put(e.getKey(), new Table(Json.integer(t, "rolls", 2), entries));
		}
	}

	public boolean has(String table) {
		return tables.containsKey(table);
	}

	public Map<String, Integer> roll(String table, long seed) {
		Map<String, Integer> out = new HashMap<>();
		Table t = tables.get(table);
		if (t == null) return out;
		Rng rng = new Rng(seed);
		float total = 0;
		for (Entry e : t.entries) total += e.weight;
		for (int r = 0; r < t.rolls; r++) {
			float pick = rng.nextFloat() * total;
			for (Entry e : t.entries) {
				pick -= e.weight;
				if (pick <= 0) {
					out.merge(e.item, rng.range(e.min, e.max), Integer::sum);
					break;
				}
			}
		}
		return out;
	}
}
