package team.korscripterdev.mineofduty.editor;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.world.World;
import team.korscripterdev.mineofduty.world.structure.ContentSink;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts a map's placed props into the live world (render objects and colliders) and takes them out again.
 * The editor keeps one instance per placement so single objects can be added, moved and deleted.
 */
public final class MapRuntime {
	public static final class Instance {
		public MapDocument.Placement placement;
		final List<RenderObject> objects = new ArrayList<>();
		final List<BoxCollider> colliders = new ArrayList<>();

		public List<RenderObject> objects() {
			return objects;
		}
	}

	private final World world;
	private final List<Instance> instances = new ArrayList<>();

	public MapRuntime(World world) {
		this.world = world;
	}

	public List<Instance> instances() {
		return instances;
	}

	public void load(MapDocument d) {
		clear();
		for (MapDocument.Placement p : d.objects) add(p);
	}

	public Instance add(MapDocument.Placement p) {
		ContentSink sink = new ContentSink(world.materials, world.props);
		sink.prop(world.props.get(p.prop()), p.x(), p.y(), p.z(), p.yaw(), p.scale(), 1f);
		Instance in = new Instance();
		in.placement = p;
		for (RenderObject o : sink.objects) {
			o.owner = in;
			world.scene.add(o);
			in.objects.add(o);
		}
		for (BoxCollider b : sink.colliders) {
			world.collision.add(b);
			in.colliders.add(b);
		}
		instances.add(in);
		return in;
	}

	public void remove(Instance in) {
		for (RenderObject o : in.objects) world.scene.remove(o);
		for (BoxCollider b : in.colliders) world.collision.remove(b);
		instances.remove(in);
	}

	/** Replaces an instance's placement (move, rotate, scale) and returns the new instance. */
	public Instance replace(Instance in, MapDocument.Placement p) {
		int idx = instances.indexOf(in);
		remove(in);
		Instance n = add(p);
		if (idx >= 0) {
			instances.remove(n);
			instances.add(Math.min(idx, instances.size()), n);
		}
		return n;
	}

	public void clear() {
		for (Instance in : new ArrayList<>(instances)) remove(in);
	}

	/** The document's placements in the current order. */
	public List<MapDocument.Placement> placements() {
		List<MapDocument.Placement> out = new ArrayList<>();
		for (Instance in : instances) out.add(in.placement);
		return out;
	}
}
