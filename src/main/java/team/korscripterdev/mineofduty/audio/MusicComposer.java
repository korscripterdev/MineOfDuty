package team.korscripterdev.mineofduty.audio;

/**
 * Composes the score procedurally: seamless stereo loops for each mood (menu, day, night, danger, boss,
 * ending, restored world) from pads, plucked strings, bells, bass, drums and a formant choir.
 * The note choices are seeded, so the music is the same every launch.
 */
final class MusicComposer {
	private static final int SR = SoundBank.MUSIC_RATE;
	private static final float TAIL = 4f;

	private final float[] left, right;
	private final int loopLen;
	private final float spb;
	private final Dsp.Rand rand;

	private MusicComposer(float bpm, int bars, long seed) {
		spb = 60f / bpm;
		loopLen = (int) (bars * 4 * spb * SR);
		int n = loopLen + (int) (TAIL * SR);
		left = new float[n];
		right = new float[n];
		rand = new Dsp.Rand(seed);
	}

	// chords as MIDI notes (voiced around middle C) and bass roots
	private static final int[] AM = {57, 60, 64}, F = {53, 57, 60}, C = {55, 60, 64}, G = {55, 59, 62}, DM = {57, 62, 65}, BB = {58, 62, 65}, E = {56, 59, 64}, A = {57, 61, 64};
	private static final int AM_B = 45, F_B = 41, C_B = 36, G_B = 43, DM_B = 38, BB_B = 34, E_B = 40, A_B = 45;

	/** One job per track so they can be composed in parallel. */
	static java.util.List<java.util.function.Consumer<SoundBank>> tracks() {
		return java.util.List.of(MusicComposer::menu, MusicComposer::day, MusicComposer::night, MusicComposer::danger, MusicComposer::boss,
				MusicComposer::ending, MusicComposer::restored);
	}

	// ---------------------------------------------------------------- tracks

	private static void menu(SoundBank bank) {
		MusicComposer m = new MusicComposer(70, 16, 11);
		int[][] prog = {AM, F, C, G};
		int[] bass = {AM_B, F_B, C_B, G_B};
		int[] penta = {69, 72, 74, 76, 79, 81};
		for (int bar = 0; bar < 16; bar += 2) {
			int c = (bar / 2) % 4;
			float t = m.beat(bar * 4);
			m.pad(prog[c], t, m.beat(8), 1100, 0.5f);
			m.bass(bass[c] + 12, t, m.beat(8), 0.25f);
		}
		for (int beat = 0; beat < 64; beat++) {
			if (m.rand.unit() < 0.35f) m.pluck(penta[m.rand.pick(penta.length)], m.beat(beat), 0.35f, m.rand.range(-0.4f, 0.4f));
			if (m.rand.unit() < 0.08f) m.bell(penta[m.rand.pick(penta.length)] + 12, m.beat(beat), 0.15f, m.rand.range(-0.6f, 0.6f));
		}
		m.finish(bank, "music_menu", 0.45f, 0.35f);
	}

	private static void day(SoundBank bank) {
		MusicComposer m = new MusicComposer(76, 16, 12);
		int[][] prog = {C, G, AM, F};
		int[] bass = {C_B, G_B, AM_B, F_B};
		for (int bar = 0; bar < 16; bar++) {
			int c = (bar / 2) % 4;
			if (bar % 2 == 0) m.pad(prog[c], m.beat(bar * 4), m.beat(8), 1600, 0.4f);
			m.bass(bass[c] + 12, m.beat(bar * 4), m.beat(1.5f), 0.45f);
			m.bass(bass[c] + 12, m.beat(bar * 4 + 2), m.beat(1.5f), 0.35f);
			for (int e = 0; e < 8; e++) {
				int[] ch = prog[c];
				int note = ch[e % 3] + 12 + (e >= 6 ? 12 : 0);
				m.pluck(note, m.beat(bar * 4 + e * 0.5f), e % 2 == 0 ? 0.25f : 0.17f, (e % 3 - 1) * 0.35f);
			}
		}
		m.finish(bank, "music_day", 0.4f, 0.3f);
	}

	private static void night(SoundBank bank) {
		MusicComposer m = new MusicComposer(60, 12, 13);
		int[][] prog = {DM, BB, DM, C};
		for (int bar = 0; bar < 12; bar += 3) {
			int c = (bar / 3) % 4;
			m.pad(prog[c], m.beat(bar * 4), m.beat(12), 700, 0.55f);
		}
		m.drone(Dsp.midi(DM_B), 0, m.loopLen / (float) SR + 2f, 0.3f);
		int[] penta = {74, 77, 79, 81, 84};
		for (int beat = 0; beat < 48; beat++) {
			if (m.rand.unit() < 0.12f) m.bell(penta[m.rand.pick(penta.length)], m.beat(beat), 0.2f, m.rand.range(-0.6f, 0.6f));
		}
		m.finish(bank, "music_night", 0.6f, 0.45f);
	}

