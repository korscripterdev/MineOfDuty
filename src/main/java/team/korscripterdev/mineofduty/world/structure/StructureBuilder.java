package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.mesh.Primitives;
import team.korscripterdev.mineofduty.engine.scene.PointLight;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Noise;
import team.korscripterdev.mineofduty.math.Quat;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.generation.Terrain;

import java.util.ArrayList;
import java.util.List;

/**
 * Hand-designed landmarks of the campaign. Positions match {@code WorldLayout}; every gameplay anchor is
 * emitted as a {@link PointOfInterest} with a stable id that missions and dialogue refer to.
 */
public final class StructureBuilder {
	/** Interiors below ground are reached by elevators/stairs (instanced underground levels). */
	public static final float LAB_BASEMENT_Y = -50f;
	public static final float SUBWAY_Y = -40f;

	private final Terrain terrain;
	private final ContentSink sink;
	private final Rng rng;
	private final Noise noise;
	/** Footprints that city generation must avoid: {x0, z0, x1, z1}. */
	public final List<float[]> reserved = new ArrayList<>();

	public StructureBuilder(Terrain terrain, ContentSink sink, long seed) {
		this.terrain = terrain;
		this.sink = sink;
		this.rng = new Rng(seed ^ 0x57A7L);
		this.noise = new Noise(seed ^ 0xB10BL);
	}

	private float h(float x, float z) {
		return terrain.height(x, z);
	}

	public void buildAll() {
		camp();
		lab();
		hospital();
		powerStation();
		subway();
		observatory();
		bridge();
		farmland();
		spire();
		growthsAndLandmarks();
	}

	// ------------------------------------------------------------------ camp

	private void camp() {
		float cx = 0, cz = 0, y = h(cx, cz);
		sink.poi("camp_center", PointOfInterest.Type.TRIGGER, cx, y, cz, 0).with("radius", "34").with("area", "camp");
		// fence ring with a gate towards the road (south-east)
		int segments = 44;
		float radius = 30f;
		for (int i = 0; i < segments; i++) {
			float a = i / (float) segments * 6.2832f;
			if (Math.abs(a - 1.0f) < 0.18f) continue; // gate
			float x = cx + (float) Math.cos(a) * radius, z = cz + (float) Math.sin(a) * radius;
			sink.prop("fence", x, h(x, z), z, -a + (float) Math.PI / 2);
		}
		// tents with beds
		for (int i = 0; i < 6; i++) {
			float a = 2.4f + i * 0.62f;
			float x = cx + (float) Math.cos(a) * 18f, z = cz + (float) Math.sin(a) * 18f;
			float yaw = -a - (float) Math.PI / 2;
			sink.prop("tent", x, h(x, z), z, yaw);
			sink.poi("camp_bed_" + i, PointOfInterest.Type.BED, x, h(x, z) + 0.2f, z, yaw);
		}
		sink.prop("campfire", cx, y, cz, 0);
		PointLight fire = sink.light(cx, y + 0.8f, cz, 0xFF8A3A, 40f, 14f);
		fire.flicker = 0.25f;
		fire.flickerSeed = 3.1f;
		sink.poi("camp_campfire", PointOfInterest.Type.CAMPFIRE, cx, y, cz, 0);
		for (int i = 0; i < 4; i++) {
			float a = i * 1.57f + 0.4f;
			sink.prop("bench", cx + (float) Math.cos(a) * 3.2f, y, cz + (float) Math.sin(a) * 3.2f, -a);
		}
		// greenhouse: steel frame, glass panels, planters inside
		float gx = -14, gz = 10, gy = h(gx, gz);
		InteriorBuilder ib = new InteriorBuilder(sink, 1f);
		ib.wall("glass", gx - 6, gz - 4, gx + 6, gz - 4, gy, 3f, 0.1f, 6f);
		ib.wall("glass", gx - 6, gz + 4, gx + 6, gz + 4, gy, 3f, 0.1f);
		ib.wall("glass", gx - 6, gz - 4, gx - 6, gz + 4, gy, 3f, 0.1f);
		ib.wall("glass", gx + 6, gz - 4, gx + 6, gz + 4, gy, 3f, 0.1f);
		ib.box("steel", gx - 6.1f, gy + 3f, gz - 4.1f, gx + 6.1f, gy + 3.15f, gz + 4.1f, true);
		for (float fx = gx - 6; fx <= gx + 6.01f; fx += 3) ib.box("steel", fx - 0.06f, gy, gz - 4.06f, fx + 0.06f, gy + 3f, gz - 3.94f, false);
		ib.finish("greenhouse");
		for (int i = 0; i < 3; i++) sink.prop("flower_bed", gx - 3 + i * 3, gy, gz + 1.5f, (float) Math.PI / 2);
		sink.light(gx, gy + 2.6f, gz, 0xFFE2B0, 8f, 9f);
		// supplies, trucks, radio mast
		sink.prop("crate", 9, h(9, -8), -8, 0.3f);
		sink.prop("crate", 10, h(10, -7) + 0.62f, -7, 0.1f);
		sink.prop("barrel", 11.5f, h(11.5f, -9), -9, 0);
		sink.poi("camp_stash", PointOfInterest.Type.STASH, 10, h(10, -8) + 0.6f, -8, 0);
		sink.prop(sink.props().get("car_3"), 20, h(20, 4), 4, 1.2f, 1f, 1f);
		sink.prop(sink.props().get("car_1"), 16, h(16, -16), -16, 2.6f, 1f, 1f);
		MeshData mast = new MeshData();
		Primitives.cylinder(mast, 0, 0, 0, 14f, 0.12f, 0.05f, 6, -1, -1, true);
		Primitives.box(mast, -0.8f, 13f, -0.03f, 0.8f, 13.1f, 0.03f, -1);
		sink.mesh("radio_mast", mast, "rust_metal", RenderObject.Pass.OPAQUE, new Vec3(-6, h(-6, -12), -12), 0, 1f);
		sink.collider(new BoxCollider(-6, h(-6, -12) + 7, -12, 0.15f, 7, 0.15f, 0));
		sink.light(-6, h(-6, -12) + 13.2f, -12, 0xFF3A2A, 6f, 4f).flicker = 0.9f;
		for (int i = 0; i < 5; i++) {
			float a = 0.3f + i * 1.25f;
			sink.poi("camp_spawn_" + i, PointOfInterest.Type.NPC_SPAWN, cx + (float) Math.cos(a) * 6, y, cz + (float) Math.sin(a) * 6, -a).with("role", "companion").with("index", String.valueOf(i));
		}
		for (int i = 0; i < 12; i++) {
			float a = rng.nextFloat() * 6.28f, r = rng.range(8, 26);
			float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
			sink.prop(sink.props().pick("grass", rng), x, h(x, z), z, rng.nextFloat() * 6.28f, 1.2f, 1f);
		}
		reserved.add(new float[] {-40, -40, 40, 40});
	}

