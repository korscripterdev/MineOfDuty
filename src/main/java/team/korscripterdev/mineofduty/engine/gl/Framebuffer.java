package team.korscripterdev.mineofduty.engine.gl;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

/** Framebuffer with texture attachments that can be resized as a whole. */
public final class Framebuffer implements GpuResources.Resource {
	public record ColorFormat(int internalFormat, int format, int type, boolean linear) {
		public static final ColorFormat RGBA8 = new ColorFormat(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, true);
		public static final ColorFormat RGBA16F = new ColorFormat(GL30.GL_RGBA16F, GL11.GL_RGBA, GL30.GL_HALF_FLOAT, true);
		public static final ColorFormat R8 = new ColorFormat(GL30.GL_R8, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, true);
		public static final ColorFormat R16F = new ColorFormat(GL30.GL_R16F, GL11.GL_RED, GL11.GL_FLOAT, true);
		public static final ColorFormat R32F = new ColorFormat(GL30.GL_R32F, GL11.GL_RED, GL11.GL_FLOAT, false);
		public static final ColorFormat RG16F = new ColorFormat(GL30.GL_RG16F, GL30.GL_RG, GL11.GL_FLOAT, true);
	}

	private final String label;
	private final List<ColorFormat> formats;
	private final boolean withDepth;
	private final List<Texture> colors = new ArrayList<>();
	private Texture depth;
	private int id;
	private int width, height;

	public Framebuffer(String label, int width, int height, List<ColorFormat> formats, boolean withDepth) {
		this.label = label;
		this.formats = List.copyOf(formats);
		this.withDepth = withDepth;
		GpuResources.register(this);
		allocate(width, height);
	}

	private void allocate(int w, int h) {
		this.width = Math.max(1, w);
		this.height = Math.max(1, h);
		id = GL30.glGenFramebuffers();
		GL.bindFramebuffer(id);
		int[] drawBuffers = new int[formats.size()];
		for (int i = 0; i < formats.size(); i++) {
			ColorFormat f = formats.get(i);
			Texture t = Texture.renderTarget(label + "#" + i, width, height, f.internalFormat(), f.format(), f.type(), f.linear());
			GpuResources.unregister(t); // owned and accounted by this framebuffer
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + i, GL11.GL_TEXTURE_2D, t.id(), 0);
			colors.add(t);
			drawBuffers[i] = GL30.GL_COLOR_ATTACHMENT0 + i;
		}
		if (withDepth) {
			depth = Texture.depth(label + "#depth", width, height, false);
			GpuResources.unregister(depth);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depth.id(), 0);
		}
		if (drawBuffers.length == 0) {
			GL11.glDrawBuffer(GL11.GL_NONE);
			GL11.glReadBuffer(GL11.GL_NONE);
		} else {
			GL20.glDrawBuffers(drawBuffers);
		}
		int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
		GL.bindTexture(0, GL11.GL_TEXTURE_2D, 0);
		if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
			throw new GL.GlException("Framebuffer " + label + " incomplete: 0x" + Integer.toHexString(status));
		}
	}

	/** Attaches an externally owned depth texture (used to share scene depth between passes). */
	public void attachExternalDepth(Texture tex) {
		GL.bindFramebuffer(id);
		GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, tex == null ? 0 : tex.id(), 0);
	}

	public void resize(int w, int h) {
		if (w == width && h == height) return;
		release();
		allocate(w, h);
	}

	public void bind() {
		GL.bindFramebuffer(id);
		GL.viewport(0, 0, width, height);
	}

	/** Binds only a subset of the color attachments for drawing. */
	public void drawBuffers(int... attachments) {
		int[] bufs = new int[attachments.length];
		for (int i = 0; i < attachments.length; i++) bufs[i] = GL30.GL_COLOR_ATTACHMENT0 + attachments[i];
		GL20.glDrawBuffers(bufs);
	}

	public void restoreDrawBuffers() {
		int[] bufs = new int[formats.size()];
		for (int i = 0; i < bufs.length; i++) bufs[i] = GL30.GL_COLOR_ATTACHMENT0 + i;
		if (bufs.length > 0) GL20.glDrawBuffers(bufs);
	}

	public Texture color(int i) {
		return colors.get(i);
	}

	public Texture depth() {
		return depth;
	}

	public int id() {
		return id;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	private void release() {
		for (Texture t : colors) t.dispose();
		colors.clear();
		if (depth != null) depth.dispose();
		depth = null;
		if (id != 0) GL30.glDeleteFramebuffers(id);
		id = 0;
	}

	@Override
	public void dispose() {
		release();
		GpuResources.unregister(this);
	}

	@Override
	public long gpuBytes() {
		long b = 0;
		for (Texture t : colors) b += t.gpuBytes();
		if (depth != null) b += depth.gpuBytes();
		return b;
	}

	@Override
	public String kind() {
		return "framebuffer";
	}
}
