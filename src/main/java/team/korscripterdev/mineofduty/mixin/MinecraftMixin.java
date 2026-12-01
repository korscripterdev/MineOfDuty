package team.korscripterdev.mineofduty.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import team.korscripterdev.mineofduty.MineOfDuty;
import team.korscripterdev.mineofduty.integration.HostScreen;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	/** Every vanilla screen request (title screen, accessibility onboarding, ...) is replaced by the inert host screen. */
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen mineofduty$replaceScreen(Screen screen) {
		if (!MineOfDuty.active() || screen instanceof HostScreen) return screen;
		return MineOfDuty.hostScreen();
	}

	@Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
	private void mineofduty$title(CallbackInfoReturnable<String> cir) {
		if (MineOfDuty.active()) cir.setReturnValue(MineOfDuty.windowTitle());
	}

	/** Vanilla caps menus at 60 FPS when no world is loaded; the game applies its own limit. */
	@Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
	private void mineofduty$framerate(CallbackInfoReturnable<Integer> cir) {
		if (MineOfDuty.active()) cir.setReturnValue(MineOfDuty.framerateLimit());
	}

	@Inject(method = "destroy", at = @At("HEAD"))
	private void mineofduty$shutdown(CallbackInfo ci) {
		if (MineOfDuty.active()) MineOfDuty.shutdown();
	}
}
