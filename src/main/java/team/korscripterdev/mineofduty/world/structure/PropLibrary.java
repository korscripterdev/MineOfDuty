package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.mesh.Primitives;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Noise;
import team.korscripterdev.mineofduty.math.Quat;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Procedurally modeled props shared by the whole world. Build on the render thread (creates meshes). */
public final class PropLibrary {
	private static final int WHITE = 0xFFFFFFFF;
	private final Map<String, Prop> props = new HashMap<>();
	private final Map<String, List<Prop>> families = new HashMap<>();
	private final List<Mesh> meshes = new ArrayList<>();
	private final Noise noise = new Noise(7331);

	public Prop get(String name) {
		Prop p = props.get(name);
		if (p == null) throw new IllegalArgumentException("Unknown prop " + name);
		return p;
	}

	/** Random member of a family such as "tree" or "car". */
	public Prop pick(String family, Rng rng) {
		List<Prop> l = families.get(family);
		return l.get(rng.nextInt(l.size()));
	}

	public List<String> names() {
		return new ArrayList<>(props.keySet());
	}

	private Mesh mesh(String name, MeshData d) {
		Mesh m = new Mesh(name, d);
		meshes.add(m);
		return m;
	}

	private void register(String family, Prop p) {
		props.put(p.name, p);
		families.computeIfAbsent(family, k -> new ArrayList<>()).add(p);
	}

	public void build() {
		for (int i = 0; i < 6; i++) register("tree", deciduous("tree_" + i, new Rng(100 + i), i % 3 == 2));
		for (int i = 0; i < 4; i++) register("pine", pine("pine_" + i, new Rng(200 + i)));
		for (int i = 0; i < 2; i++) register("dead_tree", deadTree("dead_tree_" + i, new Rng(300 + i)));
		for (int i = 0; i < 3; i++) register("bush", bush("bush_" + i, new Rng(400 + i)));
		for (int i = 0; i < 3; i++) register("grass", grass("grass_" + i, new Rng(500 + i)));
		for (int i = 0; i < 4; i++) register("rock", rock("rock_" + i, new Rng(600 + i), 0.8f + i * 0.6f));
		int[] paints = {0xA23B2F, 0x3F5E8C, 0xD8D6D0, 0x5B6B4E, 0x2E2E30};
		for (int i = 0; i < paints.length; i++) register("car", car("car_" + i, paints[i], i % 2 == 1));
		register("lamp", streetLamp("street_lamp", false));
		register("lamp", streetLamp("street_lamp_lit", true));
		register("bench", bench());
		register("barrier", barrier());
		register("crate", crate());
		register("barrel", barrel());
		register("dumpster", dumpster());
		register("traffic_light", trafficLight());
		for (int i = 0; i < 3; i++) register("debris", debris("debris_" + i, new Rng(700 + i)));
		register("ivy", ivy());
		register("tent", tent());
		register("campfire", campfire());
		register("fence", fence());
		register("pylon", pylon());
		register("bed", bed());
		register("desk", desk());
		register("terminal", terminal());
		register("shelf", shelf());
		register("med_cabinet", medCabinet());
		register("record", record());
		register("syringe_case", syringeCase());
		register("flower_bed", flowerBed());
		for (int i = 0; i < 3; i++) register("growth", growth("growth_" + i, new Rng(800 + i)));
		register("mirror", mirror());
		register("valve", valve());
	}

	/** Infection bloom: glowing fleshy nodules. Tagged by the world so they vanish when the Earth is restored. */
	private Prop growth(String name, Rng rng) {
		MeshData m = new MeshData();
		int n = rng.range(3, 6);
		for (int i = 0; i < n; i++) {
			float s = rng.range(0.3f, 0.9f);
			Primitives.sphere(m, rng.range(-1f, 1f), s * 0.4f, rng.range(-1f, 1f), s, s * rng.range(0.8f, 1.6f), s, 6, 8, WHITE, noise, 0.4f);
		}
		Prop p = new Prop(name);
		p.part(mesh(name, m), "infected_growth", RenderObject.Pass.OPAQUE);
		p.castsShadow = false;
		return p;
	}

