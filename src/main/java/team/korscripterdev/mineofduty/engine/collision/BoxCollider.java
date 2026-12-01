package team.korscripterdev.mineofduty.engine.collision;

import team.korscripterdev.mineofduty.math.Aabb;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Oriented box rotated around the vertical axis (covers walls, buildings, vehicles, props). Optionally a
 * ramp: its top surface rises linearly along local +Z from {@link #rampLow} to the box top.
 */
public final class BoxCollider {
	public final float cx, cy, cz, hx, hy, hz, yaw;
	private final float cos, sin;
	public final Aabb bounds = new Aabb();
	/** Ramp: height of the low end above the box bottom (NaN = flat box). */
	public final float rampLow;
	public Object tag;
	/** Blocks movement (false for trigger volumes). */
	public boolean solid = true;
	/** Whether this collider blocks bullets/line of sight. */
	public boolean blocksSight = true;

	public BoxCollider(float cx, float cy, float cz, float hx, float hy, float hz, float yaw) {
		this(cx, cy, cz, hx, hy, hz, yaw, Float.NaN);
	}

	public BoxCollider(float cx, float cy, float cz, float hx, float hy, float hz, float yaw, float rampLow) {
		this.cx = cx;
		this.cy = cy;
		this.cz = cz;
		this.hx = hx;
		this.hy = hy;
		this.hz = hz;
		this.yaw = yaw;
		this.cos = (float) Math.cos(yaw);
		this.sin = (float) Math.sin(yaw);
		this.rampLow = rampLow;
		float ex = Math.abs(cos) * hx + Math.abs(sin) * hz;
		float ez = Math.abs(sin) * hx + Math.abs(cos) * hz;
		bounds.set(cx - ex, cy - hy, cz - ez, cx + ex, cy + hy, cz + ez);
	}

	/** Axis-aligned box from min/max corners. */
	public static BoxCollider aabb(float x0, float y0, float z0, float x1, float y1, float z1) {
		return new BoxCollider((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, (x1 - x0) / 2, (y1 - y0) / 2, (z1 - z0) / 2, 0);
	}

	public boolean isRamp() {
		return !Float.isNaN(rampLow);
	}

	/** World → local (x, z) around the center. */
	public float localX(float x, float z) {
		float dx = x - cx, dz = z - cz;
		return dx * cos - dz * sin;
	}

	public float localZ(float x, float z) {
		float dx = x - cx, dz = z - cz;
		return dx * sin + dz * cos;
	}

	public boolean containsXZ(float x, float z, float margin) {
		return Math.abs(localX(x, z)) <= hx + margin && Math.abs(localZ(x, z)) <= hz + margin;
	}

	/** Top surface height at (x, z) if inside the footprint, else NaN. */
	public float topAt(float x, float z) {
		float lx = localX(x, z), lz = localZ(x, z);
		if (Math.abs(lx) > hx || Math.abs(lz) > hz) return Float.NaN;
		if (!isRamp()) return cy + hy;
		float t = (lz + hz) / (2 * hz);
		return cy - hy + rampLow + (2 * hy - rampLow) * t;
	}

	/** Top surface height at the footprint point closest to (x, z). */
	public float topAtClamped(float x, float z) {
		if (!isRamp()) return cy + hy;
		float lz = Math.max(-hz, Math.min(hz, localZ(x, z)));
		float t = (lz + hz) / (2 * hz);
		return cy - hy + rampLow + (2 * hy - rampLow) * t;
	}

	/**
	 * Pushes a vertical circle (x, z, radius) out of this box in the XZ plane. Returns the push vector in
	 * {@code out} and whether there was penetration.
	 */
	public boolean pushOutCircle(float x, float z, float radius, Vec3 out) {
		float lx = localX(x, z), lz = localZ(x, z);
		float qx = Math.max(-hx, Math.min(hx, lx)), qz = Math.max(-hz, Math.min(hz, lz));
		float dx = lx - qx, dz = lz - qz;
		float d2 = dx * dx + dz * dz;
		float px, pz;
		if (d2 > 1e-10f) {
			if (d2 >= radius * radius) return false;
			float d = (float) Math.sqrt(d2);
			float push = radius - d;
			px = dx / d * push;
			pz = dz / d * push;
		} else {
			// center inside the box: push out along the shallowest axis
			float ox = hx - Math.abs(lx) + radius, oz = hz - Math.abs(lz) + radius;
			if (ox < oz) {
				px = Math.signum(lx == 0 ? 1 : lx) * ox;
				pz = 0;
			} else {
				px = 0;
				pz = Math.signum(lz == 0 ? 1 : lz) * oz;
			}
		}
		// back to world
		out.set(px * cos + pz * sin, 0, -px * sin + pz * cos);
		return true;
	}

	/** Ray intersection; returns distance or -1. Normal written to {@code normal}. */
	public float raycast(Vec3 o, Vec3 d, float maxDist, Vec3 normal) {
		// transform ray into box space (rotation around Y)
		float ox = localX(o.x, o.z), oz = localZ(o.x, o.z), oy = o.y - cy;
		float dx = d.x * cos - d.z * sin, dz = d.x * sin + d.z * cos, dy = d.y;
		float tmin = 0, tmax = maxDist;
		int axis = -1;
		float sign = 0;
		float[] os = {ox, oy, oz}, ds = {dx, dy, dz}, hs = {hx, hy, hz};
		for (int i = 0; i < 3; i++) {
			if (Math.abs(ds[i]) < 1e-9f) {
				if (os[i] < -hs[i] || os[i] > hs[i]) return -1;
				continue;
			}
			float inv = 1f / ds[i];
			float t1 = (-hs[i] - os[i]) * inv, t2 = (hs[i] - os[i]) * inv;
			float s = -1;
			if (t1 > t2) {
				float t = t1;
				t1 = t2;
				t2 = t;
				s = 1;
			}
			if (t1 > tmin) {
				tmin = t1;
				axis = i;
				sign = s;
			}
			tmax = Math.min(tmax, t2);
			if (tmin > tmax) return -1;
		}
		if (axis < 0) return -1;
		float nx = axis == 0 ? sign : 0, ny = axis == 1 ? sign : 0, nz = axis == 2 ? sign : 0;
		if (normal != null) normal.set(nx * cos + nz * sin, ny, -nx * sin + nz * cos);
		return tmin;
	}
}
