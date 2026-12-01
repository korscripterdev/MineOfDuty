package team.korscripterdev.mineofduty.mixin;

import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.korscripterdev.mineofduty.MineOfDuty;

/** The game has its own music director; vanilla menu music must never start. */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mineofduty$tick(CallbackInfo ci) {
		if (MineOfDuty.active()) ci.cancel();
	}
}
