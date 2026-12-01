package team.korscripterdev.mineofduty.engine.shader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.util.Resources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Owns every shader program. Programs are requested by (vertex, fragment, defines); failed compiles are
 * recorded for the debug screen and fall back to a guaranteed-simple error shader so the frame keeps
 * rendering. {@link #reloadAll()} implements shader hot reload.
 */
public final class ShaderLibrary {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Shaders");
	private static final String ROOT = "shaders/";

	public static final class Handle {
		final String vertex, fragment;
		final Map<String, String> defines;
		ShaderProgram program;
		boolean failed;

		Handle(String vertex, String fragment, Map<String, String> defines) {
			this.vertex = vertex;
			this.fragment = fragment;
			this.defines = defines;
		}

		public ShaderProgram get() {
			return program;
		}

		public boolean failed() {
			return failed;
		}
	}

	private final Map<String, Handle> handles = new LinkedHashMap<>();
	private final List<String> errors = Collections.synchronizedList(new ArrayList<>());
	private final ShaderPreprocessor pre = new ShaderPreprocessor(path -> Resources.readString(ROOT + path));
	private ShaderProgram fallback;

	public void init() throws ShaderProgram.ShaderException, IOException {
		ShaderPreprocessor.Result vs = pre.process("fallback.vert", Map.of());
		ShaderPreprocessor.Result fs = pre.process("fallback.frag", Map.of());
		fallback = ShaderProgram.link("fallback", vs.source(), vs.files(), fs.source(), fs.files());
	}

	public Handle get(String vertex, String fragment, String... defines) {
		Map<String, String> defs = new TreeMap<>();
		for (String d : defines) {
			int eq = d.indexOf('=');
			if (eq > 0) defs.put(d.substring(0, eq), d.substring(eq + 1));
			else defs.put(d, "");
		}
		String key = vertex + "|" + fragment + "|" + defs;
		Handle h = handles.get(key);
		if (h == null) {
			h = new Handle(vertex, fragment, defs);
			handles.put(key, h);
			build(h);
		}
		return h;
	}

	private void build(Handle h) {
		String label = h.vertex + "+" + h.fragment + (h.defines.isEmpty() ? "" : " " + h.defines.keySet());
		try {
			ShaderPreprocessor.Result vs = pre.process(h.vertex, h.defines);
			ShaderPreprocessor.Result fs = pre.process(h.fragment, h.defines);
			ShaderProgram p = ShaderProgram.link(label, vs.source(), vs.files(), fs.source(), fs.files());
			if (h.program != null && h.program != fallback) h.program.dispose();
			h.program = p;
			h.failed = false;
		} catch (IOException | ShaderProgram.ShaderException e) {
			String msg = e.getMessage();
			LOG.error("Shader build failed: {}", msg);
			errors.add(msg);
			h.failed = true;
			if (h.program == null) h.program = fallback;
		}
	}

	/** Rebuilds every program from the current sources. Programs that fail keep their previous version. */
	public int reloadAll() {
		errors.clear();
		int failures = 0;
		for (Handle h : handles.values()) {
			build(h);
			if (h.failed) failures++;
		}
		return failures;
	}

	public List<String> errors() {
		synchronized (errors) {
			return List.copyOf(errors);
		}
	}

	public int programCount() {
		return handles.size();
	}

	public long failedCount() {
		return handles.values().stream().filter(h -> h.failed).count();
	}

	public void dispose() {
		for (Handle h : handles.values()) {
			if (h.program != null && h.program != fallback) h.program.dispose();
		}
		handles.clear();
		if (fallback != null) fallback.dispose();
	}
}
