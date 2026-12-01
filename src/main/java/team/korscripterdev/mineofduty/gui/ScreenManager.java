package team.korscripterdev.mineofduty.gui;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.ui.core.Anim;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.ArrayList;
import java.util.List;

/** Stack of screens with fade transitions and input routing to the top screen. */
public final class ScreenManager {
	private final GameEngine engine;
	private final List<Screen> stack = new ArrayList<>();
	private final Anim fade = new Anim(1, 9);
	private Runnable pendingSwap;

	public ScreenManager(GameEngine engine) {
		this.engine = engine;
	}

	public Screen top() {
		return stack.isEmpty() ? null : stack.get(stack.size() - 1);
	}

	public List<Screen> stack() {
		return stack;
	}

	public boolean contains(Class<? extends Screen> type) {
		for (Screen s : stack) if (type.isInstance(s)) return true;
		return false;
	}

	public void push(Screen s) {
		s.attach(engine);
		engine.ui().resetForScreen();
		engine.input().releaseAll();
		stack.add(s);
		s.onOpen();
		s.invalidate();
	}

	public void pop() {
		if (stack.isEmpty()) return;
		Screen s = stack.remove(stack.size() - 1);
		s.onClose();
		engine.ui().resetForScreen();
		engine.input().releaseAll();
		Screen t = top();
		if (t != null) t.onResume();
	}

	/** Removes screens until {@code s} is on top (inclusive pop of everything above). */
	public void popUntil(Screen s) {
		while (!stack.isEmpty() && top() != s) pop();
	}

	/** Replaces the whole stack with one screen behind a short fade. */
	public void replaceAll(Screen s, boolean animate) {
		Runnable swap = () -> {
			while (!stack.isEmpty()) pop();
			push(s);
		};
		if (animate && !engine.ui().reduceMotion()) {
			pendingSwap = swap;
			fade.target(0);
		} else {
			swap.run();
		}
	}

	public void update(float dt) {
		fade.update(dt, engine.ui().reduceMotion());
		if (pendingSwap != null && fade.get() < 0.02f) {
			Runnable r = pendingSwap;
			pendingSwap = null;
			r.run();
			fade.target(1);
		}
		Screen t = top();
		if (t != null) t.tick(dt);
	}

	public boolean handle(InputSystem.Event e, float lx, float ly) {
		Screen t = top();
		if (t == null || pendingSwap != null) return true;
		UiContext ctx = engine.ui();
		if (ctx.handle(t, e, lx, ly)) return true;
		if (e.type() == InputSystem.Type.KEY && e.action() == GLFW.GLFW_PRESS && e.key() == GLFW.GLFW_KEY_ESCAPE) {
			if (ctx.hasOverlay()) {
				ctx.closeAllOverlays();
				return true;
			}
			ctx.playBack();
			return t.onBack();
		}
		return t.onUnhandledEvent(e);
	}

	public void layoutAndRender(UiRenderer r, float dt, boolean pointerActive) {
		Screen t = top();
		if (t == null) return;
		int first = stack.size() - 1;
		while (first > 0 && stack.get(first).isOverlay()) first--;
		UiContext ctx = engine.ui();
		for (int i = first; i < stack.size(); i++) {
			Screen s = stack.get(i);
			s.ensureBuilt(r.width(), r.height());
			s.setBounds(0, 0, r.width(), r.height());
			s.doLayout(ctx);
		}
		ctx.update(t, dt, ctx.mouseX(), ctx.mouseY(), pointerActive);
		r.pushAlpha(fade.get());
		for (int i = first; i < stack.size(); i++) {
			Screen s = stack.get(i);
			s.renderBackdrop(r);
			s.render(ctx, r);
			s.renderExtra(r);
		}
		ctx.renderOverlays(r);
		r.popAlpha();
		if (fade.get() < 0.999f) r.rect(0, 0, r.width(), r.height(), ((int) ((1 - fade.get()) * 255) << 24));
	}

	public float fade() {
		return fade.get();
	}
}
