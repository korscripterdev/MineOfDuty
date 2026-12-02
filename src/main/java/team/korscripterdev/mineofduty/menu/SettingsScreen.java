package team.korscripterdev.mineofduty.menu;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.localization.Lang;
import team.korscripterdev.mineofduty.screens.OverlayScreen;
import team.korscripterdev.mineofduty.settings.GameSettings;
import team.korscripterdev.mineofduty.settings.GraphicsPreset;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Dropdown;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.Modal;
import team.korscripterdev.mineofduty.ui.widget.RadioGroup;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.Slider;
import team.korscripterdev.mineofduty.ui.widget.TabBar;
import team.korscripterdev.mineofduty.ui.widget.TextField;
import team.korscripterdev.mineofduty.ui.widget.Toggle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Settings: display, graphics (presets and every effect individually), audio, controls (with key
 * rebinding), interface, accessibility, gameplay and developer options. Display changes must be confirmed
 * within 15 seconds or they revert automatically.
 */
public final class SettingsScreen extends OverlayScreen {
	private int tab;
	private GameSettings.Display displayBackup;
	private float revertTimer = -1;
	private Modal revertModal;
	private Keybinds.Action rebinding;

	public SettingsScreen() {
		panelWidth = 1100;
		panelHeight = 760;
	}

	@Override
	protected String titleKey() {
		return "menu.settings";
	}

	private GameSettings s() {
		return engine.settings();
	}

	@Override
	public void onClose() {
		engine.settingsStore().save();
		engine.applyUiSettings();
	}

	@Override
	protected void buildBody(Widget body) {
		Widget col = new Widget().layout(FlexLayout.column(12));
		col.fill(0);
		String[] names = {"settings.display", "settings.graphics", "settings.audio", "settings.controls", "settings.interface", "settings.accessibility", "settings.gameplay", "settings.developer"};
		List<Supplier<String>> tabs = new ArrayList<>();
		for (String n : names) tabs.add(() -> ui.tr(n));
		TabBar bar = new TabBar(tabs, i -> {
			tab = i;
			invalidate();
		});
		bar.select(tab);
		col.add(bar);
		Widget list = new Widget().layout(FlexLayout.column(2));
		ScrollView sv = new ScrollView(list);
		sv.grow = 1;
		col.add(sv);
		switch (tab) {
			case 0 -> display(list);
			case 1 -> graphics(list);
			case 2 -> audio(list);
			case 3 -> controls(list);
			case 4 -> interfaceTab(list);
			case 5 -> accessibility(list);
			case 6 -> gameplay(list);
			default -> developer(list);
		}
		Widget actions = new Widget().layout(FlexLayout.row(10).justify(FlexLayout.Justify.END));
		actions.prefH = 44;
		actions.add(new Button(ui.tr("settings.reset"), this::confirmReset).style(Button.Style.DANGER));
		actions.add(new Button(ui.tr("common.back"), this::onBack).style(Button.Style.PRIMARY));
		col.add(actions);
		body.add(col);
	}

	private Supplier<String> t(String key) {
		return () -> ui.tr(key);
	}

	private void section(Widget list, String key) {
		Label l = new Label(ui.tr(key)).style(FontWeight.BOLD, 15);
		l.color = ui.theme().accent;
		l.marginT = 12;
		l.padL = 12;
		list.add(l);
	}

	// ---------------------------------------------------------------- display

