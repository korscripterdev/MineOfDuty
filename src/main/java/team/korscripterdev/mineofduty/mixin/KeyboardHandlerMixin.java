package team.korscripterdev.mineofduty.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.korscripterdev.mineofduty.MineOfDuty;

/** Routes keyboard input to the game's input system; vanilla key handling (F3, F11, chat, screenshots) never runs. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
	private void mineofduty$key(long window, int key, int scancode, int action, int mods, CallbackInfo ci) {
		if (!MineOfDuty.active()) return;
		MineOfDuty.input().onKey(key, scancode, action, mods);
		ci.cancel();
	}

	@Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
	private void mineofduty$char(long window, int codepoint, int mods, CallbackInfo ci) {
		if (!MineOfDuty.active()) return;
		MineOfDuty.input().onChar(codepoint, mods);
		ci.cancel();
	}
}
