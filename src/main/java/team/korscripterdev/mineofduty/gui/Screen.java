package team.korscripterdev.mineofduty.gui;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

/**
 * A full-screen UI state (menu, HUD, inventory, editor...). Screens are stacked by
 * {@link ScreenManager}; the top screen receives input. Widgets are (re)built in {@link #build} so a
 * language or UI-scale change can rebuild the tree without losing screen state.
 */
public abstract class Screen extends Widget {
	protected GameEngine engine;
	protected UiContext ui;
	private boolean built;
	private float builtW, builtH;
	private String builtLang;

	public void attach(GameEngine engine) {
		this.engine = engine;
		this.ui = engine.ui();
	}

	/** Creates the widget tree. Called on open and whenever the screen size or language changes. */
	protected abstract void build();

	public void onOpen() {
	}

	public void onClose() {
	}

	/** Called when a screen above this one was closed. */
	public void onResume() {
	}

	/** Per-frame logic before layout. */
	public void tick(float dt) {
	}

	/** Whether screens below should still be drawn (false for full-screen opaque menus). */
	public boolean isOverlay() {
		return false;
	}

	/** First-person gameplay hides the cursor and uses relative mouse motion. */
	public boolean capturesMouse() {
		return false;
	}

	/** Whether the game world simulation pauses while this screen is on top. */
	public boolean pausesGame() {
		return true;
	}

	/** Whether the 3D scene should be rendered behind this screen. */
	public boolean showsWorld() {
		return true;
	}

	/** Escape/back. Return false to ignore. */
	public boolean onBack() {
		engine.screens().pop();
		return true;
	}

	/** Raw events not consumed by widgets (gameplay controls). */
	public boolean onUnhandledEvent(InputSystem.Event e) {
		return false;
	}

	/** Drawn after widgets and before overlays (HUD elements that are not widgets). */
	public void renderExtra(UiRenderer r) {
	}

	/** Drawn before widgets. */
	public void renderBackdrop(UiRenderer r) {
	}

	public final void ensureBuilt(float width, float height) {
		String lang = engine.lang().code();
		if (!built || width != builtW || height != builtH || !lang.equals(builtLang)) {
			clearChildren();
			build();
			built = true;
			builtW = width;
			builtH = height;
			builtLang = lang;
		}
	}

	public void invalidate() {
		built = false;
	}

	@Override
	protected boolean acceptsPointer() {
		return false;
	}
}
