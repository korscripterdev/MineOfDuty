package team.korscripterdev.mineofduty.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.korscripterdev.mineofduty.MineOfDuty;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
	private void mineofduty$press(long window, int button, int action, int mods, CallbackInfo ci) {
		if (!MineOfDuty.active()) return;
		MineOfDuty.input().onMouseButton(button, action, mods);
		ci.cancel();
	}

	@Inject(method = "onMove", at = @At("HEAD"), cancellable = true)
	private void mineofduty$move(long window, double x, double y, CallbackInfo ci) {
		if (!MineOfDuty.active()) return;
		MineOfDuty.input().onCursorPos(x, y);
		ci.cancel();
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void mineofduty$scroll(long window, double dx, double dy, CallbackInfo ci) {
		if (!MineOfDuty.active()) return;
		MineOfDuty.input().onScroll(dx, dy);
		ci.cancel();
	}
}
