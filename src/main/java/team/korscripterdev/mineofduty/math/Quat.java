package team.korscripterdev.mineofduty.math;

/** Unit quaternion (x, y, z, w). */
public final class Quat {
	public float x, y, z, w = 1f;

	public Quat() {
	}

	public Quat(float x, float y, float z, float w) {
		set(x, y, z, w);
	}

	public Quat set(float x, float y, float z, float w) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.w = w;
		return this;
	}

	public Quat set(Quat q) {
		return set(q.x, q.y, q.z, q.w);
	}

	public Quat identity() {
		return set(0, 0, 0, 1);
	}

	public static Quat fromAxisAngle(float ax, float ay, float az, float angle) {
		float len = (float) Math.sqrt(ax * ax + ay * ay + az * az);
		if (len < 1e-8f) return new Quat();
		float s = (float) Math.sin(angle * 0.5f) / len;
		return new Quat(ax * s, ay * s, az * s, (float) Math.cos(angle * 0.5f));
	}

	/** Rotation applying roll (Z), then pitch (X), then yaw (Y). */
	public static Quat fromEuler(float yaw, float pitch, float roll) {
		return fromAxisAngle(0, 1, 0, yaw).mul(fromAxisAngle(1, 0, 0, pitch)).mul(fromAxisAngle(0, 0, 1, roll));
	}

	public Quat mul(Quat q) {
		float nx = w * q.x + x * q.w + y * q.z - z * q.y;
		float ny = w * q.y - x * q.z + y * q.w + z * q.x;
		float nz = w * q.z + x * q.y - y * q.x + z * q.w;
		float nw = w * q.w - x * q.x - y * q.y - z * q.z;
		return set(nx, ny, nz, nw);
	}

	public Quat normalize() {
		float l = (float) Math.sqrt(x * x + y * y + z * z + w * w);
		if (l < 1e-8f) return identity();
		return set(x / l, y / l, z / l, w / l);
	}

	/** Rotates {@code v} in place. */
	public Vec3 transform(Vec3 v) {
		float tx = 2f * (y * v.z - z * v.y);
		float ty = 2f * (z * v.x - x * v.z);
		float tz = 2f * (x * v.y - y * v.x);
		return v.set(v.x + w * tx + (y * tz - z * ty), v.y + w * ty + (z * tx - x * tz), v.z + w * tz + (x * ty - y * tx));
	}

	public Quat slerp(Quat o, float t) {
		float cos = x * o.x + y * o.y + z * o.z + w * o.w;
		float ox = o.x, oy = o.y, oz = o.z, ow = o.w;
		if (cos < 0) {
			cos = -cos;
			ox = -ox;
			oy = -oy;
			oz = -oz;
			ow = -ow;
		}
		float a, b;
		if (cos > 0.9995f) {
			a = 1f - t;
			b = t;
		} else {
			float theta = (float) Math.acos(cos);
			float sin = (float) Math.sin(theta);
			a = (float) Math.sin((1f - t) * theta) / sin;
			b = (float) Math.sin(t * theta) / sin;
		}
		return set(x * a + ox * b, y * a + oy * b, z * a + oz * b, w * a + ow * b).normalize();
	}

	public Quat copy() {
		return new Quat(x, y, z, w);
	}
}