	private static void danger(SoundBank bank) {
		MusicComposer m = new MusicComposer(112, 24, 14);
		int[][] prog = {AM, F, DM, E};
		int[] bass = {AM_B, F_B, DM_B, E_B};
		for (int bar = 0; bar < 24; bar++) {
			int c = (bar / 2) % 4;
			if (bar % 2 == 0) {
				m.pad(prog[c], m.beat(bar * 4), m.beat(8), 900, 0.25f);
				m.lead(prog[c][2] + 12, m.beat(bar * 4), m.beat(8), 0.1f);
			}
			for (int s = 0; s < 16; s++) m.bass(bass[c], m.beat(bar * 4 + s * 0.25f), m.beat(0.2f), s % 4 == 0 ? 0.5f : 0.3f);
			m.kick(m.beat(bar * 4), 0.8f);
			m.kick(m.beat(bar * 4 + 2), 0.7f);
			if (bar % 4 == 3) m.kick(m.beat(bar * 4 + 3.5f), 0.5f);
			for (int e = 0; e < 8; e++) m.hat(m.beat(bar * 4 + e * 0.5f), e % 2 == 0 ? 0.25f : 0.15f);
		}
		m.finish(bank, "music_danger", 0.25f, 0.25f);
	}

	private static void boss(SoundBank bank) {
		MusicComposer m = new MusicComposer(124, 24, 15);
		int[][] prog = {DM, BB, C, A};
		int[] bass = {DM_B, BB_B, C_B, A_B};
		for (int bar = 0; bar < 24; bar++) {
			int c = (bar / 2) % 4;
			if (bar % 2 == 0) m.pad(prog[c], m.beat(bar * 4), m.beat(8), 1300, 0.3f);
			m.stab(prog[c], m.beat(bar * 4), 0.25f);
			for (int e = 0; e < 8; e++) m.bass(bass[c] + (e % 2 == 1 ? 12 : 0), m.beat(bar * 4 + e * 0.5f), m.beat(0.4f), 0.45f);
			for (int b = 0; b < 4; b++) m.kick(m.beat(bar * 4 + b), 0.8f);
			m.snare(m.beat(bar * 4 + 1), 0.5f);
			m.snare(m.beat(bar * 4 + 3), 0.5f);
			for (int s = 0; s < 16; s++) m.hat(m.beat(bar * 4 + s * 0.25f), s % 2 == 0 ? 0.2f : 0.1f);
		}
		m.finish(bank, "music_boss", 0.25f, 0.25f);
	}

	private static void ending(SoundBank bank) {
		MusicComposer m = new MusicComposer(72, 16, 16);
		int[][] prog = {C, G, AM, F, C, G, F, C};
		int[] bass = {C_B, G_B, AM_B, F_B, C_B, G_B, F_B, C_B};
		for (int bar = 0; bar < 16; bar += 2) {
			int c = bar / 2;
			float t = m.beat(bar * 4);
			float progress = bar / 16f;
			m.pad(prog[c], t, m.beat(8), 800 + 1700 * progress, 0.4f);
			m.bass(bass[c] + 12, t, m.beat(8), 0.3f);
			m.choir(prog[c], t, m.beat(8), 0.12f + 0.2f * progress);
			if (bar >= 8) {
				for (int k = 0; k < 8; k++) m.bell(prog[c][k % 3] + 24, m.beat(bar * 4 + k), 0.12f, (k % 3 - 1) * 0.5f);
			}
		}
		m.finish(bank, "music_ending", 0.55f, 0.4f);
	}

	private static void restored(SoundBank bank) {
		MusicComposer m = new MusicComposer(84, 16, 17);
		int[][] prog = {F, C, G, AM};
		int[] bass = {F_B, C_B, G_B, AM_B};
		for (int bar = 0; bar < 16; bar++) {
			int c = (bar / 2) % 4;
			if (bar % 2 == 0) m.pad(prog[c], m.beat(bar * 4), m.beat(8), 2200, 0.35f);
			m.bass(bass[c] + 12, m.beat(bar * 4), m.beat(3), 0.4f);
			for (int e = 0; e < 8; e++) m.pluck(prog[c][(e * 2) % 3] + 12 + (e % 4 == 3 ? 12 : 0), m.beat(bar * 4 + e * 0.5f), 0.22f, (e % 2 == 0 ? -0.3f : 0.3f));
			if (bar % 4 == 1) m.bell(prog[c][2] + 24, m.beat(bar * 4 + 2), 0.15f, 0.4f);
		}
		m.finish(bank, "music_restored", 0.45f, 0.3f);
	}