	// ------------------------------------------------------------------ Helix Research Institute

	private void lab() {
		float x0 = 668, x1 = 712, z0 = 126, z1 = 154;
		float y = h(690, 140) + 0.05f;
		float hgt = 4.2f;
		InteriorBuilder ib = new InteriorBuilder(sink, 0f);
		InteriorBuilder shell = new InteriorBuilder(sink, 1f);
		ib.floor("tile_floor", x0, z0, x1, z1, y + 0.3f);
		float fy = y + 0.3f;
		// outer walls (facade material outside), entrance in the south wall
		shell.wall("concrete", x0, z1, x1, z1, fy, hgt, 0.4f, 22f);
		shell.wall("concrete", x0, z0, x1, z0, fy, hgt, 0.4f);
		shell.wall("concrete", x0, z0, x0, z1, fy, hgt, 0.4f, 6f);
		shell.wall("concrete", x1, z0, x1, z1, fy, hgt, 0.4f);
		shell.ceiling("concrete", x0 - 0.5f, z0 - 0.5f, x1 + 0.5f, z1 + 0.5f, fy + hgt);
		// interior partitions: lobby (south), lab A (west), lab B (east), office NW, storage NE, elevator N
		ib.wall("lab_wall", x0, 144, x1, 144, fy, hgt, 0.2f, 8f, 22f, 36f);
		ib.wall("lab_wall", 684, z0, 684, 144, fy, hgt, 0.2f, 12f);
		ib.wall("lab_wall", 696, z0, 696, 144, fy, hgt, 0.2f, 12f);
		ib.wall("lab_wall", 684, 135, 696, 135, fy, hgt, 0.2f, 6f);
		ib.finish("lab_interior");
		shell.finish("lab_shell");
		// furniture
		sink.prop("desk", 676, fy, 150, 0);
		sink.prop("terminal", 676, fy, 150.2f, (float) Math.PI);
		sink.poi("lab_terminal_main", PointOfInterest.Type.TERMINAL, 676, fy + 1.2f, 149.6f, 0).with("record", "helix_terminal");
		for (int i = 0; i < 3; i++) sink.prop("bench", 700 + i * 3, fy, 151, (float) Math.PI);
		// lab A (west)
		for (int i = 0; i < 3; i++) sink.prop("desk", 672 + i * 4, fy, 139, 0);
		sink.prop("syringe_case", 676, fy + 0.78f, 139, 0.2f);
		sink.poi("lab_syringe_a", PointOfInterest.Type.SYRINGE_CASE, 676, fy + 1.0f, 139, 0).with("count", "2");
		sink.prop("record", 672, fy + 0.78f, 139, 0.4f);
		sink.poi("lab_record_1", PointOfInterest.Type.RECORD, 672, fy + 0.85f, 139, 0).with("record", "helix_log_01");
		sink.prop("shelf", 670, fy, 130, (float) Math.PI / 2);
		// lab B (east)
		for (int i = 0; i < 3; i++) sink.prop("desk", 700 + i * 4, fy, 139, 0);
		sink.prop("med_cabinet", 710.5f, fy, 132, -(float) Math.PI / 2);
		sink.prop("syringe_case", 704, fy + 0.78f, 139, -0.3f);
		sink.poi("lab_syringe_b", PointOfInterest.Type.SYRINGE_CASE, 704, fy + 1.0f, 139, 0).with("count", "1");
		sink.prop("record", 708, fy + 0.78f, 139, 0.1f);
		sink.poi("lab_record_2", PointOfInterest.Type.RECORD, 708, fy + 0.85f, 139, 0).with("record", "helix_log_02");
		// office & storage
		sink.prop("desk", 690, fy, 130, 0);
		sink.prop("terminal", 690, fy, 130.2f, (float) Math.PI);
		sink.prop("record", 688.8f, fy + 0.78f, 130, 0.2f);
		sink.poi("lab_record_3", PointOfInterest.Type.RECORD, 688.8f, fy + 0.85f, 130, 0).with("record", "helix_log_03");
		sink.prop("shelf", 692, fy, 127, 0);
		sink.prop("crate", 694, fy, 140, 0.4f);
		sink.poi("lab_loot_storage", PointOfInterest.Type.LOOT, 694, fy + 0.6f, 140, 0).with("table", "lab");
		// elevator alcove (north wall, office side)
		sink.poi("lab_elevator_up", PointOfInterest.Type.ELEVATOR, 690, fy, 128, 0).with("target", "lab_elevator_down").with("label", "elevator.down");
		// cold ceiling lights, a couple flickering
		float[][] lamps = {{676, 150}, {704, 150}, {676, 138}, {704, 138}, {690, 130}, {690, 140}};
		for (int i = 0; i < lamps.length; i++) {
			PointLight l = sink.light(lamps[i][0], fy + hgt - 0.3f, lamps[i][1], 0xCFE8FF, 14f, 10f);
			if (i % 3 == 1) {
				l.flicker = 0.7f;
				l.flickerSeed = i * 1.7f;
			}
			MeshData tube = new MeshData();
			Primitives.box(tube, -0.6f, -0.05f, -0.08f, 0.6f, 0.0f, 0.08f, -1);
			sink.meshNoShadow("lab_lamp", tube, "lamp_cold", RenderObject.Pass.OPAQUE, new Vec3(lamps[i][0], fy + hgt, lamps[i][1]), 120f);
		}
		sink.poi("lab_entrance", PointOfInterest.Type.TRIGGER, 690, fy, 158, 0).with("radius", "10").with("area", "helix_institute");
		// sign and parking lot
		MeshData sign = new MeshData();
		Primitives.box(sign, -4f, 0, -0.15f, 4f, 1.2f, 0.15f, -1);
		sink.mesh("lab_sign", sign, "medical_white", RenderObject.Pass.OPAQUE, new Vec3(690, y + 0.2f, 166), 0, 1f);
		sink.collider(new BoxCollider(690, y + 0.8f, 166, 4f, 0.6f, 0.15f, 0));
		for (int i = 0; i < 4; i++) sink.prop(sink.props().pick("car", rng), 672 + i * 6, h(672 + i * 6, 172), 172, (float) Math.PI / 2 + rng.range(-0.2f, 0.2f), 1f, 1f);
		sink.poi("lab_outside_horde", PointOfInterest.Type.ZOMBIE_SPAWN, 700, h(700, 175), 175, 0).with("count", "4").with("types", "walker,runner");

		// ---- underground archive (reached by elevator)
		float by = LAB_BASEMENT_Y;
		InteriorBuilder bb = new InteriorBuilder(sink, 0f);
		float bx0 = 675, bx1 = 705, bz0 = 125, bz1 = 145;
		bb.floor("tile_floor", bx0, bz0, bx1, bz1, by);
		bb.ceiling("concrete", bx0, bz0, bx1, bz1, by + 3.6f);
		bb.wall("lab_wall", bx0, bz0, bx1, bz0, by, 3.6f, 0.3f);
		bb.wall("lab_wall", bx0, bz1, bx1, bz1, by, 3.6f, 0.3f);
		bb.wall("lab_wall", bx0, bz0, bx0, bz1, by, 3.6f, 0.3f);
		bb.wall("lab_wall", bx1, bz0, bx1, bz1, by, 3.6f, 0.3f);
		bb.wall("lab_wall", 690, bz0, 690, bz1, by, 3.6f, 0.2f, 10f);
		// containment cell with glass front
		bb.wall("glass", 697, bz0, 697, 133, by, 3.6f, 0.1f);
		bb.wall("glass", 697, 133, bx1, 133, by, 3.6f, 0.1f, 4f);
		bb.finish("lab_basement");
		sink.poi("lab_elevator_down", PointOfInterest.Type.ELEVATOR, 680, by, 128, 0).with("target", "lab_elevator_up").with("label", "elevator.up");
		sink.prop("shelf", 678, by, 143, 0);
		sink.prop("shelf", 683, by, 143, 0);
		sink.prop("desk", 686, by, 136, 0);
		sink.prop("terminal", 686, by, 136.2f, (float) Math.PI);
		sink.prop("record", 684.8f, by + 0.78f, 136, 0.3f);
		sink.poi("lab_archive_record", PointOfInterest.Type.RECORD, 684.8f, by + 0.85f, 136, 0).with("record", "helix_archive");
		sink.prop("syringe_case", 694, by + 0.0f, 143, 0);
		sink.poi("lab_basement_syringes", PointOfInterest.Type.SYRINGE_CASE, 694, by + 0.3f, 143, 0).with("count", "3");
		sink.poi("lab_basement_containment", PointOfInterest.Type.ZOMBIE_SPAWN, 701, by, 129, 0).with("count", "1").with("types", "glimmer").with("story", "subject_zero");
		for (float[] l : new float[][] {{680, 135}, {695, 140}, {701, 129}}) sink.light(l[0], by + 3.2f, l[1], 0xBFE8FF, 10f, 9f).flicker = l[0] > 700 ? 0.8f : 0f;
		reserved.add(new float[] {650, 110, 730, 185});
	}

