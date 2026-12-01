package team.korscripterdev.mineofduty.engine.gl;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryUtil;
import team.korscripterdev.mineofduty.math.Mat4;

import java.nio.ByteBuffer;

/**
 * std140 uniform buffer. Callers write values by byte offset (all fields used by the engine are vec4 or
 * mat4, which keeps std140 alignment trivial) and upload once per frame.
 */
public final class UniformBuffer implements GpuResources.Resource {
	/** Binding points shared with {@code ShaderProgram}. */
	public static final int FRAME = 0, LIGHTS = 1, MATERIALS = 2, SHADOWS = 3;

	private int id;
	private final int size;
	private final ByteBuffer data;
	private final int binding;

	public UniformBuffer(int sizeBytes, int binding) {
		this.size = sizeBytes;
		this.binding = binding;
		this.data = MemoryUtil.memCalloc(sizeBytes);
		id = GL15.glGenBuffers();
		GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, id);
		GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, sizeBytes, GL15.GL_DYNAMIC_DRAW);
		GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);
		GpuResources.register(this);
	}

	public UniformBuffer mat4(int offset, Mat4 m) {
		for (int i = 0; i < 16; i++) data.putFloat(offset + i * 4, m.m[i]);
		return this;
	}

	public UniformBuffer vec4(int offset, float x, float y, float z, float w) {
		data.putFloat(offset, x).putFloat(offset + 4, y).putFloat(offset + 8, z).putFloat(offset + 12, w);
		return this;
	}

	public void upload() {
		GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, id);
		data.position(0).limit(size);
		GL15.glBufferSubData(GL31.GL_UNIFORM_BUFFER, 0, data);
		GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);
		bind();
	}

	public void bind() {
		GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, binding, id);
	}

	@Override
	public void dispose() {
		if (id != 0) {
			GL15.glDeleteBuffers(id);
			id = 0;
		}
		MemoryUtil.memFree(data);
		GpuResources.unregister(this);
	}

	@Override
	public long gpuBytes() {
		return size;
	}

	@Override
	public String kind() {
		return "buffer";
	}
}
