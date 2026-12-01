package team.korscripterdev.mineofduty.engine.mesh;

import team.korscripterdev.mineofduty.math.Noise;

/**
 * Procedural geometry generators. UVs are expressed in world units (1 UV = 1 meter) so tiling materials
 * keep a consistent texel density regardless of the object's size.
 */
public final class Primitives {
	private Primitives() {
	}

	/** Axis-aligned box spanning [x0,x1]x[y0,y1]x[z0,z1], appended to {@code m}. */
	public static void box(MeshData m, float x0, float y0, float z0, float x1, float y1, float z1, int rgba) {
		box(m, x0, y0, z0, x1, y1, z1, rgba, true);
	}

	public static void box(MeshData m, float x0, float y0, float z0, float x1, float y1, float z1, int rgba, boolean bottom) {
		// +X
		face(m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, z1 - z0, y1 - y0, rgba, z0, y0);
		// -X
		face(m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, z1 - z0, y1 - y0, rgba, z0, y0);
		// +Z
		face(m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, x1 - x0, y1 - y0, rgba, x0, y0);
		// -Z
		face(m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, x1 - x0, y1 - y0, rgba, x0, y0);
		// +Y
		face(m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, x1 - x0, z1 - z0, rgba, x0, z0);
		if (bottom) face(m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, x1 - x0, z1 - z0, rgba, x0, z0);
	}

	private static void face(MeshData m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
			float nx, float ny, float nz, float su, float sv, int rgba, float u0, float v0) {
		int a = m.vertex(ax, ay, az, nx, ny, nz, u0, v0, rgba);
		int b = m.vertex(bx, by, bz, nx, ny, nz, u0 + su, v0, rgba);
		int c = m.vertex(cx, cy, cz, nx, ny, nz, u0 + su, v0 + sv, rgba);
		int d = m.vertex(dx, dy, dz, nx, ny, nz, u0, v0 + sv, rgba);
		m.quad(a, b, c, d);
	}

	/** Single upward quad (used for decals, puddles, signs). */
	public static void quadXZ(MeshData m, float x0, float z0, float x1, float z1, float y, int rgba) {
		int a = m.vertex(x0, y, z1, 0, 1, 0, x0, z1, rgba);
		int b = m.vertex(x1, y, z1, 0, 1, 0, x1, z1, rgba);
		int c = m.vertex(x1, y, z0, 0, 1, 0, x1, z0, rgba);
		int d = m.vertex(x0, y, z0, 0, 1, 0, x0, z0, rgba);
		m.quad(a, b, c, d);
	}

	/** Vertical double-sided card (foliage, grass, rain-streaked glass). */
	public static void card(MeshData m, float cx, float cz, float yaw, float width, float height, float y0, int rgbaBottom, int rgbaTop) {
		float dx = (float) Math.cos(yaw) * width * 0.5f, dz = (float) Math.sin(yaw) * width * 0.5f;
		float nx = -(float) Math.sin(yaw), nz = (float) Math.cos(yaw);
		for (int side = 0; side < 2; side++) {
			float s = side == 0 ? 1f : -1f;
			int a = m.vertex(cx - dx, y0, cz - dz, nx * s, 0.25f, nz * s, 0, 0, rgbaBottom);
			int b = m.vertex(cx + dx, y0, cz + dz, nx * s, 0.25f, nz * s, 1, 0, rgbaBottom);
			int c = m.vertex(cx + dx, y0 + height, cz + dz, nx * s, 0.25f, nz * s, 1, 1, rgbaTop);
			int d = m.vertex(cx - dx, y0 + height, cz - dz, nx * s, 0.25f, nz * s, 0, 1, rgbaTop);
			if (side == 0) m.quad(a, b, c, d);
			else m.quad(b, a, d, c);
		}
	}

	/** Cylinder (or cone when radii differ) along +Y from y0 to y1 with optional caps. */
	public static void cylinder(MeshData m, float cx, float cz, float y0, float y1, float r0, float r1, int segments, int rgbaBottom, int rgbaTop, boolean caps) {
		float circ = (float) (Math.PI * 2 * Math.max(r0, r1));
		int base = m.vertexCount();
		float slope = (r0 - r1) / Math.max(1e-4f, y1 - y0);
		for (int i = 0; i <= segments; i++) {
			float a = (float) (i * Math.PI * 2 / segments);
			float c = (float) Math.cos(a), s = (float) Math.sin(a);
			float nl = (float) Math.sqrt(1 + slope * slope);
			float u = circ * i / segments;
			m.vertex(cx + c * r0, y0, cz + s * r0, c / nl, slope / nl, s / nl, u, y0, rgbaBottom);
			m.vertex(cx + c * r1, y1, cz + s * r1, c / nl, slope / nl, s / nl, u, y1, rgbaTop);
		}
		for (int i = 0; i < segments; i++) {
			int a = base + i * 2, b = a + 1, c = a + 2, d = a + 3;
			m.quad(a, b, d, c);
		}
		if (caps) {
			cap(m, cx, cz, y1, r1, segments, 1, rgbaTop);
			if (r0 > 0) cap(m, cx, cz, y0, r0, segments, -1, rgbaBottom);
		}
	}

