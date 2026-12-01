package team.korscripterdev.mineofduty.engine.gl;

import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** OpenGL texture object (2D, 2D array or cube map). */
public final class Texture implements GpuResources.Resource {
	public final int target;
	private int id;
	private int width, height, layers;
	private int internalFormat;
	private boolean mipmapped;
	private final String label;

	private Texture(int target, String label) {
		this.target = target;
		this.label = label;
		this.id = GL11.glGenTextures();
		GpuResources.register(this);
	}

	public static Texture create2D(String label, int w, int h, int internalFormat, int format, int type, ByteBuffer data, boolean linear, boolean repeat, boolean mipmaps) {
		Texture t = new Texture(GL11.GL_TEXTURE_2D, label);
		t.width = w;
		t.height = h;
		t.layers = 1;
		t.internalFormat = internalFormat;
		t.mipmapped = mipmaps;
		GL.bindTexture(0, GL11.GL_TEXTURE_2D, t.id);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, w, h, 0, format, type, data);
		t.applyParams(linear, repeat);
		if (mipmaps) GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
		return t;
	}

	/** Render-target texture without initial data. */
	public static Texture renderTarget(String label, int w, int h, int internalFormat, int format, int type, boolean linear) {
		return create2D(label, w, h, internalFormat, format, type, null, linear, false, false);
	}

	/** Depth texture usable with sampler2DShadow (hardware PCF) when {@code compare} is set. */
	public static Texture depth(String label, int w, int h, boolean compare) {
		Texture t = new Texture(GL11.GL_TEXTURE_2D, label);
		t.width = w;
		t.height = h;
		t.layers = 1;
		t.internalFormat = GL30.GL_DEPTH_COMPONENT32F;
		GL.bindTexture(0, GL11.GL_TEXTURE_2D, t.id);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT32F, w, h, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (ByteBuffer) null);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, compare ? GL11.GL_LINEAR : GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, compare ? GL11.GL_LINEAR : GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		if (compare) {
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_FUNC, GL11.GL_LEQUAL);
		}
		return t;
	}

	/** RGBA8 2D array texture; {@code data} holds all layers back to back (may be null). */
	public static Texture create2DArray(String label, int w, int h, int layers, ByteBuffer data, int internalFormat, boolean mipmaps) {
		Texture t = new Texture(GL30.GL_TEXTURE_2D_ARRAY, label);
		t.width = w;
		t.height = h;
		t.layers = layers;
		t.internalFormat = internalFormat;
		t.mipmapped = mipmaps;
		GL.bindTexture(0, GL30.GL_TEXTURE_2D_ARRAY, t.id);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
		GL12.glTexImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, internalFormat, w, h, layers, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, data);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
		t.applyParams(true, true);
		if (mipmaps) GL30.glGenerateMipmap(GL30.GL_TEXTURE_2D_ARRAY);
		GL.unbindTexture(0, GL30.GL_TEXTURE_2D_ARRAY);
		return t;
	}

	public static Texture createCube(String label, int size, int internalFormat, boolean mipmaps) {
		Texture t = new Texture(GL13.GL_TEXTURE_CUBE_MAP, label);
		t.width = size;
		t.height = size;
		t.layers = 6;
		t.internalFormat = internalFormat;
		t.mipmapped = mipmaps;
		GL.bindTexture(0, GL13.GL_TEXTURE_CUBE_MAP, t.id);
		for (int face = 0; face < 6; face++) {
			GL11.glTexImage2D(GL13.GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, 0, internalFormat, size, size, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (ByteBuffer) null);
		}
		GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_MIN_FILTER, mipmaps ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
		GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
		if (mipmaps) GL30.glGenerateMipmap(GL13.GL_TEXTURE_CUBE_MAP);
		GL.unbindTexture(0, GL13.GL_TEXTURE_CUBE_MAP);
		return t;
	}

	private void applyParams(boolean linear, boolean repeat) {
		int min = linear ? (mipmapped ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR) : (mipmapped ? GL11.GL_NEAREST_MIPMAP_NEAREST : GL11.GL_NEAREST);
		GL11.glTexParameteri(target, GL11.GL_TEXTURE_MIN_FILTER, min);
		GL11.glTexParameteri(target, GL11.GL_TEXTURE_MAG_FILTER, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
		int wrap = repeat ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
		GL11.glTexParameteri(target, GL11.GL_TEXTURE_WRAP_S, wrap);
		GL11.glTexParameteri(target, GL11.GL_TEXTURE_WRAP_T, wrap);
	}

	public void setAnisotropy(GpuCaps caps, float level) {
		if (!caps.anisotropic || !mipmapped) return;
		GL.bindTexture(0, target, id);
		GL11.glTexParameterf(target, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, Math.max(1f, Math.min(level, caps.maxAnisotropy)));
		GL.unbindTexture(0, target);
	}

	/** Limits sampled mip levels; used by texture streaming to keep only coarse levels resident on low quality. */
	public void setBaseLevel(int level) {
		if (!mipmapped) return;
		GL.bindTexture(0, target, id);
		GL11.glTexParameteri(target, GL12.GL_TEXTURE_BASE_LEVEL, Math.max(0, level));
		GL.unbindTexture(0, target);
	}

	public void generateMipmaps() {
		GL.bindTexture(0, target, id);
		if (!mipmapped) GL11.glTexParameteri(target, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_NEAREST);
		GL30.glGenerateMipmap(target);
		GL.unbindTexture(0, target);
		mipmapped = true;
	}

	/** Switches sampling between bilinear and nearest. */
	public void setLinear(boolean linear) {
		GL.bindTexture(0, target, id);
		GL11.glTexParameteri(target, GL11.GL_TEXTURE_MAG_FILTER, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
		if (!mipmapped) GL11.glTexParameteri(target, GL11.GL_TEXTURE_MIN_FILTER, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
		GL.unbindTexture(0, target);
	}

	public void bind(int unit) {
		GL.bindTexture(unit, target, id);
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

	@Override
	public void dispose() {
		if (id != 0) {
			GL11.glDeleteTextures(id);
			id = 0;
		}
		GpuResources.unregister(this);
	}

	@Override
	public long gpuBytes() {
		int bpp = switch (internalFormat) {
			case GL30.GL_RGBA16F -> 8;
			case GL30.GL_RGBA32F -> 16;
			case GL30.GL_R8, GL11.GL_ALPHA -> 1;
			case GL30.GL_RG16F -> 4;
			case GL30.GL_R16F -> 2;
			default -> 4;
		};
		long base = (long) width * height * layers * bpp;
		return mipmapped ? base * 4 / 3 : base;
	}

	@Override
	public String kind() {
		return "texture";
	}

	@Override
	public String toString() {
		return "Texture[" + label + " " + width + "x" + height + "]";
	}
}
