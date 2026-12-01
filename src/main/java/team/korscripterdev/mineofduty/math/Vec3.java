package team.korscripterdev.mineofduty.math;

import java.util.Locale;

/** Mutable 3D float vector. Mutating methods return {@code this}. */
public final class Vec3 {
	public float x, y, z;

	public Vec3() {
	}

	public Vec3(float x, float y, float z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}

	public Vec3(Vec3 o) {
		this(o.x, o.y, o.z);
	}

	public Vec3 set(float x, float y, float z) {
		this.x = x;
		this.y = y;
		this.z = z;
		return this;
	}

	public Vec3 set(Vec3 o) {
		return set(o.x, o.y, o.z);
	}

	public Vec3 add(Vec3 o) {
		x += o.x;
		y += o.y;
		z += o.z;
		return this;
	}

	public Vec3 add(float ax, float ay, float az) {
		x += ax;
		y += ay;
		z += az;
		return this;
	}

	public Vec3 sub(Vec3 o) {
		x -= o.x;
		y -= o.y;
		z -= o.z;
		return this;
	}

	public Vec3 mul(float s) {
		x *= s;
		y *= s;
		z *= s;
		return this;
	}

	public Vec3 addScaled(Vec3 o, float s) {
		x += o.x * s;
		y += o.y * s;
		z += o.z * s;
		return this;
	}

	public float dot(Vec3 o) {
		return x * o.x + y * o.y + z * o.z;
	}

	public Vec3 cross(Vec3 o) {
		float cx = y * o.z - z * o.y;
		float cy = z * o.x - x * o.z;
		float cz = x * o.y - y * o.x;
		return set(cx, cy, cz);
	}

	public float lengthSquared() {
		return x * x + y * y + z * z;
	}

	public float length() {
		return (float) Math.sqrt(lengthSquared());
	}

	public float horizontalLength() {
		return (float) Math.sqrt(x * x + z * z);
	}

	public Vec3 normalize() {
		float l = length();
		if (l > 1e-8f) mul(1f / l);
		return this;
	}

	public float distance(Vec3 o) {
		return (float) Math.sqrt(distanceSquared(o));
	}

	public float distanceSquared(Vec3 o) {
		float dx = o.x - x, dy = o.y - y, dz = o.z - z;
		return dx * dx + dy * dy + dz * dz;
	}

	public float horizontalDistance(Vec3 o) {
		float dx = o.x - x, dz = o.z - z;
		return (float) Math.sqrt(dx * dx + dz * dz);
	}

	public float horizontalDistance(float ox, float oz) {
		float dx = ox - x, dz = oz - z;
		return (float) Math.sqrt(dx * dx + dz * dz);
	}

	public Vec3 lerp(Vec3 o, float t) {
		x += (o.x - x) * t;
		y += (o.y - y) * t;
		z += (o.z - z) * t;
		return this;
	}

	public Vec3 negate() {
		return set(-x, -y, -z);
	}

	public Vec3 copy() {
		return new Vec3(x, y, z);
	}

	public boolean isFinite() {
		return Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Vec3 v && v.x == x && v.y == y && v.z == z;
	}

	@Override
	public int hashCode() {
		return (Float.hashCode(x) * 31 + Float.hashCode(y)) * 31 + Float.hashCode(z);
	}

	@Override
	public String toString() {
		return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)", x, y, z);
	}
}
