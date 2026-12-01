package team.korscripterdev.mineofduty.world.structure;

import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.mesh.Primitives;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * Procedural ruined buildings: rectangular or L-shaped plans, window facades mapped per floor, jagged
 * collapsed tops, exposed floor slabs, ivy climbing the walls and gardens grown on low roofs. Each
 * building is a few meshes in world space plus solid box colliders.
 */
public final class BuildingGenerator {
	public static final float FLOOR = 3.5f;

	private BuildingGenerator() {
	}

	public record Spec(float x, float y, float z, float w, float d, int floors, float yaw, String facade, float ruin, long seed) {
	}

	public static void build(Spec s, ContentSink sink) {
		Rng rng = new Rng(s.seed());
		MeshData walls = new MeshData();
		MeshData concrete = new MeshData();
		float c = (float) Math.cos(s.yaw()), sn = (float) Math.sin(s.yaw());
		// plan: main block plus optional wing (L shape)
		float[][] blocks;
		if (rng.chance(0.45f) && s.w() > 16 && s.d() > 16) {
			float wingW = s.w() * rng.range(0.35f, 0.55f), wingD = s.d() * rng.range(0.4f, 0.6f);
			blocks = new float[][] {{-s.w() / 2, -s.d() / 2, s.w() / 2, -s.d() / 2 + s.d() - wingD}, {-s.w() / 2, s.d() / 2 - wingD, -s.w() / 2 + wingW, s.d() / 2}};
		} else {
			blocks = new float[][] {{-s.w() / 2, -s.d() / 2, s.w() / 2, s.d() / 2}};
		}
		float totalH = s.floors() * FLOOR;
		for (int bi = 0; bi < blocks.length; bi++) {
			float[] b = blocks[bi];
			float h = bi == 0 ? totalH : Math.max(FLOOR * 2, totalH * rng.range(0.4f, 0.8f));
			h = (float) Math.floor(h / FLOOR) * FLOOR;
			float bw = b[2] - b[0], bd = b[3] - b[1];
			float intactH = s.ruin() > 0.2f ? h - FLOOR * rng.range(1, Math.max(1, (int) (s.floors() * 0.4f * s.ruin()) + 1)) : h;
			intactH = Math.max(FLOOR, (float) Math.floor(intactH / FLOOR) * FLOOR);
			facadeBox(walls, b[0], -0.5f, b[1], b[2], intactH, b[3]);
			slab(concrete, b[0] - 0.15f, intactH, b[1] - 0.15f, b[2] + 0.15f, intactH + 0.35f, b[3] + 0.15f);
			collider(sink, s, c, sn, b[0], b[1], b[2], b[3], 0, intactH + 0.35f);
			// collapsed upper floors: jagged columns
			if (intactH < h) {
				int cols = Math.max(2, (int) (bw / 6));
				for (int k = 0; k < cols; k++) {
					float x0 = b[0] + k * bw / cols, x1 = x0 + bw / cols;
					float colH = intactH + (h - intactH) * rng.range(0f, 1f);
					colH = (float) Math.floor(colH / FLOOR) * FLOOR;
					if (colH <= intactH) continue;
					float z0 = rng.chance(0.5f) ? b[1] : b[1] + bd * rng.range(0.2f, 0.5f);
					facadeBox(walls, x0, intactH + 0.35f, z0, x1, colH, b[3]);
					slab(concrete, x0 - 0.1f, colH, z0 - 0.1f, x1 + 0.1f, colH + 0.3f, b[3] + 0.1f);
					collider(sink, s, c, sn, x0, z0, x1, b[3], intactH, colH + 0.3f);
					// exposed slab edges sticking out where the facade fell
					if (rng.chance(0.6f)) slab(concrete, x0, colH - FLOOR + 0.1f, b[1] - 1.2f, x1, colH - FLOOR + 0.35f, z0);
				}
			}
			// ivy on random walls
			int ivyCount = (int) (s.ruin() * 6) + rng.range(0, 2);
			for (int i = 0; i < ivyCount; i++) {
				int side = rng.nextInt(4);
				float lx, lz, iyaw;
				switch (side) {
					case 0 -> {
						lx = rng.range(b[0] + 2, b[2] - 2);
						lz = b[3];
						iyaw = 0;
					}
					case 1 -> {
						lx = rng.range(b[0] + 2, b[2] - 2);
						lz = b[1];
						iyaw = (float) Math.PI;
					}
					case 2 -> {
						lx = b[2];
						lz = rng.range(b[1] + 2, b[3] - 2);
						iyaw = (float) Math.PI / 2;
					}
					default -> {
						lx = b[0];
						lz = rng.range(b[1] + 2, b[3] - 2);
						iyaw = (float) -Math.PI / 2;
					}
				}
				float wx = s.x() + lx * c + lz * sn, wz = s.z() - lx * sn + lz * c;
				float scale = rng.range(0.8f, 1.6f);
				sink.prop(sink.props().get("ivy"), wx, s.y() - 0.2f, wz, s.yaw() + iyaw, scale, 1f);
			}
			// rooftop garden on lower buildings
			if (intactH <= FLOOR * 5 && rng.chance(0.55f)) {
				int n = rng.range(1, 3);
				for (int i = 0; i < n; i++) {
					float lx = rng.range(b[0] + 3, b[2] - 3), lz = rng.range(b[1] + 3, b[3] - 3);
					float wx = s.x() + lx * c + lz * sn, wz = s.z() - lx * sn + lz * c;
					Prop tree = rng.chance(0.6f) ? sink.props().pick("bush", rng) : sink.props().pick("tree", rng);
					sink.prop(tree, wx, s.y() + intactH + 0.35f, wz, rng.nextFloat() * 6.28f, rng.range(0.6f, 0.9f), 1f);
				}
			}
		}
		Vec3 pos = new Vec3(s.x(), s.y(), s.z());
		sink.mesh("building_walls", walls, s.facade(), RenderObject.Pass.OPAQUE, pos, s.yaw(), 1f);
		sink.mesh("building_slabs", concrete, "concrete", RenderObject.Pass.OPAQUE, pos, s.yaw(), 1f);
		// rubble at the base
		int rubble = (int) (s.ruin() * 3);
		for (int i = 0; i < rubble; i++) {
			float lx = rng.range(-s.w() / 2, s.w() / 2);
			float lz = (rng.chance(0.5f) ? 1 : -1) * (s.d() / 2 + rng.range(1.5f, 4f));
			float wx = s.x() + lx * c + lz * sn, wz = s.z() - lx * sn + lz * c;
			sink.prop(sink.props().pick("debris", rng), wx, s.y(), wz, rng.nextFloat() * 6.28f, rng.range(0.7f, 1.3f), 1f);
		}
	}

