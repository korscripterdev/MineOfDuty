package team.korscripterdev.mineofduty.zombie;

/**
 * Kinds of infected. Each changes speed, toughness, senses and a special behavior:
 * runners sprint, bloaters release spore clouds, lurkers ambush from dark water and shadows,
 * glimmers are rare luminous infected that drop extra cure material when treated.
 */
public enum InfectedType {
	WALKER(1.4f, 3.2f, 60f, 18f, 0.18f, 1.0f, 0.95f, "walker"),
	RUNNER(2.2f, 6.6f, 45f, 26f, 0.16f, 1.25f, 0.9f, "runner"),
	BLOATER(1.0f, 2.4f, 140f, 14f, 0.24f, 0.8f, 1.15f, "bloater"),
	LURKER(1.6f, 5.0f, 70f, 12f, 0.2f, 1.6f, 0.85f, "lurker"),
	GLIMMER(1.8f, 4.6f, 90f, 22f, 0.12f, 1.1f, 1.0f, "glimmer");

	public final float walkSpeed, chaseSpeed, toughness, sightRange, biteInfection, hearing, scale;
	public final String key;

	InfectedType(float walkSpeed, float chaseSpeed, float toughness, float sightRange, float biteInfection, float hearing, float scale, String key) {
		this.walkSpeed = walkSpeed;
		this.chaseSpeed = chaseSpeed;
		this.toughness = toughness;
		this.sightRange = sightRange;
		this.biteInfection = biteInfection;
		this.hearing = hearing;
		this.scale = scale;
		this.key = key;
	}

	public static InfectedType parse(String s) {
		for (InfectedType t : values()) if (t.key.equalsIgnoreCase(s.trim())) return t;
		return WALKER;
	}
}