	// ------------------------------------------------------------------ St. Aurora Hospital

	private void hospital() {
		float cx = 460, cz = -575, y = h(cx, cz);
		BuildingGenerator.build(new BuildingGenerator.Spec(cx, y, cz - 12, 46, 20, 9, 0f, "facade_warm", 0.5f, 4242), sink);
		// enterable ward wing in front
		float x0 = 440, x1 = 480, z0 = -562, z1 = -546;
		float fy = h(460, -554) + 0.3f;
		InteriorBuilder ib = new InteriorBuilder(sink, 0f);
		InteriorBuilder shell = new InteriorBuilder(sink, 1f);
		ib.floor("tile_floor", x0, z0, x1, z1, fy);
		shell.wall("plaster", x0, z1, x1, z1, fy, 3.8f, 0.35f, 20f);
		shell.wall("plaster", x0, z0, x1, z0, fy, 3.8f, 0.35f);
		shell.wall("plaster", x0, z0, x0, z1, fy, 3.8f, 0.35f);
		shell.wall("plaster", x1, z0, x1, z1, fy, 3.8f, 0.35f);
		shell.ceiling("concrete", x0 - 0.4f, z0 - 0.4f, x1 + 0.4f, z1 + 0.4f, fy + 3.8f);
		ib.wall("lab_wall", 460, z0, 460, z1, fy, 3.8f, 0.2f, 8f);
		ib.finish("ward_interior");
		shell.finish("ward_shell");
		for (int i = 0; i < 4; i++) {
			sink.prop("bed", 444 + i * 4, fy, -559, 0);
			sink.prop("bed", 464 + i * 4, fy, -559, 0);
		}
		sink.prop("med_cabinet", 441, fy, -550, (float) Math.PI / 2);
		sink.prop("med_cabinet", 479, fy, -550, -(float) Math.PI / 2);
		sink.poi("hospital_syringe", PointOfInterest.Type.SYRINGE_CASE, 479, fy + 1.2f, -550, 0).with("count", "2");
		sink.poi("hospital_loot_1", PointOfInterest.Type.LOOT, 441, fy + 1.0f, -550, 0).with("table", "medical");
		sink.prop("desk", 455, fy, -549, 0);
		sink.prop("record", 455, fy + 0.78f, -549, 0.5f);
		sink.poi("hospital_record", PointOfInterest.Type.RECORD, 455, fy + 0.85f, -549, 0).with("record", "aurora_log");
		for (int i = 0; i < 4; i++) sink.light(446 + i * 10, fy + 3.4f, -554, 0xE6F2FF, 9f, 8f).flicker = i == 2 ? 0.8f : 0f;
		sink.poi("hospital_entrance", PointOfInterest.Type.TRIGGER, 460, fy, -540, 0).with("radius", "12").with("area", "st_aurora");
		sink.poi("hospital_horde", PointOfInterest.Type.ZOMBIE_SPAWN, 462, fy, -535, 0).with("count", "5").with("types", "walker,bloater");
		sink.poi("hospital_ward_infected", PointOfInterest.Type.ZOMBIE_SPAWN, 470, fy, -556, 0).with("count", "2").with("types", "walker");
		sink.prop(sink.props().get("car_2"), 452, h(452, -532), -532, 0.4f, 1f, 1f);
		reserved.add(new float[] {425, -600, 495, -525});
	}