	private void display(Widget list) {
		GameSettings.Display d = s().display;
		section(list, "settings.display");
		list.add(new Dropdown<>(t("settings.window_mode"), () -> List.of("WINDOWED", "FULLSCREEN", "BORDERLESS"), m -> ui.tr("window." + m.toLowerCase(Locale.ROOT)),
				() -> d.windowMode, m -> changeDisplay(() -> d.windowMode = m)));
		List<int[]> modes = videoModes();
		list.add(new Dropdown<>(t("settings.resolution"), () -> modes, m -> m[0] == 0 ? ui.tr("settings.native") : m[0] + " × " + m[1] + (m[2] > 0 ? " @ " + m[2] + "Hz" : ""),
				() -> modes.stream().filter(m -> m[0] == d.width && m[1] == d.height && m[2] == d.refreshRate).findFirst().orElse(modes.get(0)),
				m -> changeDisplay(() -> {
					d.width = m[0];
					d.height = m[1];
					d.refreshRate = m[2];
				})));
		List<String> mons = engine.host().monitors();
		if (mons.isEmpty()) mons = List.of("1: Monitor");
		List<String> monitors = mons;
		list.add(new Dropdown<>(t("settings.monitor"), () -> monitors, m -> m, () -> monitors.get(Math.min(d.monitor, monitors.size() - 1)),
				m -> changeDisplay(() -> d.monitor = monitors.indexOf(m))));
		list.add(new Toggle(t("settings.vsync"), () -> d.vsync, v -> {
			d.vsync = v;
			engine.applyDisplaySettings();
		}));
		list.add(new Slider(t("settings.fps_limit"), 30, 1000, 10, () -> (float) d.fpsLimit, v -> {
			d.fpsLimit = Math.round(v);
			engine.applyDisplaySettings();
		}).format(v -> v >= 1000 ? ui.tr("settings.unlimited") : Math.round(v) + " FPS"));
		list.add(new Slider(t("settings.render_scale"), 0.5f, 2f, 0.05f, () -> d.renderScale, v -> {
			d.renderScale = v;
			engine.applyGraphicsSettings();
		}).format(v -> Math.round(v * 100) + "%"));
	}

	private List<int[]> videoModes() {
		List<int[]> out = new ArrayList<>();
		out.add(new int[] {0, 0, 0});
		long mon = GLFW.glfwGetPrimaryMonitor();
		if (mon == 0) return out;
		var buf = GLFW.glfwGetVideoModes(mon);
		if (buf == null) return out;
		for (int i = 0; i < buf.limit(); i++) {
			var m = buf.get(i);
			if (m.width() < 1024) continue;
			int[] e = {m.width(), m.height(), m.refreshRate()};
			if (out.stream().noneMatch(x -> x[0] == e[0] && x[1] == e[1] && x[2] == e[2])) out.add(e);
		}
		return out;
	}

	private void changeDisplay(Runnable change) {
		if (displayBackup == null) displayBackup = copy(s().display);
		change.run();
		engine.applyDisplaySettings();
		revertTimer = 15f;
		if (revertModal == null) {
			revertModal = new Modal(ui.tr("settings.keep_display"));
			revertModal.text(ui, ui.tr("settings.keep_display_body"));
			revertModal.button(ui.tr("settings.revert"), Button.Style.SECONDARY, this::revertDisplay);
			revertModal.button(ui.tr("settings.keep"), Button.Style.PRIMARY, () -> {
				displayBackup = null;
				revertTimer = -1;
				revertModal.close(ui);
				revertModal = null;
				engine.settingsStore().save();
			});
			revertModal.open(ui);
		}
	}

	private void revertDisplay() {
		if (displayBackup != null) {
			s().display = displayBackup;
			engine.applyDisplaySettings();
		}
		displayBackup = null;
		revertTimer = -1;
		if (revertModal != null) revertModal.close(ui);
		revertModal = null;
		invalidate();
	}

	private static GameSettings.Display copy(GameSettings.Display d) {
		GameSettings.Display c = new GameSettings.Display();
		c.windowMode = d.windowMode;
		c.width = d.width;
		c.height = d.height;
		c.refreshRate = d.refreshRate;
		c.monitor = d.monitor;
		c.vsync = d.vsync;
		c.fpsLimit = d.fpsLimit;
		c.renderScale = d.renderScale;
		return c;
	}

	@Override
	public void tick(float dt) {
		if (revertTimer > 0) {
			revertTimer -= dt;
			if (revertTimer <= 0) revertDisplay();
		}
	}

	// ---------------------------------------------------------------- graphics

