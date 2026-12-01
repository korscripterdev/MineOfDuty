package team.korscripterdev.mineofduty;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.integration.HostScreen;
import team.korscripterdev.mineofduty.integration.InputSink;
import team.korscripterdev.mineofduty.platform.GamePaths;

/**
 * Static entry points used by the mixins. This is the only global access point to the game; everything
 * below it is owned by the {@link GameEngine} instance and passed explicitly.
 */
public final class MineOfDuty {
	public static final String MOD_ID = "mineofduty";
	public static final String TITLE = "Mine of Duty";
	public static final String AUTHOR = "korscripterdev";
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty");

	private static GameEngine engine;
	private static boolean active;
	private static HostScreen hostScreen;
	private static boolean audioContextReady;

	private MineOfDuty() {
	}

	public static void bootstrap() {
		if (Boolean.getBoolean("mineofduty.disable")) {
			LOG.warn("Mine of Duty disabled by -Dmineofduty.disable=true; Minecraft runs unmodified.");
			return;
		}
		FabricLoader fl = FabricLoader.getInstance();
		GamePaths paths = new GamePaths(fl.getGameDir(), fl.getConfigDir());
		String version = fl.getModContainer(MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("dev");
		engine = new GameEngine(paths, version);
		active = true;
		LOG.info("{} {} by {} initialized", TITLE, version, AUTHOR);
	}

	public static boolean active() {
		return active;
	}

	public static GameEngine engine() {
		return engine;
	}

	public static HostScreen hostScreen() {
		if (hostScreen == null) hostScreen = new HostScreen();
		return hostScreen;
	}

	public static String windowTitle() {
		return TITLE;
	}

	public static int framerateLimit() {
		return engine == null ? 120 : engine.framerateLimit();
	}

	public static InputSink input() {
		return engine.input();
	}

	public static void renderFrame(boolean overVanillaOverlay) {
		engine.renderFrame(overVanillaOverlay);
	}

	public static void shutdown() {
		if (engine != null) engine.shutdown();
	}

	public static void audioContextCreated() {
		audioContextReady = true;
		if (engine != null) engine.onAudioContextCreated();
	}

	public static void audioContextLost() {
		audioContextReady = false;
		if (engine != null) engine.onAudioContextLost();
	}

	public static boolean audioContextReady() {
		return audioContextReady;
	}
}
