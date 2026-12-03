package team.korscripterdev.mineofduty.audio;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundBankTest {
	private static SoundBank bank;
	private static long millis;

	@BeforeAll
	static void generate() {
		long t0 = System.nanoTime();
		bank = SoundBank.generate();
		millis = (System.nanoTime() - t0) / 1_000_000;
		System.out.printf("sound bank: %d sounds, %.1f MB, %d ms%n", bank.all().size(), bank.bytes() / 1048576.0, millis);
	}

	@Test
	void everySoundTheGameUsesExists() {
		for (String name : List.of("shot", "impact", "reload", "dry_fire", "step_soft", "step_hard", "step_water", "land", "hurt", "bite", "down",
				"syringe", "pickup", "search", "page", "open", "elevator", "groan", "growl", "scream", "gurgle", "glimmer", "cure", "turn", "bell",
				"mirror", "pylon_hum", "pylon_break", "thunder", "boss_roar", "boss_phase", "orb_hum", "orb_hum_restored", "restoration", "ui_hover",
				"ui_click", "ui_back", "ui_notice", "ui_mission", "ui_objective", "ui_fail", "ui_open", "rain_loop", "storm_loop", "wind_loop",
				"crickets_loop", "forest_loop", "city_loop", "underground_loop", "campfire_loop", "water_loop", "bird", "voice", "music_menu",
				"music_day", "music_night", "music_danger", "music_boss", "music_ending", "music_restored")) {
			assertNotNull(bank.get(name), name);
		}
	}

	@Test
	void soundsAreAudibleAndNotClipped() {
		for (Pcm p : bank.all()) {
			assertTrue(p.peak() > 0.1f, p.name + " is nearly silent (peak " + p.peak() + ")");
			assertTrue(p.peak() <= 0.97f, p.name + " clips (peak " + p.peak() + ")");
			assertTrue(p.rms() > 0.003f, p.name + " has almost no energy");
		}
	}

	@Test
	void musicIsStereoAndLongEnough() {
		for (String n : bank.names()) {
			if (!n.startsWith("music_")) continue;
			Pcm p = bank.get(n);
			assertEquals(2, p.channels, n);
			assertTrue(p.seconds() > 30 && p.seconds() < 70, n + " length " + p.seconds());
		}
	}

	@Test
	void loopSeamsAreNoHarsherThanTheMaterial() {
		for (String n : bank.names()) {
			if (!n.endsWith("_loop") && !n.startsWith("music_") && !n.equals("pylon_hum") && !n.startsWith("orb_hum")) continue;
			Pcm p = bank.get(n);
			int ch = p.channels;
			for (int c = 0; c < ch; c++) {
				int frames = p.frames();
				float[] deltas = new float[frames - 1];
				for (int i = 0; i < frames - 1; i++) deltas[i] = Math.abs(p.samples[(i + 1) * ch + c] - p.samples[i * ch + c]);
				Arrays.sort(deltas);
				float p999 = deltas[(int) (deltas.length * 0.999)];
				float seam = Math.abs(p.samples[c] - p.samples[(frames - 1) * ch + c]);
				assertTrue(seam <= p999 + 64, n + " channel " + c + " has a click at the loop point (" + seam + " > " + p999 + ")");
			}
		}
	}

	/** Set MINEOFDUTY_EXPORT_SOUNDS to a folder to write every sound as WAV for listening. */
	@Test
	void exportWhenRequested() throws java.io.IOException {
		String dir = System.getenv("MINEOFDUTY_EXPORT_SOUNDS");
		if (dir == null || dir.isBlank()) return;
		int n = WavWriter.exportAll(bank, java.nio.file.Path.of(dir));
		assertEquals(bank.all().size(), n);
	}

	@Test
	void generationIsDeterministic() {
		SoundBank again = SoundBank.generate();
		assertEquals(Arrays.hashCode(bank.get("shot").samples), Arrays.hashCode(again.get("shot").samples));
		assertEquals(Arrays.hashCode(bank.get("music_menu").samples), Arrays.hashCode(again.get("music_menu").samples));
	}
}
