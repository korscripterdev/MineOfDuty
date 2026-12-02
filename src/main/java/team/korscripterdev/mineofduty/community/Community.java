package team.korscripterdev.mineofduty.community;

import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A survivor group with a base, members with roles, shared resources, morale, trust towards the player
 * and goals that change as it grows.
 */
public final class Community {
	public final String id;
	public final String nameKo;
	public final String nameEn;
	public final Vec3 center = new Vec3();
	public final List<String> members = new ArrayList<>();
	public final Map<String, String> roles = new LinkedHashMap<>();
	public float food = 20f;
	public float medicine = 4f;
	public float scrap = 10f;
	public float morale = 0.6f;
	public float trustPlayer = 0.5f;
	/** Development level of the base (0..5): shelters, greenhouse, workshop, infirmary, radio, wall. */
	public int development = 1;
	public float developmentProgress;
	public String goal = "survive";
	public final List<String> log = new ArrayList<>();
	public boolean playerHome;

	public Community(String id, String nameKo, String nameEn, float x, float y, float z) {
		this.id = id;
		this.nameKo = nameKo;
		this.nameEn = nameEn;
		center.set(x, y, z);
	}

	public String name(boolean korean) {
		return korean ? nameKo : nameEn;
	}

	public int size() {
		return members.size();
	}

	public void addLog(String entry) {
		log.add(entry);
		if (log.size() > 60) log.remove(0);
	}
}
