package team.korscripterdev.mineofduty.world.region;

import java.util.List;

/** Polyline road. Terrain is flattened along it and it is textured as asphalt. */
public record Road(String id, List<float[]> points, float width, boolean highway) {
	/** Distance from (x,z) to the road centerline and the interpolated parameter, as {distance, segmentIndex, t}. */
	public float[] closest(float x, float z) {
		float best = Float.MAX_VALUE, bi = 0, bt = 0;
		for (int i = 0; i + 1 < points.size(); i++) {
			float[] a = points.get(i), b = points.get(i + 1);
			float abx = b[0] - a[0], abz = b[1] - a[1];
			float len2 = abx * abx + abz * abz;
			float t = len2 < 1e-6f ? 0 : ((x - a[0]) * abx + (z - a[1]) * abz) / len2;
			t = Math.max(0, Math.min(1, t));
			float px = a[0] + abx * t, pz = a[1] + abz * t;
			float d = (float) Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz));
			if (d < best) {
				best = d;
				bi = i;
				bt = t;
			}
		}
		return new float[] {best, bi, bt};
	}

	/** Direction (unit x,z) of the segment. */
	public float[] direction(int segment) {
		float[] a = points.get(segment), b = points.get(Math.min(segment + 1, points.size() - 1));
		float dx = b[0] - a[0], dz = b[1] - a[1];
		float l = (float) Math.sqrt(dx * dx + dz * dz);
		return l < 1e-6f ? new float[] {1, 0} : new float[] {dx / l, dz / l};
	}

	public float minX() {
		float m = Float.MAX_VALUE;
		for (float[] p : points) m = Math.min(m, p[0]);
		return m - width;
	}

	public float maxX() {
		float m = -Float.MAX_VALUE;
		for (float[] p : points) m = Math.max(m, p[0]);
		return m + width;
	}

	public float minZ() {
		float m = Float.MAX_VALUE;
		for (float[] p : points) m = Math.min(m, p[1]);
		return m - width;
	}

	public float maxZ() {
		float m = -Float.MAX_VALUE;
		for (float[] p : points) m = Math.max(m, p[1]);
		return m + width;
	}
}
