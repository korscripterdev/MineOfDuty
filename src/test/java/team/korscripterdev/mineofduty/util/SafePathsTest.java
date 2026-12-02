package team.korscripterdev.mineofduty.util;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafePathsTest {
	@Test
	void rejectsTraversalAndReservedNames() {
		assertTrue(SafePaths.isSafeName("slot_1"));
		assertFalse(SafePaths.isSafeName(".."));
		assertFalse(SafePaths.isSafeName("../evil"));
		assertFalse(SafePaths.isSafeName("a/b"));
		assertFalse(SafePaths.isSafeName("CON"));
		assertFalse(SafePaths.isSafeName("nul.txt"));
		assertFalse(SafePaths.isSafeName(""));
	}

	@Test
	void resolveInsideStaysInBase() {
		Path base = Path.of("build", "tmp", "safe");
		assertTrue(SafePaths.resolveInside(base, "a.mods").startsWith(base.toAbsolutePath().normalize()));
		assertThrows(IllegalArgumentException.class, () -> SafePaths.resolveInside(base, "../escape.mods"));
	}

	@Test
	void sanitizeProducesSafeNames() {
		assertEquals("my_save", SafePaths.sanitize("my save"));
		assertEquals("unnamed", SafePaths.sanitize(""));
		assertTrue(SafePaths.isSafeName(SafePaths.sanitize("../../etc/passwd")));
	}

	@Test
	void resourceReferences() {
		assertTrue(SafePaths.isSafeResourceRef("textures/brick.png"));
		assertFalse(SafePaths.isSafeResourceRef("../secret"));
		assertFalse(SafePaths.isSafeResourceRef("/abs/path"));
	}
}
