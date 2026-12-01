package team.korscripterdev.mineofduty.engine.material;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.engine.gl.UniformBuffer;
import team.korscripterdev.mineofduty.engine.texture.TextureLayer;
import team.korscripterdev.mineofduty.util.Json;
import team.korscripterdev.mineofduty.util.Resources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven material table loaded from {@code materials/materials.json}. Materials are referenced by
 * name in world data and by index on the GPU (uniform buffer "Materials").
 */
public final class MaterialLibrary {
	public static final int MAX = 64;
	public static final int FLAG_PUDDLES = 1, FLAG_FOLIAGE = 2, FLAG_INTERIOR = 4, FLAG_GLASS = 8;

	public record Material(int index, String name, TextureLayer layer, float r, float g, float b, float roughness, float metallic, float normal, float uvScale,
			float er, float eg, float eb, int flags) {
		public boolean foliage() {
			return (flags & FLAG_FOLIAGE) != 0;
		}
	}

	private final List<Material> materials = new ArrayList<>();
	private final Map<String, Material> byName = new HashMap<>();
	private UniformBuffer ubo;

	public void load() throws IOException {
		JsonObject root = Json.parse(Resources.open("materials/materials.json")).getAsJsonObject();
		materials.clear();
		byName.clear();
		for (JsonElement e : Json.arr(root, "materials")) {
			if (materials.size() >= MAX) break;
			JsonObject o = e.getAsJsonObject();
			String name = Json.str(o, "name", "material" + materials.size());
			int tint = parseColor(Json.str(o, "tint", "#FFFFFF"));
			int emissive = parseColor(Json.str(o, "emissive", "#000000"));
			float es = Json.num(o, "emissiveStrength", 0f);
			int flags = 0;
			for (String f : Json.strings(o, "flags")) {
				switch (f) {
					case "puddles" -> flags |= FLAG_PUDDLES;
					case "foliage" -> flags |= FLAG_FOLIAGE;
					case "interior" -> flags |= FLAG_INTERIOR;
					case "glass" -> flags |= FLAG_GLASS;
					default -> throw new IOException("Unknown material flag '" + f + "' in " + name);
				}
			}
			Material m = new Material(materials.size(), name, TextureLayer.parse(Json.str(o, "layer", "PLAIN")),
					((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f,
					Json.num(o, "roughness", 0.7f), Json.num(o, "metallic", 0f), Json.num(o, "normal", 1f), Json.num(o, "uvScale", 1f),
					((emissive >> 16) & 255) / 255f * es, ((emissive >> 8) & 255) / 255f * es, (emissive & 255) / 255f * es, flags);
			if (byName.put(name, m) != null) throw new IOException("Duplicate material name: " + name);
			materials.add(m);
		}
		if (materials.isEmpty()) throw new IOException("No materials defined");
	}

	static int parseColor(String s) {
		String t = s.startsWith("#") ? s.substring(1) : s;
		try {
			return Integer.parseInt(t, 16) & 0xFFFFFF;
		} catch (NumberFormatException e) {
			return 0xFFFFFF;
		}
	}

	public Material get(String name) {
		Material m = byName.get(name);
		if (m == null) throw new IllegalArgumentException("Unknown material: " + name);
		return m;
	}

	public int id(String name) {
		return get(name).index();
	}

	public boolean has(String name) {
		return byName.containsKey(name);
	}

	public Material get(int index) {
		return materials.get(Math.max(0, Math.min(materials.size() - 1, index)));
	}

	public List<Material> all() {
		return materials;
	}

	/** Uploads the table into the "Materials" uniform buffer. GPU thread only. */
	public void upload() {
		if (ubo == null) ubo = new UniformBuffer(MAX * 16 * 3, UniformBuffer.MATERIALS);
		for (Material m : materials) {
			int i = m.index();
			ubo.vec4(i * 16, m.r(), m.g(), m.b(), m.layer().ordinal());
			ubo.vec4(MAX * 16 + i * 16, m.roughness(), m.metallic(), m.normal(), m.uvScale());
			ubo.vec4(MAX * 32 + i * 16, m.er(), m.eg(), m.eb(), m.flags());
		}
		ubo.upload();
	}

	public void bind() {
		if (ubo != null) ubo.bind();
	}

	public void dispose() {
		if (ubo != null) ubo.dispose();
		ubo = null;
	}
}
