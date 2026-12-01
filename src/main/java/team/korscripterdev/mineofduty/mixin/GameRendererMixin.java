package team.korscripterdev.mineofduty.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.korscripterdev.mineofduty.MineOfDuty;

/**
 * Replaces Minecraft's whole frame (world, HUD, screens) with the game's renderer. While vanilla is still
 * loading its resources the original overlay keeps ticking (it drives the reload callbacks) and the game's
 * own loading screen is painted over it.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "render(FJZ)V", at = @At("HEAD"), cancellable = true)
	private void mineofduty$render(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
		if (!MineOfDuty.active()) return;
		if (Minecraft.getInstance().getOverlay() != null) return;
		MineOfDuty.renderFrame(false);
		ci.cancel();
	}

	@Inject(method = "render(FJZ)V", at = @At("TAIL"))
	private void mineofduty$renderOverOverlay(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
		if (MineOfDuty.active() && Minecraft.getInstance().getOverlay() != null) MineOfDuty.renderFrame(true);
	}
}
