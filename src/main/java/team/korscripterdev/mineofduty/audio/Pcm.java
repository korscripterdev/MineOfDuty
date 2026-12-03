package team.korscripterdev.mineofduty.audio;

/** 16-bit PCM audio kept in memory so buffers can be re-uploaded when the audio device changes. */
public final class Pcm {
	public final String name;
	public final short[] samples;
	public final int sampleRate;
	public final int channels;

	public Pcm(String name, short[] samples, int sampleRate, int channels) {
		if (channels != 1 && channels != 2) throw new IllegalArgumentException("channels must be 1 or 2");
		this.name = name;
		this.samples = samples;
		this.sampleRate = sampleRate;
		this.channels = channels;
	}

	public float seconds() {
		return samples.length / (float) (sampleRate * channels);
	}

	public int frames() {
		return samples.length / channels;
	}

	/** Peak absolute amplitude in 0..1. */
	public float peak() {
		int m = 0;
		for (short s : samples) m = Math.max(m, Math.abs((int) s));
		return m / 32767f;
	}

	/** Root mean square level in 0..1. */
	public float rms() {
		double sum = 0;
		for (short s : samples) sum += (double) s * s;
		return (float) (Math.sqrt(sum / Math.max(1, samples.length)) / 32767.0);
	}
}
