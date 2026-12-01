package team.korscripterdev.mineofduty.core;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.diagnostics.CrashHandler;
import team.korscripterdev.mineofduty.diagnostics.SelfTestDriver;
import team.korscripterdev.mineofduty.diagnostics.SelfTestScenarios;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.GpuCaps;
import team.korscripterdev.mineofduty.engine.gl.GpuResources;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.font.FontSystem;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.ScreenManager;
import team.korscripterdev.mineofduty.ime.TextEditBuffer;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.integration.GlBridge;
import team.korscripterdev.mineofduty.integration.MinecraftHost;
import team.korscripterdev.mineofduty.localization.Lang;
import team.korscripterdev.mineofduty.menu.ErrorScreen;
import team.korscripterdev.mineofduty.menu.MainMenuScreen;
import team.korscripterdev.mineofduty.menu.SplashScreen;
import team.korscripterdev.mineofduty.platform.GamePaths;
import team.korscripterdev.mineofduty.platform.Platform;
import team.korscripterdev.mineofduty.settings.GameSettings;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.settings.SettingsStore;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.util.Resources;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/**
 * Owns every game subsystem and runs one frame per call from the render hook. Startup is staged: CPU
 * work (settings, fonts) begins at bootstrap, GPU work on the first frame, and the remaining loading is
 * spread across frames by the {@link Loader} while the loading screen animates.
 */
public final class GameEngine {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Engine");

	private final GamePaths paths;
	private final String version;
	private final MinecraftHost host = new MinecraftHost();
	private final GlBridge bridge = new GlBridge();
	private final SettingsStore settingsStore;
	private final Lang lang = new Lang();
	private final InputSystem input = new InputSystem();
	private final FontSystem fonts = new FontSystem();
	private final CompletableFuture<Void> fontLoad;
	private final CrashHandler crash;
	private final ShaderLibrary shaders = new ShaderLibrary();
	private final Loader loader = new Loader();
	private GpuCaps caps;
	private UiRenderer uiRenderer;
	private UiContext ui;
	private ScreenManager screens;
	private SelfTestDriver selfTest;

	private boolean gpuReady;
	private boolean loaded;
	private boolean fatal;
	private int consecutiveFailures;
	private long lastFrame;
	private float frameDt;
	private float uiScale = 1f;
	private int fbW = 1, fbH = 1;
	private long frameCount;
	private boolean shutdownDone;

	public GameEngine(GamePaths paths, String version) {
		this.paths = paths;
		this.version = version;
		try {
			paths.createAll();
		} catch (IOException e) {
			LOG.error("Cannot create game directories: {}", e.getMessage());
		}
		this.crash = new CrashHandler(paths);
		crash.markSessionStart();
		this.settingsStore = new SettingsStore(paths.settingsFile());
		GameSettings s = settingsStore.load();
		if (crash.previousSessionCrashed() && !s.developer.safeMode) {
			LOG.warn("Previous session did not shut down cleanly");
		}
		lang.load(s.ui.language);
		input.setBindings(s.controls.keys);
		if (s.developer.enabled && !s.developer.assetOverrideDir.isBlank()) {
			Path dir = Path.of(s.developer.assetOverrideDir);
			if (Files.isDirectory(dir)) Resources.setOverrideDir(dir.toAbsolutePath().normalize());
		}
		fontLoad = CompletableFuture.runAsync(() -> {
			try {
				fonts.loadFaces();
			} catch (IOException e) {
				throw new IllegalStateException("Font loading failed: " + e.getMessage(), e);
			}
		});
		crash.setContextProvider(this::diagnosticContext);
		LOG.info("Platform: {}", Platform.describe());
	}

	// ---------------------------------------------------------------- accessors

	public GamePaths paths() {
		return paths;
	}

	public String version() {
		return version;
	}

	public MinecraftHost host() {
		return host;
	}

	public GameSettings settings() {
		return settingsStore.get();
	}

	public SettingsStore settingsStore() {
		return settingsStore;
	}

	public Lang lang() {
		return lang;
	}

	public InputSystem input() {
		return input;
	}

	public FontSystem fonts() {
		return fonts;
	}

	public ShaderLibrary shaders() {
		return shaders;
	}

	public GpuCaps caps() {
		return caps;
	}

	public UiContext ui() {
		return ui;
	}

	public UiRenderer uiRenderer() {
		return uiRenderer;
	}