	// ------------------------------------------------------------------ Ninefold Power Station (The Conductor)

	private void powerStation() {
		float cx = 820, cz = -820, y = h(cx, cz) + 0.05f;
		InteriorBuilder ib = new InteriorBuilder(sink, 1f);
		ib.floor("concrete", cx - 48, cz - 48, cx + 48, cz + 48, y + 0.3f);
		float fy = y + 0.3f;
		ib.box("rust_metal", cx - 5, fy, cz - 5, cx + 5, fy + 6, cz + 5, true);
		ib.box("steel", cx - 6, fy + 6, cz - 6, cx + 6, fy + 6.4f, cz + 6, true);
		// catwalk ring on posts
		for (int i = 0; i < 4; i++) {
			float a = i * 1.5708f;
			float px = cx + (float) Math.cos(a) * 32, pz = cz + (float) Math.sin(a) * 32;
			ib.box("steel", px - 0.2f, fy, pz - 0.2f, px + 0.2f, fy + 4f, pz + 0.2f, true);
		}
		ib.box("steel", cx - 34, fy + 4f, cz - 33, cx + 34, fy + 4.2f, cz - 31, true);
		ib.box("steel", cx - 34, fy + 4f, cz + 31, cx + 34, fy + 4.2f, cz + 33, true);
		// access ramp to the north catwalk
		ramp(sink, "steel", cx - 28, fy + 2.1f, cz - 26, 1.2f, 2.1f, 5f, (float) Math.PI);
		// cooling tower and chimney
		MeshData tower = new MeshData();
		Primitives.cylinder(tower, 0, 0, 0, 34f, 16f, 11f, 24, -1, -1, true);
		sink.mesh("cooling_tower", tower, "concrete", RenderObject.Pass.OPAQUE, new Vec3(cx + 70, h(cx + 70, cz - 20), cz - 20), 0, 1f);
		sink.collider(new BoxCollider(cx + 70, h(cx + 70, cz - 20) + 17, cz - 20, 14, 17, 14, 0));
		sink.collider(new BoxCollider(cx + 70, h(cx + 70, cz - 20) + 17, cz - 20, 14, 17, 14, 0.785f));
		MeshData chimney = new MeshData();
		Primitives.cylinder(chimney, 0, 0, 0, 60f, 3f, 2f, 16, -1, -1, true);
		sink.mesh("chimney", chimney, "brick", RenderObject.Pass.OPAQUE, new Vec3(cx - 60, h(cx - 60, cz - 40), cz - 40), 0, 1f);
		sink.collider(new BoxCollider(cx - 60, h(cx - 60, cz - 40) + 30, cz - 40, 2.8f, 30, 2.8f, 0));
		ib.finish("power_station");
		StringBuilder pylons = new StringBuilder();
		for (int i = 0; i < 4; i++) {
			float a = 0.785f + i * 1.5708f;
			float px = cx + (float) Math.cos(a) * 24, pz = cz + (float) Math.sin(a) * 24;
			sink.prop("pylon", px, fy, pz, 0);
			sink.light(px, fy + 6.2f, pz, 0x6AE6FF, 18f, 12f);
			if (i > 0) pylons.append(';');
			pylons.append(px).append(',').append(pz);
		}
		for (int i = 0; i < 6; i++) {
			float a = i * 1.047f;
			float px = cx + (float) Math.cos(a) * 46, pz = cz + (float) Math.sin(a) * 46;
			sink.light(px, fy + 5, pz, 0xFF4030, 6f, 10f).flicker = 0.3f;
		}
		sink.poi("conductor_arena", PointOfInterest.Type.BOSS_ARENA, cx, fy, cz, 0).with("boss", "conductor").with("pylons", pylons.toString()).with("radius", "46");
		sink.poi("station_record", PointOfInterest.Type.RECORD, cx + 5.5f, fy + 1.0f, cz, 0).with("record", "ninefold_log");
		sink.prop("record", cx + 5.5f, fy + 0.95f, cz, 0);
		sink.poi("station_gate", PointOfInterest.Type.TRIGGER, cx - 50, fy, cz + 40, 0).with("radius", "60").with("area", "ninefold_station");
		reserved.add(new float[] {cx - 90, cz - 90, cx + 90, cz + 90});
	}

