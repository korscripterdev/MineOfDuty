package team.korscripterdev.mineofduty.settings;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every user setting. Serialized as JSON by {@link SettingsStore}; fields keep defaults when missing so
 * older files load cleanly. Bump {@link #CURRENT_VERSION} and add a step to {@link SettingsMigration}
 * when a field changes meaning.
 */
public final class GameSettings {
	public static final int CURRENT_VERSION = 3;

	public int version = CURRENT_VERSION;

	public Display display = new Display();
	public Graphics graphics = new Graphics();
	public Audio audio = new Audio();
	public Controls controls = new Controls();
	public Interface ui = new Interface();
	public Accessibility accessibility = new Accessibility();
	public Gameplay gameplay = new Gameplay();
	public Developer developer = new Developer();

	public static final class Display {
		public String windowMode = "WINDOWED";
		public int width = 0;
		public int height = 0;
		public int refreshRate = 0;
		public int monitor = 0;
		public boolean vsync = true;
		public int fpsLimit = 144;
		public float renderScale = 1.0f;
	}

	public static final class Graphics {
		public String preset = "HIGH";
		public int textureQuality = 2;
		public int shadowQuality = 2;
		public int reflectionQuality = 2;
		public int lightingQuality = 2;
		public int waterQuality = 2;
		public int fogQuality = 2;
		public int vegetationQuality = 2;
		public int particleQuality = 2;
		public int viewDistance = 2;
		public String antiAliasing = "FXAA";
		public float anisotropy = 8f;
		public boolean ssao = true;
		public boolean ssr = true;
		public boolean bloom = true;
		public boolean volumetricFog = true;
		public boolean volumetricLight = true;
		public boolean motionBlur = false;
		public boolean depthOfField = true;
		public boolean lensFlare = true;
		public boolean filmGrain = true;
		public boolean chromaticAberration = false;
		public boolean vignette = true;
		public boolean autoExposure = true;
		public boolean contactShadows = true;
		public float exposureBias = 0f;
	}

	public static final class Audio {
		public float master = 0.9f;
		public float music = 0.7f;
		public float ambient = 0.8f;
		public float effects = 0.9f;
		public float voice = 1.0f;
		public float ui = 0.8f;
	}

	public static final class Controls {
		public float mouseSensitivity = 1.0f;
		public boolean invertY = false;
		public boolean rawInput = true;
		public float fov = 80f;
		public Map<String, Integer> keys = new LinkedHashMap<>();
	}

	public static final class Interface {
		public String language = "ko_kr";
		public float uiScale = 1.0f;
		public float hudScale = 1.0f;
		public float hudOpacity = 1.0f;
		public boolean hudVisible = true;
		public boolean hudCompanions = true;
		public boolean hudObjective = true;
		public boolean hudMinimap = true;
		public boolean hudClock = true;
		public String hudObjectiveAnchor = "TOP_RIGHT";
		public boolean subtitles = true;
		public float subtitleSize = 1.0f;
		public boolean subtitleBackground = true;
		public boolean voicePlayback = true;
		public boolean skipCinematicsAllowed = true;
		public float chatOpacity = 0.85f;
		public boolean chatTimestamps = true;
		public int chatHistory = 300;
	}

	public static final class Accessibility {
		/** NONE, PROTANOPIA, DEUTERANOPIA, TRITANOPIA */
		public String colorBlindMode = "NONE";
		public boolean reduceScreenEffects = false;
		public float cameraShake = 1.0f;
		public boolean highContrastUi = false;
		public boolean holdToSprint = true;
	}

	public static final class Gameplay {
		/** STORY, NORMAL, HARD */
		public String difficulty = "NORMAL";
		public int autosaveMinutes = 5;
		public boolean companionBanter = true;
	}

	public static final class Developer {
		public boolean enabled = false;
		public boolean shaderHotReload = false;
		public String assetOverrideDir = "";
		public boolean showColliders = false;
		public boolean showNavigation = false;
		public boolean wireframe = false;
		public int aiBudgetMicros = 2500;
		public boolean safeMode = false;
	}
}