	public ScreenManager screens() {
		return screens;
	}

	public Loader loader() {
		return loader;
	}

	public CrashHandler crash() {
		return crash;
	}

	public float frameDt() {
		return frameDt;
	}

	public long frameCount() {
		return frameCount;
	}

	public int framebufferWidth() {
		return fbW;
	}

	public int framebufferHeight() {
		return fbH;
	}

	public float uiScale() {
		return uiScale;
	}

	public boolean isLoaded() {
		return loaded;
	}

	public boolean safeMode() {
		return settings().developer.safeMode;
	}

	public int framerateLimit() {
		int limit = settings().display.fpsLimit;
		return limit >= 1000 ? 260 : Math.max(30, limit);
	}

	// ---------------------------------------------------------------- startup

	private void initGpu() throws Exception {
		caps = new GpuCaps();
		LOG.info("GPU: {}", caps);
		if (!caps.meetsMinimum()) {
			LOG.warn("GPU below the full renderer's requirements; forcing safe mode");
			settings().developer.safeMode = true;
		}
		shaders.init();
		fontLoad.join();
		fonts.initGpu(caps.maxTextureSize);
		uiRenderer = new UiRenderer(fonts);
		uiRenderer.init(shaders);
		ui = new UiContext(uiRenderer, lang, Theme.create(settings().accessibility.colorBlindMode, settings().accessibility.highContrastUi), new TextEditBuffer.Clipboard() {
			@Override
			public String get() {
				return host.clipboard();
			}

			@Override
			public void set(String text) {
				host.setClipboard(text);
			}
		});
		ui.setReduceMotion(settings().accessibility.reduceScreenEffects);
		screens = new ScreenManager(this);
		screens.push(new SplashScreen());
		fonts.prewarm(FontWeight.BOLD, lang.allText());
		fonts.prewarm(FontWeight.REGULAR, lang.allText());
		applyDisplaySettings();
		buildLoader();
		if (SelfTestDriver.enabled()) selfTest = SelfTestScenarios.build(this);
		gpuReady = true;
	}

	private void buildLoader() {
		loader.step("loading.fonts", 1f, () -> {
			for (FontWeight w : new FontWeight[] {FontWeight.MEDIUM, FontWeight.SEMI_BOLD}) fonts.prewarm(w, lang.allText());
		});
		loader.waitFor("loading.glyphs", 2f, () -> fonts.pendingGlyphs() < 32);
	}

	private void onLoaded() {
		loaded = true;
		screens.replaceAll(new MainMenuScreen(), true);
	}

	// ---------------------------------------------------------------- frame

	public void renderFrame(boolean overVanillaOverlay) {
		if (fatal || shutdownDone) return;
		bridge.beginFrame();
		try {
			if (!gpuReady) initGpu();
			frame(overVanillaOverlay);
			consecutiveFailures = 0;
		} catch (Throwable t) {
			handleFrameError(t);
		} finally {
			bridge.endFrame(fbW, fbH);
		}
	}

	private void frame(boolean overVanillaOverlay) {
		long now = System.nanoTime();
		frameDt = lastFrame == 0 ? 1f / 60f : Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		frameCount++;
		fbW = host.framebufferWidth();
		fbH = host.framebufferHeight();
		uiScale = computeUiScale(fbW, fbH);

		input.beginFrame(this::onInputEvent);
		fonts.processUploads(64);

		if (!loaded) {
			loader.run(12_000_000L);
			if (loader.failure() != null) {
				showError("loading:" + loader.failedStep(), loader.failure());
				loaded = true;
			} else if (loader.isDone() && !overVanillaOverlay) {
				onLoaded();
			}
		}

		screens.update(frameDt);
		if (selfTest != null) selfTest.update();
		var top = screens.top();
		host.setCursorGrabbed(top != null && top.capturesMouse() && host.isFocused());

		GL.bindFramebuffer(bridge.hostFramebuffer());
		GL.viewport(0, 0, fbW, fbH);
		GL.clearColor(0.02f, 0.025f, 0.024f, 1f);
		GL.clear(true, true);

		uiRenderer.begin(fbW, fbH, uiScale);
		boolean pointer = top == null || !top.capturesMouse();
		screens.layoutAndRender(uiRenderer, frameDt, pointer);
		uiRenderer.end();
		if (selfTest != null) selfTest.afterRender(bridge.hostFramebuffer(), fbW, fbH);
	}

