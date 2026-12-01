package team.korscripterdev.mineofduty.integration;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import team.korscripterdev.mineofduty.mixin.ShaderInstanceAccessor;

/**
 * Keeps Minecraft's cached OpenGL state consistent with what the game's renderer does. Vanilla's
 * {@link GlStateManager} skips GL calls when it believes a state is already set, so the engine routes
 * cached state (blend, depth, cull, texture units, program) through it and resets the remaining
 * vanilla caches once per frame.
 */
public final class GlBridge {
	private int hostFramebuffer;

	/** Called before the engine renders. Remembers which framebuffer vanilla expects the frame in. */
	public void beginFrame() {
		hostFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
	}

	public int hostFramebuffer() {
		return hostFramebuffer;
	}

	/** Restores a state vanilla code can continue from (its blit to the window happens right after). */
	public void endFrame(int fbWidth, int fbHeight) {
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, hostFramebuffer);
		GlStateManager._viewport(0, 0, fbWidth, fbHeight);
		GlStateManager._glBindVertexArray(0);
		GlStateManager._glBindBuffer(GL30.GL_ARRAY_BUFFER, 0);
		GlStateManager._glUseProgram(0);
		ShaderInstanceAccessor.mineofduty$setLastProgramId(-1);
		ShaderInstanceAccessor.mineofduty$setLastAppliedShader(null);
		BufferUploader.invalidate();
		for (int unit = GlStateManager.TEXTURE_COUNT - 1; unit >= 0; unit--) {
			GlStateManager._activeTexture(GL30.GL_TEXTURE0 + unit);
			GlStateManager._bindTexture(0);
		}
		GlStateManager._disableScissorTest();
		GlStateManager._disableBlend();
		GlStateManager._depthMask(true);
		GlStateManager._enableDepthTest();
		GlStateManager._enableCull();
		GlStateManager._colorMask(true, true, true, true);
	}
}
