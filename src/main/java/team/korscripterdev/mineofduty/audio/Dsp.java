package team.korscripterdev.mineofduty.audio;

/**
 * Small synthesis toolkit used to build every sound procedurally: deterministic noise, oscillators,
 * envelopes, biquad filters, a Freeverb-style reverb, formant voices and loop folding.
 */
final class Dsp {
	static final float TAU = (float) (Math.PI * 2);

	private Dsp() {
	}

	// ---------------------------------------------------------------- noise

	/** Deterministic xorshift noise so the same build always produces the same sounds. */
	static final class Rand {
		private long s;

		Rand(long seed) {
			s = seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
			if (s == 0) s = 1;
		}

		/** Uniform in [-1, 1). */
		float white() {
			s ^= s << 13;
			s ^= s >>> 7;
			s ^= s << 17;
			return ((s >>> 40) / (float) (1L << 24)) * 2f - 1f;
		}

		/** Uniform in [0, 1). */
		float unit() {
			return white() * 0.5f + 0.5f;
		}

		float range(float a, float b) {
			return a + unit() * (b - a);
		}

		int pick(int n) {
			return Math.min(n - 1, (int) (unit() * n));
		}
	}

	/** Pink-ish noise (Paul Kellet's economy filter). */
	static final class Pink {
		private final Rand r;
		private float b0, b1, b2;

		Pink(long seed) {
			r = new Rand(seed);
		}

		float next() {
			float w = r.white();
			b0 = 0.99765f * b0 + w * 0.0990460f;
			b1 = 0.96300f * b1 + w * 0.2965164f;
			b2 = 0.57000f * b2 + w * 1.0526913f;
			return (b0 + b1 + b2 + w * 0.1848f) * 0.2f;
		}
	}

	/** Brown noise (integrated white, leaky). */
	static final class Brown {
		private final Rand r;
		private float v;

		Brown(long seed) {
			r = new Rand(seed);
		}

		float next() {
			v = (v + r.white() * 0.02f) * 0.998f;
			return v * 3.5f;
		}
	}

	// ---------------------------------------------------------------- oscillators

	static float sine(float phase) {
		return (float) Math.sin(phase * TAU);
	}

	/** Band-limited sawtooth (PolyBLEP). {@code phase} in [0,1), {@code dt} = freq / sampleRate. */
	static float saw(float phase, float dt) {
		float v = 2f * phase - 1f;
		return v - blep(phase, dt);
	}

	static float square(float phase, float dt) {
		float v = phase < 0.5f ? 1f : -1f;
		v += blep(phase, dt);
		v -= blep((phase + 0.5f) % 1f, dt);
		return v;
	}

	static float triangle(float phase) {
		return 1f - 4f * Math.abs(phase - 0.5f);
	}

	private static float blep(float t, float dt) {
		if (t < dt) {
			t /= dt;
			return t + t - t * t - 1f;
		} else if (t > 1f - dt) {
			t = (t - 1f) / dt;
			return t * t + t + t + 1f;
		}
		return 0f;
	}

	// ---------------------------------------------------------------- envelopes

	/** Attack-decay-sustain-release; {@code gate} is how long the note is held. */
	static float adsr(float t, float a, float d, float s, float r, float gate) {
		if (t < 0) return 0;
		float v;
		if (t < a) v = t / a;
		else if (t < a + d) v = 1f - (1f - s) * ((t - a) / d);
		else v = s;
		if (t > gate) {
			float rt = (t - gate) / r;
			if (rt >= 1) return 0;
			float atGate = gate < a ? gate / a : (gate < a + d ? 1f - (1f - s) * ((gate - a) / d) : s);
			v = atGate * (1f - rt);
		}
		return v;
	}

	/** Fast attack, exponential decay. */
	static float pluck(float t, float attack, float tau) {
		if (t < 0) return 0;
		if (t < attack) return t / attack;
		return (float) Math.exp(-(t - attack) / tau);
	}

	static float smoothstep(float e0, float e1, float x) {
		float t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
		return t * t * (3 - 2 * t);
	}

	static float midi(float note) {
		return 440f * (float) Math.pow(2, (note - 69) / 12f);
	}

	// ---------------------------------------------------------------- filters

	/** Transposed direct form II biquad (RBJ cookbook coefficients). */
	static final class Biquad {
		private float b0, b1, b2, a1, a2, z1, z2;

		static Biquad lowpass(int sr, float f, float q) {
			Biquad b = new Biquad();
			b.setLowpass(sr, f, q);
			return b;
		}

