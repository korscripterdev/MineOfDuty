package team.korscripterdev.mineofduty.engine.gl;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.math.Aabb;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * GPU mesh: one VAO with an interleaved vertex buffer (position, normal, uv, rgba8 color) and a 32-bit
 * index buffer. Instance attributes (rows of a 3x4 transform plus a parameter vec4) are attached per
 * draw from an {@link InstanceBuffer}.
 */
public final class Mesh implements GpuResources.Resource {
	public static final int STRIDE = 36;
	public static final int INSTANCE_STRIDE = 64;

	private int vao, vbo, ebo;
	private final int indexCount;
	private final int vertexCount;
	private final Aabb bounds;
	private final String name;
	private final int primitive;

	public Mesh(String name, MeshData data) {
		this(name, data, GL11.GL_TRIANGLES);
	}

	public Mesh(String name, MeshData data, int primitive) {
		this.name = name;
		this.primitive = primitive;
		this.vertexCount = data.vertexCount();
		this.indexCount = data.indexCount();
		this.bounds = data.bounds();
		ByteBuffer vb = MemoryUtil.memAlloc(Math.max(1, vertexCount) * STRIDE);
		IntBuffer ib = MemoryUtil.memAllocInt(Math.max(1, indexCount));
		try {
			data.writeVertices(vb);
			vb.flip();
			data.writeIndices(ib);
			ib.flip();
			vao = GL30.glGenVertexArrays();
			GL30.glBindVertexArray(vao);
			vbo = GL15.glGenBuffers();
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vb, GL15.GL_STATIC_DRAW);
			ebo = GL15.glGenBuffers();
			GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo);
			GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, ib, GL15.GL_STATIC_DRAW);
			GL20.glEnableVertexAttribArray(0);
			GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, STRIDE, 0);
			GL20.glEnableVertexAttribArray(1);
			GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, STRIDE, 12);
			GL20.glEnableVertexAttribArray(2);
			GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, STRIDE, 24);
			GL20.glEnableVertexAttribArray(3);
			GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, true, STRIDE, 32);
			GL30.glBindVertexArray(0);
		} finally {
			MemoryUtil.memFree(vb);
			MemoryUtil.memFree(ib);
		}
		GpuResources.register(this);
	}

	/** Binds this mesh with instance attributes sourced from {@code instances} starting at {@code firstInstance}. */
	public void bindInstanced(InstanceBuffer instances, int firstInstance) {
		GL30.glBindVertexArray(vao);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instances.id());
		long base = (long) firstInstance * INSTANCE_STRIDE;
		for (int i = 0; i < 4; i++) {
			int loc = 4 + i;
			GL20.glEnableVertexAttribArray(loc);
			GL20.glVertexAttribPointer(loc, 4, GL11.GL_FLOAT, false, INSTANCE_STRIDE, base + i * 16L);
			vertexAttribDivisor(loc, 1);
		}
	}

	/**
	 * GL 3.3 core or ARB_instanced_arrays. Minecraft asks for a 3.2 context, and some drivers (e.g. NVIDIA)
	 * then expose only the ARB entry point.
	 */
	public static void vertexAttribDivisor(int index, int divisor) {
		if (org.lwjgl.opengl.GL.getCapabilities().OpenGL33) GL33.glVertexAttribDivisor(index, divisor);
		else org.lwjgl.opengl.ARBInstancedArrays.glVertexAttribDivisorARB(index, divisor);
	}

	/** Binds without instance arrays; shaders read the constant attribute values set with glVertexAttrib4f. */
	public void bindSingle() {
		GL30.glBindVertexArray(vao);
		for (int i = 4; i < 8; i++) GL20.glDisableVertexAttribArray(i);
	}

	public void drawInstanced(int count) {
		GL31.glDrawElementsInstanced(primitive, indexCount, GL11.GL_UNSIGNED_INT, 0L, count);
	}

	public void draw() {
		GL11.glDrawElements(primitive, indexCount, GL11.GL_UNSIGNED_INT, 0L);
	}

	public static void unbind() {
		GL30.glBindVertexArray(0);
	}

	public int indexCount() {
		return indexCount;
	}

	public int triangleCount() {
		return primitive == GL11.GL_TRIANGLES ? indexCount / 3 : 0;
	}

	public int vertexCount() {
		return vertexCount;
	}

	public Aabb bounds() {
		return bounds;
	}

	public String name() {
		return name;
	}

	@Override
	public void dispose() {
		if (vao != 0) {
			GL30.glDeleteVertexArrays(vao);
			GL15.glDeleteBuffers(vbo);
			GL15.glDeleteBuffers(ebo);
			vao = vbo = ebo = 0;
		}
		GpuResources.unregister(this);
	}

	@Override
	public long gpuBytes() {
		return (long) vertexCount * STRIDE + indexCount * 4L;
	}

	@Override
	public String kind() {
		return "mesh";
	}
}
