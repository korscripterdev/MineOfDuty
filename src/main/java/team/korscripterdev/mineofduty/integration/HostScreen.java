package team.korscripterdev.mineofduty.integration;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Placeholder occupying Minecraft's screen slot. Vanilla opens its title screen whenever no world and
 * no screen are present; keeping this inert screen installed prevents any vanilla GUI from appearing.
 * It draws and handles nothing: all menus are rendered by the game's own UI framework.
 */
public final class HostScreen extends Screen {
	public HostScreen() {
		super(Component.empty());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public void renderBackground(GuiGraphics graphics) {
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
