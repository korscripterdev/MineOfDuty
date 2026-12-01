package team.korscripterdev.mineofduty.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Directory layout for game data:
 *
 * <pre>
 * .minecraft/config/mineofduty/     settings
 * .minecraft/mineofduty/maps        user maps
 * .minecraft/mineofduty/saves       save slots
 * ...
 * </pre>
 */
public final class GamePaths {
	private final Path gameDir;
	private final Path configDir;
	private final Path root;

	public GamePaths(Path gameDir, Path configRoot) {
		this.gameDir = gameDir.toAbsolutePath().normalize();
		this.configDir = configRoot.toAbsolutePath().normalize().resolve("mineofduty");
		this.root = this.gameDir.resolve("mineofduty");
	}

	public void createAll() throws IOException {
		for (Path p : new Path[] {configDir, maps(), saves(), projects(), assets(), cache(), backups(), screenshots(), logs()}) {
			Files.createDirectories(p);
		}
	}

	public Path gameDir() {
		return gameDir;
	}

	public Path config() {
		return configDir;
	}

	public Path root() {
		return root;
	}

	public Path maps() {
		return root.resolve("maps");
	}

	public Path saves() {
		return root.resolve("saves");
	}

	public Path projects() {
		return root.resolve("projects");
	}

	public Path assets() {
		return root.resolve("assets");
	}

	public Path cache() {
		return root.resolve("cache");
	}

	public Path backups() {
		return root.resolve("backups");
	}

	public Path screenshots() {
		return root.resolve("screenshots");
	}

	public Path logs() {
		return root.resolve("logs");
	}

	public Path settingsFile() {
		return configDir.resolve("settings.json");
	}

	/** Present while the game runs; left behind after a crash so the next launch can offer safe mode. */
	public Path runningSentinel() {
		return configDir.resolve("session.lock");
	}
}