	private float computeUiScale(int w, int h) {
		float base = Math.min(w / 1600f, h / 900f);
		return Math.max(0.5f, base * settings().ui.uiScale);
	}

	private void onInputEvent(InputSystem.Event e) {
		if (e.type() == InputSystem.Type.KEY && e.action() == GLFW.GLFW_PRESS) {
			if (input.matches(e, Keybinds.Action.FULLSCREEN)) {
				toggleFullscreen();
				return;
			}
		}
		if (screens == null) return;
		float cs = host.contentScale();
		float lx = (float) (e.type() == InputSystem.Type.MOVE ? e.x() : input.mouseX()) * cs / uiScale;
		float ly = (float) (e.type() == InputSystem.Type.MOVE ? e.y() : input.mouseY()) * cs / uiScale;
		screens.handle(e, lx, ly);
	}

	public void toggleFullscreen() {
		GameSettings.Display d = settings().display;
		MinecraftHost.WindowMode mode = host.windowMode() == MinecraftHost.WindowMode.WINDOWED ? MinecraftHost.WindowMode.BORDERLESS : MinecraftHost.WindowMode.WINDOWED;
		d.windowMode = mode.name();
		host.applyWindowMode(mode, d.monitor, d.width, d.height, d.refreshRate);
		settingsStore.save();
	}

	public void applyDisplaySettings() {
		GameSettings.Display d = settings().display;
		host.setVsync(d.vsync);
		host.setFramerateLimit(framerateLimit());
		MinecraftHost.WindowMode mode;
		try {
			mode = MinecraftHost.WindowMode.valueOf(d.windowMode);
		} catch (IllegalArgumentException e) {
			mode = MinecraftHost.WindowMode.WINDOWED;
		}
		if (mode != host.windowMode()) host.applyWindowMode(mode, d.monitor, d.width, d.height, d.refreshRate);
	}

	/** Re-reads accessibility/language settings into the UI. */
	public void applyUiSettings() {
		GameSettings s = settings();
		if (!lang.code().equals(s.ui.language)) {
			lang.load(s.ui.language);
			fonts.prewarm(FontWeight.REGULAR, lang.allText());
		}
		ui.setTheme(Theme.create(s.accessibility.colorBlindMode, s.accessibility.highContrastUi));
		ui.setReduceMotion(s.accessibility.reduceScreenEffects);
		input.setBindings(s.controls.keys);
		for (var sc : screens.stack()) sc.invalidate();
	}

	private void handleFrameError(Throwable t) {
		consecutiveFailures++;
		Path report = crash.report("frame", t);
		if (consecutiveFailures > 3 || ui == null) {
			LOG.error("Repeated failures; the game's renderer is shutting down to keep Minecraft responsive");
			fatal = true;
			return;
		}
		showError(report == null ? "frame" : report.toString(), t);
	}

	public void showError(String where, Throwable t) {
		if (screens == null) return;
		Path report = where.startsWith("loading") ? crash.report(where, t) : Path.of(where);
		screens.replaceAll(new ErrorScreen(CrashHandler.summary(t), report == null ? "" : report.toString()), false);
	}

	private String diagnosticContext() {
		StringBuilder sb = new StringBuilder();
		sb.append("Version: ").append(version).append('\n');
		if (caps != null) sb.append("GPU: ").append(caps).append('\n');
		sb.append("Safe mode: ").append(settings().developer.safeMode).append('\n');
		sb.append("Frames: ").append(frameCount).append('\n');
		if (screens != null && screens.top() != null) sb.append("Screen: ").append(screens.top().getClass().getSimpleName()).append('\n');
		sb.append("GPU objects: ").append(GpuResources.count()).append('\n');
		return sb.toString();
	}

	// ---------------------------------------------------------------- lifecycle

	public void onAudioContextCreated() {
	}

	public void onAudioContextLost() {
	}

	public void shutdown() {
		if (shutdownDone) return;
		shutdownDone = true;
		LOG.info("Shutting down");
		settingsStore.save();
		try {
			if (uiRenderer != null) uiRenderer.dispose();
			shaders.dispose();
			fonts.close();
			GpuResources.disposeAll();
			GL11.glFinish();
		} catch (Throwable t) {
			LOG.warn("Error while releasing GPU resources: {}", t.toString());
		}
		crash.markCleanShutdown();
	}
}
