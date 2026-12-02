package team.korscripterdev.mineofduty.engine.scene;

import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.math.Aabb;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Quat;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * A drawable instance: mesh + material + transform. Static objects are inserted into the scene's spatial
 * grid once; dynamic objects (NPCs, props in motion) update their transform every frame.
 */
public final class RenderObject {
	public enum Pass { OPAQUE, FOLIAGE, TERRAIN }

	public Mesh mesh;
	public int material;
	public Pass pass = Pass.OPAQUE;
	public final Vec3 position = new Vec3();
	public final Quat rotation = new Quat();
	public final Vec3 scale = new Vec3(1, 1, 1);
	public final Mat4 world = new Mat4();
	public final Aabb bounds = new Aabb();
	/** Random seed for per-instance color variation and wind phase. */
	public float variation;
	public float emissive = 1f;
	/** 1 for surfaces exposed to rain, 0 for interiors. */
	public float weatherExposure = 1f;
	public boolean castsShadow = true;
	public boolean visible = true;
	/** Objects beyond this distance are culled (0 = use the renderer's view distance). */
	public float maxDistance;
	/** Optional lower-detail mesh used past {@link #lodDistance}. */
	public Mesh lodMesh;
	public float lodDistance;
	public boolean dynamic;
	public Object owner;
	int gridKey = Integer.MIN_VALUE;

	public RenderObject(Mesh mesh, int material) {
		this.mesh = mesh;
		this.material = material;
		updateTransform();
	}

	public RenderObject at(float x, float y, float z) {
		position.set(x, y, z);
		return this;
	}

	public RenderObject yaw(float radians) {
		rotation.set(Quat.fromAxisAngle(0, 1, 0, radians));
		return this;
	}

	public RenderObject scaled(float s) {
		scale.set(s, s, s);
		return this;
	}

	public RenderObject pass(Pass p) {
		pass = p;
		return this;
	}

	/** Sets a per-instance RGB tint (packed RGB565 in the variation channel, decoded by the shader). */
	public RenderObject tint(int rgb) {
		int r = ((rgb >> 16) & 255) >> 3, g = ((rgb >> 8) & 255) >> 2, b = (rgb & 255) >> 3;
		variation = 16f + ((r << 11) | (g << 5) | b);
		return this;
	}

	/** Sets the world matrix directly (animated character parts). */
	public RenderObject setWorld(Mat4 m) {
		world.set(m);
		if (mesh != null) mesh.bounds().transformed(world, bounds);
		position.set(m.m[12], m.m[13], m.m[14]);
		return this;
	}

	public RenderObject updateTransform() {
		world.compose(position, rotation, scale);
		if (mesh != null) mesh.bounds().transformed(world, bounds);
		return this;
	}
}
