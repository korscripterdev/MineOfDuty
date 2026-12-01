package team.korscripterdev.mineofduty.mixin;

import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the GL bridge invalidate vanilla's "currently bound program" cache after the engine used its own programs. */
@Mixin(ShaderInstance.class)
public interface ShaderInstanceAccessor {
	@Accessor("lastProgramId")
	static void mineofduty$setLastProgramId(int id) {
		throw new AssertionError();
	}

	@Accessor("lastAppliedShader")
	static void mineofduty$setLastAppliedShader(ShaderInstance shader) {
		throw new AssertionError();
	}
}