	/** Rotatable observatory mirror on a post (Astronomer encounter). */
	private Prop mirror() {
		MeshData post = new MeshData();
		Primitives.cylinder(post, 0, 0, 0, 1.6f, 0.12f, 0.1f, 8, WHITE, WHITE, true);
		MeshData glass = new MeshData();
		Primitives.box(glass, -0.9f, 1.5f, -0.05f, 0.9f, 2.9f, 0.05f, WHITE);
		Prop p = new Prop("mirror");
		p.part(mesh("mirror_post", post), "steel", RenderObject.Pass.OPAQUE);
		p.part(mesh("mirror_glass", glass), "glass", RenderObject.Pass.OPAQUE);
		p.box(0, 1.4f, 0, 0.9f, 1.4f, 0.15f);
		return p;
	}

	/** Alarm bell lure used in the flooded subway (Matriarch encounter). */
	private Prop valve() {
		MeshData post = new MeshData();
		Primitives.box(post, -0.1f, 0, -0.1f, 0.1f, 1.7f, 0.1f, WHITE);
		MeshData bell = new MeshData();
		Primitives.cylinder(bell, 0, 0, 1.5f, 2.0f, 0.35f, 0.18f, 12, WHITE, WHITE, true);
		Prop p = new Prop("valve");
		p.part(mesh("bell_post", post), "rust_metal", RenderObject.Pass.OPAQUE);
		p.part(mesh("bell_body", bell), "energy_red", RenderObject.Pass.OPAQUE);
		p.box(0, 1f, 0, 0.35f, 1f, 0.35f);
		return p;
	}

	// ------------------------------------------------------------------ vegetation

	private Prop deciduous(String name, Rng rng, boolean autumn) {
		float height = rng.range(6f, 10f);
		MeshData trunk = new MeshData();
		float r0 = rng.range(0.22f, 0.35f);
		Primitives.cylinder(trunk, 0, 0, -0.3f, height * 0.62f, r0, r0 * 0.55f, 7, WHITE, WHITE, false);
		MeshData leaves = new MeshData();
		int branches = rng.range(4, 6);
		List<Vec3> tips = new ArrayList<>();
		for (int b = 0; b < branches; b++) {
			float a = b / (float) branches * 6.28f + rng.range(-0.3f, 0.3f);
			float by = height * rng.range(0.42f, 0.6f);
			float len = rng.range(1.6f, 2.8f);
			Vec3 tip = new Vec3((float) Math.cos(a) * len, by + len * 0.7f, (float) Math.sin(a) * len);
			addBranch(trunk, new Vec3(0, by, 0), tip, r0 * 0.45f, r0 * 0.15f);
			tips.add(tip);
		}
		tips.add(new Vec3(0, height * 0.85f, 0));
		for (Vec3 tip : tips) leafCluster(leaves, tip, rng.range(1.6f, 2.4f), rng, 9);
		MeshData lod = new MeshData();
		lod.append(trunk, null);
		MeshData lodLeaves = new MeshData();
		for (Vec3 tip : tips) leafCluster(lodLeaves, tip, 2.2f, rng, 3);
		Prop p = new Prop(name);
		p.partLod(mesh(name + "_trunk", trunk), "bark", RenderObject.Pass.OPAQUE, mesh(name + "_trunk_lod", lod), 140f);
		p.partLod(mesh(name + "_leaves", leaves), autumn ? "leaves_autumn" : "leaves", RenderObject.Pass.FOLIAGE, mesh(name + "_leaves_lod", lodLeaves), 140f);
		p.box(0, height * 0.3f, 0, r0, height * 0.3f, r0);
		return p;
	}

	private void addBranch(MeshData m, Vec3 from, Vec3 to, float r0, float r1) {
		MeshData c = new MeshData();
		float len = from.distance(to);
		Primitives.cylinder(c, 0, 0, 0, len, r0, r1, 5, WHITE, WHITE, false);
		Vec3 dir = to.copy().sub(from).normalize();
		Vec3 axis = new Vec3(0, 1, 0).cross(dir);
		float angle = (float) Math.acos(Math.max(-1, Math.min(1, dir.y)));
		Quat q = axis.lengthSquared() < 1e-6f ? new Quat() : Quat.fromAxisAngle(axis.x, axis.y, axis.z, angle);
		m.append(c, new Mat4().compose(from, q, new Vec3(1, 1, 1)));
	}

