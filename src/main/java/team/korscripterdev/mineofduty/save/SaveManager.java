package team.korscripterdev.mineofduty.save;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.util.AtomicFiles;
import team.korscripterdev.mineofduty.util.Json;
import team.korscripterdev.mineofduty.util.SafePaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Save slots on disk. Each save is a JSON envelope {format, checksum, data}; writes are atomic and the
 * previous version of a slot is rotated into the backups folder. On load the checksum is verified; a
 * corrupt slot falls back to its newest valid backup. Older save versions are migrated forward.
 */
public final class SaveManager {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Save");
	public static final String EXT = ".mods";
	public static final long MAX_SIZE = 64L * 1024 * 1024;
	public static final String AUTOSAVE = "autosave";
	public static final String CHECKPOINT = "checkpoint";
	private static final int BACKUPS_PER_SLOT = 3;
	private final Path dir;
	private final Path backups;

	public record SlotInfo(String slot, String name, long savedAt, double playSeconds, String location, boolean corrupt, int version) {
	}

	public static final class SaveException extends Exception {
		public SaveException(String msg, Throwable cause) {
			super(msg, cause);
		}
	}

	public SaveManager(Path dir, Path backups) {
		this.dir = dir;
		this.backups = backups;
	}

	private Path file(String slot) {
		if (!SafePaths.isSafeName(slot)) throw new IllegalArgumentException("Invalid save slot name: " + slot);
		return SafePaths.resolveInside(dir, slot + EXT);
	}

	public void save(String slot, SaveData data) throws SaveException {
		try {
			Files.createDirectories(dir);
			Files.createDirectories(backups);
			data.slotName = slot;
			data.version = SaveData.CURRENT_VERSION;
			if (data.createdAt == 0) data.createdAt = System.currentTimeMillis();
			String payload = Json.GSON.toJson(data);
			JsonObject env = new JsonObject();
			env.addProperty("format", "mineofduty-save");
			env.addProperty("version", SaveData.CURRENT_VERSION);
			env.addProperty("checksum", AtomicFiles.sha256(payload));
			env.addProperty("data", payload);
			Path f = file(slot);
			if (Files.isRegularFile(f)) rotateBackup(slot, f);
			AtomicFiles.writeString(f, Json.GSON.toJson(env));
		} catch (IOException | RuntimeException e) {
			throw new SaveException("Could not save " + slot + ": " + e.getMessage(), e);
		}
	}

	private void rotateBackup(String slot, Path f) throws IOException {
		for (int i = BACKUPS_PER_SLOT - 1; i >= 1; i--) {
			Path from = backups.resolve(slot + "." + i + EXT), to = backups.resolve(slot + "." + (i + 1) + EXT);
			if (Files.isRegularFile(from)) Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
		}
		Files.copy(f, backups.resolve(slot + ".1" + EXT), StandardCopyOption.REPLACE_EXISTING);
	}

	public SaveData load(String slot) throws SaveException {
		Path f = file(slot);
		try {
			return read(f);
		} catch (IOException | RuntimeException primary) {
			LOG.warn("Save {} unreadable ({}), trying backups", slot, primary.getMessage());
			for (int i = 1; i <= BACKUPS_PER_SLOT; i++) {
				Path b = backups.resolve(slot + "." + i + EXT);
				if (!Files.isRegularFile(b)) continue;
				try {
					SaveData d = read(b);
					LOG.info("Recovered {} from backup {}", slot, i);
					return d;
				} catch (IOException | RuntimeException ignored) {
					// try the next older backup
				}
			}
			throw new SaveException("Save " + slot + " is corrupt and no valid backup exists", primary);
		}
	}

	static SaveData read(Path f) throws IOException {
		if (Files.size(f) > MAX_SIZE) throw new IOException("save file too large");
		JsonObject env = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
		if (!"mineofduty-save".equals(Json.str(env, "format", ""))) throw new IOException("not a Mine of Duty save");
		String payload = Json.str(env, "data", "");
		if (!AtomicFiles.sha256(payload).equals(Json.str(env, "checksum", ""))) throw new IOException("checksum mismatch");
		JsonObject data = JsonParser.parseString(payload).getAsJsonObject();
		SaveMigration.migrate(data);
		SaveData d = Json.GSON.fromJson(data, SaveData.class);
		if (d == null || d.player == null) throw new IOException("save has no player");
		return d;
	}

	public boolean exists(String slot) {
		return Files.isRegularFile(file(slot));
	}

	public List<SlotInfo> list() {
		List<SlotInfo> out = new ArrayList<>();
		if (!Files.isDirectory(dir)) return out;
		try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*" + EXT)) {
			for (Path p : ds) {
				String name = p.getFileName().toString();
				String slot = name.substring(0, name.length() - EXT.length());
				try {
					SaveData d = read(p);
					out.add(new SlotInfo(slot, d.slotName, d.savedAt, d.playSeconds, d.locationKey, false, d.version));
				} catch (IOException | RuntimeException e) {
					out.add(new SlotInfo(slot, slot, Files.getLastModifiedTime(p).toMillis(), 0, "", true, 0));
				}
			}
		} catch (IOException e) {
			LOG.warn("Cannot list saves: {}", e.getMessage());
		}
		out.sort(Comparator.comparingLong(SlotInfo::savedAt).reversed());
		return out;
	}

	public SlotInfo latest() {
		List<SlotInfo> l = list();
		for (SlotInfo s : l) if (!s.corrupt()) return s;
		return null;
	}

	public void delete(String slot) throws SaveException {
		try {
			Path f = file(slot);
			if (Files.isRegularFile(f)) {
				Files.createDirectories(backups);
				Files.move(f, backups.resolve(slot + ".deleted" + EXT), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			throw new SaveException("Could not delete " + slot, e);
		}
	}

	public void rename(String slot, String newSlot) throws SaveException {
		try {
			Path from = file(slot), to = file(newSlot);
			if (Files.exists(to)) throw new IOException("target exists");
			SaveData d = read(from);
			save(newSlot, d);
			Files.delete(from);
		} catch (IOException | RuntimeException e) {
			throw new SaveException("Could not rename " + slot, e);
		}
	}

	public void copy(String slot, String newSlot) throws SaveException {
		try {
			save(newSlot, read(file(slot)));
		} catch (IOException | RuntimeException e) {
			throw new SaveException("Could not copy " + slot, e);
		}
	}
}
