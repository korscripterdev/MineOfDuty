package team.korscripterdev.mineofduty.settings;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.util.AtomicFiles;
import team.korscripterdev.mineofduty.util.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Loads and saves {@link GameSettings}. Writes are atomic and keep the previous good file as
 * {@code settings.json.bak}. A corrupt file is moved aside (so the user can inspect it) and the backup
 * or defaults are used instead.
 */
public final class SettingsStore {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Settings");
	private final Path file;
	private GameSettings settings = new GameSettings();
	private String lastIssue = "";

	public SettingsStore(Path file) {
		this.file = file;
	}

	public GameSettings get() {
		return settings;
	}

	/** Human-readable description of a recovery performed during the last load, empty when none. */
	public String lastIssue() {
		return lastIssue;
	}

	public GameSettings load() {
		lastIssue = "";
		Path bak = backupFile();
		if (Files.isRegularFile(file)) {
			try {
				settings = parse(Files.readString(file, StandardCharsets.UTF_8));
				return settings;
			} catch (IOException | RuntimeException e) {
				lastIssue = "settings.json was corrupt (" + e.getMessage() + ")";
				LOG.warn("Corrupt settings file, recovering: {}", e.getMessage());
				try {
					Files.move(file, file.resolveSibling("settings.json.corrupt"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// keeping the corrupt file in place is acceptable; it will be overwritten on save
				}
			}
		}
		if (Files.isRegularFile(bak)) {
			try {
				settings = parse(Files.readString(bak, StandardCharsets.UTF_8));
				if (lastIssue.isEmpty()) lastIssue = "settings restored from backup";
				save();
				return settings;
			} catch (IOException | RuntimeException e) {
				LOG.warn("Backup settings unusable: {}", e.getMessage());
			}
		}
		settings = new GameSettings();
		Keybinds.applyDefaults(settings.controls.keys);
		return settings;
	}

	static GameSettings parse(String text) {
		JsonObject root = JsonParser.parseString(text).getAsJsonObject();
		SettingsMigration.migrate(root);
		GameSettings s = Json.GSON.fromJson(root, GameSettings.class);
		if (s == null) throw new IllegalStateException("empty settings");
		sanitize(s);
		return s;
	}

	/** Clamps out-of-range values so a hand-edited file cannot break rendering or input. */
	static void sanitize(GameSettings s) {
		if (s.display == null) s.display = new GameSettings.Display();
		if (s.graphics == null) s.graphics = new GameSettings.Graphics();
		if (s.audio == null) s.audio = new GameSettings.Audio();
		if (s.controls == null) s.controls = new GameSettings.Controls();
		if (s.ui == null) s.ui = new GameSettings.Interface();
		if (s.accessibility == null) s.accessibility = new GameSettings.Accessibility();
		if (s.gameplay == null) s.gameplay = new GameSettings.Gameplay();
		if (s.developer == null) s.developer = new GameSettings.Developer();
		s.display.fpsLimit = clampI(s.display.fpsLimit, 30, 1000);
		s.display.renderScale = clampF(s.display.renderScale, 0.5f, 2f);
		s.controls.fov = clampF(s.controls.fov, 60f, 110f);
		s.controls.mouseSensitivity = clampF(s.controls.mouseSensitivity, 0.05f, 5f);
		if (s.controls.keys == null) s.controls.keys = new java.util.LinkedHashMap<>();
		Keybinds.applyDefaults(s.controls.keys);
		s.ui.uiScale = clampF(s.ui.uiScale, 0.6f, 2f);
		s.ui.hudScale = clampF(s.ui.hudScale, 0.5f, 2f);
		s.ui.hudOpacity = clampF(s.ui.hudOpacity, 0.1f, 1f);
		s.ui.subtitleSize = clampF(s.ui.subtitleSize, 0.6f, 2f);
		s.audio.master = clampF(s.audio.master, 0, 1);
		s.audio.music = clampF(s.audio.music, 0, 1);
		s.audio.ambient = clampF(s.audio.ambient, 0, 1);
		s.audio.effects = clampF(s.audio.effects, 0, 1);
		s.audio.voice = clampF(s.audio.voice, 0, 1);
		s.audio.ui = clampF(s.audio.ui, 0, 1);
		s.graphics.anisotropy = clampF(s.graphics.anisotropy, 1, 16);
		s.graphics.exposureBias = clampF(s.graphics.exposureBias, -3f, 3f);
		s.accessibility.cameraShake = clampF(s.accessibility.cameraShake, 0f, 1f);
		s.gameplay.autosaveMinutes = clampI(s.gameplay.autosaveMinutes, 0, 60);
		s.developer.aiBudgetMicros = clampI(s.developer.aiBudgetMicros, 500, 20000);
		s.version = GameSettings.CURRENT_VERSION;
	}

	private static float clampF(float v, float lo, float hi) {
		return Float.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : lo;
	}

	private static int clampI(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	public void save() {
		try {
			if (Files.isRegularFile(file)) Files.copy(file, backupFile(), StandardCopyOption.REPLACE_EXISTING);
			AtomicFiles.writeString(file, Json.GSON.toJson(settings));
		} catch (IOException e) {
			LOG.error("Could not save settings: {}", e.getMessage());
		}
	}

	public void resetToDefaults() {
		settings = new GameSettings();
		Keybinds.applyDefaults(settings.controls.keys);
		save();
	}

	/** Replaces settings without saving (used by the display-change revert timer). */
	public void replace(GameSettings s) {
		settings = s;
	}

	public GameSettings copy() {
		return parse(Json.GSON.toJson(settings));
	}

	private Path backupFile() {
		return file.resolveSibling(file.getFileName() + ".bak");
	}
}
