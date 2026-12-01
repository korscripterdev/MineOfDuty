package team.korscripterdev.mineofduty.ui.widget;

import team.korscripterdev.mineofduty.ui.core.Widget;

/** Empty flexible space for flex layouts. */
public final class Spacer extends Widget {
	public Spacer(float grow) {
		this.grow = grow;
		this.prefW = 0;
		this.prefH = 0;
	}

	public static Spacer fixed(float size) {
		Spacer s = new Spacer(0);
		s.prefW = size;
		s.prefH = size;
		return s;
	}
}
