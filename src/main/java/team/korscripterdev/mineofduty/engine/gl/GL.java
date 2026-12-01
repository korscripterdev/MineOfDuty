package team.korscripterdev.mineofduty.engine.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

/**
 * State-change entry points for the engine. Anything Minecraft caches in {@link GlStateManager} must go
 * through these helpers, otherwise vanilla code that runs after the engine would skip required GL calls.
 * Texture units are limited to {@link #MAX_UNITS} because the vanilla cache only tracks that many.
 */
public final class GL {
	public static final int MAX_UNITS = GlStateManager.TEXTURE_COUNT;

	private GL() {
	}

	public static void bindTexture(int unit, int target, int id) {
		if (unit < 0 || unit >= MAX_UNITS) throw new IllegalArgumentException("texture unit out of range: " + unit);
		GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
		if (target == GL11.GL_TEXTURE_2D) {
			GlStateManager._bindTexture(id);
		} else {
			GL11.glBindTexture(target, id);
		}
	}

	public static void unbindTexture(int unit, int target) {
		bindTexture(unit, target, 0);
	}

	public static void useProgram(int id) {
		GlStateManager._glUseProgram(id);
	}

	public static void bindFramebuffer(int id) {
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, id);
	}

	public static void viewport(int x, int y, int w, int h) {
		GlStateManager._viewport(x, y, w, h);
	}

	public static void blend(boolean on) {
		if (on) GlStateManager._enableBlend();
		else GlStateManager._disableBlend();
	}

	/** Premultiplied-alpha friendly standard blending. */
	public static void blendAlpha() {
		GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	public static void blendAdditive() {
		GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
	}

	public static void blendPremultiplied() {
		GlStateManager._blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	public static void depthTest(boolean on) {
		if (on) GlStateManager._enableDepthTest();
		else GlStateManager._disableDepthTest();
	}

	public static void depthMask(boolean write) {
		GlStateManager._depthMask(write);
	}

	public static void depthFunc(int func) {
		GlStateManager._depthFunc(func);
	}

	public static void cull(boolean on) {
		if (on) GlStateManager._enableCull();
		else GlStateManager._disableCull();
	}

	public static void colorMask(boolean r, boolean g, boolean b, boolean a) {
		GlStateManager._colorMask(r, g, b, a);
	}

	public static void scissor(boolean on) {
		if (on) GlStateManager._enableScissorTest();
		else GlStateManager._disableScissorTest();
	}

	public static void scissorBox(int x, int y, int w, int h) {
		GlStateManager._scissorBox(x, y, Math.max(0, w), Math.max(0, h));
	}

	public static void polygonOffset(boolean on, float factor, float units) {
		if (on) {
			GlStateManager._enablePolygonOffset();
			GlStateManager._polygonOffset(factor, units);
		} else {
			GlStateManager._disablePolygonOffset();
		}
	}

	public static void wireframe(boolean on) {
		GlStateManager._polygonMode(GL11.GL_FRONT_AND_BACK, on ? GL11.GL_LINE : GL11.GL_FILL);
	}

	public static void clearColor(float r, float g, float b, float a) {
		GlStateManager._clearColor(r, g, b, a);
	}

	public static void clear(boolean color, boolean depth) {
		int mask = (color ? GL11.GL_COLOR_BUFFER_BIT : 0) | (depth ? GL11.GL_DEPTH_BUFFER_BIT : 0);
		if (depth) GlStateManager._depthMask(true);
		GlStateManager._clear(mask, false);
	}

	/** Standard opaque 3D state. */
	public static void opaque3d() {
		blend(false);
		depthTest(true);
		depthMask(true);
		depthFunc(GL11.GL_LEQUAL);
		cull(true);
		colorMask(true, true, true, true);
	}

	/** State for full-screen passes. */
	public static void fullscreen() {
		blend(false);
		depthTest(false);
		depthMask(false);
		cull(false);
		colorMask(true, true, true, true);
	}

	public static void checkError(String where) {
		int err = GL11.glGetError();
		if (err != GL11.GL_NO_ERROR) throw new GlException("OpenGL error 0x" + Integer.toHexString(err) + " at " + where);
	}

	public static final class GlException extends RuntimeException {
		public GlException(String msg) {
			super(msg);
		}
	}
}