	/** Crossed leaf cards around a point; vertex alpha carries wind sway weight. */
	private void leafCluster(MeshData m, Vec3 c, float size, Rng rng, int cards) {
		for (int i = 0; i < cards; i++) {
			float yaw = rng.nextFloat() * 3.14f;
			float tilt = rng.range(-0.6f, 0.6f);
			float ox = rng.range(-0.6f, 0.6f) * size, oy = rng.range(-0.4f, 0.4f) * size, oz = rng.range(-0.6f, 0.6f) * size;
			float s = size * rng.range(0.7f, 1.1f);
			Vec3 right = new Vec3((float) Math.cos(yaw), 0, (float) Math.sin(yaw)).mul(s);
			Vec3 up = new Vec3((float) -Math.sin(yaw) * tilt, 1, (float) Math.cos(yaw) * tilt).normalize().mul(s);
			Vec3 center = new Vec3(c.x + ox, c.y + oy, c.z + oz);
			Vec3 n = right.copy().cross(up).normalize();
			// bias normals upwards for softer canopy lighting
			n.add(0, 0.8f, 0).normalize();
			int tint = MeshData.rgba(rng.range(0.85f, 1.05f), rng.range(0.9f, 1.05f), rng.range(0.85f, 1f), 1f);
			int a = m.vertex(center.x - right.x - up.x, center.y - right.y - up.y, center.z - right.z - up.z, n.x, n.y, n.z, 0, 0, tint);
			int b = m.vertex(center.x + right.x - up.x, center.y + right.y - up.y, center.z + right.z - up.z, n.x, n.y, n.z, 2, 0, tint);
			int cc = m.vertex(center.x + right.x + up.x, center.y + right.y + up.y, center.z + right.z + up.z, n.x, n.y, n.z, 2, 2, tint);
			int d = m.vertex(center.x - right.x + up.x, center.y - right.y + up.y, center.z - right.z + up.z, n.x, n.y, n.z, 0, 2, tint);
			m.quad(a, b, cc, d);
		}
	}

	private Prop pine(String name, Rng rng) {
		float height = rng.range(9f, 15f);
		MeshData trunk = new MeshData();
		Primitives.cylinder(trunk, 0, 0, -0.3f, height, 0.3f, 0.05f, 7, WHITE, WHITE, false);
		MeshData leaves = new MeshData();
		int layers = 7;
		for (int l = 0; l < layers; l++) {
			float t = l / (float) (layers - 1);
			float y = height * (0.25f + t * 0.7f);
			float r = (1f - t) * 3.0f + 0.6f;
			for (int k = 0; k < 4; k++) {
				float yaw = k * 0.785f + l * 0.4f;
				float dx = (float) Math.cos(yaw) * r, dz = (float) Math.sin(yaw) * r;
				int top = MeshData.rgba(0.75f, 0.85f, 0.8f, 1f);
				int a = leaves.vertex(-dx, y - 0.6f, -dz, 0, 1, 0, 0, 0, top);
				int b = leaves.vertex(dx, y - 0.6f, dz, 0, 1, 0, 2, 0, top);
				int c = leaves.vertex(dx * 0.2f, y + 1.6f, dz * 0.2f, 0, 1, 0, 2, 2, top);
				int d = leaves.vertex(-dx * 0.2f, y + 1.6f, -dz * 0.2f, 0, 1, 0, 0, 2, top);
				leaves.quad(a, b, c, d);
			}
		}
		Prop p = new Prop(name);
		p.part(mesh(name + "_trunk", trunk), "bark", RenderObject.Pass.OPAQUE);
		p.part(mesh(name + "_leaves", leaves), "foliage_dark", RenderObject.Pass.FOLIAGE);
		p.box(0, height * 0.3f, 0, 0.3f, height * 0.3f, 0.3f);
		return p;
	}

