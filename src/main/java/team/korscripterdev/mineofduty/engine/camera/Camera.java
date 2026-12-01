package team.korscripterdev.mineofduty.engine.camera;

import team.korscripterdev.mineofduty.math.Frustum;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Perspective or orthographic camera. Yaw rotates around +Y (0 looks towards -Z), pitch around the
 * camera's right axis (positive looks up).
 */
public final class Camera {
	public final Vec3 position = new Vec3();
	public float yaw, pitch, roll;
	public float fovY = 75f * MathUtil.DEG2RAD;
	public float near = 0.08f, far = 2200f;
	public boolean orthographic;
	public float orthoHeight = 40f;
	private float aspect = 16f / 9f;

	public final Mat4 view = new Mat4();
	public final Mat4 proj = new Mat4();
	public final Mat4 viewProj = new Mat4();
	public final Mat4 invView = new Mat4();
	public final Mat4 invProj = new Mat4();
	public final Mat4 invViewProj = new Mat4();
	public final Mat4 prevViewProj = new Mat4();
	public final Frustum frustum = new Frustum();
	private boolean hasPrev;

	public Camera set(Camera o) {
		position.set(o.position);
		yaw = o.yaw;
		pitch = o.pitch;
		roll = o.roll;
		fovY = o.fovY;
		near = o.near;
		far = o.far;
		orthographic = o.orthographic;
		orthoHeight = o.orthoHeight;
		return this;
	}

	public Vec3 forward(Vec3 out) {
		float cp = (float) Math.cos(pitch);
		return out.set((float) -Math.sin(yaw) * cp, (float) Math.sin(pitch), (float) -Math.cos(yaw) * cp);
	}

	public Vec3 right(Vec3 out) {
		return out.set((float) Math.cos(yaw), 0, (float) -Math.sin(yaw));
	}

	public void lookAt(Vec3 target) {
		float dx = target.x - position.x, dy = target.y - position.y, dz = target.z - position.z;
		yaw = (float) Math.atan2(-dx, -dz);
		pitch = (float) Math.atan2(dy, Math.sqrt(dx * dx + dz * dz));
	}

	public float aspect() {
		return aspect;
	}

	/** Recomputes all matrices. Call once per frame before rendering. */
	public void update(float aspectRatio) {
		if (hasPrev) prevViewProj.set(viewProj);
		this.aspect = aspectRatio;
		Vec3 f = forward(new Vec3());
		Vec3 target = position.copy().add(f);
		// roll tilts the up vector towards the camera's right axis
		Vec3 r = right(new Vec3());
		Vec3 up = new Vec3(0, 1, 0).mul((float) Math.cos(roll)).addScaled(r, (float) Math.sin(roll));
		view.lookAt(position, target, up);
		if (orthographic) {
			float hh = orthoHeight * 0.5f, hw = hh * aspect;
			proj.orthographic(-hw, hw, -hh, hh, -far, far);
		} else {
			proj.perspective(fovY, aspect, near, far);
		}
		Mat4.mul(proj, view, viewProj);
		invView.set(view).invert();
		invProj.set(proj).invert();
		invViewProj.set(viewProj).invert();
		frustum.update(viewProj);
		if (!hasPrev) {
			prevViewProj.set(viewProj);
			hasPrev = true;
		}
	}

	/** Forget history (after teleports and cuts, so motion blur does not smear). */
	public void resetHistory() {
		hasPrev = false;
	}

	/** Projects a world point to normalized screen coordinates (0..1, y up). Returns null when behind. */
	public float[] project(Vec3 p) {
		float[] m = viewProj.m;
		float x = m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12];
		float y = m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13];
		float w = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15];
		if (w <= 0.001f) return null;
		return new float[] {x / w * 0.5f + 0.5f, y / w * 0.5f + 0.5f, w};
	}
}
