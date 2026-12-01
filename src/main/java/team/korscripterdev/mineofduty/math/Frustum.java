package team.korscripterdev.mineofduty.math;

/** View frustum extracted from a view-projection matrix (Gribb/Hartmann). */
public final class Frustum {
	private final float[][] planes = new float[6][4];

	public Frustum update(Mat4 viewProj) {
		float[] m = viewProj.m;
		// rows of the matrix
		float r0x = m[0], r0y = m[4], r0z = m[8], r0w = m[12];
		float r1x = m[1], r1y = m[5], r1z = m[9], r1w = m[13];
		float r2x = m[2], r2y = m[6], r2z = m[10], r2w = m[14];
		float r3x = m[3], r3y = m[7], r3z = m[11], r3w = m[15];
		setPlane(0, r3x + r0x, r3y + r0y, r3z + r0z, r3w + r0w);
		setPlane(1, r3x - r0x, r3y - r0y, r3z - r0z, r3w - r0w);
		setPlane(2, r3x + r1x, r3y + r1y, r3z + r1z, r3w + r1w);
		setPlane(3, r3x - r1x, r3y - r1y, r3z - r1z, r3w - r1w);
		setPlane(4, r3x + r2x, r3y + r2y, r3z + r2z, r3w + r2w);
		setPlane(5, r3x - r2x, r3y - r2y, r3z - r2z, r3w - r2w);
		return this;
	}

	private void setPlane(int i, float a, float b, float c, float d) {
		float len = (float) Math.sqrt(a * a + b * b + c * c);
		planes[i][0] = a / len;
		planes[i][1] = b / len;
		planes[i][2] = c / len;
		planes[i][3] = d / len;
	}

	public boolean testAabb(Aabb box) {
		for (float[] p : planes) {
			float x = p[0] >= 0 ? box.maxX : box.minX;
			float y = p[1] >= 0 ? box.maxY : box.minY;
			float z = p[2] >= 0 ? box.maxZ : box.minZ;
			if (p[0] * x + p[1] * y + p[2] * z + p[3] < 0) return false;
		}
		return true;
	}

	public boolean testSphere(float x, float y, float z, float r) {
		for (float[] p : planes) {
			if (p[0] * x + p[1] * y + p[2] * z + p[3] < -r) return false;
		}
		return true;
	}
}
