package team.korscripterdev.mineofduty.audio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes PCM as a standard 16-bit WAV file (used to export the synthesized sounds for listening). */
public final class WavWriter {
	private WavWriter() {
	}

	public static byte[] encode(Pcm p) {
		int dataBytes = p.samples.length * 2;
		ByteBuffer b = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
		b.put(new byte[] {'R', 'I', 'F', 'F'}).putInt(36 + dataBytes).put(new byte[] {'W', 'A', 'V', 'E'});
		b.put(new byte[] {'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) p.channels).putInt(p.sampleRate)
				.putInt(p.sampleRate * p.channels * 2).putShort((short) (p.channels * 2)).putShort((short) 16);
		b.put(new byte[] {'d', 'a', 't', 'a'}).putInt(dataBytes);
		for (short s : p.samples) b.putShort(s);
		return b.array();
	}

	/** Writes every sound of the bank into {@code dir} as {@code <name>_<variant>.wav}. Returns the file count. */
	public static int exportAll(SoundBank bank, Path dir) throws IOException {
		Files.createDirectories(dir);
		int n = 0;
		for (String name : bank.names()) {
			int v = 0;
			for (Pcm p : bank.variants(name)) {
				Files.write(dir.resolve(name + "_" + (v++) + ".wav"), encode(p));
				n++;
			}
		}
		return n;
	}
}