		static Biquad highpass(int sr, float f, float q) {
			Biquad b = new Biquad();
			b.setHighpass(sr, f, q);
			return b;
		}

		static Biquad bandpass(int sr, float f, float q) {
			Biquad b = new Biquad();
			b.setBandpass(sr, f, q);
			return b;
		}

		void setLowpass(int sr, float f, float q) {
			double w = 2 * Math.PI * clampFreq(f, sr) / sr, c = Math.cos(w), al = Math.sin(w) / (2 * q), a0 = 1 + al;
			set((1 - c) / 2 / a0, (1 - c) / a0, (1 - c) / 2 / a0, -2 * c / a0, (1 - al) / a0);
		}

		void setHighpass(int sr, float f, float q) {
			double w = 2 * Math.PI * clampFreq(f, sr) / sr, c = Math.cos(w), al = Math.sin(w) / (2 * q), a0 = 1 + al;
			set((1 + c) / 2 / a0, -(1 + c) / a0, (1 + c) / 2 / a0, -2 * c / a0, (1 - al) / a0);
		}

		void setBandpass(int sr, float f, float q) {
			double w = 2 * Math.PI * clampFreq(f, sr) / sr, c = Math.cos(w), al = Math.sin(w) / (2 * q), a0 = 1 + al;
			set(al / a0, 0, -al / a0, -2 * c / a0, (1 - al) / a0);
		}

		private static double clampFreq(float f, int sr) {
			return Math.max(10, Math.min(sr * 0.45, f));
		}

		private void set(double b0, double b1, double b2, double a1, double a2) {
			this.b0 = (float) b0;
			this.b1 = (float) b1;
			this.b2 = (float) b2;
			this.a1 = (float) a1;
			this.a2 = (float) a2;
		}

		float process(float x) {
			float y = b0 * x + z1;
			z1 = b1 * x - a1 * y + z2;
			z2 = b2 * x - a2 * y;
			return y;
		}
	}

	/** One-pole lowpass, cheap smoothing. */
	static final class OnePole {
		private final float a;
		private float y;

		OnePole(int sr, float f) {
			a = (float) Math.exp(-2 * Math.PI * f / sr);
		}

		float process(float x) {
			y = x * (1 - a) + y * a;
			return y;
		}
	}

	// ---------------------------------------------------------------- reverb

	/** Freeverb-style mono reverb; returns dry+wet with an added tail of {@code tailSec}. */
	static float[] reverb(float[] in, int sr, float room, float damp, float wet, float tailSec) {
		int tail = (int) (tailSec * sr);
		float[] out = new float[in.length + tail];
		float scale = sr / 44100f;
		int[] combs = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
		int[] alls = {556, 441, 341, 225};
		float[][] cb = new float[combs.length][];
		int[] ci = new int[combs.length];
		float[] cf = new float[combs.length];
		for (int i = 0; i < combs.length; i++) cb[i] = new float[Math.max(1, (int) (combs[i] * scale))];
		float[][] ab = new float[alls.length][];
		int[] ai = new int[alls.length];
		for (int i = 0; i < alls.length; i++) ab[i] = new float[Math.max(1, (int) (alls[i] * scale))];
		float fb = 0.7f + room * 0.28f, d1 = damp * 0.4f, d2 = 1 - d1;
		for (int n = 0; n < out.length; n++) {
			float x = n < in.length ? in[n] : 0f;
			float acc = 0;
			float inp = x * 0.015f;
			for (int i = 0; i < combs.length; i++) {
				float o = cb[i][ci[i]];
				cf[i] = o * d2 + cf[i] * d1;
				cb[i][ci[i]] = inp + cf[i] * fb;
				if (++ci[i] >= cb[i].length) ci[i] = 0;
				acc += o;
			}
			for (int i = 0; i < alls.length; i++) {
				float bo = ab[i][ai[i]];
				float o = -acc + bo;
				ab[i][ai[i]] = acc + bo * 0.5f;
				if (++ai[i] >= ab[i].length) ai[i] = 0;
				acc = o;
			}
			out[n] = x + acc * wet * 3f;
		}
		return out;
	}

	// ---------------------------------------------------------------- voices

	/** Formant frequencies (F1, F2, F3) for the vowels a, e, i, o, u. */
	static final float[][] VOWELS = {{800, 1150, 2900}, {480, 1900, 2600}, {300, 2300, 3000}, {450, 800, 2830}, {325, 700, 2530}};

