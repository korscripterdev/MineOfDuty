package team.korscripterdev.mineofduty.engine.collision;

import team.korscripterdev.mineofduty.math.Vec3;

/** Vertical capsule for characters (feet at {@link #position}). Used for raycasts and crowd separation. */
public final class CapsuleBody {
	public final Vec3 position = new Vec3();
	public float radius = 0.35f;
	public float height = 1.75f;
	public Object owner;
	public boolean enabled = true;

	public CapsuleBody(Object owner) {
		this.owner = owner;
	}

	/** Ray vs capsule (approximated as a cylinder with hemispherical caps). Returns distance or -1. */
	public float raycast(Vec3 o, Vec3 d, float maxDist) {
		float best = -1;
		// infinite cylinder in XZ
		float ox = o.x - position.x, oz = o.z - position.z;
		float a = d.x * d.x + d.z * d.z;
		float b = 2 * (ox * d.x + oz * d.z);
		float c = ox * ox + oz * oz - radius * radius;
		if (a > 1e-9f) {
			float disc = b * b - 4 * a * c;
			if (disc >= 0) {
				float s = (float) Math.sqrt(disc);
				float t = (-b - s) / (2 * a);
				if (t < 0) t = (-b + s) / (2 * a);
				if (t >= 0 && t <= maxDist) {
					float y = o.y + d.y * t;
					if (y >= position.y + radius && y <= position.y + height - radius) best = t;
				}
			}
		}
		for (float capY : new float[] {position.y + radius, position.y + height - radius}) {
			float t = sphere(o, d, position.x, capY, position.z, radius, maxDist);
			if (t >= 0 && (best < 0 || t < best)) best = t;
		}
		return best;
	}

	private static float sphere(Vec3 o, Vec3 d, float cx, float cy, float cz, float r, float maxDist) {
		float ox = o.x - cx, oy = o.y - cy, oz = o.z - cz;
		float b = ox * d.x + oy * d.y + oz * d.z;
		float c = ox * ox + oy * oy + oz * oz - r * r;
		float disc = b * b - c;
		if (disc < 0) return -1;
		float t = -b - (float) Math.sqrt(disc);
		if (t < 0) t = -b + (float) Math.sqrt(disc);
		return t >= 0 && t <= maxDist ? t : -1;
	}
}