	private void graphics(Widget list) {
		GameSettings.Graphics g = s().graphics;
		section(list, "settings.graphics");
		list.add(new RadioGroup<>(t("settings.preset"), List.of(GraphicsPreset.values()), p -> ui.tr("preset." + p.name().toLowerCase(Locale.ROOT)),
				() -> GraphicsPreset.parse(g.preset), p -> {
					p.applyTo(g);
					engine.applyGraphicsSettings();
					invalidate();
				}));
		quality(list, "settings.texture_quality", () -> g.textureQuality, v -> g.textureQuality = v);
		quality(list, "settings.shadow_quality", () -> g.shadowQuality, v -> g.shadowQuality = v);
		quality(list, "settings.reflection_quality", () -> g.reflectionQuality, v -> g.reflectionQuality = v);
		quality(list, "settings.lighting_quality", () -> g.lightingQuality, v -> g.lightingQuality = v);
		quality(list, "settings.water_quality", () -> g.waterQuality, v -> g.waterQuality = v);
		quality(list, "settings.fog_quality", () -> g.fogQuality, v -> g.fogQuality = v);
		quality(list, "settings.vegetation_quality", () -> g.vegetationQuality, v -> g.vegetationQuality = v);
		quality(list, "settings.particle_quality", () -> g.particleQuality, v -> g.particleQuality = v);
		quality(list, "settings.view_distance", () -> g.viewDistance, v -> g.viewDistance = v);
		section(list, "settings.effects");
		list.add(new Dropdown<>(t("settings.antialiasing"), () -> List.of("OFF", "FXAA"), m -> ui.tr("aa." + m.toLowerCase(Locale.ROOT)), () -> g.antiAliasing, m -> {
			g.antiAliasing = m;
			custom();
		}));
		list.add(new Slider(t("settings.anisotropy"), 1, 16, 1, () -> g.anisotropy, v -> {
			g.anisotropy = v;
			custom();
		}).format(v -> Math.round(v) + "×"));
		effect(list, "settings.ssao", () -> g.ssao, v -> g.ssao = v);
		effect(list, "settings.ssr", () -> g.ssr, v -> g.ssr = v);
		effect(list, "settings.contact_shadows", () -> g.contactShadows, v -> g.contactShadows = v);
		effect(list, "settings.bloom", () -> g.bloom, v -> g.bloom = v);
		effect(list, "settings.volumetric_light", () -> g.volumetricLight, v -> g.volumetricLight = v);
		effect(list, "settings.auto_exposure", () -> g.autoExposure, v -> g.autoExposure = v);
		effect(list, "settings.dof", () -> g.depthOfField, v -> g.depthOfField = v);
		effect(list, "settings.motion_blur", () -> g.motionBlur, v -> g.motionBlur = v);
		effect(list, "settings.lens_flare", () -> g.lensFlare, v -> g.lensFlare = v);
		effect(list, "settings.film_grain", () -> g.filmGrain, v -> g.filmGrain = v);
		effect(list, "settings.chromatic", () -> g.chromaticAberration, v -> g.chromaticAberration = v);
		effect(list, "settings.vignette", () -> g.vignette, v -> g.vignette = v);
		list.add(new Slider(t("settings.exposure"), -3, 3, 0.1f, () -> g.exposureBias, v -> {
			g.exposureBias = v;
			custom();
		}).format(v -> String.format(Locale.ROOT, "%+.1f EV", v)));
		if (engine.caps() != null) {
			Label info = new Label(ui.tr("settings.gpu", engine.caps().renderer, engine.caps().version));
			info.color = ui.theme().textMuted;
			info.padL = 12;
			list.add(info);
		}
	}

	private void quality(Widget list, String key, Supplier<Integer> get, Consumer<Integer> set) {
		list.add(new RadioGroup<>(t(key), List.of(0, 1, 2, 3), q -> ui.tr("quality." + q), get, v -> {
			set.accept(v);
			custom();
		}));
	}

	private void effect(Widget list, String key, Supplier<Boolean> get, Consumer<Boolean> set) {
		list.add(new Toggle(t(key), get, v -> {
			set.accept(v);
			custom();
		}));
	}

	private void custom() {
		s().graphics.preset = GraphicsPreset.CUSTOM.name();
		engine.applyGraphicsSettings();
	}

	// ---------------------------------------------------------------- audio