	// ---------------------------------------------------------------- instruments

	private float beat(float b) {
		return b * spb;
	}

	private void add(int i, float v, float pan) {
		if (i < 0 || i >= left.length) return;
		float a = (pan + 1) * (float) Math.PI / 4;
		left[i] += v * (float) Math.cos(a);
		right[i] += v * (float) Math.sin(a);
	}

	/** Slow detuned-saw pad: one voice per chord tone, spread left and right. */
	private void pad(int[] chord, float start, float dur, float cutoff, float gain) {
		float release = 2f;
		int s = (int) (start * SR), n = (int) ((dur + release) * SR);
		for (int k = 0; k < chord.length; k++) {
			float f = Dsp.midi(chord[k]);
			float pan = (k - (chord.length - 1) / 2f) * 0.5f;
			Dsp.Biquad lpa = Dsp.Biquad.lowpass(SR, cutoff, 0.7f), lpb = Dsp.Biquad.lowpass(SR, cutoff, 0.7f);
			float pa = rand.unit(), pb = rand.unit();
			float fa = f * 0.996f, fb = f * 1.004f;
			for (int i = 0; i < n; i++) {
				float t = i / (float) SR;
				float env = Dsp.adsr(t, 1.5f, 1f, 0.8f, release, dur);
				if (env <= 0 && t > dur) break;
				pa = (pa + fa / SR) % 1f;
				pb = (pb + fb / SR) % 1f;
				float va = lpa.process(Dsp.saw(pa, fa / SR)), vb = lpb.process(Dsp.saw(pb, fb / SR));
				add(s + i, va * env * gain * 0.2f, pan - 0.3f);
				add(s + i, vb * env * gain * 0.2f, pan + 0.3f);
			}
		}
	}

	/** Karplus-Strong plucked string. */
	private void pluck(int note, float start, float gain, float pan) {
		float f = Dsp.midi(note);
		int period = Math.max(2, Math.round(SR / f));
		float[] line = new float[period];
		for (int i = 0; i < period; i++) line[i] = rand.white();
		int s = (int) (start * SR), n = (int) (1.6f * SR), idx = 0;
		Dsp.OnePole lp = new Dsp.OnePole(SR, 3500);
		for (int i = 0; i < n; i++) {
			float v = line[idx];
			int nx = (idx + 1) % period;
			line[idx] = (v + line[nx]) * 0.5f * 0.996f;
			idx = nx;
			float fadeOut = 1 - Dsp.smoothstep(1.3f, 1.6f, i / (float) SR);
			add(s + i, lp.process(v) * gain * fadeOut, pan);
		}
	}

	private void bell(int note, float start, float gain, float pan) {
		float f = Dsp.midi(note);
		float[] ratio = {1f, 2.0f, 3.0f, 4.2f};
		float[] amp = {1f, 0.4f, 0.2f, 0.1f};
		int s = (int) (start * SR), n = (int) (2.5f * SR);
		for (int i = 0; i < n; i++) {
			float t = i / (float) SR, v = 0;
			for (int k = 0; k < ratio.length; k++) {
				if (f * ratio[k] > SR * 0.45f) continue;
				v += Dsp.sine(f * ratio[k] * t) * amp[k] * (float) Math.exp(-t / (0.9f / (k + 1)));
			}
			add(s + i, v * gain * Math.min(1f, t / 0.003f), pan);
		}
	}

	private void bass(int note, float start, float dur, float gain) {
		float f = Dsp.midi(note);
		int s = (int) (start * SR), n = (int) ((dur + 0.15f) * SR);
		for (int i = 0; i < n; i++) {
			float t = i / (float) SR;
			float env = Dsp.adsr(t, 0.01f, 0.2f, 0.7f, 0.15f, dur);
			add(s + i, (Dsp.sine(f * t) + 0.3f * Dsp.triangle((f * 2 * t) % 1f)) * env * gain * 0.6f, 0);
		}
	}

	private void drone(float f, float start, float dur, float gain) {
		int s = (int) (start * SR), n = (int) (dur * SR);
		for (int i = 0; i < n; i++) {
			float t = i / (float) SR;
			add(s + i, (Dsp.sine(f * t) + 0.4f * Dsp.sine(f * 1.5f * t)) * gain * 0.4f * (0.8f + 0.2f * Dsp.sine(0.1f * t)), 0);
		}
	}

