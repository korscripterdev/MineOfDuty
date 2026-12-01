package team.korscripterdev.mineofduty.engine.shader;

import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryStack;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.GpuResources;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Vec3;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A linked GLSL program with cached uniform locations. */
public final class ShaderProgram implements GpuResources.Resource {
	/** Fixed vertex attribute slots shared by all mesh shaders. */
	public static final String[] ATTRIBUTES = {"a_Position", "a_Normal", "a_UV", "a_Color", "i_Row0", "i_Row1", "i_Row2", "i_Params", "a_Data", "a_Extra"};

	private int id;
	private final String name;
	private final Map<String, Integer> uniforms = new HashMap<>();

	private ShaderProgram(String name, int id) {
		this.name = name;
		this.id = id;
		GpuResources.register(this);
	}

	public static ShaderProgram link(String name, String vertexSrc, List<String> vertexFiles, String fragmentSrc, List<String> fragmentFiles) throws ShaderException {
		int vs = compile(GL20.GL_VERTEX_SHADER, vertexSrc, name + " (vertex)", vertexFiles);
		int fs;
		try {
			fs = compile(GL20.GL_FRAGMENT_SHADER, fragmentSrc, name + " (fragment)", fragmentFiles);
		} catch (ShaderException e) {
			GL20.glDeleteShader(vs);
			throw e;
		}
		int prog = GL20.glCreateProgram();
		GL20.glAttachShader(prog, vs);
		GL20.glAttachShader(prog, fs);
		for (int i = 0; i < ATTRIBUTES.length; i++) GL20.glBindAttribLocation(prog, i, ATTRIBUTES[i]);
		org.lwjgl.opengl.GL30.glBindFragDataLocation(prog, 0, "o_Color");
		org.lwjgl.opengl.GL30.glBindFragDataLocation(prog, 1, "o_Normal");
		org.lwjgl.opengl.GL30.glBindFragDataLocation(prog, 2, "o_Extra");
		GL20.glLinkProgram(prog);
		GL20.glDetachShader(prog, vs);
		GL20.glDetachShader(prog, fs);
		GL20.glDeleteShader(vs);
		GL20.glDeleteShader(fs);
		if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == 0) {
			String log = GL20.glGetProgramInfoLog(prog, 8192);
			GL20.glDeleteProgram(prog);
			throw new ShaderException(name + ": link failed\n" + log);
		}
		bindBlock(prog, "Frame", team.korscripterdev.mineofduty.engine.gl.UniformBuffer.FRAME);
		bindBlock(prog, "Lights", team.korscripterdev.mineofduty.engine.gl.UniformBuffer.LIGHTS);
		bindBlock(prog, "Materials", team.korscripterdev.mineofduty.engine.gl.UniformBuffer.MATERIALS);
		bindBlock(prog, "Shadows", team.korscripterdev.mineofduty.engine.gl.UniformBuffer.SHADOWS);
		return new ShaderProgram(name, prog);
	}

	private static void bindBlock(int prog, String block, int binding) {
		int idx = org.lwjgl.opengl.GL31.glGetUniformBlockIndex(prog, block);
		if (idx != org.lwjgl.opengl.GL31.GL_INVALID_INDEX) org.lwjgl.opengl.GL31.glUniformBlockBinding(prog, idx, binding);
	}

	private static int compile(int type, String src, String label, List<String> files) throws ShaderException {
		int sh = GL20.glCreateShader(type);
		GL20.glShaderSource(sh, src);
		GL20.glCompileShader(sh);
		if (GL20.glGetShaderi(sh, GL20.GL_COMPILE_STATUS) == 0) {
			String log = GL20.glGetShaderInfoLog(sh, 8192);
			GL20.glDeleteShader(sh);
			throw new ShaderException(label + ": compile failed\n" + ShaderPreprocessor.annotateLog(log, files, i -> "file#" + i));
		}
		return sh;
	}

	public void use() {
		GL.useProgram(id);
	}

	public String name() {
		return name;
	}

	public int location(String uniform) {
		Integer loc = uniforms.get(uniform);
		if (loc == null) {
			loc = GL20.glGetUniformLocation(id, uniform);
			uniforms.put(uniform, loc);
		}
		return loc;
	}

	public boolean has(String uniform) {
		return location(uniform) >= 0;
	}

	public void set(String u, int v) {
		int l = location(u);
		if (l >= 0) GL20.glUniform1i(l, v);
	}

	public void set(String u, float v) {
		int l = location(u);
		if (l >= 0) GL20.glUniform1f(l, v);
	}

	public void set(String u, boolean v) {
		set(u, v ? 1 : 0);
	}

	public void set(String u, float x, float y) {
		int l = location(u);
		if (l >= 0) GL20.glUniform2f(l, x, y);
	}

	public void set(String u, float x, float y, float z) {
		int l = location(u);
		if (l >= 0) GL20.glUniform3f(l, x, y, z);
	}

	public void set(String u, Vec3 v) {
		set(u, v.x, v.y, v.z);
	}

	public void set(String u, float x, float y, float z, float w) {
		int l = location(u);
		if (l >= 0) GL20.glUniform4f(l, x, y, z, w);
	}

	public void set(String u, Mat4 m) {
		int l = location(u);
		if (l < 0) return;
		try (MemoryStack st = MemoryStack.stackPush()) {
			FloatBuffer fb = st.mallocFloat(16);
			fb.put(m.m).flip();
			GL20.glUniformMatrix4fv(l, false, fb);
		}
	}

	public void setVec3Array(String u, float[] data, int count) {
		int l = location(u);
		if (l < 0 || count <= 0) return;
		try (MemoryStack st = MemoryStack.stackPush()) {
			FloatBuffer fb = st.mallocFloat(count * 3);
			fb.put(data, 0, count * 3).flip();
			GL20.glUniform3fv(l, fb);
		}
	}

	public void setVec4Array(String u, float[] data, int count) {
		int l = location(u);
		if (l < 0 || count <= 0) return;
		try (MemoryStack st = MemoryStack.stackPush()) {
			FloatBuffer fb = st.mallocFloat(count * 4);
			fb.put(data, 0, count * 4).flip();
			GL20.glUniform4fv(l, fb);
		}
	}

	public void setMat4Array(String u, Mat4[] mats, int count) {
		int l = location(u);
		if (l < 0 || count <= 0) return;
		try (MemoryStack st = MemoryStack.stackPush()) {
			FloatBuffer fb = st.mallocFloat(count * 16);
			for (int i = 0; i < count; i++) fb.put(mats[i].m);
			fb.flip();
			GL20.glUniformMatrix4fv(l, false, fb);
		}
	}

	public int id() {
		return id;
	}

	@Override
	public void dispose() {
		if (id != 0) {
			GL20.glDeleteProgram(id);
			id = 0;
		}
		GpuResources.unregister(this);
	}

	@Override
	public long gpuBytes() {
		return 0;
	}

	@Override
	public String kind() {
		return "program";
	}

	public static final class ShaderException extends Exception {
		public ShaderException(String msg) {
			super(msg);
		}
	}
}