	private void audio(Widget list) {
		GameSettings.Audio a = s().audio;
		section(list, "settings.audio");
		list.add(new Slider(t("settings.master"), 0, 1, 0.01f, () -> a.master, v -> a.master = v));
		list.add(new Slider(t("settings.music"), 0, 1, 0.01f, () -> a.music, v -> a.music = v));
		list.add(new Slider(t("settings.ambient"), 0, 1, 0.01f, () -> a.ambient, v -> a.ambient = v));
		list.add(new Slider(t("settings.effects_volume"), 0, 1, 0.01f, () -> a.effects, v -> a.effects = v));
		list.add(new Slider(t("settings.voice"), 0, 1, 0.01f, () -> a.voice, v -> a.voice = v));
		list.add(new Slider(t("settings.ui_volume"), 0, 1, 0.01f, () -> a.ui, v -> a.ui = v));
		list.add(new Toggle(t("settings.voice_playback"), () -> s().ui.voicePlayback, v -> s().ui.voicePlayback = v));
	}

	// ---------------------------------------------------------------- controls

	private void controls(Widget list) {
		GameSettings.Controls c = s().controls;
		section(list, "settings.mouse");
		list.add(new Slider(t("settings.sensitivity"), 0.05f, 5f, 0.05f, () -> c.mouseSensitivity, v -> c.mouseSensitivity = v).format(v -> String.format(Locale.ROOT, "%.2f", v)));
		list.add(new Toggle(t("settings.invert_y"), () -> c.invertY, v -> c.invertY = v));
		list.add(new Toggle(t("settings.raw_input"), () -> c.rawInput, v -> c.rawInput = v));
		list.add(new Slider(t("settings.fov"), 60, 110, 1, () -> c.fov, v -> c.fov = v).format(v -> Math.round(v) + "°"));
		section(list, "settings.keys");
		for (Keybinds.Action a : Keybinds.Action.values()) list.add(new KeyRow(a));
	}

	private final class KeyRow extends Widget {
		private final Keybinds.Action action;

		KeyRow(Keybinds.Action action) {
			this.action = action;
			prefH = 44;
			focusable = true;
		}

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			if (rebinding == action && button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
				bind(Keybinds.MOUSE_BASE + button);
				return true;
			}
			return true;
		}

