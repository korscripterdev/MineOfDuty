package team.korscripterdev.mineofduty.math;

/** Axis-aligned bounding box. */
public final class Aabb {
	public float minX, minY, minZ, maxX, maxY, maxZ;

	public Aabb() {
		empty();
	}

	public Aabb(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
		set(minX, minY, minZ, maxX, maxY, maxZ);
	}

	public Aabb set(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
		this.minX = minX;
		this.minY = minY;
		this.minZ = minZ;
		this.maxX = maxX;
		this.maxY = maxY;
		this.maxZ = maxZ;
		return this;
	}

	public Aabb set(Aabb o) {
		return set(o.minX, o.minY, o.minZ, o.maxX, o.maxY, o.maxZ);
	}

	public Aabb empty() {
		return set(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY);
	}

	public boolean isEmpty() {
		return minX > maxX || minY > maxY || minZ > maxZ;
	}

	public Aabb include(float x, float y, float z) {
		if (x < minX) minX = x;
		if (y < minY) minY = y;
		if (z < minZ) minZ = z;
		if (x > maxX) maxX = x;
		if (y > maxY) maxY = y;
		if (z > maxZ) maxZ = z;
		return this;
	}

	public Aabb include(Aabb o) {
		if (o.isEmpty()) return this;
		include(o.minX, o.minY, o.minZ);
		return include(o.maxX, o.maxY, o.maxZ);
	}

	public boolean intersects(Aabb o) {
		return minX <= o.maxX && maxX >= o.minX && minY <= o.maxY && maxY >= o.minY && minZ <= o.maxZ && maxZ >= o.minZ;
	}

	public boolean contains(float x, float y, float z) {
		return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
	}

	public float centerX() {
		return (minX + maxX) * 0.5f;
	}

	public float centerY() {
		return (minY + maxY) * 0.5f;
	}

	public float centerZ() {
		return (minZ + maxZ) * 0.5f;
	}

	public float radius() {
		float dx = maxX - minX, dy = maxY - minY, dz = maxZ - minZ;
		return 0.5f * (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Transforms the 8 corners by {@code mat} and stores the enclosing box in {@code dst}. */
	public Aabb transformed(Mat4 mat, Aabb dst) {
		float[] m = mat.m;
		float nminX = m[12], nminY = m[13], nminZ = m[14];
		float nmaxX = m[12], nmaxY = m[13], nmaxZ = m[14];
		float[] mins = {minX, minY, minZ};
		float[] maxs = {maxX, maxY, maxZ};
		float[] outMin = {nminX, nminY, nminZ};
		float[] outMax = {nmaxX, nmaxY, nmaxZ};
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				float e = m[col * 4 + row];
				float a = e * mins[col], b = e * maxs[col];
				outMin[row] += Math.min(a, b);
				outMax[row] += Math.max(a, b);
			}
		}
		return dst.set(outMin[0], outMin[1], outMin[2], outMax[0], outMax[1], outMax[2]);
	}

	/** Slab ray test. Returns the entry distance or {@code -1} when there is no hit in [0, maxDist]. */
	public float raycast(Vec3 origin, Vec3 dir, float maxDist) {
		float tmin = 0f, tmax = maxDist;
		float[] o = {origin.x, origin.y, origin.z};
		float[] d = {dir.x, dir.y, dir.z};
		float[] lo = {minX, minY, minZ};
		float[] hi = {maxX, maxY, maxZ};
		for (int i = 0; i < 3; i++) {
			if (Math.abs(d[i]) < 1e-9f) {
				if (o[i] < lo[i] || o[i] > hi[i]) return -1f;
			} else {
				float inv = 1f / d[i];
				float t1 = (lo[i] - o[i]) * inv, t2 = (hi[i] - o[i]) * inv;
				if (t1 > t2) {
					float t = t1;
					t1 = t2;
					t2 = t;
				}
				tmin = Math.max(tmin, t1);
				tmax = Math.min(tmax, t2);
				if (tmin > tmax) return -1f;
			}
		}
		return tmin;
	}

	public Aabb copy() {
		return new Aabb(minX, minY, minZ, maxX, maxY, maxZ);
	}
}
