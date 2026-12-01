package team.korscripterdev.mineofduty.math;

import java.nio.FloatBuffer;

/**
 * Column-major 4x4 float matrix matching OpenGL's layout: element (row r, column c) is stored at
 * {@code m[c * 4 + r]}.
 */
public final class Mat4 {
	public final float[] m = new float[16];

	public Mat4() {
		identity();
	}

	public Mat4(Mat4 o) {
		set(o);
	}

	public Mat4 set(Mat4 o) {
		System.arraycopy(o.m, 0, m, 0, 16);
		return this;
	}

	public Mat4 identity() {
		java.util.Arrays.fill(m, 0f);
		m[0] = m[5] = m[10] = m[15] = 1f;
		return this;
	}

	public float get(int row, int col) {
		return m[col * 4 + row];
	}

	/** this = this * o */
	public Mat4 mul(Mat4 o) {
		return mul(this, o, this);
	}

	/** dst = a * b. dst may alias either operand. */
	public static Mat4 mul(Mat4 a, Mat4 b, Mat4 dst) {
		float[] r = new float[16];
		float[] x = a.m, y = b.m;
		for (int c = 0; c < 4; c++) {
			for (int row = 0; row < 4; row++) {
				r[c * 4 + row] = x[row] * y[c * 4] + x[4 + row] * y[c * 4 + 1] + x[8 + row] * y[c * 4 + 2] + x[12 + row] * y[c * 4 + 3];
			}
		}
		System.arraycopy(r, 0, dst.m, 0, 16);
		return dst;
	}

	public Mat4 perspective(float fovYRadians, float aspect, float near, float far) {
		float f = 1f / (float) Math.tan(fovYRadians * 0.5f);
		java.util.Arrays.fill(m, 0f);
		m[0] = f / aspect;
		m[5] = f;
		m[10] = (far + near) / (near - far);
		m[11] = -1f;
		m[14] = 2f * far * near / (near - far);
		return this;
	}

	public Mat4 orthographic(float left, float right, float bottom, float top, float near, float far) {
		java.util.Arrays.fill(m, 0f);
		m[0] = 2f / (right - left);
		m[5] = 2f / (top - bottom);
		m[10] = -2f / (far - near);
		m[12] = -(right + left) / (right - left);
		m[13] = -(top + bottom) / (top - bottom);
		m[14] = -(far + near) / (far - near);
		m[15] = 1f;
		return this;
	}

	public Mat4 lookAt(Vec3 eye, Vec3 target, Vec3 up) {
		Vec3 f = target.copy().sub(eye).normalize();
		Vec3 s = f.copy().cross(up).normalize();
		if (s.lengthSquared() < 1e-10f) s = f.copy().cross(new Vec3(0, 0, 1)).normalize();
		Vec3 u = s.copy().cross(f);
		identity();
		m[0] = s.x;
		m[4] = s.y;
		m[8] = s.z;
		m[1] = u.x;
		m[5] = u.y;
		m[9] = u.z;
		m[2] = -f.x;
		m[6] = -f.y;
		m[10] = -f.z;
		m[12] = -s.dot(eye);
		m[13] = -u.dot(eye);
		m[14] = f.dot(eye);
		return this;
	}

	/** Builds a translation * rotation * scale matrix. */
	public Mat4 compose(Vec3 t, Quat q, Vec3 s) {
		float x2 = q.x + q.x, y2 = q.y + q.y, z2 = q.z + q.z;
		float xx = q.x * x2, xy = q.x * y2, xz = q.x * z2;
		float yy = q.y * y2, yz = q.y * z2, zz = q.z * z2;
		float wx = q.w * x2, wy = q.w * y2, wz = q.w * z2;
		m[0] = (1f - (yy + zz)) * s.x;
		m[1] = (xy + wz) * s.x;
		m[2] = (xz - wy) * s.x;
		m[3] = 0f;
		m[4] = (xy - wz) * s.y;
		m[5] = (1f - (xx + zz)) * s.y;
		m[6] = (yz + wx) * s.y;
		m[7] = 0f;
		m[8] = (xz + wy) * s.z;
		m[9] = (yz - wx) * s.z;
		m[10] = (1f - (xx + yy)) * s.z;
		m[11] = 0f;
		m[12] = t.x;
		m[13] = t.y;
		m[14] = t.z;
		m[15] = 1f;
		return this;
	}

	public Mat4 translation(float x, float y, float z) {
		identity();
		m[12] = x;
		m[13] = y;
		m[14] = z;
		return this;
	}

	public Vec3 transformPoint(Vec3 v) {
		float x = m[0] * v.x + m[4] * v.y + m[8] * v.z + m[12];
		float y = m[1] * v.x + m[5] * v.y + m[9] * v.z + m[13];
		float z = m[2] * v.x + m[6] * v.y + m[10] * v.z + m[14];
		float w = m[3] * v.x + m[7] * v.y + m[11] * v.z + m[15];
		if (w != 0f && w != 1f) {
			x /= w;
			y /= w;
			z /= w;
		}
		return v.set(x, y, z);
	}

