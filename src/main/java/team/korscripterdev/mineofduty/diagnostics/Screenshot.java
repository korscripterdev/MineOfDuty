package team.korscripterdev.mineofduty.diagnostics;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.stb.STBImageWrite;
import org.lwjgl.system.MemoryUtil;
import team.korscripterdev.mineofduty.engine.gl.GL;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads the finished frame back from the GPU and writes it as PNG. */
public final class Screenshot {
	private Screenshot() {
	}

	public static void capture(int framebuffer, int w, int h, Path file) throws IOException {
		Files.createDirectories(file.toAbsolutePath().getParent());
		ByteBuffer px = MemoryUtil.memAlloc(w * h * 4);
		ByteBuffer flipped = MemoryUtil.memAlloc(w * h * 4);
		try {
			GL.bindFramebuffer(framebuffer);
			GL11.glReadBuffer(framebuffer == 0 ? GL11.GL_BACK : GL30.GL_COLOR_ATTACHMENT0);
			GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
			GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
			int row = w * 4;
			for (int y = 0; y < h; y++) {
				for (int i = 0; i < row; i++) {
					byte b = px.get((h - 1 - y) * row + i);
					flipped.put(y * row + i, (i & 3) == 3 ? (byte) 255 : b);
				}
			}
			if (!STBImageWrite.stbi_write_png(file.toString(), w, h, 4, flipped, row)) {
				throw new IOException("PNG encoder failed for " + file);
			}
		} finally {
			MemoryUtil.memFree(px);
			MemoryUtil.memFree(flipped);
		}
	}
}