		@Override
		public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
			if (rebinding == null && contains(mx, my)) activate(ctx);
			else if (rebinding == action && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && contains(mx, my) && armed) bind(Keybinds.MOUSE_BASE + button);
			armed = rebinding == action;
			return true;
		}

		private boolean armed;

		@Override
		public void activate(UiContext ctx) {
			rebinding = action;
			armed = false;
		}

		@Override
		public boolean onKey(UiContext ctx, int key, int scancode, int act, int mods) {
			if (rebinding != action || act != GLFW.GLFW_PRESS) return false;
			if (key == GLFW.GLFW_KEY_ESCAPE && action != Keybinds.Action.PAUSE) {
				rebinding = null;
				return true;
			}
			bind(key);
			return true;
		}

		private void bind(int code) {
			s().controls.keys.put(action.name(), code);
			engine.input().setBindings(s().controls.keys);
			rebinding = null;
		}

		@Override
		protected void renderSelf(UiContext ctx, UiRenderer r) {
			Theme th = ctx.theme();
			if (hoverAnim.get() > 0.01f) r.roundRect(x, y, w, h, 6, Theme.withAlpha(0xFFFFFFFF, 0.04f * hoverAnim.get()));
			r.text(ui.tr(action.langKey()), x + 12, y + (h - r.lineHeight(15)) / 2, FontWeight.MEDIUM, 15, th.textPrimary);
			boolean waiting = rebinding == action;
			int code = s().controls.keys.getOrDefault(action.name(), action.defaultKey);
			String label = waiting ? ui.tr("settings.press_key") : Keybinds.keyName(code);
			float bw = Math.max(110, r.measure(label, FontWeight.BOLD, 14) + 24);
			r.roundRect(x + w - bw - 12, y + 6, bw, h - 12, 6, waiting ? Theme.withAlpha(th.accent, 0.85f) : 0xFF222A27);
			r.text(label, x + w - bw / 2 - 12, y + (h - r.lineHeight(14)) / 2, FontWeight.BOLD, 14, waiting ? th.accentText : th.textPrimary, UiRenderer.Align.CENTER);
			boolean conflict = !waiting && s().controls.keys.entrySet().stream().anyMatch(e -> !e.getKey().equals(action.name()) && e.getValue() == code);
			if (conflict) r.text(ui.tr("settings.conflict"), x + w - bw - 24, y + (h - r.lineHeight(12)) / 2, FontWeight.MEDIUM, 12, th.warning, UiRenderer.Align.RIGHT);
		}
	}

	// ---------------------------------------------------------------- interface

	private void interfaceTab(Widget list) {
		GameSettings.Interface u = s().ui;
		section(list, "settings.language");
		Lang lang = engine.lang();
		list.add(new Dropdown<>(t("settings.language"), lang::languages, Lang.Language::name,
				() -> lang.languages().stream().filter(l -> l.code().equals(u.language)).findFirst().orElse(lang.languages().get(0)), l -> {
					u.language = l.code();
					engine.applyUiSettings();
					invalidate();
				}));
		list.add(new Slider(t("settings.ui_scale"), 0.6f, 2f, 0.05f, () -> u.uiScale, v -> u.uiScale = v).format(v -> Math.round(v * 100) + "%"));
		section(list, "settings.hud");
		list.add(new Toggle(t("settings.hud_visible"), () -> u.hudVisible, v -> u.hudVisible = v));
		list.add(new Slider(t("settings.hud_scale"), 0.5f, 2f, 0.05f, () -> u.hudScale, v -> u.hudScale = v).format(v -> Math.round(v * 100) + "%"));
		list.add(new Slider(t("settings.hud_opacity"), 0.1f, 1f, 0.05f, () -> u.hudOpacity, v -> u.hudOpacity = v));
		list.add(new Toggle(t("settings.hud_companions"), () -> u.hudCompanions, v -> u.hudCompanions = v));
		list.add(new Toggle(t("settings.hud_objective"), () -> u.hudObjective, v -> u.hudObjective = v));
		list.add(new Toggle(t("settings.hud_compass"), () -> u.hudMinimap, v -> u.hudMinimap = v));
		list.add(new Toggle(t("settings.hud_clock"), () -> u.hudClock, v -> u.hudClock = v));
		section(list, "settings.subtitles");
		list.add(new Toggle(t("settings.subtitles"), () -> u.subtitles, v -> u.subtitles = v));
		list.add(new Slider(t("settings.subtitle_size"), 0.6f, 2f, 0.05f, () -> u.subtitleSize, v -> u.subtitleSize = v).format(v -> Math.round(v * 100) + "%"));
		list.add(new Toggle(t("settings.subtitle_background"), () -> u.subtitleBackground, v -> u.subtitleBackground = v));
		list.add(new Toggle(t("settings.skip_cinematics"), () -> u.skipCinematicsAllowed, v -> u.skipCinematicsAllowed = v));
		section(list, "settings.chat");
		list.add(new Slider(t("settings.chat_opacity"), 0.2f, 1f, 0.05f, () -> u.chatOpacity, v -> u.chatOpacity = v));
		list.add(new Toggle(t("settings.chat_timestamps"), () -> u.chatTimestamps, v -> u.chatTimestamps = v));
		list.add(new Slider(t("settings.chat_history"), 50, 1000, 50, () -> (float) u.chatHistory, v -> u.chatHistory = Math.round(v)).format(v -> String.valueOf(Math.round(v))));
	}

	// ---------------------------------------------------------------- accessibility

	private void accessibility(Widget list) {
		GameSettings.Accessibility a = s().accessibility;
		section(list, "settings.accessibility");
		list.add(new Dropdown<>(t("settings.colorblind"), () -> List.of("NONE", "PROTANOPIA", "DEUTERANOPIA", "TRITANOPIA"), m -> ui.tr("colorblind." + m.toLowerCase(Locale.ROOT)),
				() -> a.colorBlindMode, m -> {
					a.colorBlindMode = m;
					engine.applyUiSettings();
					engine.applyGraphicsSettings();
				}));
		list.add(new Toggle(t("settings.reduce_effects"), () -> a.reduceScreenEffects, v -> {
			a.reduceScreenEffects = v;
			engine.applyUiSettings();
			engine.applyGraphicsSettings();
		}));
		list.add(new Slider(t("settings.camera_shake"), 0, 1, 0.05f, () -> a.cameraShake, v -> a.cameraShake = v));
		list.add(new Toggle(t("settings.high_contrast"), () -> a.highContrastUi, v -> {
			a.highContrastUi = v;
			engine.applyUiSettings();
		}));
	}

	// ---------------------------------------------------------------- gameplay

	private void gameplay(Widget list) {
		GameSettings.Gameplay g = s().gameplay;
		section(list, "settings.gameplay");
		list.add(new RadioGroup<>(t("settings.difficulty"), List.of("STORY", "NORMAL", "HARD"), d -> ui.tr("difficulty." + d.toLowerCase(Locale.ROOT)), () -> g.difficulty, d -> g.difficulty = d));
		list.add(new Slider(t("settings.autosave"), 0, 30, 1, () -> (float) g.autosaveMinutes, v -> g.autosaveMinutes = Math.round(v))
				.format(v -> v < 1 ? ui.tr("settings.off") : Math.round(v) + ui.tr("settings.minutes")));
		list.add(new Toggle(t("settings.banter"), () -> g.companionBanter, v -> g.companionBanter = v));
	}

	// ---------------------------------------------------------------- developer

	private void developer(Widget list) {
		GameSettings.Developer d = s().developer;
		section(list, "settings.developer");
		list.add(new Toggle(t("settings.dev_enabled"), () -> d.enabled, v -> d.enabled = v));
		list.add(new Toggle(t("settings.safe_mode"), () -> d.safeMode, v -> {
			d.safeMode = v;
			engine.applyGraphicsSettings();
		}));
		list.add(new Toggle(t("settings.wireframe"), () -> d.wireframe, v -> {
			d.wireframe = v;
			engine.applyGraphicsSettings();
		}));
		list.add(new Toggle(t("settings.show_colliders"), () -> d.showColliders, v -> d.showColliders = v));
		list.add(new Toggle(t("settings.show_navigation"), () -> d.showNavigation, v -> d.showNavigation = v));
		list.add(new Slider(t("settings.ai_budget"), 500, 20000, 250, () -> (float) d.aiBudgetMicros, v -> d.aiBudgetMicros = Math.round(v)).format(v -> Math.round(v) + " µs"));
		TextField dir = new TextField(260, false).placeholder(ui.tr("settings.asset_dir"));
		dir.setText(d.assetOverrideDir);
		dir.onChange(v -> d.assetOverrideDir = v);
		dir.margin(4);
		list.add(dir);
		Widget row = new Widget().layout(FlexLayout.row(10));
		row.prefH = 44;
		Label result = new Label("");
		row.add(new Button(ui.tr("settings.reload_shaders"), () -> result.setText(ui.tr("settings.reload_result", engine.shaders().reloadAll()))));
		row.add(new Button(ui.tr("settings.debug_overlay"), () -> engine.debugOverlay().toggle()));
		list.add(row);
		list.add(result);
	}

	private void confirmReset() {
		Modal m = new Modal(ui.tr("settings.reset"));
		m.text(ui, ui.tr("settings.reset_body"));
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("common.ok"), Button.Style.DANGER, () -> {
			engine.settingsStore().resetToDefaults();
			engine.applyDisplaySettings();
			engine.applyUiSettings();
			engine.applyGraphicsSettings();
			m.close(ui);
			invalidate();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	@Override
	public void renderExtra(UiRenderer r) {
		super.renderExtra(r);
		if (revertTimer > 0) r.text(ui.tr("settings.revert_in", (int) Math.ceil(revertTimer)), r.width() / 2, r.height() - 40, FontWeight.SEMI_BOLD, 15, ui.theme().warning, UiRenderer.Align.CENTER);
	}
}
