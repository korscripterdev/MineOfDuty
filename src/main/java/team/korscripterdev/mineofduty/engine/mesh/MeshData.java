package team.korscripterdev.mineofduty.engine.mesh;

import team.korscripterdev.mineofduty.math.Aabb;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Vec3;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * CPU-side triangle mesh: positions, normals, UVs, packed RGBA colors and 32-bit indices. Vertex color
 * alpha carries a per-vertex parameter (wind sway weight for foliage, baked occlusion for structures).
 */
public final class MeshData {
	private float[] pos = new float[256 * 3];
	private float[] nrm = new float[256 * 3];
	private float[] uv = new float[256 * 2];
	private int[] col = new int[256];
	private int[] idx = new int[512];
	private int vcount, icount;

	public int vertexCount() {
		return vcount;
	}

	public int indexCount() {
		return icount;
	}

	public int vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v, int rgba) {
		if (vcount == col.length) {
			int n = col.length * 2;
			pos = Arrays.copyOf(pos, n * 3);
			nrm = Arrays.copyOf(nrm, n * 3);
			uv = Arrays.copyOf(uv, n * 2);
			col = Arrays.copyOf(col, n);
		}
		int i = vcount;
		pos[i * 3] = x;
		pos[i * 3 + 1] = y;
		pos[i * 3 + 2] = z;
		nrm[i * 3] = nx;
		nrm[i * 3 + 1] = ny;
		nrm[i * 3 + 2] = nz;
		uv[i * 2] = u;
		uv[i * 2 + 1] = v;
		col[i] = rgba;
		return vcount++;
	}

	public void triangle(int a, int b, int c) {
		if (icount + 3 > idx.length) idx = Arrays.copyOf(idx, idx.length * 2);
		idx[icount++] = a;
		idx[icount++] = b;
		idx[icount++] = c;
	}

	public void line(int a, int b) {
		if (icount + 2 > idx.length) idx = Arrays.copyOf(idx, idx.length * 2);
		idx[icount++] = a;
		idx[icount++] = b;
	}

	public void quad(int a, int b, int c, int d) {
		triangle(a, b, c);
		triangle(a, c, d);
	}

	public float px(int i) {
		return pos[i * 3];
	}

	public float py(int i) {
		return pos[i * 3 + 1];
	}

	public float pz(int i) {
		return pos[i * 3 + 2];
	}

	public int index(int i) {
		return idx[i];
	}

	public int color(int i) {
		return col[i];
	}

	public void setColor(int i, int rgba) {
		col[i] = rgba;
	}

	/** Appends {@code other} transformed by {@code m} (normals by the upper 3x3, renormalized). */
	public MeshData append(MeshData other, Mat4 m) {
		int base = vcount;
		Vec3 p = new Vec3();
		Vec3 n = new Vec3();
		for (int i = 0; i < other.vcount; i++) {
			p.set(other.pos[i * 3], other.pos[i * 3 + 1], other.pos[i * 3 + 2]);
			n.set(other.nrm[i * 3], other.nrm[i * 3 + 1], other.nrm[i * 3 + 2]);
			if (m != null) {
				m.transformPoint(p);
				m.transformDirection(n).normalize();
			}
			vertex(p.x, p.y, p.z, n.x, n.y, n.z, other.uv[i * 2], other.uv[i * 2 + 1], other.col[i]);
		}
		for (int i = 0; i + 2 < other.icount; i += 3) {
			triangle(base + other.idx[i], base + other.idx[i + 1], base + other.idx[i + 2]);
		}
		return this;
	}

	/** Multiplies vertex colors by an RGB tint, keeping alpha. */
	public MeshData tint(int rgb) {
		float tr = ((rgb >> 16) & 255) / 255f, tg = ((rgb >> 8) & 255) / 255f, tb = (rgb & 255) / 255f;
		for (int i = 0; i < vcount; i++) {
			int c = col[i];
			int r = Math.round(((c >>> 24) & 255) * tr), g = Math.round(((c >>> 16) & 255) * tg), b = Math.round(((c >>> 8) & 255) * tb);
			col[i] = (r << 24) | (g << 16) | (b << 8) | (c & 255);
		}
		return this;
	}

	/** Recomputes smooth vertex normals from triangle faces. */
	public MeshData computeNormals() {
		Arrays.fill(nrm, 0, vcount * 3, 0f);
		for (int t = 0; t + 2 < icount; t += 3) {
			int a = idx[t], b = idx[t + 1], c = idx[t + 2];
			float ux = pos[b * 3] - pos[a * 3], uy = pos[b * 3 + 1] - pos[a * 3 + 1], uz = pos[b * 3 + 2] - pos[a * 3 + 2];
			float vx = pos[c * 3] - pos[a * 3], vy = pos[c * 3 + 1] - pos[a * 3 + 1], vz = pos[c * 3 + 2] - pos[a * 3 + 2];
			float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
			addNormal(a, nx, ny, nz);
			addNormal(b, nx, ny, nz);
			addNormal(c, nx, ny, nz);
		}
		for (int i = 0; i < vcount; i++) {
			float x = nrm[i * 3], y = nrm[i * 3 + 1], z = nrm[i * 3 + 2];
			float l = (float) Math.sqrt(x * x + y * y + z * z);
			if (l > 1e-8f) {
				nrm[i * 3] = x / l;
				nrm[i * 3 + 1] = y / l;
				nrm[i * 3 + 2] = z / l;
			} else {
				nrm[i * 3 + 1] = 1f;
			}
		}
		return this;
	}

	/** Copies normals of {@code src} (vertex i) into this mesh's vertex {@code base + i}. */
	public void replaceNormalsFrom(MeshData src, int base) {
		for (int i = 0; i < src.vcount && base + i < vcount; i++) {
			nrm[(base + i) * 3] = src.nrm[i * 3];
			nrm[(base + i) * 3 + 1] = src.nrm[i * 3 + 1];
			nrm[(base + i) * 3 + 2] = src.nrm[i * 3 + 2];
		}
	}

	private void addNormal(int k, float nx, float ny, float nz) {
		nrm[k * 3] += nx;
		nrm[k * 3 + 1] += ny;
		nrm[k * 3 + 2] += nz;
	}

	public Aabb bounds() {
		Aabb b = new Aabb();
		for (int i = 0; i < vcount; i++) b.include(pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]);
		if (b.isEmpty()) b.set(0, 0, 0, 0, 0, 0);
		return b;
	}

	public void writeVertices(ByteBuffer out) {
		for (int i = 0; i < vcount; i++) {
			out.putFloat(pos[i * 3]).putFloat(pos[i * 3 + 1]).putFloat(pos[i * 3 + 2]);
			out.putFloat(nrm[i * 3]).putFloat(nrm[i * 3 + 1]).putFloat(nrm[i * 3 + 2]);
			out.putFloat(uv[i * 2]).putFloat(uv[i * 2 + 1]);
			int c = col[i];
			out.put((byte) (c >>> 24)).put((byte) (c >>> 16)).put((byte) (c >>> 8)).put((byte) c);
		}
	}

	public void writeIndices(IntBuffer out) {
		out.put(idx, 0, icount);
	}

	/** Copies of the raw arrays for physics mesh colliders and navigation baking. */
	public float[] positions() {
		return Arrays.copyOf(pos, vcount * 3);
	}

	public int[] indices() {
		return Arrays.copyOf(idx, icount);
	}

	public static int rgba(float r, float g, float b, float a) {
		return (clamp255(r) << 24) | (clamp255(g) << 16) | (clamp255(b) << 8) | clamp255(a);
	}

	/** Packs a 0xRRGGBB color with an alpha parameter. */
	public static int rgb(int rgb, float alpha) {
		return (rgb << 8) | clamp255(alpha);
	}

	private static int clamp255(float v) {
		return Math.max(0, Math.min(255, Math.round(v * 255f)));
	}
}