	public Vec3 transformDirection(Vec3 v) {
		float x = m[0] * v.x + m[4] * v.y + m[8] * v.z;
		float y = m[1] * v.x + m[5] * v.y + m[9] * v.z;
		float z = m[2] * v.x + m[6] * v.y + m[10] * v.z;
		return v.set(x, y, z);
	}

	public Mat4 invert() {
		float[] a = m;
		float[] inv = new float[16];
		inv[0] = a[5] * a[10] * a[15] - a[5] * a[11] * a[14] - a[9] * a[6] * a[15] + a[9] * a[7] * a[14] + a[13] * a[6] * a[11] - a[13] * a[7] * a[10];
		inv[4] = -a[4] * a[10] * a[15] + a[4] * a[11] * a[14] + a[8] * a[6] * a[15] - a[8] * a[7] * a[14] - a[12] * a[6] * a[11] + a[12] * a[7] * a[10];
		inv[8] = a[4] * a[9] * a[15] - a[4] * a[11] * a[13] - a[8] * a[5] * a[15] + a[8] * a[7] * a[13] + a[12] * a[5] * a[11] - a[12] * a[7] * a[9];
		inv[12] = -a[4] * a[9] * a[14] + a[4] * a[10] * a[13] + a[8] * a[5] * a[14] - a[8] * a[6] * a[13] - a[12] * a[5] * a[10] + a[12] * a[6] * a[9];
		inv[1] = -a[1] * a[10] * a[15] + a[1] * a[11] * a[14] + a[9] * a[2] * a[15] - a[9] * a[3] * a[14] - a[13] * a[2] * a[11] + a[13] * a[3] * a[10];
		inv[5] = a[0] * a[10] * a[15] - a[0] * a[11] * a[14] - a[8] * a[2] * a[15] + a[8] * a[3] * a[14] + a[12] * a[2] * a[11] - a[12] * a[3] * a[10];
		inv[9] = -a[0] * a[9] * a[15] + a[0] * a[11] * a[13] + a[8] * a[1] * a[15] - a[8] * a[3] * a[13] - a[12] * a[1] * a[11] + a[12] * a[3] * a[9];
		inv[13] = a[0] * a[9] * a[14] - a[0] * a[10] * a[13] - a[8] * a[1] * a[14] + a[8] * a[2] * a[13] + a[12] * a[1] * a[10] - a[12] * a[2] * a[9];
		inv[2] = a[1] * a[6] * a[15] - a[1] * a[7] * a[14] - a[5] * a[2] * a[15] + a[5] * a[3] * a[14] + a[13] * a[2] * a[7] - a[13] * a[3] * a[6];
		inv[6] = -a[0] * a[6] * a[15] + a[0] * a[7] * a[14] + a[4] * a[2] * a[15] - a[4] * a[3] * a[14] - a[12] * a[2] * a[7] + a[12] * a[3] * a[6];
		inv[10] = a[0] * a[5] * a[15] - a[0] * a[7] * a[13] - a[4] * a[1] * a[15] + a[4] * a[3] * a[13] + a[12] * a[1] * a[7] - a[12] * a[3] * a[5];
		inv[14] = -a[0] * a[5] * a[14] + a[0] * a[6] * a[13] + a[4] * a[1] * a[14] - a[4] * a[2] * a[13] - a[12] * a[1] * a[6] + a[12] * a[2] * a[5];
		inv[3] = -a[1] * a[6] * a[11] + a[1] * a[7] * a[10] + a[5] * a[2] * a[11] - a[5] * a[3] * a[10] - a[9] * a[2] * a[7] + a[9] * a[3] * a[6];
		inv[7] = a[0] * a[6] * a[11] - a[0] * a[7] * a[10] - a[4] * a[2] * a[11] + a[4] * a[3] * a[10] + a[8] * a[2] * a[7] - a[8] * a[3] * a[6];
		inv[11] = -a[0] * a[5] * a[11] + a[0] * a[7] * a[9] + a[4] * a[1] * a[11] - a[4] * a[3] * a[9] - a[8] * a[1] * a[7] + a[8] * a[3] * a[5];
		inv[15] = a[0] * a[5] * a[10] - a[0] * a[6] * a[9] - a[4] * a[1] * a[10] + a[4] * a[2] * a[9] + a[8] * a[1] * a[6] - a[8] * a[2] * a[5];
		float det = a[0] * inv[0] + a[1] * inv[4] + a[2] * inv[8] + a[3] * inv[12];
		if (Math.abs(det) < 1e-12f) return identity();
		float id = 1f / det;
		for (int i = 0; i < 16; i++) m[i] = inv[i] * id;
		return this;
	}

	public void store(FloatBuffer buf) {
		buf.put(m);
	}

	/** Writes the upper 3 rows (12 floats, column-major) used for compact instance transforms. */
	public void store4x3(FloatBuffer buf) {
		buf.put(m[0]).put(m[1]).put(m[2]);
		buf.put(m[4]).put(m[5]).put(m[6]);
		buf.put(m[8]).put(m[9]).put(m[10]);
		buf.put(m[12]).put(m[13]).put(m[14]);
	}
}