	// ------------------------------------------------------------------ Lumen Line subway (The Matriarch)

	private void subway() {
		float ex = 180, ez = -150, ey = h(ex, ez);
		InteriorBuilder top = new InteriorBuilder(sink, 1f);
		top.wall("concrete", ex - 3, ez - 4, ex - 3, ez + 4, ey, 3f, 0.3f);
		top.wall("concrete", ex + 3, ez - 4, ex + 3, ez + 4, ey, 3f, 0.3f);
		top.wall("concrete", ex - 3, ez - 4, ex + 3, ez - 4, ey, 3f, 0.3f);
		top.box("roof_metal", ex - 3.5f, ey + 3f, ez - 4.5f, ex + 3.5f, ey + 3.25f, ez + 4.5f, true);
		top.finish("subway_entrance");
		sink.poi("subway_stairs_down", PointOfInterest.Type.ELEVATOR, ex, ey, ez + 1, 0).with("target", "subway_stairs_up").with("label", "stairs.down");
		// station hall far below the street
		float sy = SUBWAY_Y;
		float x0 = ex - 34, x1 = ex + 34, z0 = ez - 7, z1 = ez + 9;
		InteriorBuilder st = new InteriorBuilder(sink, 0f);
		st.floor("tile_floor", x0, ez + 1, x1, z1, sy);
		st.floor("concrete", x0, z0, x1, ez + 1, sy - 1.3f);
		st.ceiling("concrete", x0, z0, x1, z1, sy + 5f);
		st.wall("tile_floor", x0, z0, x1, z0, sy - 1.3f, 6.3f, 0.4f);
		st.wall("tile_floor", x0, z1, x1, z1, sy, 5f, 0.4f);
		st.wall("tile_floor", x0, z0, x0, z1, sy - 1.3f, 6.3f, 0.4f);
		st.wall("tile_floor", x1, z0, x1, z1, sy - 1.3f, 6.3f, 0.4f);
		for (float px = x0 + 8; px < x1; px += 12) st.box("concrete", px - 0.4f, sy, ez + 2.5f, px + 0.4f, sy + 5f, ez + 3.3f, true);
		st.finish("subway_station");
		// tracks pit flooded with dark water
		sink.poi("subway_water", PointOfInterest.Type.LANDMARK, ex, sy - 0.6f, ez - 3, 0).with("water", x0 + "," + z0 + "," + x1 + "," + (ez + 1)).with("level", String.valueOf(sy - 0.55f));
		sink.poi("subway_stairs_up", PointOfInterest.Type.ELEVATOR, ex - 30, sy, ez + 6, 0).with("target", "subway_stairs_down").with("label", "stairs.up");
		StringBuilder bells = new StringBuilder();
		float[] bellX = {ex - 20, ex, ex + 20};
		for (int i = 0; i < 3; i++) {
			sink.prop("valve", bellX[i], sy, ez + 7, (float) Math.PI);
			if (i > 0) bells.append(';');
			bells.append(bellX[i]).append(',').append(ez + 7);
		}
		sink.poi("matriarch_arena", PointOfInterest.Type.BOSS_ARENA, ex, sy, ez - 3, 0).with("boss", "matriarch").with("bells", bells.toString()).with("radius", "34");
		sink.prop("record", ex + 25, sy + 0.0f, ez + 8, 0.2f);
		sink.poi("subway_record", PointOfInterest.Type.RECORD, ex + 25, sy + 0.1f, ez + 8, 0).with("record", "lumen_log");
		for (float lx = x0 + 6; lx < x1; lx += 16) sink.light(lx, sy + 4.5f, ez + 5, 0xD9F0FF, 7f, 10f).flicker = lx > ex ? 0.6f : 0.1f;
		sink.poi("subway_entrance_trigger", PointOfInterest.Type.TRIGGER, ex, ey, ez + 6, 0).with("radius", "8").with("area", "lumen_line");
		reserved.add(new float[] {ex - 10, ez - 10, ex + 10, ez + 10});
	}

	// ------------------------------------------------------------------ Halden Ridge Observatory (The Astronomer)

	private void observatory() {
		float cx = -700, cz = -1040, y = h(cx, cz) + 0.05f;
		InteriorBuilder ib = new InteriorBuilder(sink, 0.6f);
		ib.floor("concrete", cx - 9, cz - 9, cx + 9, cz + 9, y + 0.3f);
		float fy = y + 0.3f;
		ib.wall("plaster", cx - 8, cz + 8, cx + 8, cz + 8, fy, 5f, 0.4f, 8f);
		ib.wall("plaster", cx - 8, cz - 8, cx + 8, cz - 8, fy, 5f, 0.4f);
		ib.wall("plaster", cx - 8, cz - 8, cx - 8, cz + 8, fy, 5f, 0.4f);
		ib.wall("plaster", cx + 8, cz - 8, cx + 8, cz + 3, fy, 5f, 0.4f);
		ib.finish("observatory");
		MeshData dome = new MeshData();
		Primitives.sphere(dome, 0, 0, 0, 8.5f, 8.5f, 8.5f, 10, 20, -1, null, 0);
		// keep the upper half only by clamping vertices below the equator
		sink.mesh("observatory_dome", clampHemisphere(dome), "roof_metal", RenderObject.Pass.OPAQUE, new Vec3(cx, fy + 5f, cz), 0, 1f);
		MeshData scope = new MeshData();
		Primitives.cylinder(scope, 0, 0, 0, 5f, 0.6f, 0.45f, 12, -1, -1, true);
		Mat4 tilt = new Mat4().compose(new Vec3(cx, fy + 1.5f, cz), Quat.fromAxisAngle(1, 0, 0, -0.7f), new Vec3(1, 1, 1));
		sink.mesh("telescope", new MeshData().append(scope, tilt), "tower_metal", RenderObject.Pass.OPAQUE, new Vec3(), 0, 0f);
		sink.collider(new BoxCollider(cx, fy + 1.2f, cz, 1f, 1.2f, 1f, 0));
		sink.prop("terminal", cx + 5, fy, cz - 6, 0);
		sink.poi("observatory_terminal", PointOfInterest.Type.TERMINAL, cx + 5, fy + 1.2f, cz - 5.6f, 0).with("record", "halden_terminal");
		sink.prop("record", cx - 5, fy + 0.0f, cz - 5, 0.4f);
		sink.poi("observatory_record", PointOfInterest.Type.RECORD, cx - 5, fy + 0.1f, cz - 5, 0).with("record", "halden_log");
		sink.light(cx, fy + 4.5f, cz, 0xFFD9A0, 8f, 12f);
		StringBuilder mirrors = new StringBuilder();
		for (int i = 0; i < 3; i++) {
			float a = 0.4f + i * 2.09f;
			float mx = cx + (float) Math.cos(a) * 20, mz = cz + (float) Math.sin(a) * 20;
			sink.prop("mirror", mx, h(mx, mz), mz, -a);
			if (i > 0) mirrors.append(';');
			mirrors.append(mx).append(',').append(mz);
		}
		sink.poi("astronomer_arena", PointOfInterest.Type.BOSS_ARENA, cx, fy, cz + 22, 0).with("boss", "astronomer").with("mirrors", mirrors.toString()).with("radius", "34");
		sink.poi("observatory_trigger", PointOfInterest.Type.TRIGGER, cx, fy, cz, 0).with("radius", "40").with("area", "halden_observatory");
	}

