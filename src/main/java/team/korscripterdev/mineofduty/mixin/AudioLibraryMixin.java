package team.korscripterdev.mineofduty.mixin;

import com.mojang.blaze3d.audio.Library;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.korscripterdev.mineofduty.MineOfDuty;

/**
 * The game shares Minecraft's OpenAL device and context. Vanilla recreates them when the default output
 * device changes, so the audio engine is told to drop and rebuild its sources and buffers around that.
 */
@Mixin(Library.class)
public abstract class AudioLibraryMixin {
	@Inject(method = "init", at = @At("TAIL"))
	private void mineofduty$contextCreated(String deviceName, boolean hrtf, CallbackInfo ci) {
		MineOfDuty.audioContextCreated();
	}

	@Inject(method = "cleanup", at = @At("HEAD"))
	private void mineofduty$contextLost(CallbackInfo ci) {
		MineOfDuty.audioContextLost();
	}
}