	private static void collider(ContentSink sink, Spec s, float c, float sn, float x0, float z0, float x1, float z1, float y0, float y1) {
		float lcx = (x0 + x1) / 2, lcz = (z0 + z1) / 2;
		float wx = s.x() + lcx * c + lcz * sn, wz = s.z() - lcx * sn + lcz * c;
		sink.collider(new BoxCollider(wx, s.y() + (y0 + y1) / 2, wz, (x1 - x0) / 2, (y1 - y0) / 2, (z1 - z0) / 2, s.yaw()));
	}

	/** Box with facade UVs: one window column per 3 m and one window row per floor. */
	static void facadeBox(MeshData m, float x0, float y0, float z0, float x1, float y1, float z1) {
		int col = -1;
		wall(m, x1, z1, x1, z0, y0, y1, 1, 0, col);
		wall(m, x0, z0, x0, z1, y0, y1, -1, 0, col);
		wall(m, x0, z1, x1, z1, y0, y1, 0, 1, col);
		wall(m, x1, z0, x0, z0, y0, y1, 0, -1, col);
	}

	private static void wall(MeshData m, float ax, float az, float bx, float bz, float y0, float y1, float nx, float nz, int rgba) {
		float len = (float) Math.sqrt((bx - ax) * (bx - ax) + (bz - az) * (bz - az));
		float u1 = len / 6f, v0 = y0 / FLOOR, v1 = y1 / FLOOR;
		// darken the base slightly (grime) through vertex color
		int base = MeshData.rgba(0.82f, 0.8f, 0.78f, 1f);
		int a = m.vertex(ax, y0, az, nx, 0, nz, 0, v0, base);
		int b = m.vertex(bx, y0, bz, nx, 0, nz, u1, v0, base);
		int c = m.vertex(bx, y1, bz, nx, 0, nz, u1, v1, rgba);
		int d = m.vertex(ax, y1, az, nx, 0, nz, 0, v1, rgba);
		m.quad(a, b, c, d);
	}

	static void slab(MeshData m, float x0, float y0, float z0, float x1, float y1, float z1) {
		Primitives.box(m, x0, y0, z0, x1, y1, z1, -1, true);
	}
}
