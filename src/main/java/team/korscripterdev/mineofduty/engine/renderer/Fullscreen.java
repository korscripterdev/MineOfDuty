package team.korscripterdev.mineofduty.engine.renderer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Draws a full-screen triangle; core profiles require a bound VAO even without attributes. */
public final class Fullscreen {
	private int vao;

	public void init() {
		vao = GL30.glGenVertexArrays();
	}

	public void draw() {
		GL30.glBindVertexArray(vao);
		GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
	}

	/** Draws {@code count} instances of a 6-vertex quad whose corners the vertex shader derives from gl_VertexID. */
	public void drawInstancedQuads(int count) {
		if (count <= 0) return;
		GL30.glBindVertexArray(vao);
		org.lwjgl.opengl.GL31.glDrawArraysInstanced(GL11.GL_TRIANGLES, 0, 6, count);
	}

	public void dispose() {
		if (vao != 0) GL30.glDeleteVertexArrays(vao);
		vao = 0;
	}
}