	private static MeshData clampHemisphere(MeshData src) {
		MeshData out = new MeshData();
		float[] p = src.positions();
		int[] idx = src.indices();
		for (int i = 0; i < src.vertexCount(); i++) {
			float y = Math.max(0f, p[i * 3 + 1]);
			float x = p[i * 3], z = p[i * 3 + 2];
			float len = (float) Math.sqrt(x * x + y * y + z * z);
			out.vertex(x, y, z, x / Math.max(len, 1e-4f), y / Math.max(len, 1e-4f), z / Math.max(len, 1e-4f), x * 0.25f, y * 0.25f, src.color(i));
		}
		for (int i = 0; i + 2 < idx.length; i += 3) out.triangle(idx[i], idx[i + 1], idx[i + 2]);
		return out;
	}

	// ------------------------------------------------------------------ Broken Crossing

	private void bridge() {
		float x = 90, zN = -1205, zS = -1095;
		float deckY = Math.max(h(x, zS), h(x, zN)) + 0.2f;
		InteriorBuilder ib = new InteriorBuilder(sink, 1f);
		// intact southern and northern spans, broken in the middle with a steel beam to cross
		ib.box("concrete", x - 8, deckY - 1.2f, -1150 + 6, x + 8, deckY, zS + 6, true);
		ib.box("concrete", x - 8, deckY - 1.2f, zN - 6, x + 8, deckY, -1150 - 6, true);
		ib.box("steel", x - 0.7f, deckY - 0.3f, -1156.5f, x + 0.7f, deckY, -1143.5f, true);
		for (float pz = zN; pz <= zS; pz += 22) {
			if (Math.abs(pz + 1150) < 8) continue;
			ib.box("concrete", x - 1.2f, -8f, pz - 1.2f, x + 1.2f, deckY - 1.2f, pz + 1.2f, true);
		}
		// railings
		ib.box("rust_metal", x - 8, deckY, -1144, x - 7.8f, deckY + 1.1f, zS + 6, true);
		ib.box("rust_metal", x + 7.8f, deckY, -1144, x + 8, deckY + 1.1f, zS + 6, true);
		ib.box("rust_metal", x - 8, deckY, zN - 6, x - 7.8f, deckY + 1.1f, -1156, true);
		ib.box("rust_metal", x + 7.8f, deckY, zN - 6, x + 8, deckY + 1.1f, -1156, true);
		ib.finish("broken_crossing");
		for (int i = 0; i < 4; i++) {
			float cz = -1105 - i * 14 + (i > 1 ? -30 : 0);
			sink.prop(sink.props().pick("car", rng), x + rng.range(-4, 4), deckY, cz, rng.range(-0.3f, 0.3f), 1f, 1f);
		}
		sink.poi("crossing_trigger", PointOfInterest.Type.TRIGGER, x, deckY, -1150, 0).with("radius", "30").with("area", "broken_crossing");
		sink.poi("crossing_horde", PointOfInterest.Type.ZOMBIE_SPAWN, x, deckY, -1215, 0).with("count", "4").with("types", "walker,runner");
	}

	// ------------------------------------------------------------------ Eastern fields (Meadowlight community)

