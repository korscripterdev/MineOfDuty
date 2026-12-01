package team.korscripterdev.mineofduty.ui.core;

/** Positions a container's children inside its content box. */
public interface Layout {
	void apply(Widget container, UiContext ctx);

	float measureWidth(Widget container, UiContext ctx);

	float measureHeight(Widget container, UiContext ctx, float width);
}
