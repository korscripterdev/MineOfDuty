package team.korscripterdev.mineofduty.save;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveManagerTest {
	private static SaveData sample(double hours) {
		SaveData d = new SaveData();
		d.totalHours = hours;
		d.playSeconds = 123;
		d.discovered.add("camp");
		d.locationKey = "region.camp";
		return d;
	}

	@Test
	void roundTrip(@TempDir Path dir) throws Exception {
		SaveManager m = new SaveManager(dir.resolve("saves"), dir.resolve("backups"));
		m.save("slot1", sample(12.5));
		SaveData d = m.load("slot1");
		assertEquals(12.5, d.totalHours);
		assertEquals("slot1", d.slotName);
		assertTrue(d.discovered.contains("camp"));
		assertEquals(1, m.list().size());
	}

	@Test
	void corruptSaveFallsBackToBackup(@TempDir Path dir) throws Exception {
		SaveManager m = new SaveManager(dir.resolve("saves"), dir.resolve("backups"));
		m.save("slot", sample(1));
		m.save("slot", sample(2));
		Path f = dir.resolve("saves").resolve("slot" + SaveManager.EXT);
		String text = Files.readString(f, StandardCharsets.UTF_8);
		Files.writeString(f, text.replace("totalHours", "totalHourz"), StandardCharsets.UTF_8);
		assertEquals(1.0, m.load("slot").totalHours, "checksum mismatch must fall back to the previous save");
	}

	@Test
	void corruptWithoutBackupFails(@TempDir Path dir) throws Exception {
		SaveManager m = new SaveManager(dir.resolve("saves"), dir.resolve("backups"));
		m.save("only", sample(1));
		Files.writeString(dir.resolve("saves").resolve("only" + SaveManager.EXT), "{not json", StandardCharsets.UTF_8);
		assertThrows(SaveManager.SaveException.class, () -> m.load("only"));
	}

	@Test
	void rejectsUnsafeSlotNames(@TempDir Path dir) {
		SaveManager m = new SaveManager(dir.resolve("saves"), dir.resolve("backups"));
		assertThrows(Exception.class, () -> m.save("../escape", sample(1)));
		assertFalse(Files.exists(dir.resolve("escape" + SaveManager.EXT)));
	}

	@Test
	void renameCopyDelete(@TempDir Path dir) throws Exception {
		SaveManager m = new SaveManager(dir.resolve("saves"), dir.resolve("backups"));
		m.save("a", sample(3));
		m.copy("a", "b");
		m.rename("a", "c");
		assertFalse(m.exists("a"));
		assertTrue(m.exists("b"));
		assertTrue(m.exists("c"));
		m.delete("b");
		assertFalse(m.exists("b"));
	}
}
