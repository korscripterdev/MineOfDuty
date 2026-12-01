package team.korscripterdev.mineofduty.engine.shader;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Expands {@code #include "file"} directives (each file once per program) and injects {@code #define}s
 * right after the {@code #version} line. Source files are identified by index in the error map so GLSL
 * compiler messages can be traced back to the original file and line.
 */
public final class ShaderPreprocessor {
	public interface SourceLoader {
		String load(String path) throws IOException;
	}

	public record Result(String source, List<String> files) {
	}

	private final SourceLoader loader;

	public ShaderPreprocessor(SourceLoader loader) {
		this.loader = loader;
	}

	public Result process(String path, Map<String, String> defines) throws IOException {
		Map<String, Integer> fileIds = new LinkedHashMap<>();
		StringBuilder out = new StringBuilder();
		Set<String> included = new HashSet<>();
		Deque<String> stack = new ArrayDeque<>();
		String root = loader.load(path);
		String[] lines = root.split("\\R", -1);
		int startLine = 0;
		if (lines.length > 0 && lines[0].trim().startsWith("#version")) {
			out.append(lines[0].trim()).append('\n');
			startLine = 1;
		} else {
			out.append("#version 150 core\n");
		}
		for (Map.Entry<String, String> d : defines.entrySet()) {
			out.append("#define ").append(d.getKey());
			if (d.getValue() != null && !d.getValue().isEmpty()) out.append(' ').append(d.getValue());
			out.append('\n');
		}
		fileIds.put(path, 0);
		stack.push(path);
		out.append("#line ").append(startLine + 1).append(" 0\n");
		append(lines, startLine, path, out, included, stack, fileIds);
		return new Result(out.toString(), List.copyOf(fileIds.keySet()));
	}

	private void append(String[] lines, int from, String file, StringBuilder out, Set<String> included, Deque<String> stack, Map<String, Integer> fileIds) throws IOException {
		int fileId = fileIds.get(file);
		for (int i = from; i < lines.length; i++) {
			String t = lines[i].trim();
			if (t.startsWith("#include")) {
				int a = t.indexOf('"'), b = t.lastIndexOf('"');
				if (a < 0 || b <= a) throw new IOException(file + ":" + (i + 1) + ": malformed #include");
				String inc = resolve(file, t.substring(a + 1, b));
				if (stack.contains(inc)) throw new IOException(file + ":" + (i + 1) + ": circular #include of " + inc);
				if (included.add(inc)) {
					fileIds.putIfAbsent(inc, fileIds.size());
					stack.push(inc);
					out.append("#line 1 ").append(fileIds.get(inc)).append('\n');
					append(loader.load(inc).split("\\R", -1), 0, inc, out, included, stack, fileIds);
					stack.pop();
				}
				out.append("#line ").append(i + 2).append(' ').append(fileId).append('\n');
			} else if (t.startsWith("#version")) {
				out.append("// ").append(t).append('\n');
			} else {
				out.append(lines[i]).append('\n');
			}
		}
	}

	/** Includes are relative to the including file's directory unless they start with '/'. */
	static String resolve(String from, String inc) {
		if (inc.startsWith("/")) return inc.substring(1);
		int slash = from.lastIndexOf('/');
		String base = slash >= 0 ? from.substring(0, slash + 1) : "";
		String joined = base + inc;
		Deque<String> parts = new ArrayDeque<>();
		for (String p : joined.split("/")) {
			if (p.isEmpty() || p.equals(".")) continue;
			if (p.equals("..")) {
				if (!parts.isEmpty()) parts.removeLast();
			} else {
				parts.addLast(p);
			}
		}
		return String.join("/", parts);
	}

	/** Rewrites "0(12) : error" style references using the file table returned by {@link #process}. */
	public static String annotateLog(String log, List<String> files, Function<Integer, String> fallback) {
		if (log == null) return "";
		StringBuilder sb = new StringBuilder();
		for (String line : log.split("\\R")) {
			String annotated = line;
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(?:ERROR: )?(\\d+)[:(](\\d+)\\)?").matcher(line.trim());
			if (m.find()) {
				int id = Integer.parseInt(m.group(1));
				String name = id < files.size() ? files.get(id) : fallback.apply(id);
				annotated = name + ":" + m.group(2) + " -> " + line.trim();
			}
			sb.append(annotated).append('\n');
		}
		return sb.toString();
	}
}
