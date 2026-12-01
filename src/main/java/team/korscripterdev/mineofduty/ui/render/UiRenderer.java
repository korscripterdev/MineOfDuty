package team.korscripterdev.mineofduty.ui.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.Texture;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.font.FontSystem;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.font.Glyph;
import team.korscripterdev.mineofduty.font.TextLayout;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Batched 2D renderer for the game's UI. All public coordinates are logical UI units; they are scaled
 * to framebuffer pixels with the current UI scale (resolution and user UI-size setting). Shapes are drawn
 * as signed-distance rounded boxes so corners and borders stay crisp at every DPI.
 */
public final class UiRenderer {
	public enum Align { LEFT, CENTER, RIGHT }

	private static final int STRIDE = 52;
	private static final int MAX_QUADS = 16384;
	private static final int T_SHAPE = 0, T_GLYPH = 1, T_IMAGE = 2, T_BLUR = 3;

	private final FontSystem fonts;
	private ShaderLibrary.Handle shader;
	private int vao, vbo, ebo;
	private ByteBuffer data;
	private int quads;
	private int fbW, fbH;
	private float scale = 1f;
	private int blurTexture;
	private int imageTexture;
	private float saturation = 1f;
	private final Deque<float[]> clips = new ArrayDeque<>();
	private final Deque<Float> alphas = new ArrayDeque<>();
	private float alpha = 1f;
	private int drawCalls;

	public UiRenderer(FontSystem fonts) {
		this.fonts = fonts;
	}