	private Prop deadTree(String name, Rng rng) {
		float height = rng.range(5f, 8f);
		MeshData trunk = new MeshData();
		Primitives.cylinder(trunk, 0, 0, -0.3f, height, 0.28f, 0.06f, 7, WHITE, WHITE, false);
		for (int b = 0; b < 5; b++) {
			float a = rng.nextFloat() * 6.28f;
			float by = height * rng.range(0.35f, 0.8f);
			float len = rng.range(1f, 2.4f);
			addBranch(trunk, new Vec3(0, by, 0), new Vec3((float) Math.cos(a) * len, by + len * 0.6f, (float) Math.sin(a) * len), 0.1f, 0.02f);
		}
		trunk.tint(0x8A8279);
		Prop p = new Prop(name);
		p.part(mesh(name, trunk), "bark", RenderObject.Pass.OPAQUE);
		p.box(0, height * 0.3f, 0, 0.28f, height * 0.3f, 0.28f);
		return p;
	}

	private Prop bush(String name, Rng rng) {
		MeshData leaves = new MeshData();
		for (int i = 0; i < 3; i++) leafCluster(leaves, new Vec3(rng.range(-0.5f, 0.5f), 0.7f, rng.range(-0.5f, 0.5f)), 0.9f, rng, 6);
		Prop p = new Prop(name);
		p.part(mesh(name, leaves), "leaves", RenderObject.Pass.FOLIAGE);
		p.castsShadow = true;
		p.maxDistance = 160f;
		return p;
	}

	private Prop grass(String name, Rng rng) {
		MeshData m = new MeshData();
		for (int i = 0; i < 4; i++) {
			float yaw = i * 0.8f + rng.nextFloat();
			float w = rng.range(0.8f, 1.3f), h = rng.range(0.45f, 0.8f);
			float ox = rng.range(-0.3f, 0.3f), oz = rng.range(-0.3f, 0.3f);
			Primitives.card(m, ox, oz, yaw, w, h, -0.02f, MeshData.rgba(1, 1, 1, 0f), MeshData.rgba(1, 1, 1, 1f));
		}
		Prop p = new Prop(name);
		p.part(mesh(name, m), "grass_blades", RenderObject.Pass.FOLIAGE);
		p.castsShadow = false;
		p.maxDistance = 70f;
		return p;
	}

	private Prop rock(String name, Rng rng, float size) {
		MeshData m = new MeshData();
		Primitives.sphere(m, 0, size * 0.25f, 0, size, size * rng.range(0.5f, 0.8f), size * rng.range(0.7f, 1f), 7, 10, WHITE, noise, 0.35f);
		Prop p = new Prop(name);
		p.part(mesh(name, m), "terrain_rock", RenderObject.Pass.OPAQUE);
		p.box(0, size * 0.3f, 0, size * 0.8f, size * 0.5f, size * 0.8f);
		return p;
	}

	// ------------------------------------------------------------------ urban

	private Prop car(String name, int paint, boolean wrecked) {
		int c = MeshData.rgb(paint, 0f);
		MeshData body = new MeshData();
		Primitives.box(body, -0.9f, 0.35f, -2.1f, 0.9f, 0.95f, 2.1f, c);
		// cabin roof
		Primitives.box(body, -0.8f, 1.35f, -1.0f, 0.8f, 1.45f, 0.9f, c);
		// pillars
		for (float x : new float[] {-0.78f, 0.72f}) {
			Primitives.box(body, x, 0.95f, -1.05f, x + 0.06f, 1.4f, -0.95f, c);
			Primitives.box(body, x, 0.95f, 0.85f, x + 0.06f, 1.4f, 0.95f, c);
		}
		MeshData glass = new MeshData();
		Primitives.box(glass, -0.76f, 0.95f, -0.98f, 0.76f, 1.35f, 0.88f, WHITE);
		MeshData tires = new MeshData();
		for (float x : new float[] {-0.95f, 0.75f}) {
			for (float z : new float[] {-1.35f, 1.35f}) {
				MeshData w = new MeshData();
				Primitives.cylinder(w, 0, 0, 0, 0.22f, 0.36f, 0.36f, 10, WHITE, WHITE, true);
				Mat4 m = new Mat4().compose(new Vec3(x + (x < 0 ? 0 : 0.2f), wrecked ? 0.25f : 0.36f, z), Quat.fromAxisAngle(0, 0, 1, (float) Math.PI / 2), new Vec3(1, 1, 1));
				tires.append(w, m);
			}
		}
		Prop p = new Prop(name);
		p.part(mesh(name + "_body", body), "car_paint", RenderObject.Pass.OPAQUE);
		p.part(mesh(name + "_glass", glass), "glass", RenderObject.Pass.OPAQUE);
		p.part(mesh(name + "_tires", tires), "tire", RenderObject.Pass.OPAQUE);
		p.box(0, 0.75f, 0, 0.95f, 0.75f, 2.15f);
		return p;
	}