	private void lead(int note, float start, float dur, float gain) {
		float f = Dsp.midi(note);
		int s = (int) (start * SR), n = (int) ((dur + 0.5f) * SR);
		Dsp.Biquad lp = Dsp.Biquad.lowpass(SR, 2000, 0.7f);
		float ph = 0;
		for (int i = 0; i < n; i++) {
			float t = i / (float) SR;
			float fr = f * (1 + 0.004f * Dsp.sine(5 * t));
			ph = (ph + fr / SR) % 1f;
			add(s + i, lp.process(Dsp.saw(ph, fr / SR)) * Dsp.adsr(t, 0.6f, 0.5f, 0.7f, 0.5f, dur) * gain, 0.2f);
		}
	}

	private void stab(int[] chord, float start, float gain) {
		int s = (int) (start * SR), n = (int) (0.5f * SR);
		for (int note : chord) {
			float f = Dsp.midi(note);
			Dsp.Biquad lp = new Dsp.Biquad();
			float ph = rand.unit();
			for (int i = 0; i < n; i++) {
				float t = i / (float) SR;
				if ((i & 15) == 0) lp.setLowpass(SR, 400 + 3000 * (float) Math.exp(-t / 0.08), 0.9f);
				ph = (ph + f / SR) % 1f;
				add(s + i, lp.process(Dsp.saw(ph, f / SR)) * (float) Math.exp(-t / 0.18) * gain * 0.4f, 0);
			}
		}
	}

	private void choir(int[] chord, float start, float dur, float gain) {
		for (int k = 0; k < chord.length; k++) {
			float f = Dsp.midi(chord[k]);
			final float ff = f;
			float[] v = Dsp.formant(SR, dur + 1.5f, i -> ff * (1 + 0.006 * Math.sin(i / (double) SR * 2 * Math.PI * 5.2)), 0, 3,
					i -> 0.5 + 0.5 * Math.sin(i / (double) SR * 0.7), 0.05f, (long) (start * 1000) + k);
			int s = (int) (start * SR);
			float pan = (k - 1) * 0.6f;
			for (int i = 0; i < v.length; i++) {
				float t = i / (float) SR;
				add(s + i, v[i] * Dsp.adsr(t, 1.2f, 0.5f, 0.8f, 1.5f, dur) * gain, pan);
			}
		}
	}

	private void kick(float start, float gain) {
		int s = (int) (start * SR), n = (int) (0.35f * SR);
		float ph = 0;
		for (int i = 0; i < n; i++) {
			float t = i / (float) SR;
			ph += (45 + 75 * (float) Math.exp(-t / 0.04)) / SR;
			add(s + i, Dsp.sine(ph % 1f) * (float) Math.exp(-t / 0.12) * gain, 0);
		}
	}

	private void snare(float start, float gain) {
		int s = (int) (start * SR), n = (int) (0.25f * SR);
		Dsp.Biquad bp = Dsp.Biquad.bandpass(SR, 1800, 0.8f);
		for (int i = 0; i < n; i++) {
			float t = i / (float) SR;
			add(s + i, (bp.process(rand.white()) * (float) Math.exp(-t / 0.08) + Dsp.sine(180 * t) * (float) Math.exp(-t / 0.04) * 0.5f) * gain, 0.05f);
		}
	}

	private void hat(float start, float gain) {
		int s = (int) (start * SR), n = (int) (0.06f * SR);
		Dsp.Biquad hp = Dsp.Biquad.highpass(SR, 7000, 0.7f);
		for (int i = 0; i < n; i++) add(s + i, hp.process(rand.white()) * (float) Math.exp(-i / (0.015f * SR)) * gain * 0.5f, 0.3f);
	}

	// ---------------------------------------------------------------- mixdown

	private void finish(SoundBank bank, String name, float room, float wet) {
		float[] l = Dsp.reverb(left, SR, room, 0.5f, wet, 0f);
		float[] r = Dsp.reverb(right, SR, Math.min(0.98f, room + 0.03f), 0.5f, wet, 0f);
		float[] lf = Dsp.foldTail(l, loopLen), rf = Dsp.foldTail(r, loopLen);
		float[] inter = new float[loopLen * 2];
		for (int i = 0; i < loopLen; i++) {
			inter[i * 2] = lf[i];
			inter[i * 2 + 1] = rf[i];
		}
		bank.put(name, inter, SR, 2, 0.8f);
	}
}