	private static void cap(MeshData m, float cx, float cz, float y, float r, int segments, int dir, int rgba) {
		if (r <= 0) return;
		int center = m.vertex(cx, y, cz, 0, dir, 0, cx, cz, rgba);
		int first = m.vertexCount();
		for (int i = 0; i <= segments; i++) {
			float a = (float) (i * Math.PI * 2 / segments);
			float x = cx + (float) Math.cos(a) * r, z = cz + (float) Math.sin(a) * r;
			m.vertex(x, y, z, 0, dir, 0, x, z, rgba);
		}
		for (int i = 0; i < segments; i++) {
			if (dir > 0) m.triangle(center, first + i + 1, first + i);
			else m.triangle(center, first + i, first + i + 1);
		}
	}

	/** UV sphere, optionally displaced by noise to form organic blobs (canopies, rocks, infected growths). */
	public static void sphere(MeshData m, float cx, float cy, float cz, float rx, float ry, float rz, int rings, int segments, int rgba, Noise noise, float displacement) {
		int base = m.vertexCount();
		for (int r = 0; r <= rings; r++) {
			float phi = (float) (Math.PI * r / rings);
			float sy = (float) Math.cos(phi), sr = (float) Math.sin(phi);
			for (int s = 0; s <= segments; s++) {
				float th = (float) (Math.PI * 2 * s / segments);
				float nx = (float) Math.cos(th) * sr, nz = (float) Math.sin(th) * sr, ny = sy;
				float d = 1f;
				if (noise != null && displacement > 0) {
					d += displacement * noise.noise(nx * 1.7f + cx * 0.13f, ny * 1.7f + cy * 0.13f, nz * 1.7f + cz * 0.13f);
				}
				m.vertex(cx + nx * rx * d, cy + ny * ry * d, cz + nz * rz * d, nx, ny, nz, s / (float) segments * 2f * rx * 3.14f, r / (float) rings * 3.14f * ry, rgba);
			}
		}
		for (int r = 0; r < rings; r++) {
			for (int s = 0; s < segments; s++) {
				int a = base + r * (segments + 1) + s;
				int b = a + segments + 1;
				m.quad(a, a + 1, b + 1, b);
			}
		}
		if (noise != null && displacement > 0) recomputeRange(m, base);
	}

	/** Recomputes normals only for vertices appended after {@code base} (keeps earlier geometry untouched). */
	private static void recomputeRange(MeshData m, int base) {
		MeshData part = new MeshData();
		int vc = m.vertexCount();
		float[] p = m.positions();
		int[] idx = m.indices();
		for (int i = base; i < vc; i++) part.vertex(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], 0, 1, 0, 0, 0, m.color(i));
		for (int t = 0; t + 2 < idx.length; t += 3) {
			if (idx[t] >= base) part.triangle(idx[t] - base, idx[t + 1] - base, idx[t + 2] - base);
		}
		part.computeNormals();
		m.replaceNormalsFrom(part, base);
	}

	/** Flat subdivided grid in XZ centered at the origin. */
	public static MeshData grid(float size, int cells, int rgba) {
		MeshData m = new MeshData();
		float step = size / cells, h = size / 2f;
		for (int z = 0; z <= cells; z++) {
			for (int x = 0; x <= cells; x++) {
				float px = -h + x * step, pz = -h + z * step;
				m.vertex(px, 0, pz, 0, 1, 0, px, pz, rgba);
			}
		}
		for (int z = 0; z < cells; z++) {
			for (int x = 0; x < cells; x++) {
				int a = z * (cells + 1) + x;
				int b = a + cells + 1;
				m.quad(b, b + 1, a + 1, a);
			}
		}
		return m;
	}

	/** Unit cube centered at the origin (debug, gizmos, colliders). */
	public static MeshData unitCube(int rgba) {
		MeshData m = new MeshData();
		box(m, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, rgba);
		return m;
	}
}