	private Prop streetLamp(String name, boolean lit) {
		MeshData pole = new MeshData();
		Primitives.cylinder(pole, 0, 0, 0, 6.5f, 0.09f, 0.07f, 8, WHITE, WHITE, true);
		Primitives.box(pole, -0.04f, 6.3f, 0, 0.04f, 6.4f, 1.4f, WHITE);
		MeshData head = new MeshData();
		Primitives.box(head, -0.18f, 6.15f, 1.1f, 0.18f, 6.3f, 1.6f, WHITE);
		Prop p = new Prop(name);
		p.part(mesh(name + "_pole", pole), "rust_metal", RenderObject.Pass.OPAQUE);
		p.part(mesh(name + "_head", head), lit ? "lamp_warm" : "steel", RenderObject.Pass.OPAQUE);
		p.box(0, 3.2f, 0, 0.12f, 3.2f, 0.12f);
		return p;
	}

	private Prop bench() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.9f, 0.42f, -0.22f, 0.9f, 0.48f, 0.22f, WHITE);
		Primitives.box(m, -0.9f, 0.5f, 0.18f, 0.9f, 0.95f, 0.24f, WHITE);
		for (float x : new float[] {-0.8f, 0.72f}) Primitives.box(m, x, 0, -0.2f, x + 0.08f, 0.42f, 0.2f, WHITE);
		Prop p = new Prop("bench");
		p.part(mesh("bench", m), "wood", RenderObject.Pass.OPAQUE);
		p.box(0, 0.45f, 0, 0.9f, 0.45f, 0.25f);
		return p;
	}

	private Prop barrier() {
		MeshData m = new MeshData();
		Primitives.box(m, -1.5f, 0, -0.3f, 1.5f, 0.3f, 0.3f, WHITE);
		Primitives.box(m, -1.5f, 0.3f, -0.15f, 1.5f, 0.85f, 0.15f, WHITE);
		Prop p = new Prop("barrier");
		p.part(mesh("barrier", m), "concrete", RenderObject.Pass.OPAQUE);
		p.box(0, 0.42f, 0, 1.5f, 0.42f, 0.3f);
		return p;
	}

	private Prop crate() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.45f, 0, -0.35f, 0.45f, 0.6f, 0.35f, WHITE);
		Primitives.box(m, -0.47f, 0.55f, -0.37f, 0.47f, 0.62f, 0.37f, MeshData.rgba(0.7f, 0.7f, 0.7f, 1));
		Prop p = new Prop("crate");
		p.part(mesh("crate", m), "crate", RenderObject.Pass.OPAQUE);
		p.box(0, 0.31f, 0, 0.47f, 0.31f, 0.37f);
		return p;
	}

	private Prop barrel() {
		MeshData m = new MeshData();
		Primitives.cylinder(m, 0, 0, 0, 0.9f, 0.3f, 0.3f, 12, WHITE, WHITE, true);
		Prop p = new Prop("barrel");
		p.part(mesh("barrel", m), "rust_metal", RenderObject.Pass.OPAQUE);
		p.box(0, 0.45f, 0, 0.3f, 0.45f, 0.3f);
		return p;
	}

	private Prop dumpster() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.95f, 0.15f, -0.65f, 0.95f, 1.2f, 0.65f, MeshData.rgb(0x3E5C46, 1));
		Prop p = new Prop("dumpster");
		p.part(mesh("dumpster", m), "rust_metal", RenderObject.Pass.OPAQUE);
		p.box(0, 0.65f, 0, 0.95f, 0.6f, 0.65f);
		return p;
	}

	private Prop trafficLight() {
		MeshData pole = new MeshData();
		Primitives.cylinder(pole, 0, 0, 0, 5.2f, 0.1f, 0.08f, 8, WHITE, WHITE, true);
		Primitives.box(pole, -0.04f, 5.0f, 0, 0.04f, 5.1f, 3.2f, WHITE);
		Primitives.box(pole, -0.2f, 4.2f, 2.9f, 0.2f, 5.0f, 3.2f, MeshData.rgb(0x2A2A2A, 1));
		Prop p = new Prop("traffic_light");
		p.part(mesh("traffic_light", pole), "steel", RenderObject.Pass.OPAQUE);
		p.box(0, 2.6f, 0, 0.12f, 2.6f, 0.12f);
		return p;
	}

	private Prop debris(String name, Rng rng) {
		MeshData m = new MeshData();
		for (int i = 0; i < 9; i++) {
			float w = rng.range(0.3f, 1.3f), h = rng.range(0.15f, 0.6f), d = rng.range(0.3f, 1.1f);
			MeshData b = new MeshData();
			Primitives.box(b, -w / 2, 0, -d / 2, w / 2, h, d / 2, MeshData.rgba(rng.range(0.6f, 1f), rng.range(0.6f, 0.95f), rng.range(0.55f, 0.9f), 1));
			m.append(b, new Mat4().compose(new Vec3(rng.range(-1.5f, 1.5f), rng.range(-0.1f, 0.3f), rng.range(-1.5f, 1.5f)), Quat.fromEuler(rng.nextFloat() * 6f, rng.range(-0.4f, 0.4f), rng.range(-0.4f, 0.4f)), new Vec3(1, 1, 1)));
		}
		Prop p = new Prop(name);
		p.part(mesh(name, m), "concrete", RenderObject.Pass.OPAQUE);
		p.box(0, 0.3f, 0, 1.6f, 0.3f, 1.6f);
		return p;
	}

	private Prop ivy() {
		MeshData m = new MeshData();
		int top = MeshData.rgba(1, 1, 1, 0.35f), bottom = MeshData.rgba(1, 1, 1, 0.1f);
		int a = m.vertex(-2f, 0, 0.03f, 0, 0, 1, 0, 0, bottom);
		int b = m.vertex(2f, 0, 0.03f, 0, 0, 1, 2, 0, bottom);
		int c = m.vertex(2f, 6f, 0.03f, 0, 0, 1, 2, 3, top);
		int d = m.vertex(-2f, 6f, 0.03f, 0, 0, 1, 0, 3, top);
		m.quad(a, b, c, d);
		Prop p = new Prop("ivy");
		p.part(mesh("ivy", m), "ivy", RenderObject.Pass.FOLIAGE);
		p.castsShadow = false;
		p.maxDistance = 220f;
		return p;
	}

	// ------------------------------------------------------------------ camp, lab, special

	private Prop tent() {
		MeshData m = new MeshData();
		float w = 1.6f, d = 2.2f, h = 1.7f;
		int c = MeshData.rgb(0x6F7B5A, 1);
		for (int side = -1; side <= 1; side += 2) {
			int a = m.vertex(side * w, 0, -d, side, 0.9f, 0, 0, 0, c);
			int b = m.vertex(side * w, 0, d, side, 0.9f, 0, 2 * d, 0, c);
			int cc = m.vertex(0, h, d, side, 0.9f, 0, 2 * d, 2, c);
			int dd = m.vertex(0, h, -d, side, 0.9f, 0, 0, 2, c);
			if (side > 0) m.quad(a, dd, cc, b);
			else m.quad(a, b, cc, dd);
		}
		int bl = m.vertex(-w, 0, -d, 0, 0, -1, 0, 0, c), br = m.vertex(w, 0, -d, 0, 0, -1, 1, 0, c), tp = m.vertex(0, h, -d, 0, 0, -1, 0.5f, 1, c);
		m.triangle(bl, tp, br);
		Prop p = new Prop("tent");
		p.part(mesh("tent", m), "cloth", RenderObject.Pass.OPAQUE);
		p.box(0, h / 2, 0, w, h / 2, d);
		return p;
	}

	private Prop campfire() {
		MeshData stones = new MeshData();
		for (int i = 0; i < 9; i++) {
			float a = i / 9f * 6.28f;
			Primitives.sphere(stones, (float) Math.cos(a) * 0.65f, 0.08f, (float) Math.sin(a) * 0.65f, 0.18f, 0.14f, 0.18f, 4, 6, WHITE, null, 0);
		}
		MeshData logs = new MeshData();
		for (int i = 0; i < 4; i++) {
			MeshData l = new MeshData();
			Primitives.cylinder(l, 0, 0, 0, 1.0f, 0.07f, 0.07f, 6, WHITE, WHITE, true);
			logs.append(l, new Mat4().compose(new Vec3(0, 0.05f, 0), Quat.fromEuler(i * 1.57f, 0, 1.1f), new Vec3(1, 1, 1)));
		}
		Prop p = new Prop("campfire");
		p.part(mesh("campfire_stones", stones), "terrain_rock", RenderObject.Pass.OPAQUE);
		p.part(mesh("campfire_logs", logs), "bark", RenderObject.Pass.OPAQUE);
		p.box(0, 0.15f, 0, 0.8f, 0.15f, 0.8f);
		return p;
	}

	private Prop fence() {
		MeshData m = new MeshData();
		for (float x = -2f; x <= 2.01f; x += 1f) Primitives.box(m, x - 0.05f, 0, -0.05f, x + 0.05f, 1.6f, 0.05f, WHITE);
		Primitives.box(m, -2f, 1.3f, -0.03f, 2f, 1.4f, 0.03f, WHITE);
		Primitives.box(m, -2f, 0.5f, -0.03f, 2f, 0.6f, 0.03f, WHITE);
		Prop p = new Prop("fence");
		p.part(mesh("fence", m), "wood", RenderObject.Pass.OPAQUE);
		p.box(0, 0.8f, 0, 2f, 0.8f, 0.08f);
		return p;
	}

	/** Energy pylon used by the power-station boss encounter. */
	private Prop pylon() {
		MeshData frame = new MeshData();
		Primitives.cylinder(frame, 0, 0, 0, 0.6f, 1.2f, 1.0f, 8, WHITE, WHITE, true);
		Primitives.cylinder(frame, 0, 0, 0.6f, 5.5f, 0.35f, 0.25f, 8, WHITE, WHITE, true);
		MeshData core = new MeshData();
		Primitives.sphere(core, 0, 6.2f, 0, 0.75f, 0.75f, 0.75f, 10, 14, WHITE, null, 0);
		Prop p = new Prop("pylon");
		p.part(mesh("pylon_frame", frame), "tower_metal", RenderObject.Pass.OPAQUE);
		p.part(mesh("pylon_core", core), "energy", RenderObject.Pass.OPAQUE);
		p.box(0, 3f, 0, 1.0f, 3f, 1.0f);
		return p;
	}

	private Prop bed() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.5f, 0.3f, -1f, 0.5f, 0.55f, 1f, WHITE);
		MeshData frame = new MeshData();
		Primitives.box(frame, -0.55f, 0, -1.05f, 0.55f, 0.3f, 1.05f, WHITE);
		Prop p = new Prop("bed");
		p.part(mesh("bed_mattress", m), "fabric", RenderObject.Pass.OPAQUE);
		p.part(mesh("bed_frame", frame), "steel", RenderObject.Pass.OPAQUE);
		p.box(0, 0.28f, 0, 0.55f, 0.28f, 1.05f);
		return p;
	}

	private Prop desk() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.8f, 0.72f, -0.4f, 0.8f, 0.78f, 0.4f, WHITE);
		for (float x : new float[] {-0.75f, 0.7f}) for (float z : new float[] {-0.35f, 0.3f}) Primitives.box(m, x, 0, z, x + 0.05f, 0.72f, z + 0.05f, WHITE);
		Prop p = new Prop("desk");
		p.part(mesh("desk", m), "medical_white", RenderObject.Pass.OPAQUE);
		p.box(0, 0.39f, 0, 0.8f, 0.39f, 0.4f);
		return p;
	}

	private Prop terminal() {
		MeshData body = new MeshData();
		Primitives.box(body, -0.3f, 0.78f, -0.15f, 0.3f, 0.82f, 0.1f, WHITE);
		Primitives.box(body, -0.04f, 0.82f, 0.0f, 0.04f, 1.0f, 0.05f, WHITE);
		Primitives.box(body, -0.32f, 1.0f, -0.02f, 0.32f, 1.4f, 0.04f, WHITE);
		MeshData screen = new MeshData();
		Primitives.box(screen, -0.29f, 1.03f, -0.035f, 0.29f, 1.37f, -0.02f, WHITE);
		Prop p = new Prop("terminal");
		p.part(mesh("terminal_body", body), "steel", RenderObject.Pass.OPAQUE);
		p.part(mesh("terminal_screen", screen), "screen", RenderObject.Pass.OPAQUE);
		return p;
	}

	private Prop shelf() {
		MeshData m = new MeshData();
		for (float y = 0; y <= 1.8f; y += 0.6f) Primitives.box(m, -0.9f, y, -0.25f, 0.9f, y + 0.04f, 0.25f, WHITE);
		for (float x : new float[] {-0.9f, 0.86f}) Primitives.box(m, x, 0, -0.25f, x + 0.04f, 1.85f, 0.25f, WHITE);
		Prop p = new Prop("shelf");
		p.part(mesh("shelf", m), "steel", RenderObject.Pass.OPAQUE);
		p.box(0, 0.92f, 0, 0.9f, 0.92f, 0.25f);
		return p;
	}

	private Prop medCabinet() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.5f, 0, -0.25f, 0.5f, 1.6f, 0.25f, WHITE);
		MeshData cross = new MeshData();
		Primitives.box(cross, -0.15f, 1.15f, 0.25f, 0.15f, 1.21f, 0.27f, WHITE);
		Primitives.box(cross, -0.03f, 1.03f, 0.25f, 0.03f, 1.33f, 0.27f, WHITE);
		Prop p = new Prop("med_cabinet");
		p.part(mesh("med_cabinet", m), "medical_white", RenderObject.Pass.OPAQUE);
		p.part(mesh("med_cabinet_cross", cross), "energy_red", RenderObject.Pass.OPAQUE);
		p.box(0, 0.8f, 0, 0.5f, 0.8f, 0.25f);
		return p;
	}

	/** Research record / data pad lying on a surface. */
	private Prop record() {
		MeshData m = new MeshData();
		Primitives.box(m, -0.12f, 0, -0.17f, 0.12f, 0.015f, 0.17f, WHITE);
		MeshData s = new MeshData();
		Primitives.box(s, -0.1f, 0.015f, -0.14f, 0.1f, 0.02f, 0.14f, WHITE);
		Prop p = new Prop("record");
		p.part(mesh("record", m), "steel", RenderObject.Pass.OPAQUE);
		p.part(mesh("record_screen", s), "screen", RenderObject.Pass.OPAQUE);
		p.castsShadow = false;
		return p;
	}

	private Prop syringeCase() {
		MeshData box = new MeshData();
		Primitives.box(box, -0.3f, 0, -0.18f, 0.3f, 0.16f, 0.18f, WHITE);
		MeshData vials = new MeshData();
		for (int i = 0; i < 4; i++) Primitives.cylinder(vials, -0.18f + i * 0.12f, 0, 0.16f, 0.24f, 0.025f, 0.025f, 6, WHITE, WHITE, true);
		Prop p = new Prop("syringe_case");
		p.part(mesh("syringe_case", box), "medical_white", RenderObject.Pass.OPAQUE);
		p.part(mesh("syringe_vials", vials), "syringe_fluid", RenderObject.Pass.OPAQUE);
		p.box(0, 0.1f, 0, 0.3f, 0.1f, 0.18f);
		return p;
	}

	private Prop flowerBed() {
		MeshData box = new MeshData();
		Primitives.box(box, -1.2f, 0, -0.5f, 1.2f, 0.35f, 0.5f, WHITE);
		MeshData plants = new MeshData();
		Rng rng = new Rng(77);
		for (int i = 0; i < 5; i++) leafCluster(plants, new Vec3(-0.9f + i * 0.45f, 0.65f, 0), 0.35f, rng, 3);
		Prop p = new Prop("flower_bed");
		p.part(mesh("flower_bed_box", box), "wood", RenderObject.Pass.OPAQUE);
		p.part(mesh("flower_bed_plants", plants), "leaves", RenderObject.Pass.FOLIAGE);
		p.box(0, 0.2f, 0, 1.2f, 0.2f, 0.5f);
		return p;
	}

	public void dispose() {
		for (Mesh m : meshes) m.dispose();
		meshes.clear();
		props.clear();
		families.clear();
	}
}
