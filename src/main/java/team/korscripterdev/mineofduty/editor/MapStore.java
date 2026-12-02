package team.korscripterdev.mineofduty.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import team.korscripterdev.mineofduty.util.AtomicFiles;
import team.korscripterdev.mineofduty.util.Json;
import team.korscripterdev.mineofduty.util.SafePaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** User maps on disk: one {@code <id>.modmap} JSON file per map inside the maps folder. */
public final class MapStore {
	public static final String EXT = ".modmap";
	public static final long MAX_SIZE = 8L * 1024 * 1024;

	public record Entry(String id, String name, long modified, int objects, boolean valid, String problem) {
	}

	private final Path dir;
	private final Predicate<String> knownProp;

	public MapStore(Path dir, Predicate<String> knownProp) {
		this.dir = dir;
		this.knownProp = knownProp;
	}

	private Path file(String id) {
		if (!SafePaths.isSafeName(id)) throw new IllegalArgumentException("Invalid map name: " + id);
		return SafePaths.resolveInside(dir, id + EXT);
	}

	public boolean exists(String id) {
		return Files.isRegularFile(file(id));
	}

	public List<Entry> list() {
		List<Entry> out = new ArrayList<>();
		if (!Files.isDirectory(dir)) return out;
		try (Stream<Path> s = Files.list(dir)) {
			for (Path p : s.filter(f -> f.getFileName().toString().endsWith(EXT)).toList()) {
				String fn = p.getFileName().toString();
				String id = fn.substring(0, fn.length() - EXT.length());
				if (!SafePaths.isSafeName(id)) continue;
				long modified = Files.getLastModifiedTime(p).toMillis();
				try {
					MapDocument d = load(id);
					out.add(new Entry(id, d.name.isEmpty() ? id : d.name, modified, d.objects.size(), true, ""));
				} catch (IOException | RuntimeException e) {
					out.add(new Entry(id, id, modified, 0, false, e.getMessage()));
				}
			}
		} catch (IOException e) {
			return out;
		}
		out.sort(Comparator.comparingLong(Entry::modified).reversed());
		return out;
	}

	public MapDocument load(String id) throws IOException {
		Path f = file(id);
		if (Files.size(f) > MAX_SIZE) throw new IOException("map file too large");
		JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
		return MapDocument.fromJson(o, knownProp);
	}

	public void save(String id, MapDocument d) throws IOException {
		Files.createDirectories(dir);
		AtomicFiles.writeString(file(id), Json.GSON.toJson(d.toJson()));
	}

	public void delete(String id) throws IOException {
		Files.deleteIfExists(file(id));
	}

	/** A free id derived from a display name ("My Map" -> "My_Map", "My_Map_2", ...). */
	public String freeId(String displayName) {
		String base = SafePaths.sanitize(displayName.isBlank() ? "map" : displayName);
		String id = base;
		for (int i = 2; exists(id); i++) id = base + "_" + i;
		return id;
	}
}
