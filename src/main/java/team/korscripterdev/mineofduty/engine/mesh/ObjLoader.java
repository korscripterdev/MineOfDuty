package team.korscripterdev.mineofduty.engine.mesh;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Wavefront OBJ reader (positions, normals, UVs, polygon faces with fan triangulation, negative
 * indices). Materials are ignored; the engine assigns materials per object. Missing normals are generated.
 */
public final class ObjLoader {
	private ObjLoader() {
	}

	public static MeshData parse(String text, int rgba) throws IOException {
		List<float[]> v = new ArrayList<>();
		List<float[]> vn = new ArrayList<>();
		List<float[]> vt = new ArrayList<>();
		MeshData mesh = new MeshData();
		Map<String, Integer> cache = new HashMap<>();
		boolean hasNormals = true;
		int lineNo = 0;
		try (BufferedReader r = new BufferedReader(new StringReader(text))) {
			String line;
			while ((line = r.readLine()) != null) {
				lineNo++;
				line = line.trim();
				if (line.isEmpty() || line.startsWith("#")) continue;
				String[] p = line.split("\\s+");
				switch (p[0]) {
					case "v" -> v.add(new float[] {f(p, 1, lineNo), f(p, 2, lineNo), f(p, 3, lineNo)});
					case "vn" -> vn.add(new float[] {f(p, 1, lineNo), f(p, 2, lineNo), f(p, 3, lineNo)});
					case "vt" -> vt.add(new float[] {f(p, 1, lineNo), p.length > 2 ? f(p, 2, lineNo) : 0f});
					case "f" -> {
						if (p.length < 4) throw new IOException("line " + lineNo + ": face needs at least 3 vertices");
						int[] ids = new int[p.length - 1];
						for (int i = 1; i < p.length; i++) {
							String key = p[i];
							Integer id = cache.get(key);
							if (id == null) {
								String[] parts = key.split("/", -1);
								float[] pos = v.get(resolve(parts[0], v.size(), lineNo));
								float[] uv = parts.length > 1 && !parts[1].isEmpty() ? vt.get(resolve(parts[1], vt.size(), lineNo)) : new float[] {0, 0};
								float[] n;
								if (parts.length > 2 && !parts[2].isEmpty()) {
									n = vn.get(resolve(parts[2], vn.size(), lineNo));
								} else {
									n = new float[] {0, 1, 0};
									hasNormals = false;
								}
								id = mesh.vertex(pos[0], pos[1], pos[2], n[0], n[1], n[2], uv[0], uv[1], rgba);
								cache.put(key, id);
							}
							ids[i - 1] = id;
						}
						for (int i = 1; i + 1 < ids.length; i++) mesh.triangle(ids[0], ids[i], ids[i + 1]);
					}
					default -> {
						// o, g, s, usemtl, mtllib: grouping information is not needed
					}
				}
			}
		} catch (IndexOutOfBoundsException e) {
			throw new IOException("line " + lineNo + ": index out of range", e);
		}
		if (!hasNormals) mesh.computeNormals();
		return mesh;
	}

	private static float f(String[] p, int i, int line) throws IOException {
		if (i >= p.length) throw new IOException("line " + line + ": missing component");
		try {
			return Float.parseFloat(p[i]);
		} catch (NumberFormatException e) {
			throw new IOException("line " + line + ": bad number " + p[i], e);
		}
	}

	private static int resolve(String token, int size, int line) throws IOException {
		int i;
		try {
			i = Integer.parseInt(token);
		} catch (NumberFormatException e) {
			throw new IOException("line " + line + ": bad index " + token, e);
		}
		int r = i < 0 ? size + i : i - 1;
		if (r < 0 || r >= size) throw new IOException("line " + line + ": index " + i + " out of range");
		return r;
	}
}