	private void farmland() {
		float cx = 420, cz = 420;
		for (int i = 0; i < 4; i++) {
			float hx = cx - 30 + i * 22, hz = cz - 18 + (i % 2) * 30;
			BuildingGenerator.build(new BuildingGenerator.Spec(hx, h(hx, hz), hz, 10, 8, 2, rng.range(-0.3f, 0.3f), "facade_warm", 0.15f, 9000 + i), sink);
		}
		for (int r = 0; r < 6; r++) {
			for (int c = 0; c < 12; c++) {
				float x = cx + 20 + c * 2.2f, z = cz + 10 + r * 3f;
				sink.prop(sink.props().pick("grass", rng), x, h(x, z), z, rng.nextFloat() * 6.28f, 1.4f, 1f);
			}
		}
		for (int i = 0; i < 10; i++) sink.prop("fence", cx + 18 + i * 4, h(cx + 18 + i * 4, cz + 6), cz + 6, 0);
		MeshData mill = new MeshData();
		Primitives.cylinder(mill, 0, 0, 0, 12f, 1.6f, 1.0f, 10, -1, -1, true);
		for (int b = 0; b < 4; b++) {
			MeshData blade = new MeshData();
			Primitives.box(blade, -0.3f, 0, -0.05f, 0.3f, 6f, 0.05f, -1);
			mill.append(blade, new Mat4().compose(new Vec3(0, 11.5f, 1.2f), Quat.fromAxisAngle(0, 0, 1, b * 1.5708f + 0.3f), new Vec3(1, 1, 1)));
		}
		sink.mesh("windmill", mill, "wood", RenderObject.Pass.OPAQUE, new Vec3(cx - 40, h(cx - 40, cz + 30), cz + 30), 0.6f, 1f);
		sink.collider(new BoxCollider(cx - 40, h(cx - 40, cz + 30) + 6, cz + 30, 1.6f, 6, 1.6f, 0));
		sink.poi("farm_center", PointOfInterest.Type.TRIGGER, cx, h(cx, cz), cz, 0).with("radius", "60").with("area", "eastern_fields");
		for (int i = 0; i < 4; i++) {
			float x = cx - 10 + i * 6, z = cz;
			sink.poi("farm_spawn_" + i, PointOfInterest.Type.NPC_SPAWN, x, h(x, z), z, 0).with("role", "meadowlight").with("index", String.valueOf(i));
		}
		sink.prop("campfire", cx, h(cx, cz + 4), cz + 4, 0);
		sink.light(cx, h(cx, cz + 4) + 0.8f, cz + 4, 0xFF8A3A, 30f, 12f).flicker = 0.25f;
		sink.poi("farm_stash", PointOfInterest.Type.STASH, cx + 4, h(cx + 4, cz + 2), cz + 2, 0).with("community", "meadowlight");
	}

	// ------------------------------------------------------------------ The Spire

	private void spire() {
		float cx = 0, cz = -2600, base = h(cx, cz) + 0.05f;
		float[][] tiers = {{40, 0, 60}, {30, 60, 150}, {22, 150, 260}, {16, 260, 360}, {12, 360, 420}};
		MeshData stone = new MeshData();
		MeshData metal = new MeshData();
		for (int i = 0; i < tiers.length; i++) {
			float[] t = tiers[i];
			Primitives.cylinder(stone, 0, 0, t[1], t[2], t[0], t[0] * 0.92f, 8, -1, -1, true);
			Primitives.cylinder(metal, 0, 0, t[2] - 1.5f, t[2] + 0.5f, t[0] * 1.08f, t[0] * 1.02f, 8, -1, -1, true);
		}
		// top platform and arches around the orb
		Primitives.cylinder(metal, 0, 0, 420, 424, 18, 18, 16, -1, -1, true);
		for (int a = 0; a < 4; a++) {
			MeshData arch = new MeshData();
			Primitives.box(arch, -0.6f, 0, -0.6f, 0.6f, 14f, 0.6f, -1);
			metal.append(arch, new Mat4().compose(new Vec3((float) Math.cos(a * 1.5708f) * 13f, 424f, (float) Math.sin(a * 1.5708f) * 13f), Quat.fromAxisAngle(0, 0, 1, 0), new Vec3(1, 1, 1)));
		}
		Primitives.cylinder(metal, 0, 0, 437, 438.2f, 14.5f, 14.5f, 16, -1, -1, true);
		RenderObject s = placeAlwaysVisible(stone, "tower_stone", cx, base, cz);
		RenderObject m = placeAlwaysVisible(metal, "tower_metal", cx, base, cz);
		s.castsShadow = true;
		m.castsShadow = true;
		// colliders for the base tier and the top platform
		sink.collider(new BoxCollider(cx, base + 30, cz, 38, 30, 38, 0));
		sink.collider(new BoxCollider(cx, base + 30, cz, 38, 30, 38, 0.785f));
		sink.collider(new BoxCollider(cx, base + 422, cz, 17, 2, 17, 0));
		sink.collider(new BoxCollider(cx, base + 422, cz, 17, 2, 17, 0.785f));
		// infection tendrils winding up the tower (removed when the Earth is restored)
		MeshData tendrils = new MeshData();
		for (int k = 0; k < 3; k++) {
			for (float y = 5; y < 410; y += 6) {
				float a = k * 2.09f + y * 0.035f;
				float r = radiusAt(tiers, y) + 1.2f;
				Primitives.sphere(tendrils, (float) Math.cos(a) * r, y, (float) Math.sin(a) * r, 2.2f, 3.4f, 2.2f, 5, 7, -1, noise, 0.3f);
			}
		}
		RenderObject t = placeAlwaysVisible(tendrils, "infected_growth", cx, base, cz);
		t.owner = "infection_growth";
		// the Earth orb
		MeshData orb = new MeshData();
		Primitives.sphere(orb, 0, 0, 0, 4f, 4f, 4f, 20, 28, -1, null, 0);
		RenderObject o = placeAlwaysVisible(orb, "orb_infected", cx, base + 431f, cz);
		o.owner = "earth_orb";
		o.castsShadow = false;
		PointLight orbLight = sink.light(cx, base + 431f, cz, 0xB04CFF, 400f, 60f);
		orbLight.flicker = 0f;
		orbLight.tag = "orb";
		// the orb (radius 4) floats 3 m above the platform: reach is measured to its centre
		sink.poi("earth_orb", PointOfInterest.Type.ORB, cx, base + 431f, cz, 0).with("reach", "5");
		sink.poi("spire_top", PointOfInterest.Type.ELEVATOR, cx, base + 424f, cz + 9, 0).with("target", "spire_lift").with("label", "lift.down");
		// approach plaza and the Warden's arena
		float pz = -2470;
		InteriorBuilder ib = new InteriorBuilder(sink, 1f);
		ib.floor("tower_stone", cx - 60, pz - 60, cx + 60, pz + 60, h(cx, pz) + 0.35f);
		ib.finish("spire_plaza");
		float py = h(cx, pz) + 0.35f;
		StringBuilder nodes = new StringBuilder();
		for (int i = 0; i < 6; i++) {
			float a = i * 1.047f;
			float nx = cx + (float) Math.cos(a) * 34, nz = pz + (float) Math.sin(a) * 34;
			MeshData node = new MeshData();
			Primitives.sphere(node, 0, 3f, 0, 2.2f, 4.5f, 2.2f, 8, 10, -1, noise, 0.35f);
			RenderObject no = placeAlwaysVisibleLocal(node, "infected_growth", nx, py, nz);
			no.owner = "warden_node_" + i;
			sink.collider(new BoxCollider(nx, py + 3f, nz, 1.8f, 3f, 1.8f, 0));
			if (i > 0) nodes.append(';');
			nodes.append(nx).append(',').append(nz);
		}
		sink.poi("warden_arena", PointOfInterest.Type.BOSS_ARENA, cx, py, pz, 0).with("boss", "warden").with("nodes", nodes.toString()).with("radius", "58");
		sink.poi("spire_lift", PointOfInterest.Type.ELEVATOR, cx, py, pz - 52, 0).with("target", "spire_top").with("label", "lift.up").with("requires", "flag:warden_defeated");
		MeshData lift = new MeshData();
		Primitives.box(lift, -3, 0, -3, 3, 0.4f, 3, -1);
		Primitives.box(lift, -3, 0, -3, -2.8f, 3.5f, 3, -1);
		Primitives.box(lift, 2.8f, 0, -3, 3, 3.5f, 3, -1);
		sink.mesh("spire_lift_platform", lift, "tower_metal", RenderObject.Pass.OPAQUE, new Vec3(cx, py, pz - 52), 0, 1f);
		sink.poi("spire_approach", PointOfInterest.Type.TRIGGER, cx, py, pz, 0).with("radius", "70").with("area", "the_spire");
	}

