package team.korscripterdev.mineofduty.world.region;

/**
 * Named area of the world. Regions drive terrain shaping (flattening, base height), content generation
 * (which structures and vegetation appear), climate and music/ambience.
 */
public record Region(String id, Kind kind, float x, float z, float radius, float baseHeight, float flatten, float coldness, String music, String ambience) {
	public enum Kind { CAMP, CITY, FOREST, LAKE, LAB, HOSPITAL, POWER_PLANT, MOUNTAIN, OBSERVATORY, BRIDGE, TOWER, WILDS, SUBWAY, FARMLAND }

	/** 1 at the center fading to 0 at the radius. */
	public float influence(float px, float pz) {
		float dx = px - x, dz = pz - z;
		float d = (float) Math.sqrt(dx * dx + dz * dz);
		if (d >= radius) return 0f;
		float t = 1f - d / radius;
		return t * t * (3f - 2f * t);
	}

	public boolean contains(float px, float pz) {
		float dx = px - x, dz = pz - z;
		return dx * dx + dz * dz < radius * radius;
	}

	public String nameKey() {
		return "region." + id;
	}
}
