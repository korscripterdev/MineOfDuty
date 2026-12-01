package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Anim;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Horizontal tab strip with an animated underline. Q/E or Ctrl+Tab style switching is done by screens. */
public class TabBar extends Widget {
	private final List<Supplier<String>> tabs;
	private int selected;
	private final IntConsumer onSelect;
	private final Anim indicatorX = new Anim(0, 18);
	private final Anim indicatorW = new Anim(0, 18);
	private float[] tabX = new float[0], tabW = new float[0];

	public TabBar(List<Supplier<String>> tabs, IntConsumer onSelect) {
		this.tabs = tabs;
		this.onSelect = onSelect;
		this.focusable = true;
		this.prefH = 48;
	}

	public int selected() {
		return selected;
	}

	public void select(int i) {
		if (i < 0 || i >= tabs.size()) return;
		selected = i;
		onSelect.accept(i);
	}

	@Override
	protected boolean acceptsPointer() {
		return true;
	}

	@Override
	public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
		return true;
	}

	@Override
	public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
		for (int i = 0; i < tabX.length; i++) {
			if (mx >= tabX[i] && mx < tabX[i] + tabW[i]) {
				if (i != selected) ctx.playClick();
				select(i);
				return true;
			}
		}
		return true;
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_RELEASE) return false;
		if (key == GLFW.GLFW_KEY_LEFT) {
			select(Math.floorMod(selected - 1, tabs.size()));
			return true;
		}
		if (key == GLFW.GLFW_KEY_RIGHT) {
			select(Math.floorMod(selected + 1, tabs.size()));
			return true;
		}
		return false;
	}

	@Override
	public void update(UiContext ctx, float dt) {
		super.update(ctx, dt);
		UiRenderer r = ctx.renderer();
		if (tabX.length != tabs.size()) {
			tabX = new float[tabs.size()];
			tabW = new float[tabs.size()];
		}
		float cx = x + 8;
		for (int i = 0; i < tabs.size(); i++) {
			float tw = r.measure(tabs.get(i).get(), FontWeight.SEMI_BOLD, 16) + 32;
			tabX[i] = cx;
			tabW[i] = tw;
			cx += tw + 4;
		}
		if (selected < tabX.length) {
			boolean first = indicatorW.get() == 0;
			indicatorX.target(tabX[selected] + 12);
			indicatorW.target(tabW[selected] - 24);
			if (first) {
				indicatorX.set(indicatorX.target());
				indicatorW.set(indicatorW.target());
			}
		}
		indicatorX.update(dt, ctx.reduceMotion());
		indicatorW.update(dt, ctx.reduceMotion());
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		r.rect(x, y + h - 1, w, 1, 0x1FFFFFFF);
		for (int i = 0; i < tabs.size() && i < tabX.length; i++) {
			boolean hov = ctx.mouseX() >= tabX[i] && ctx.mouseX() < tabX[i] + tabW[i] && ctx.mouseY() >= y && ctx.mouseY() < y + h && hovered;
			int c = i == selected ? t.textPrimary : (hov ? t.textSecondary : t.textMuted);
			r.text(tabs.get(i).get(), tabX[i] + tabW[i] / 2, y + (h - r.lineHeight(16)) / 2, FontWeight.SEMI_BOLD, 16, c, UiRenderer.Align.CENTER);
		}
		r.roundRect(indicatorX.get(), y + h - 3, indicatorW.get(), 3, 1.5f, t.accent);
	}
}
