package team.korscripterdev.mineofduty.ui.widget;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.ArrayList;
import java.util.List;

/** Right-click menu shown in the overlay layer at the cursor. */
public class ContextMenu extends Widget {
	private record Item(String label, Runnable action, boolean enabled) {
	}

	private final List<Item> items = new ArrayList<>();
	private int keyIndex;
	private static final float ITEM_H = 34;

	public ContextMenu item(String label, Runnable action) {
		items.add(new Item(label, action, true));
		return this;
	}

	public ContextMenu item(String label, Runnable action, boolean enabled) {
		items.add(new Item(label, action, enabled));
		return this;
	}

	public void open(UiContext ctx, float mx, float my) {
		UiRenderer r = ctx.renderer();
		float mw = 180;
		for (Item i : items) mw = Math.max(mw, r.measure(i.label, FontWeight.MEDIUM, 14) + 40);
		float mh = items.size() * ITEM_H + 8;
		float px = Math.min(mx, r.width() - mw - 6), py = Math.min(my, r.height() - mh - 6);
		setBounds(px, py, mw, mh);
		focusable = true;
		ctx.openOverlay(this);
		ctx.setFocus(this);
	}

	@Override
	public void doLayout(UiContext ctx) {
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
		int i = (int) ((my - y - 4) / ITEM_H);
		ctx.closeOverlay(this);
		if (i >= 0 && i < items.size() && items.get(i).enabled) {
			ctx.playClick();
			items.get(i).action.run();
		}
		return true;
	}

	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_RELEASE) return false;
		switch (key) {
			case GLFW.GLFW_KEY_UP -> keyIndex = Math.floorMod(keyIndex - 1, items.size());
			case GLFW.GLFW_KEY_DOWN -> keyIndex = Math.floorMod(keyIndex + 1, items.size());
			case GLFW.GLFW_KEY_ENTER -> {
				ctx.closeOverlay(this);
				if (items.get(keyIndex).enabled) items.get(keyIndex).action.run();
			}
			case GLFW.GLFW_KEY_ESCAPE -> ctx.closeOverlay(this);
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		r.shadow(x, y + 6, w, h, 10, 18, 0x88000000);
		r.roundRect(x, y, w, h, 10, 0xFA1C2421);
		r.border(x, y, w, h, 10, 1, t.panelBorder);
		for (int i = 0; i < items.size(); i++) {
			float iy = y + 4 + i * ITEM_H;
			boolean hov = ctx.mouseX() >= x && ctx.mouseX() < x + w && ctx.mouseY() >= iy && ctx.mouseY() < iy + ITEM_H;
			if ((hov || (ctx.keyboardNavigation() && keyIndex == i)) && items.get(i).enabled) r.roundRect(x + 4, iy, w - 8, ITEM_H, 6, 0x22FFFFFF);
			r.text(items.get(i).label, x + 16, iy + (ITEM_H - r.lineHeight(14)) / 2, FontWeight.MEDIUM, 14, items.get(i).enabled ? t.textPrimary : t.textMuted);
		}
	}
}
