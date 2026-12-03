package team.korscripterdev.mineofduty.audio;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioMathTest {
	@Test
	void attenuationFallsOffAndReachesSilence() {
		assertEquals(1f, AudioEngine.attenuation(0.5f, 3f, 60f));
		assertEquals(1f, AudioEngine.attenuation(3f, 3f, 60f));
		float prev = 1f;
		for (float d = 3f; d < 60f; d += 0.5f) {
			float g = AudioEngine.attenuation(d, 3f, 60f);
			assertTrue(g <= prev + 1e-6f, "monotonic at " + d);
			prev = g;
		}
		assertEquals(0f, AudioEngine.attenuation(60f, 3f, 60f));
		assertEquals(0f, AudioEngine.attenuation(500f, 3f, 60f));
		assertEquals(0.5f, AudioEngine.attenuation(6f, 3f, 60f), 1e-6f);
	}

	@Test
	void wavHeaderIsValid() {
		Pcm p = new Pcm("t", new short[] {0, 1000, -1000, 32767}, 24000, 2);
		ByteBuffer b = ByteBuffer.wrap(WavWriter.encode(p)).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals("RIFF", new String(new byte[] {b.get(0), b.get(1), b.get(2), b.get(3)}));
		assertEquals(36 + 8, b.getInt(4));
		assertEquals(1, b.getShort(20));
		assertEquals(2, b.getShort(22));
		assertEquals(24000, b.getInt(24));
		assertEquals(24000 * 4, b.getInt(28));
		assertEquals(8, b.getInt(40));
		assertEquals(32767, b.getShort(50));
	}

	@Test
	void loopCrossfadeKeepsLengthAndContinuity() {
		int sr = 1000, loop = 1000;
		float[] x = new float[loop + 200];
		for (int i = 0; i < x.length; i++) x[i] = (float) Math.sin(i * 0.0371);
		float[] l = Dsp.loopCrossfade(x, loop, 1, sr, 0.2f);
		assertEquals(loop, l.length);
		// sample 0 continues from the last sample like an ordinary neighbouring pair
		assertTrue(Math.abs(l[0] - l[loop - 1]) < 0.05f);
	}
}
