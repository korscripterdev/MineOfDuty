package team.korscripterdev.mineofduty.engine.animation;

import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Quat;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Humanoid skeleton: a fixed bone hierarchy with rest offsets and animated local rotations. The
 * animator writes local Euler rotations; {@link #solve} produces world matrices for every bone.
 */
public final class CharacterRig {
	public enum Bone {
		ROOT(-1, 0, 0, 0), PELVIS(0, 0, 0.95f, 0), SPINE(1, 0, 0.08f, 0), CHEST(2, 0, 0.28f, 0), NECK(3, 0, 0.3f, 0), HEAD(4, 0, 0.07f, 0),
		UPPER_ARM_L(3, -0.2f, 0.24f, 0), LOWER_ARM_L(6, 0, -0.29f, 0), HAND_L(7, 0, -0.27f, 0),
		UPPER_ARM_R(3, 0.2f, 0.24f, 0), LOWER_ARM_R(9, 0, -0.29f, 0), HAND_R(10, 0, -0.27f, 0),
		UPPER_LEG_L(1, -0.1f, -0.02f, 0), LOWER_LEG_L(12, 0, -0.45f, 0), FOOT_L(13, 0, -0.43f, 0),
		UPPER_LEG_R(1, 0.1f, -0.02f, 0), LOWER_LEG_R(15, 0, -0.45f, 0), FOOT_R(16, 0, -0.43f, 0);

		public final int parent;
		public final float ox, oy, oz;

		Bone(int parent, float ox, float oy, float oz) {
			this.parent = parent;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
		}
	}

	public static final int COUNT = Bone.values().length;
	/** Local Euler rotations per bone: pitch (X), yaw (Y), roll (Z). */
	public final float[] pitch = new float[COUNT], yaw = new float[COUNT], roll = new float[COUNT];
	/** Extra local translation (e.g. pelvis bob, crouch). */
	public final float[] tx = new float[COUNT], ty = new float[COUNT], tz = new float[COUNT];
	public final Mat4[] world = new Mat4[COUNT];
	public float scale = 1f;

	public CharacterRig() {
		for (int i = 0; i < COUNT; i++) world[i] = new Mat4();
	}

	public void resetPose() {
		java.util.Arrays.fill(pitch, 0);
		java.util.Arrays.fill(yaw, 0);
		java.util.Arrays.fill(roll, 0);
		java.util.Arrays.fill(tx, 0);
		java.util.Arrays.fill(ty, 0);
		java.util.Arrays.fill(tz, 0);
	}

	/** Computes world matrices for a character standing at {@code feet} facing {@code facing} (radians). */
	public void solve(Vec3 feet, float facing) {
		Mat4 local = new Mat4();
		Vec3 t = new Vec3();
		Vec3 s = new Vec3(1, 1, 1);
		for (Bone b : Bone.values()) {
			int i = b.ordinal();
			Quat q = Quat.fromEuler(yaw[i], pitch[i], roll[i]);
			if (b.parent < 0) {
				t.set(feet);
				q = Quat.fromAxisAngle(0, 1, 0, facing).mul(q);
				s.set(scale, scale, scale);
				local.compose(t, q, s);
				world[i].set(local);
			} else {
				t.set(b.ox + tx[i], b.oy + ty[i], b.oz + tz[i]);
				s.set(1, 1, 1);
				local.compose(t, q, s);
				Mat4.mul(world[b.parent], local, world[i]);
			}
		}
	}

	/** World position of a bone's pivot. */
	public Vec3 position(Bone b, Vec3 out) {
		float[] m = world[b.ordinal()].m;
		return out.set(m[12], m[13], m[14]);
	}
}
