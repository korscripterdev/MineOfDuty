package team.korscripterdev.mineofduty.engine.gl;

import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;

/**
 * Streaming per-instance data (16 floats per instance: three transform rows and a parameter vec4).
 * Filled on the CPU each frame and uploaded with buffer orphaning to avoid stalls.
 */
public final class InstanceBuffer implements GpuResources.Resource {
	public static final int FLOATS = 16;
	private int id;
	private FloatBuffer cpu;
	private int capacity;
	private int count;
	private int gpuCapacity;

	public InstanceBuffer(int initialCapacity) {
		capacity = Math.max(64, initialCapacity);
		cpu = MemoryUtil.memAllocFloat(capacity * FLOATS);
		id = GL15.glGenBuffers();
		GpuResources.register(this);
	}

	public void clear() {
		count = 0;
		cpu.clear();
	}

	/** Appends an instance and returns its index. {@code m} is a column-major 4x4 matrix. */
	public int add(float[] m, float p0, float p1, float p2, float p3) {
		ensure(count + 1);
		// rows of the affine transform
		cpu.put(m[0]).put(m[4]).put(m[8]).put(m[12]);
		cpu.put(m[1]).put(m[5]).put(m[9]).put(m[13]);
		cpu.put(m[2]).put(m[6]).put(m[10]).put(m[14]);
		cpu.put(p0).put(p1).put(p2).put(p3);
		return count++;
	}

	private void ensure(int n) {
		if (n <= capacity) return;
		int newCap = Math.max(n, capacity * 2);
		FloatBuffer nb = MemoryUtil.memAllocFloat(newCap * FLOATS);
		cpu.flip();
		nb.put(cpu);
		MemoryUtil.memFree(cpu);
		cpu = nb;
		capacity = newCap;
	}

	public void upload() {
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
		long bytes = (long) count * FLOATS * 4;
		if (count > gpuCapacity) gpuCapacity = capacity;
		// orphan the previous storage so the driver does not wait for in-flight draws
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) gpuCapacity * FLOATS * 4, GL15.GL_STREAM_DRAW);
		if (bytes > 0) {
			FloatBuffer view = cpu.duplicate();
			view.flip();
			GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, view);
		}
	}

	public int count() {
		return count;
	}

	public int id() {
		return id;
	}

	@Override
	public void dispose() {
		if (id != 0) {
			GL15.glDeleteBuffers(id);
			id = 0;
		}
		if (cpu != null) {
			MemoryUtil.memFree(cpu);
			cpu = null;
		}
		GpuResources.unregister(this);
	}

	@Override
	public long gpuBytes() {
		return (long) gpuCapacity * FLOATS * 4;
	}

	@Override
	public String kind() {
		return "buffer";
	}
}
