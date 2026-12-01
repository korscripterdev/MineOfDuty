package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.material.MaterialLibrary;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.scene.PointLight;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.math.Quat;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects everything a generator produces (render objects, colliders, lights, points of interest,
 * owned meshes) so it can be added to the world at once and removed again when a chunk unloads.
 */
public final class ContentSink {
	public final List<RenderObject> objects = new ArrayList<>();
	public final List<RenderObject> alwaysVisible = new ArrayList<>();
	public final List<BoxCollider> colliders = new ArrayList<>();
	public final List<PointLight> lights = new ArrayList<>();
	public final List<PointOfInterest> pois = new ArrayList<>();
	/** Meshes created for this content only (freed when it unloads). */
	public final List<Mesh> ownedMeshes = new ArrayList<>();
	/** Mesh data waiting for GPU upload (filled on worker threads). */
	public final List<PendingMesh> pending = new ArrayList<>();
	private final MaterialLibrary materials;
	private final PropLibrary props;

	public record PendingMesh(String name, MeshData data, String material, RenderObject.Pass pass, Vec3 position, float yaw, float exposure, boolean shadows, float maxDistance) {
	}

	public ContentSink(MaterialLibrary materials, PropLibrary props) {
		this.materials = materials;
		this.props = props;
	}

	public PropLibrary props() {
		return props;
	}

	public MaterialLibrary materials() {
		return materials;
	}

	/** Instantiates a prop with its colliders. Returns the created render objects. */
	public List<RenderObject> prop(Prop p, float x, float y, float z, float yaw, float scale, float exposure) {
		List<RenderObject> out = new ArrayList<>();
		float variation = (float) (Math.abs(Math.sin(x * 12.9898 + z * 78.233)) % 1.0);
		for (Prop.Part part : p.parts) {
			RenderObject o = new RenderObject(part.mesh(), materials.id(part.material()));
			o.position.set(x, y, z);
			o.rotation.set(Quat.fromAxisAngle(0, 1, 0, yaw));
			o.scale.set(scale, scale, scale);
			o.pass = part.pass();
			o.variation = variation;
			o.weatherExposure = exposure;
			o.castsShadow = p.castsShadow;
			o.maxDistance = p.maxDistance;
			o.lodMesh = part.lod();
			o.lodDistance = part.lodDistance();
			o.updateTransform();
			objects.add(o);
			out.add(o);
		}
		float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
		for (Prop.LocalBox b : p.boxes) {
			float wx = x + (b.cx() * c + b.cz() * s) * scale, wz = z + (-b.cx() * s + b.cz() * c) * scale;
			colliders.add(new BoxCollider(wx, y + b.cy() * scale, wz, b.hx() * scale, b.hy() * scale, b.hz() * scale, yaw));
		}
		return out;
	}

	public List<RenderObject> prop(String name, float x, float y, float z, float yaw) {
		return prop(props.get(name), x, y, z, yaw, 1f, 1f);
	}

	/** Queues a unique mesh (built on a worker thread) to be uploaded and placed on the render thread. */
	public void mesh(String name, MeshData data, String material, RenderObject.Pass pass, Vec3 position, float yaw, float exposure) {
		pending.add(new PendingMesh(name, data, material, pass, position, yaw, exposure, true, 0));
	}

	public void meshNoShadow(String name, MeshData data, String material, RenderObject.Pass pass, Vec3 position, float maxDistance) {
		pending.add(new PendingMesh(name, data, material, pass, position, 0, 1f, false, maxDistance));
	}

	/** Uploads pending meshes. Render thread only. */
	public void uploadPending() {
		for (PendingMesh pm : pending) {
			if (pm.data().indexCount() == 0) continue;
			Mesh m = new Mesh(pm.name(), pm.data());
			ownedMeshes.add(m);
			RenderObject o = new RenderObject(m, materials.id(pm.material()));
			o.position.set(pm.position());
			o.rotation.set(Quat.fromAxisAngle(0, 1, 0, pm.yaw()));
			o.pass = pm.pass();
			o.weatherExposure = pm.exposure();
			o.castsShadow = pm.shadows();
			o.maxDistance = pm.maxDistance();
			o.updateTransform();
			objects.add(o);
		}
		pending.clear();
	}

	public void collider(BoxCollider b) {
		colliders.add(b);
	}

	public PointLight light(float x, float y, float z, int rgb, float intensity, float range) {
		PointLight l = new PointLight().at(x, y, z).color(rgb).power(intensity, range);
		lights.add(l);
		return l;
	}

	public PointOfInterest poi(String id, PointOfInterest.Type type, float x, float y, float z, float yaw) {
		PointOfInterest p = new PointOfInterest(id, type, new Vec3(x, y, z), yaw);
		pois.add(p);
		return p;
	}
}