	private static float radiusAt(float[][] tiers, float y) {
		for (float[] t : tiers) if (y >= t[1] && y < t[2]) return t[0];
		return tiers[tiers.length - 1][0];
	}

	private RenderObject placeAlwaysVisible(MeshData data, String material, float x, float y, float z) {
		return placeAlwaysVisibleLocal(data, material, x, y, z);
	}

	/** Large landmark geometry that must stay visible beyond the normal view distance. */
	private RenderObject placeAlwaysVisibleLocal(MeshData data, String material, float x, float y, float z) {
		team.korscripterdev.mineofduty.engine.gl.Mesh mesh = new team.korscripterdev.mineofduty.engine.gl.Mesh("landmark_" + material, data);
		sink.ownedMeshes.add(mesh);
		RenderObject o = new RenderObject(mesh, sink.materials().id(material));
		o.position.set(x, y, z);
		o.updateTransform();
		sink.alwaysVisible.add(o);
		return o;
	}

	// ------------------------------------------------------------------ scattered growths and minor landmarks

	private void growthsAndLandmarks() {
		for (int i = 0; i < 40; i++) {
			float x = rng.range(-1200, 1200), z = rng.range(-2300, 900);
			if (terrain.isUnderwater(x, z)) continue;
			sink.prop(sink.props().pick("growth", rng), x, h(x, z), z, rng.nextFloat() * 6.28f, rng.range(0.8f, 2f), 1f).forEach(o -> o.owner = "infection_growth");
			if (i % 3 == 0) {
				sink.poi("wild_infected_" + i, PointOfInterest.Type.ZOMBIE_SPAWN, x + 4, h(x + 4, z), z, 0).with("count", String.valueOf(rng.range(1, 3))).with("types", i % 2 == 0 ? "walker" : "walker,lurker");
			}
		}
		// lost travellers who can be found and rescued in the wild
		float[][] stranded = {{-260, -520}, {520, -980}, {-90, 380}, {-560, -700}};
		for (int i = 0; i < stranded.length; i++) {
			float x = stranded[i][0], z = stranded[i][1];
			sink.prop("tent", x, h(x, z), z, i);
			sink.prop("campfire", x + 3, h(x + 3, z), z, 0);
			sink.poi("stranded_" + i, PointOfInterest.Type.NPC_SPAWN, x + 2, h(x + 2, z + 2), z + 2, 0).with("role", "stranded").with("index", String.valueOf(i));
		}
	}

	/** Exposes internal buildings' interior lighting toggles for the day/night cycle. */
	public static boolean isInteriorLight(PointLight l) {
		return l.r > 0.75f && l.b > 0.9f;
	}

	/** For the self-test: verifies key anchors exist. */
	public static List<String> requiredPois() {
		return List.of("camp_center", "camp_stash", "lab_syringe_a", "lab_archive_record", "lab_elevator_up", "lab_elevator_down", "conductor_arena",
				"matriarch_arena", "astronomer_arena", "warden_arena", "earth_orb", "spire_lift", "spire_top", "hospital_syringe");
	}

	/** Places a ramp collider (rising along +Z) and matching mesh; used by editors and structures. */
	public static void ramp(ContentSink sink, String material, float cx, float cy, float cz, float hx, float hy, float hz, float yaw) {
		sink.collider(new BoxCollider(cx, cy, cz, hx, hy, hz, yaw, 0.05f));
		MeshData m = new MeshData();
		int a = m.vertex(-hx, -hy, -hz, 0, 0.9f, -0.4f, 0, 0, -1);
		int b = m.vertex(hx, -hy, -hz, 0, 0.9f, -0.4f, hx * 2, 0, -1);
		int c = m.vertex(hx, hy, hz, 0, 0.9f, -0.4f, hx * 2, hz * 2, -1);
		int d = m.vertex(-hx, hy, hz, 0, 0.9f, -0.4f, 0, hz * 2, -1);
		m.quad(a, d, c, b);
		sink.mesh("ramp", m, material, RenderObject.Pass.OPAQUE, new Vec3(cx, cy, cz), yaw, 1f);
	}
}
