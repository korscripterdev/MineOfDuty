package team.korscripterdev.mineofduty.engine.renderer;

import org.lwjgl.opengl.GL20;
import team.korscripterdev.mineofduty.engine.gl.InstanceBuffer;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.math.Frustum;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Collects visible objects and groups them by (pass, mesh) into instanced batches, so a forest of
 * identical trees or a street of identical lamps costs one draw call per mesh. Falls back to one draw per
 * object with constant instance attributes when the GPU lacks instanced arrays.
 */
public final class RenderQueue {
	public static final class Batch {
		public final Mesh mesh;
		final List<RenderObject> objects = new ArrayList<>();
		int first;

		Batch(Mesh mesh) {
			this.mesh = mesh;
		}

		public int count() {
			return objects.size();
		}
	}

	private final EnumMap<RenderObject.Pass, Map<Mesh, Batch>> batches = new EnumMap<>(RenderObject.Pass.class);
	private final InstanceBuffer instances = new InstanceBuffer(4096);
	private final boolean instancing;
	private int visible;
	private int culled;

	public RenderQueue(boolean instancing) {
		this.instancing = instancing;
		for (RenderObject.Pass p : RenderObject.Pass.values()) batches.put(p, new HashMap<>());
	}

	/** Gathers visible objects. {@code filter} may reject objects (e.g. non shadow casters). */
	public void build(Scene scene, Vec3 eye, Frustum frustum, float maxDistance, Predicate<RenderObject> filter) {
		for (Map<Mesh, Batch> m : batches.values()) m.clear();
		visible = 0;
		culled = scene.query(eye, frustum, maxDistance, o -> {
			if (filter != null && !filter.test(o)) return;
			Mesh mesh = o.mesh;
			if (o.lodMesh != null && o.lodDistance > 0) {
				float dx = o.bounds.centerX() - eye.x, dz = o.bounds.centerZ() - eye.z;
				if (dx * dx + dz * dz > o.lodDistance * o.lodDistance) mesh = o.lodMesh;
			}
			if (mesh == null) return;
			batches.get(o.pass).computeIfAbsent(mesh, Batch::new).objects.add(o);
			visible++;
		});
		instances.clear();
		for (Map<Mesh, Batch> m : batches.values()) {
			for (Batch b : m.values()) {
				b.first = instances.count();
				for (RenderObject o : b.objects) instances.add(o.world.m, o.material, o.variation, o.emissive, o.weatherExposure);
			}
		}
		instances.upload();
	}

	public int visible() {
		return visible;
	}

	public int culled() {
		return culled;
	}

	public boolean isEmpty(RenderObject.Pass pass) {
		return batches.get(pass).isEmpty();
	}

	/** Draws every batch of {@code pass} with the currently bound program. */
	public void draw(RenderObject.Pass pass, RenderStats stats) {
		for (Batch b : batches.get(pass).values()) {
			if (instancing) {
				b.mesh.bindInstanced(instances, b.first);
				b.mesh.drawInstanced(b.count());
				if (stats != null) stats.drawCalls++;
			} else {
				b.mesh.bindSingle();
				for (RenderObject o : b.objects) {
					float[] m = o.world.m;
					GL20.glVertexAttrib4f(4, m[0], m[4], m[8], m[12]);
					GL20.glVertexAttrib4f(5, m[1], m[5], m[9], m[13]);
					GL20.glVertexAttrib4f(6, m[2], m[6], m[10], m[14]);
					GL20.glVertexAttrib4f(7, o.material, o.variation, o.emissive, o.weatherExposure);
					b.mesh.draw();
					if (stats != null) stats.drawCalls++;
				}
			}
			if (stats != null) {
				stats.triangles += (long) b.mesh.triangleCount() * b.count();
				stats.vertices += (long) b.mesh.vertexCount() * b.count();
				stats.instancesDrawn += b.count();
			}
		}
		Mesh.unbind();
	}

	public void dispose() {
		instances.dispose();
	}
}
