package team.korscripterdev.mineofduty.engine.gl;

import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

/** Detected GPU capabilities. Features missing here make the renderer select fallback paths. */
public final class GpuCaps {
	public final String vendor;
	public final String renderer;
	public final String version;
	public final int major, minor;
	public final boolean instancedArrays;
	public final boolean timerQuery;
	public final boolean anisotropic;
	public final float maxAnisotropy;
	public final boolean floatColorBuffers;
	public final int maxTextureSize;
	public final int maxDrawBuffers;
	public final int maxArrayLayers;
	public final boolean memoryInfoNvx;
	public final boolean memoryInfoAti;

	public GpuCaps() {
		GLCapabilities c = GL.getCapabilities();
		vendor = safe(GL11.glGetString(GL11.GL_VENDOR));
		renderer = safe(GL11.glGetString(GL11.GL_RENDERER));
		version = safe(GL11.glGetString(GL11.GL_VERSION));
		major = GL11.glGetInteger(GL30.GL_MAJOR_VERSION);
		minor = GL11.glGetInteger(GL30.GL_MINOR_VERSION);
		instancedArrays = c.OpenGL33 || c.GL_ARB_instanced_arrays;
		timerQuery = c.OpenGL33 || c.GL_ARB_timer_query;
		anisotropic = c.GL_EXT_texture_filter_anisotropic || c.GL_ARB_texture_filter_anisotropic;
		maxAnisotropy = anisotropic ? GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT) : 1f;
		floatColorBuffers = c.OpenGL30;
		maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
		maxDrawBuffers = GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_MAX_DRAW_BUFFERS);
		maxArrayLayers = GL11.glGetInteger(GL30.GL_MAX_ARRAY_TEXTURE_LAYERS);
		memoryInfoNvx = c.GL_NVX_gpu_memory_info;
		memoryInfoAti = c.GL_ATI_meminfo;
	}

	private static String safe(String s) {
		return s == null ? "unknown" : s;
	}

	/** Minimum to run the full renderer: GL 3.2 core with float render targets and 4 draw buffers. */
	public boolean meetsMinimum() {
		return (major > 3 || (major == 3 && minor >= 2)) && floatColorBuffers && maxDrawBuffers >= 4;
	}

	/** Free video memory in KiB when the driver exposes it, otherwise -1. */
	public int freeVideoMemoryKb() {
		if (memoryInfoNvx) return GL11.glGetInteger(0x9049); // GPU_MEMORY_INFO_CURRENT_AVAILABLE_VIDMEM_NVX
		if (memoryInfoAti) {
			int[] v = new int[4];
			GL11.glGetIntegerv(0x87FC, v); // TEXTURE_FREE_MEMORY_ATI
			return v[0];
		}
		return -1;
	}

	@Override
	public String toString() {
		return renderer + " / " + vendor + " / GL " + version;
	}
}
