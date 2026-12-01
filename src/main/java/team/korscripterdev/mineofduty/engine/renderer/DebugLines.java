package team.korscripterdev.mineofduty.engine.renderer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.math.Aabb;
import team.korscripterdev.mineofduty.math.Vec3;

import java.nio.ByteBuffer;

/** Immediate-mode colored lines for collider/navigation visualization and editor gizmos. */
public final class DebugLines {
	private static final int STRIDE = 16;
	private static final int MAX = 200_000;
	private ByteBuffer data;
	private int count;
	private int vao, vbo;
	private ShaderLibrary.Handle shader;

	public void init(ShaderLibrary shaders) {
		data = MemoryUtil.memAlloc(MAX * STRIDE);
		vao = GL30.glGenVertexArrays();
		vbo = GL15.glGenBuffers();
		GL30.glBindVertexArray(vao);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) MAX * STRIDE, GL15.GL_STREAM_DRAW);
		GL20.glEnableVertexAttribArray(0);
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, STRIDE, 0);
		GL20.glEnableVertexAttribArray(3);
		GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, true, STRIDE, 12);
		GL30.glBindVertexArray(0);
		shader = shaders.get("world/line.vert", "world/line.frag");
	}

	public void line(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
		if (count + 2 > MAX) return;
		vertex(x1, y1, z1, argb);
		vertex(x2, y2, z2, argb);
	}

	public void line(Vec3 a, Vec3 b, int argb) {
		line(a.x, a.y, a.z, b.x, b.y, b.z, argb);
	}

	private void vertex(float x, float y, float z, int argb) {
		data.putFloat(x).putFloat(y).putFloat(z);
		data.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
		count++;
	}

	public void box(Aabb b, int argb) {
		float[][] c = {{b.minX, b.minY, b.minZ}, {b.maxX, b.minY, b.minZ}, {b.maxX, b.minY, b.maxZ}, {b.minX, b.minY, b.maxZ},
				{b.minX, b.maxY, b.minZ}, {b.maxX, b.maxY, b.minZ}, {b.maxX, b.maxY, b.maxZ}, {b.minX, b.maxY, b.maxZ}};
		int[][] e = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
		for (int[] k : e) line(c[k[0]][0], c[k[0]][1], c[k[0]][2], c[k[1]][0], c[k[1]][1], c[k[1]][2], argb);
	}

	public void circle(float cx, float cy, float cz, float radius, int argb) {
		int seg = 24;
		for (int i = 0; i < seg; i++) {
			double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
			line(cx + (float) Math.cos(a0) * radius, cy, cz + (float) Math.sin(a0) * radius, cx + (float) Math.cos(a1) * radius, cy, cz + (float) Math.sin(a1) * radius, argb);
		}
	}

	public int count() {
		return count / 2;
	}

	/** Draws and clears the accumulated lines. {@code onTop} disables depth testing (gizmos). */
	public void flush(boolean onTop) {
		if (count == 0) return;
		data.flip();
		shader.get().use();
		GL.blend(true);
		GL.blendAlpha();
		GL.depthTest(!onTop);
		GL.depthMask(false);
		GL30.glBindVertexArray(vao);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) MAX * STRIDE, GL15.GL_STREAM_DRAW);
		GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, data);
		GL11.glDrawArrays(GL11.GL_LINES, 0, count);
		GL30.glBindVertexArray(0);
		GL.depthMask(true);
		GL.depthTest(true);
		GL.blend(false);
		data.clear();
		count = 0;
	}

	public void dispose() {
		if (vao != 0) {
			GL30.glDeleteVertexArrays(vao);
			GL15.glDeleteBuffers(vbo);
			vao = 0;
		}
		if (data != null) MemoryUtil.memFree(data);
		data = null;
	}
}