	/**
	 * Formant voice: a glottal pulse train through three resonators. {@code f0} and {@code vowelMix}
	 * are sampled per output sample so pitch and vowel can glide.
	 */
	static float[] formant(int sr, float seconds, java.util.function.IntToDoubleFunction f0, int vowelA, int vowelB,
			java.util.function.IntToDoubleFunction vowelMix, float breath, long seed) {
		int n = (int) (seconds * sr);
		float[] out = new float[n];
		Rand r = new Rand(seed);
		Biquad[] f = {new Biquad(), new Biquad(), new Biquad()};
		float phase = 0;
		float[] gains = {1f, 0.55f, 0.28f};
		for (int i = 0; i < n; i++) {
			float freq = (float) f0.applyAsDouble(i);
			phase += freq / sr;
			if (phase >= 1) phase -= 1;
			// Rosenberg-like glottal pulse
			float g = phase < 0.4f ? 0.5f * (1 - (float) Math.cos(Math.PI * phase / 0.4f)) : (phase < 0.56f ? (float) Math.cos(Math.PI * (phase - 0.4f) / 0.32f) : 0f);
			float src = (g - 0.3f) + r.white() * breath;
			float mix = (float) vowelMix.applyAsDouble(i);
			float y = 0;
			if ((i & 31) == 0) {
				for (int k = 0; k < 3; k++) {
					float fk = VOWELS[vowelA][k] * (1 - mix) + VOWELS[vowelB][k] * mix;
					f[k].setBandpass(sr, fk, 6f + k * 2f);
				}
			}
			for (int k = 0; k < 3; k++) y += f[k].process(src) * gains[k];
			out[i] = y;
		}
		return out;
	}

	// ---------------------------------------------------------------- utilities

	static void normalize(float[] x, float peak) {
		float m = 0;
		for (float v : x) m = Math.max(m, Math.abs(v));
		if (m < 1e-6f) return;
		float k = peak / m;
		for (int i = 0; i < x.length; i++) x[i] *= k;
	}

	static void fade(float[] x, int sr, float inSec, float outSec) {
		int a = Math.min(x.length, (int) (inSec * sr)), b = Math.min(x.length, (int) (outSec * sr));
		for (int i = 0; i < a; i++) x[i] *= i / (float) a;
		for (int i = 0; i < b; i++) x[x.length - 1 - i] *= i / (float) b;
	}

	/** Adds {@code src} into {@code dst} at {@code offset} samples with gain. */
	static void mix(float[] dst, float[] src, int offset, float gain) {
		for (int i = 0; i < src.length; i++) {
			int j = offset + i;
			if (j < 0) continue;
			if (j >= dst.length) break;
			dst[j] += src[i] * gain;
		}
	}

	/**
	 * Seamless loop for musical material: whatever was rendered past {@code loopLen} (note releases,
	 * reverb) is added back onto the start, so the end flows into the beginning.
	 */
	static float[] foldTail(float[] x, int loopLen) {
		float[] out = new float[loopLen];
		System.arraycopy(x, 0, out, 0, Math.min(x.length, loopLen));
		for (int i = loopLen; i < x.length; i++) out[(i - loopLen) % loopLen] += x[i];
		return out;
	}

	/**
	 * Seamless loop for noise beds: render {@code loopLen + cross} samples; the first {@code cross}
	 * samples become an equal-power crossfade from the material after the loop point, so sample
	 * {@code loopLen-1} continues directly into sample 0.
	 */
	static float[] loopCrossfade(float[] x, int loopLen, int channels, int sr, float crossSec) {
		int cross = Math.min(loopLen / 3, (int) (crossSec * sr) * channels);
		cross -= cross % channels;
		cross = Math.min(cross, x.length - loopLen);
		float[] out = new float[loopLen];
		System.arraycopy(x, 0, out, 0, loopLen);
		for (int i = 0; i < cross; i++) {
			float t = (i / channels) / (float) Math.max(1, cross / channels);
			float in = (float) Math.sin(t * Math.PI / 2), outGain = (float) Math.cos(t * Math.PI / 2);
			out[i] = x[i] * in + x[loopLen + i] * outGain;
		}
		return out;
	}

	static short[] toPcm(float[] x) {
		short[] s = new short[x.length];
		for (int i = 0; i < x.length; i++) {
			float v = x[i];
			// gentle soft clip so loud mixes never wrap
			if (v > 0.95f) v = 0.95f + (float) Math.tanh((v - 0.95f) * 4f) * 0.04f;
			else if (v < -0.95f) v = -0.95f + (float) Math.tanh((v + 0.95f) * 4f) * 0.04f;
			s[i] = (short) Math.round(Math.max(-1f, Math.min(1f, v)) * 32767f);
		}
		return s;
	}
}
