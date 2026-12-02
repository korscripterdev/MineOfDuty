package team.korscripterdev.mineofduty.item;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Item definitions loaded from {@code items/items.json}. */
public final class ItemRegistry {
	public enum Category { WEAPON, AMMO, MEDICAL, CURE, FOOD, MATERIAL, TOOL, KEY, RELIC }

	public record ItemDef(String id, String nameKo, String nameEn, String descKo, String descEn, Category category, int maxStack, float weight,
			boolean storyProtected, String icon, int color, String useEffect, float useValue, String slot) {
		public String name(boolean korean) {
			return korean ? nameKo : nameEn;
		}

		public String description(boolean korean) {
			return korean ? descKo : descEn;
		}

		public boolean usable() {
			return !useEffect.isEmpty();
		}
	}

	private final Map<String, ItemDef> items = new LinkedHashMap<>();

	public ItemRegistry(JsonObject root) {
		for (JsonElement e : Json.arr(root, "items")) {
			JsonObject o = e.getAsJsonObject();
			String id = Json.str(o, "id", "");
			if (id.isEmpty()) throw new IllegalArgumentException("item without id");
			JsonObject name = Json.obj(o, "name"), desc = Json.obj(o, "description");
			Category cat;
			try {
				cat = Category.valueOf(Json.str(o, "category", "MATERIAL"));
			} catch (IllegalArgumentException ex) {
				throw new IllegalArgumentException("item " + id + " has unknown category");
			}
			int color;
			try {
				color = Integer.parseInt(Json.str(o, "color", "B8B8B8"), 16);
			} catch (NumberFormatException ex) {
				color = 0xB8B8B8;
			}
			ItemDef def = new ItemDef(id, Json.str(name, "ko", id), Json.str(name, "en", id), Json.str(desc, "ko", ""), Json.str(desc, "en", ""), cat,
					Json.integer(o, "maxStack", 1), Json.num(o, "weight", 0.1f), Json.bool(o, "storyProtected", false), Json.str(o, "icon", "BOX"), color,
					Json.str(o, "use", ""), Json.num(o, "value", 0f), Json.str(o, "slot", ""));
			if (items.put(id, def) != null) throw new IllegalArgumentException("duplicate item " + id);
		}
	}

	public ItemDef get(String id) {
		ItemDef d = items.get(id);
		if (d == null) throw new IllegalArgumentException("unknown item " + id);
		return d;
	}

	public boolean has(String id) {
		return items.containsKey(id);
	}

	public List<ItemDef> all() {
		return new ArrayList<>(items.values());
	}
}
