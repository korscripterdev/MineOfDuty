package team.korscripterdev.mineofduty.ui.widget;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

/** Card container: blurred-glass, solid or invisible background, optional header title. */
public class Panel extends Widget {
	public enum Look { GLASS, SOLID, NONE, OUTLINE }

	public Look look = Look.GLASS;
	public String title;
	public float radius = -1;

	public Panel() {
	}

	public Panel(Look look) {
		this.look = look;
	}

	public Panel title(String t) {
		title = t;
		padT = Math.max(padT, 52);
		return this;
	}

	@Override
	protected boolean acceptsPointer() {
		return look != Look.NONE;
	}

	@Override
	protected void renderSelf(UiContext ctx, UiRenderer r) {
		Theme t = ctx.theme();
		float rad = radius >= 0 ? radius : t.radiusLarge;
		switch (look) {
			case GLASS -> {
				r.shadow(x, y + 8, w, h, rad, 28, 0x55000000);
				r.blurPanel(x, y, w, h, rad, 0xA0121816);
				r.border(x, y, w, h, rad, 1, t.panelBorder);
			}
			case SOLID -> {
				r.shadow(x, y + 6, w, h, rad, 22, 0x66000000);
				r.roundRect(x, y, w, h, rad, t.panelSolid);
				r.border(x, y, w, h, rad, 1, t.panelBorder);
			}
			case OUTLINE -> r.border(x, y, w, h, rad, 1, t.panelBorder);
			default -> {
			}
		}
		if (title != null) {
			r.text(title, x + 22, y + 16, FontWeight.BOLD, t.fontLarge, t.textPrimary);
			r.rect(x + 22, y + 48, w - 44, 1, 0x1AFFFFFF);
		}
	}
}
