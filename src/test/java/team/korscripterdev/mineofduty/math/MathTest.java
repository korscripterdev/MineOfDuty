package team.korscripterdev.mineofduty.math;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MathTest {
	private static void near(float expected, float actual) {
		assertEquals(expected, actual, 1e-4f);
	}

	@Test
	void vectorBasics() {
		Vec3 a = new Vec3(1, 0, 0), b = new Vec3(0, 1, 0);
		Vec3 c = a.copy().cross(b);
		near(1, c.z);
		near(0, a.dot(b));
		near(5, new Vec3(3, 4, 0).length());
		near(1, new Vec3(3, 4, 12).normalize().length());
	}

	@Test
	void matrixInverseRoundTrip() {
		Mat4 m = new Mat4().compose(new Vec3(3, -2, 7), Quat.fromAxisAngle(0, 1, 0, 0.8f), new Vec3(2, 2, 2));
		Mat4 inv = new Mat4(m).invert();
		Vec3 p = new Vec3(1.5f, 2.5f, -4f);
		Vec3 back = inv.transformPoint(m.transformPoint(p.copy()));
		near(p.x, back.x);
		near(p.y, back.y);
		near(p.z, back.z);
	}

	@Test
	void lookAtLooksDownNegativeZ() {
		Mat4 v = new Mat4().lookAt(new Vec3(0, 0, 0), new Vec3(0, 0, -10), new Vec3(0, 1, 0));
		Vec3 p = v.transformPoint(new Vec3(0, 0, -5));
		near(-5, p.z);
	}

	@Test
	void rngIsDeterministic() {
		Rng a = new Rng(42), b = new Rng(42);
		for (int i = 0; i < 100; i++) assertEquals(a.nextLong(), b.nextLong());
	}
}
