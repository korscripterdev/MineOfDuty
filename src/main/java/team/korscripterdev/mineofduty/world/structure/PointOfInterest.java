package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.math.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Gameplay anchor placed by world generation: loot containers, records, spawn points, story triggers,
 * boss arenas, beds, elevators. Gameplay systems turn these into interactables and actors.
 */
public final class PointOfInterest {
	public enum Type { LOOT, SYRINGE_CASE, RECORD, TERMINAL, NPC_SPAWN, ZOMBIE_SPAWN, BOSS_ARENA, TRIGGER, BED, STASH, ELEVATOR, ORB, CAMPFIRE, LANDMARK }

	public final String id;
	public final Type type;
	public final Vec3 position;
	public final float yaw;
	public final Map<String, String> data = new HashMap<>();

	public PointOfInterest(String id, Type type, Vec3 position, float yaw) {
		this.id = id;
		this.type = type;
		this.position = position;
		this.yaw = yaw;
	}

	public PointOfInterest with(String key, String value) {
		data.put(key, value);
		return this;
	}

	public String get(String key, String def) {
		return data.getOrDefault(key, def);
	}

	public float getFloat(String key, float def) {
		try {
			return Float.parseFloat(data.getOrDefault(key, String.valueOf(def)));
		} catch (NumberFormatException e) {
			return def;
		}
	}
}
