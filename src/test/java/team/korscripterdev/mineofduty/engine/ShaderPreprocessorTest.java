package team.korscripterdev.mineofduty.engine;

import org.junit.jupiter.api.Test;
import team.korscripterdev.mineofduty.TestResources;
import team.korscripterdev.mineofduty.engine.shader.ShaderPreprocessor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShaderPreprocessorTest {
	@Test
	void expandsIncludesOnceAndInjectsDefines() throws IOException {
		Map<String, String> files = Map.of(
				"main.frag", "#version 150 core\n#include \"a.glsl\"\n#include \"b.glsl\"\nvoid main(){}\n",
				"a.glsl", "#include \"b.glsl\"\nfloat a;\n",
				"b.glsl", "float b;\n");
		ShaderPreprocessor pp = new ShaderPreprocessor(files::get);
		Map<String, String> defs = new LinkedHashMap<>();
		defs.put("SHADOW", "");
		defs.put("STEPS", "8");
		String src = pp.process("main.frag", defs).source();
		assertTrue(src.startsWith("#version 150 core\n"));
		assertTrue(src.contains("#define SHADOW\n"));
		assertTrue(src.contains("#define STEPS 8\n"));
		assertEquals(1, src.split("float b;", -1).length - 1, "b.glsl is included once");
	}

	@Test
	void detectsCircularIncludes() {
		Map<String, String> files = Map.of("x.glsl", "#include \"y.glsl\"\n", "y.glsl", "#include \"x.glsl\"\n");
		ShaderPreprocessor pp = new ShaderPreprocessor(files::get);
		assertThrows(IOException.class, () -> pp.process("x.glsl", Map.of()));
	}

	@Test
	void everyShippedShaderResolvesItsIncludes() throws IOException {
		Path dir = TestResources.asset("shaders");
		ShaderPreprocessor pp = new ShaderPreprocessor(p -> {
			Path f = dir.resolve(p);
			if (!Files.isRegularFile(f)) throw new IOException("missing include " + p);
			return Files.readString(f, StandardCharsets.UTF_8);
		});
		List<Path> stages;
		try (Stream<Path> s = Files.walk(dir)) {
			stages = s.filter(p -> p.toString().endsWith(".vert") || p.toString().endsWith(".frag")).toList();
		}
		assertFalse(stages.isEmpty());
		for (Path f : stages) {
			String rel = dir.relativize(f).toString().replace('\\', '/');
			assertTrue(pp.process(rel, Map.of()).source().contains("main"), rel);
		}
	}
}