	public void init(ShaderLibrary shaders) {
		shader = shaders.get("ui/ui.vert", "ui/ui.frag");
		data = MemoryUtil.memAlloc(MAX_QUADS * 4 * STRIDE);
		vao = GL30.glGenVertexArrays();
		GL30.glBindVertexArray(vao);
		vbo = GL15.glGenBuffers();
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) MAX_QUADS * 4 * STRIDE, GL15.GL_STREAM_DRAW);
		ebo = GL15.glGenBuffers();
		IntBuffer idx = MemoryUtil.memAllocInt(MAX_QUADS * 6);
		for (int q = 0; q < MAX_QUADS; q++) {
			int b = q * 4;
			idx.put(b).put(b + 1).put(b + 2).put(b).put(b + 2).put(b + 3);
		}
		idx.flip();
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo);
		GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, idx, GL15.GL_STATIC_DRAW);
		MemoryUtil.memFree(idx);
		GL20.glEnableVertexAttribArray(0);
		GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, STRIDE, 0);
		GL20.glEnableVertexAttribArray(2);
		GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, STRIDE, 8);
		GL20.glEnableVertexAttribArray(3);
		GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, true, STRIDE, 16);
		GL20.glEnableVertexAttribArray(8);
		GL20.glVertexAttribPointer(8, 4, GL11.GL_FLOAT, false, STRIDE, 20);
		GL20.glEnableVertexAttribArray(9);
		GL20.glVertexAttribPointer(9, 4, GL11.GL_FLOAT, false, STRIDE, 36);
		GL30.glBindVertexArray(0);
	}

	public void begin(int framebufferWidth, int framebufferHeight, float uiScale) {
		fbW = framebufferWidth;
		fbH = framebufferHeight;
		scale = uiScale;
		quads = 0;
		drawCalls = 0;
		data.clear();
		clips.clear();
		alphas.clear();
		alpha = 1f;
		GL.scissor(false);
	}

	public void end() {
		flush();
		GL.scissor(false);
	}

	public float scale() {
		return scale;
	}

	/** Logical width of the screen. */
	public float width() {
		return fbW / scale;
	}

	public float height() {
		return fbH / scale;
	}

	public int drawCalls() {
		return drawCalls;
	}

	public void setBlurTexture(int textureId, float saturation) {
		if (textureId != blurTexture) flush();
		this.blurTexture = textureId;
		this.saturation = saturation;
	}

	public FontSystem fonts() {
		return fonts;
	}

	// ---------------------------------------------------------------- alpha & clipping

	public void pushAlpha(float a) {
		alphas.push(alpha);
		alpha *= Math.max(0f, Math.min(1f, a));
	}

	public void popAlpha() {
		alpha = alphas.isEmpty() ? 1f : alphas.pop();
	}

	public void pushClip(float x, float y, float w, float h) {
		float[] r = {x, y, x + w, y + h};
		if (!clips.isEmpty()) {
			float[] p = clips.peek();
			r[0] = Math.max(r[0], p[0]);
			r[1] = Math.max(r[1], p[1]);
			r[2] = Math.min(r[2], p[2]);
			r[3] = Math.min(r[3], p[3]);
		}
		flush();
		clips.push(r);
		applyClip();
	}

	public void popClip() {
		flush();
		if (!clips.isEmpty()) clips.pop();
		applyClip();
	}

	private void applyClip() {
		if (clips.isEmpty()) {
			GL.scissor(false);
			return;
		}
		float[] r = clips.peek();
		int x0 = (int) Math.floor(r[0] * scale), y0 = (int) Math.floor(r[1] * scale);
		int x1 = (int) Math.ceil(r[2] * scale), y1 = (int) Math.ceil(r[3] * scale);
		GL.scissor(true);
		GL.scissorBox(x0, fbH - y1, x1 - x0, y1 - y0);
	}

	/** True when a logical rectangle is entirely clipped away (lets widgets skip work). */
	public boolean isClipped(float x, float y, float w, float h) {
		if (clips.isEmpty()) return x > width() || y > height() || x + w < 0 || y + h < 0;
		float[] r = clips.peek();
		return x > r[2] || y > r[3] || x + w < r[0] || y + h < r[1];
	}

	// ---------------------------------------------------------------- shapes

	public void rect(float x, float y, float w, float h, int argb) {
		roundRect(x, y, w, h, 0, argb);
	}

	public void roundRect(float x, float y, float w, float h, float radius, int argb) {
		shape(x, y, w, h, radius, 0, 0, argb, argb, T_SHAPE);
	}

	public void gradient(float x, float y, float w, float h, float radius, int topArgb, int bottomArgb) {
		shape(x, y, w, h, radius, 0, 0, topArgb, bottomArgb, T_SHAPE);
	}

	/** Left-to-right color gradient (no corner rounding). */
	public void gradientH(float x, float y, float w, float h, int leftArgb, int rightArgb) {
		ensure(1);
		float x0 = x * scale, y0 = y * scale, x1 = (x + w) * scale, y1 = (y + h) * scale;
		float cx = (x0 + x1) * 0.5f, cy = (y0 + y1) * 0.5f, hw = (x1 - x0) * 0.5f + 2, hh = (y1 - y0) * 0.5f + 2;
		int cl = rgba(leftArgb), cr = rgba(rightArgb);
		vertex(x0, y0, x0 - cx, y0 - cy, cl, T_SHAPE, 0, hw, hh, 0, 0, 0);
		vertex(x1, y0, x1 - cx, y0 - cy, cr, T_SHAPE, 0, hw, hh, 0, 0, 0);
		vertex(x1, y1, x1 - cx, y1 - cy, cr, T_SHAPE, 0, hw, hh, 0, 0, 0);
		vertex(x0, y1, x0 - cx, y1 - cy, cl, T_SHAPE, 0, hw, hh, 0, 0, 0);
		quads++;
	}

	public void border(float x, float y, float w, float h, float radius, float thickness, int argb) {
		shape(x, y, w, h, radius, thickness, 0, argb, argb, T_SHAPE);
	}

	/** Soft drop shadow: a rounded box blurred by {@code blur} logical units. */
	public void shadow(float x, float y, float w, float h, float radius, float blur, int argb) {
		float b = blur;
		shapePx((x - b) * scale, (y - b) * scale, (w + 2 * b) * scale, (h + 2 * b) * scale, w * 0.5f * scale, h * 0.5f * scale, radius * scale, 0, b * scale, argb, argb, T_SHAPE);
	}

	public void circle(float cx, float cy, float r, int argb) {
		shape(cx - r, cy - r, r * 2, r * 2, r, 0, 0, argb, argb, T_SHAPE);
	}

	public void ring(float cx, float cy, float r, float thickness, int argb) {
		shape(cx - r, cy - r, r * 2, r * 2, r, thickness, 0, argb, argb, T_SHAPE);
	}

	/** Blurred, tinted copy of the 3D scene behind a rounded panel (tint alpha = tint strength). */
	public void blurPanel(float x, float y, float w, float h, float radius, int tintArgb) {
		if (blurTexture == 0) {
			roundRect(x, y, w, h, radius, (Math.min(255, ((tintArgb >>> 24) & 255) + 60) << 24) | (tintArgb & 0xFFFFFF));
			return;
		}
		shape(x, y, w, h, radius, 0, 0, tintArgb, tintArgb, T_BLUR);
	}

	/** Anti-aliased line segment of the given thickness. */
	public void line(float x1, float y1, float x2, float y2, float thickness, int argb) {
		float dx = x2 - x1, dy = y2 - y1;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 1e-4f) return;
		float ux = dx / len, uy = dy / len;
		float hw = thickness * 0.5f * scale + 1f, hl = len * 0.5f * scale + 1f;
		float cx = (x1 + x2) * 0.5f * scale, cy = (y1 + y2) * 0.5f * scale;
		ensure(1);
		int c = rgba(argb);
		float halfT = thickness * 0.5f * scale, halfL = len * 0.5f * scale;
		float[][] corners = {{-hl, -hw}, {hl, -hw}, {hl, hw}, {-hl, hw}};
		for (float[] k : corners) {
			float px = cx + k[0] * ux - k[1] * uy;
			float py = cy + k[0] * uy + k[1] * ux;
			vertex(px, py, k[0], k[1], c, T_SHAPE, halfT, halfL, halfT, 0, 0, 0);
		}
		quads++;
	}

	private void shape(float x, float y, float w, float h, float radius, float border, float soft, int topArgb, int bottomArgb, int type) {
		shapePx(x * scale, y * scale, w * scale, h * scale, w * 0.5f * scale, h * 0.5f * scale, radius * scale, border * scale, soft, topArgb, bottomArgb, type);
	}

	private void shapePx(float px, float py, float pw, float ph, float halfW, float halfH, float radius, float border, float soft, int topArgb, int bottomArgb, int type) {
		ensure(1);
		// expand by one pixel so anti-aliased edges are not cut off
		float e = 1f + soft;
		float x0 = px - (soft > 0 ? 0 : e), y0 = py - (soft > 0 ? 0 : e), x1 = px + pw + (soft > 0 ? 0 : e), y1 = py + ph + (soft > 0 ? 0 : e);
		float cx = px + pw * 0.5f, cy = py + ph * 0.5f;
		int ct = rgba(topArgb), cb = rgba(bottomArgb);
		vertex(x0, y0, x0 - cx, y0 - cy, ct, type, radius, halfW, halfH, border, soft, 0);
		vertex(x1, y0, x1 - cx, y0 - cy, ct, type, radius, halfW, halfH, border, soft, 0);
		vertex(x1, y1, x1 - cx, y1 - cy, cb, type, radius, halfW, halfH, border, soft, 0);
		vertex(x0, y1, x0 - cx, y1 - cy, cb, type, radius, halfW, halfH, border, soft, 0);
		quads++;
	}

	// ---------------------------------------------------------------- images

	public void image(Texture tex, float x, float y, float w, float h, int argb) {
		image(tex.id(), x, y, w, h, 0, 0, 1, 1, argb);
	}

	/** Draws a texture; for framebuffer textures pass v0=1, v1=0 to flip vertically. */
	public void image(int textureId, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int argb) {
		if (textureId != imageTexture) {
			flush();
			imageTexture = textureId;
		}
		ensure(1);
		int c = rgba(argb);
		float x0 = x * scale, y0 = y * scale, x1 = (x + w) * scale, y1 = (y + h) * scale;
		vertex(x0, y0, u0, v0, c, T_IMAGE, 0, 0, 0, 0, 0, 0);
		vertex(x1, y0, u1, v0, c, T_IMAGE, 0, 0, 0, 0, 0, 0);
		vertex(x1, y1, u1, v1, c, T_IMAGE, 0, 0, 0, 0, 0, 0);
		vertex(x0, y1, u0, v1, c, T_IMAGE, 0, 0, 0, 0, 0, 0);
		quads++;
	}

	// ---------------------------------------------------------------- text

	/** Draws single-line text with its line box top at {@code y}. Returns the advance width in logical units. */
	public float text(CharSequence s, float x, float y, FontWeight weight, float size, int argb) {
		return text(s, 0, s.length(), x, y, weight, size, argb, 0f);
	}

	public float text(CharSequence s, float x, float y, FontWeight weight, float size, int argb, Align align) {
		float w = measure(s, weight, size);
		float ox = switch (align) {
			case LEFT -> 0;
			case CENTER -> -w * 0.5f;
			case RIGHT -> -w;
		};
		return text(s, 0, s.length(), x + ox, y, weight, size, argb, 0f);
	}

	/**
	 * Core text routine. {@code bias} thickens (positive) or thins glyphs and is used for outlines/glow.
	 * Glyphs that are still rasterizing are skipped for this frame.
	 */
	public float text(CharSequence s, int start, int end, float x, float y, FontWeight weight, float size, int argb, float bias) {
		float px = x * scale;
		float pxSize = size * scale;
		float baseline = Math.round((y + fonts.baseline(weight, size)) * scale);
		float k = pxSize / FontSystem.BASE_SIZE;
		var face = fonts.face(weight);
		int c = rgba(argb);
		int prev = 0;
		float startX = px;
		for (int i = start; i < end; ) {
			int cp = Character.codePointAt(s, i);
			i += Character.charCount(cp);
			Glyph g = fonts.glyph(weight, cp);
			if (prev != 0 && g.face == face) px += face.kern(prev, g.glyphIndex) * pxSize;
			if (g.ready() && !g.empty) {
				ensure(1);
				float gx0 = px + g.x0 * k, gy0 = baseline + g.y0 * k;
				float gx1 = gx0 + g.w * k, gy1 = gy0 + g.h * k;
				vertex(gx0, gy0, g.u0, g.v0, c, T_GLYPH, 0, 0, 0, 0, 0, bias);
				vertex(gx1, gy0, g.u1, g.v0, c, T_GLYPH, 0, 0, 0, 0, 0, bias);
				vertex(gx1, gy1, g.u1, g.v1, c, T_GLYPH, 0, 0, 0, 0, 0, bias);
				vertex(gx0, gy1, g.u0, g.v1, c, T_GLYPH, 0, 0, 0, 0, 0, bias);
				quads++;
			}
			px += g.advance * pxSize;
			prev = g.face == face ? g.glyphIndex : 0;
		}
		return (px - startX) / scale;
	}

	public float measure(CharSequence s, FontWeight weight, float size) {
		return fonts.measure(s, weight, size);
	}

	public float measure(CharSequence s, int start, int end, FontWeight weight, float size) {
		return fonts.measure(s.subSequence(start, end), weight, size);
	}

	public float lineHeight(float size) {
		return fonts.lineHeight(size);
	}

	/** Wrapped paragraph. Returns the total height used. */
	public float textBox(String s, float x, float y, float maxWidth, FontWeight weight, float size, int argb, Align align, float lineSpacing) {
		List<TextLayout.Line> lines = TextLayout.wrap(s, maxWidth, (t, a, b) -> fonts.measure(t.subSequence(a, b), weight, size));
		float lh = fonts.lineHeight(size) * lineSpacing;
		float cy = y;
		for (TextLayout.Line l : lines) {
			float ox = switch (align) {
				case LEFT -> 0;
				case CENTER -> (maxWidth - l.width()) * 0.5f;
				case RIGHT -> maxWidth - l.width();
			};
			if (!isClipped(x, cy, maxWidth, lh)) text(s, l.start(), l.end(), x + ox, cy, weight, size, argb, 0f);
			cy += lh;
		}
		return cy - y;
	}

	public float measureBox(String s, float maxWidth, FontWeight weight, float size, float lineSpacing) {
		List<TextLayout.Line> lines = TextLayout.wrap(s, maxWidth, (t, a, b) -> fonts.measure(t.subSequence(a, b), weight, size));
		return lines.size() * fonts.lineHeight(size) * lineSpacing;
	}

	// ---------------------------------------------------------------- batching

	private void ensure(int n) {
		if (quads + n > MAX_QUADS) flush();
	}

	private void vertex(float x, float y, float u, float v, int rgba, int type, float d1, float d2, float d3, float e0, float e1, float e2) {
		data.putFloat(x).putFloat(y).putFloat(u).putFloat(v);
		data.put((byte) rgba).put((byte) (rgba >>> 8)).put((byte) (rgba >>> 16)).put((byte) (rgba >>> 24));
		data.putFloat(type).putFloat(d1).putFloat(d2).putFloat(d3);
		data.putFloat(e0).putFloat(e1).putFloat(e2).putFloat(0f);
	}

	/** Converts ARGB to little-endian RGBA bytes with the current alpha multiplier applied. */
	private int rgba(int argb) {
		int a = Math.round(((argb >>> 24) & 255) * alpha);
		int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
		return r | (g << 8) | (b << 16) | (a << 24);
	}

	public void flush() {
		if (quads == 0) return;
		data.flip();
		ShaderProgram p = shader.get();
		p.use();
		p.set("u_Screen", (float) fbW, (float) fbH);
		p.set("u_Atlas", 0);
		p.set("u_Blur", 1);
		p.set("u_Image", 2);
		p.set("u_Saturation", saturation);
		GL.bindTexture(0, GL11.GL_TEXTURE_2D, fonts.atlas() == null ? 0 : fonts.atlas().id());
		GL.bindTexture(1, GL11.GL_TEXTURE_2D, blurTexture);
		GL.bindTexture(2, GL11.GL_TEXTURE_2D, imageTexture);
		GL.blend(true);
		GL.blendAlpha();
		GL.depthTest(false);
		GL.depthMask(false);
		GL.cull(false);
		GL30.glBindVertexArray(vao);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) MAX_QUADS * 4 * STRIDE, GL15.GL_STREAM_DRAW);
		GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, data);
		GL11.glDrawElements(GL11.GL_TRIANGLES, quads * 6, GL11.GL_UNSIGNED_INT, 0L);
		GL30.glBindVertexArray(0);
		drawCalls++;
		quads = 0;
		data.clear();
	}

	public void dispose() {
		if (vao != 0) {
			GL30.glDeleteVertexArrays(vao);
			GL15.glDeleteBuffers(vbo);
			GL15.glDeleteBuffers(ebo);
			vao = 0;
		}
		if (data != null) {
			MemoryUtil.memFree(data);
			data = null;
		}
	}
}
