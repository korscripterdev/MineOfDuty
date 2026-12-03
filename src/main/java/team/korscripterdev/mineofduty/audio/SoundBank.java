package team.korscripterdev.mineofduty.audio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every sound in the game, synthesized at load time from code (no recorded or third-party audio).
 * Names map to one or more variants. Generation is deterministic and runs on a worker thread.
 */
public final class SoundBank {
	public static final int FX_RATE = 32000;
	public static final int AMB_RATE = 24000;
	public static final int MUSIC_RATE = 24000;

	private final Map<String, List<Pcm>> sounds = new LinkedHashMap<>();

	public static SoundBank generate() {
		SoundBank b = new SoundBank();
		List<Runnable> jobs = new ArrayList<>(List.of(b::weapon, b::foley, b::infected, b::story, b::ui, b::ambience, b::voice));
		for (java.util.function.Consumer<SoundBank> track : MusicComposer.tracks()) jobs.add(() -> track.accept(b));
		// each group is generated sequentially inside its job, so variant order stays deterministic
		jobs.parallelStream().forEach(Runnable::run);
		return b;
	}

	// ---------------------------------------------------------------- access

	public synchronized List<Pcm> variants(String name) {
		return sounds.getOrDefault(name, List.of());
	}

	public Pcm get(String name) {
		List<Pcm> l = sounds.get(name);
		return l == null || l.isEmpty() ? null : l.get(0);
	}

	public Pcm pick(String name, int salt) {
		List<Pcm> l = sounds.get(name);
		if (l == null || l.isEmpty()) return null;
		return l.get(Math.floorMod(salt, l.size()));
	}

	public boolean has(String name) {
		return sounds.containsKey(name);
	}

	public Set<String> names() {
		return Collections.unmodifiableSet(sounds.keySet());
	}

	public List<Pcm> all() {
		List<Pcm> out = new ArrayList<>();
		for (List<Pcm> l : sounds.values()) out.addAll(l);
		return out;
	}

	public long bytes() {
		long b = 0;
		for (Pcm p : all()) b += p.samples.length * 2L;
		return b;
	}

	void put(String name, float[] data, int sr, int channels, float peak) {
		Dsp.normalize(data, peak);
		short[] samples = Dsp.toPcm(data);
		synchronized (this) {
			List<Pcm> l = sounds.computeIfAbsent(name, k -> new ArrayList<>());
			l.add(new Pcm(name + "#" + l.size(), samples, sr, channels));
		}
	}

	private static float[] buf(float seconds, int sr) {
		return new float[Math.max(1, (int) (seconds * sr))];
	}

	// ---------------------------------------------------------------- building blocks

	private static void click(float[] out, int sr, float at, float gain, long seed) {
		Dsp.Rand r = new Dsp.Rand(seed);
		Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 2000, 0.7f);
		int s = (int) (at * sr);
		for (int i = 0; i < sr * 0.03f; i++) {
			int j = s + i;
			if (j >= out.length) break;
			float t = i / (float) sr;
			out[j] += (hp.process(r.white()) * (float) Math.exp(-t / 0.004) + Dsp.sine(3000 * t) * (float) Math.exp(-t / 0.01) * 0.4f) * gain;
		}
	}

	/** A bell-like tone (inharmonic partials with individual decays). */
	private static void bell(float[] out, int sr, float at, float freq, float dur, float gain) {
		float[] ratio = {1f, 2.0f, 3.0f, 4.2f, 5.4f};
		float[] amp = {1f, 0.5f, 0.25f, 0.15f, 0.08f};
		float[] dec = {1f, 0.6f, 0.4f, 0.25f, 0.15f};
		int s = (int) (at * sr), n = (int) (dur * sr);
		for (int i = 0; i < n; i++) {
			int j = s + i;
			if (j >= out.length) break;
			float t = i / (float) sr;
			float v = 0;
			for (int k = 0; k < ratio.length; k++) {
				float f = freq * ratio[k];
				if (f > sr * 0.45f) continue;
				v += Dsp.sine(f * t) * amp[k] * (float) Math.exp(-t / (dur * 0.35f * dec[k]));
			}
			v *= Math.min(1f, t / 0.002f);
			out[j] += v * gain;
		}
	}

	private static float[] reverb(float[] x, int sr, float room, float wet, float tail) {
		return Dsp.reverb(x, sr, room, 0.5f, wet, tail);
	}

	private static float[] drive(float[] x, float amount) {
		for (int i = 0; i < x.length; i++) x[i] = (float) Math.tanh(x[i] * amount);
		return x;
	}

	// ---------------------------------------------------------------- weapon

	private void weapon() {
		int sr = FX_RATE;
		for (int v = 0; v < 3; v++) {
			Dsp.Rand r = new Dsp.Rand(100 + v);
			float[] x = buf(0.9f, sr);
			float start = 1700 * (0.88f + v * 0.12f), dec = 0.032f + v * 0.004f;
			Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 2200, 0.7f);
			float ph = 0, sub = 0;
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float f = 180 + start * (float) Math.exp(-t / dec);
				ph += f / sr;
				sub += (70 + 25 * (float) Math.exp(-t / 0.05)) / sr;
				float tone = Dsp.sine(ph % 1f) * (float) Math.exp(-t / 0.09);
				float low = Dsp.sine(sub % 1f) * (float) Math.exp(-t / 0.12) * 0.8f;
				float crack = hp.process(r.white()) * (float) Math.exp(-t / 0.012) * 0.9f;
				float whine = Dsp.sine((2400 + v * 180) * t) * (float) Math.exp(-t / 0.25) * 0.1f;
				x[i] = tone + low + crack + whine;
			}
			put("shot", reverb(x, sr, 0.55f, 0.22f, 0.6f), sr, 1, 0.95f);
		}
		for (int v = 0; v < 3; v++) {
			Dsp.Rand r = new Dsp.Rand(140 + v);
			float[] x = buf(0.35f, sr);
			Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, 2600 + v * 400, 1.2f);
			float ph = 0;
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				ph += (250 + 750 * (float) Math.exp(-t / 0.03)) / sr;
				float sparkle = t < 0.1f && r.unit() < 0.02f ? r.white() * 2f : 0f;
				x[i] = bp.process(r.white()) * (float) Math.exp(-t / 0.03) + Dsp.sine(ph % 1f) * (float) Math.exp(-t / 0.05) * 0.6f + sparkle * (float) Math.exp(-t / 0.05);
			}
			put("impact", x, sr, 1, 0.7f);
		}
		// reload: release click, cell slide, seat, charge whine, ready click (matches the 1.6 s reload)
		{
			float[] x = buf(1.6f, sr);
			click(x, sr, 0.05f, 1f, 1);
			Dsp.Rand r = new Dsp.Rand(160);
			Dsp.Biquad bp = new Dsp.Biquad();
			for (int i = (int) (0.25f * sr); i < 0.55f * sr; i++) {
				float t = (i / (float) sr - 0.25f) / 0.3f;
				bp.setBandpass(sr, 800 + 1700 * t, 2f);
				x[i] += bp.process(r.white()) * (float) Math.sin(Math.PI * t) * 0.8f;
			}
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 1000, 0.7f);
			for (int i = 0; i < 0.2f * sr; i++) {
				float t = i / (float) sr;
				x[(int) (0.7f * sr) + i] += Dsp.sine(140 * t) * (float) Math.exp(-t / 0.05) + lp.process(r.white()) * (float) Math.exp(-t / 0.02) * 0.8f;
			}
			float ph = 0;
			for (int i = (int) (0.85f * sr); i < 1.38f * sr; i++) {
				float t = (i / (float) sr - 0.85f) / 0.53f;
				ph += (300 + 1200 * t * t) / sr;
				x[i] += (Dsp.sine(ph % 1f) + Dsp.sine((ph * 2) % 1f) * 0.3f) * t * (1 - Dsp.smoothstep(0.9f, 1f, t)) * 0.35f;
			}
			click(x, sr, 1.42f, 1f, 2);
			bell(x, sr, 1.43f, 1800, 0.15f, 0.2f);
			put("reload", x, sr, 1, 0.7f);
		}
		{
			float[] x = buf(0.14f, sr);
			click(x, sr, 0f, 1f, 3);
			click(x, sr, 0.05f, 0.6f, 4);
			put("dry_fire", x, sr, 1, 0.5f);
		}
	}

	// ---------------------------------------------------------------- foley

	private void foley() {
		int sr = FX_RATE;
		for (int v = 0; v < 4; v++) {
			// soft ground: muffled heel and toe with a little leaf rustle
			Dsp.Rand r = new Dsp.Rand(200 + v);
			float[] x = buf(0.22f, sr);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 650 + v * 60, 0.8f), hp = Dsp.Biquad.highpass(sr, 3000, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float e = (float) Math.exp(-t / 0.025) + (t > 0.05f ? (float) Math.exp(-(t - 0.05f) / 0.03f) * 0.7f : 0);
				x[i] = lp.process(r.white()) * e + hp.process(r.white()) * (float) Math.exp(-t / 0.04) * 0.25f;
			}
			put("step_soft", x, sr, 1, 0.55f);
		}
		for (int v = 0; v < 4; v++) {
			Dsp.Rand r = new Dsp.Rand(220 + v);
			float[] x = buf(0.18f, sr);
			Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, 2000 + v * 250, 1.4f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float heel = Dsp.sine(110 * t) * (float) Math.exp(-t / 0.02) * 0.6f + bp.process(r.white()) * (float) Math.exp(-t / 0.008);
				float toe = t > 0.045f ? bp.process(r.white()) * (float) Math.exp(-(t - 0.045f) / 0.006f) * 0.5f : 0;
				x[i] = heel + toe;
			}
			put("step_hard", x, sr, 1, 0.5f);
		}
		for (int v = 0; v < 4; v++) {
			Dsp.Rand r = new Dsp.Rand(240 + v);
			float[] x = buf(0.35f, sr);
			Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, 1300 + v * 150, 0.8f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = bp.process(r.white()) * Math.min(1f, t / 0.005f) * (float) Math.exp(-t / 0.12);
			}
			for (int k = 0; k < 3; k++) {
				float at = r.range(0.02f, 0.15f), f0 = r.range(500, 800);
				int s = (int) (at * sr);
				for (int i = 0; i < 0.03f * sr && s + i < x.length; i++) {
					float t = i / (float) sr;
					x[s + i] += Dsp.sine((f0 + 900 * t / 0.03f) * t) * (float) Math.sin(Math.PI * t / 0.03f) * 0.3f;
				}
			}
			put("step_water", x, sr, 1, 0.5f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(260);
			float[] x = buf(0.3f, sr);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 500, 0.8f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = Dsp.sine(70 * t) * (float) Math.exp(-t / 0.06) + lp.process(r.white()) * (float) Math.exp(-t / 0.04) * 0.7f;
			}
			put("land", x, sr, 1, 0.6f);
		}
		for (int v = 0; v < 2; v++) {
			final int vv = v;
			float[] x = buf(0.5f, sr);
			for (int i = 0; i < 0.2f * sr; i++) {
				float t = i / (float) sr;
				x[i] += Dsp.sine(90 * t) * (float) Math.exp(-t / 0.05) * 0.8f;
			}
			float[] grunt = Dsp.formant(sr, 0.28f, i -> (140 - vv * 15) - 30 * i / (0.28 * sr), 4, 0, i -> Math.min(1, i / (0.2 * sr)), 0.3f, 270 + v);
			for (int i = 0; i < grunt.length; i++) grunt[i] *= (float) Math.sin(Math.PI * i / grunt.length);
			Dsp.mix(x, grunt, (int) (0.01f * sr), 1.2f);
			put("hurt", x, sr, 1, 0.75f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(280);
			float[] x = buf(0.45f, sr);
			Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, 1500, 1f), lp = Dsp.Biquad.lowpass(sr, 600, 0.7f);
			float am = 0;
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				if (i % (int) (0.015f * sr) == 0) am = r.unit();
				float crunch = t < 0.22f ? bp.process(r.white()) * am : 0;
				x[i] = crunch + lp.process(r.white()) * (float) Math.exp(-t / 0.12) * 0.6f + Dsp.sine(80 * t) * (float) Math.exp(-t / 0.05) * 0.5f;
			}
			put("bite", x, sr, 1, 0.8f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(290);
			float[] x = buf(0.85f, sr);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 300, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = Dsp.sine(65 * t) * (float) Math.exp(-t / 0.09) + lp.process(r.white()) * (float) Math.exp(-t / 0.07) * 0.8f;
			}
			float[] sigh = Dsp.formant(sr, 0.6f, i -> 120 - 40 * i / (0.6 * sr), 0, 4, i -> i / (0.6 * sr), 0.6f, 291);
			for (int i = 0; i < sigh.length; i++) sigh[i] *= (float) Math.sin(Math.PI * i / sigh.length);
			Dsp.mix(x, sigh, (int) (0.08f * sr), 0.35f);
			put("down", x, sr, 1, 0.7f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(300);
			float[] x = buf(1.0f, sr);
			click(x, sr, 0f, 1f, 301);
			Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 3500, 0.7f);
			for (int i = (int) (0.05f * sr); i < x.length; i++) {
				float t = i / (float) sr;
				float e = Dsp.smoothstep(0.05f, 0.12f, t) * (float) Math.exp(-(t - 0.12f) / 0.25f);
				x[i] += hp.process(r.white()) * e * 0.6f + Dsp.sine((500 + 400 * t) * t) * e * 0.15f;
			}
			put("syringe", x, sr, 1, 0.6f);
		}
		{
			float[] x = buf(0.4f, sr);
			bell(x, sr, 0f, 1318, 0.25f, 0.8f);
			bell(x, sr, 0.07f, 1975, 0.25f, 0.6f);
			put("pickup", x, sr, 1, 0.45f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(320);
			float[] x = buf(0.9f, sr);
			for (int k = 0; k < 6; k++) {
				float at = r.range(0f, 0.75f), len = r.range(0.04f, 0.09f);
				Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, r.range(1500, 3500), 1.5f);
				int s = (int) (at * sr);
				for (int i = 0; i < len * sr && s + i < x.length; i++) {
					float t = i / (float) sr;
					x[s + i] += bp.process(r.white()) * (float) Math.sin(Math.PI * t / len);
				}
			}
			for (int i = 0; i < 0.08f * sr; i++) x[(int) (0.4f * sr) + i] += Dsp.sine(180 * i / (float) sr) * (float) Math.exp(-i / (0.02f * sr)) * 0.5f;
			put("search", x, sr, 1, 0.5f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(330);
			float[] x = buf(0.6f, sr);
			Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, 3200, 0.6f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float e = (float) (Math.exp(-Math.pow((t - 0.08) / 0.04, 2)) + 0.7 * Math.exp(-Math.pow((t - 0.22) / 0.06, 2)) + 0.5 * Math.exp(-Math.pow((t - 0.38) / 0.05, 2)));
				x[i] = bp.process(r.white()) * e;
			}
			put("page", x, sr, 1, 0.4f);
		}
		{
			float[] x = buf(0.8f, sr);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float f = 260 + 30 * Dsp.sine(18 * t);
				x[i] = Dsp.saw((f * t) % 1f, f / sr) * Dsp.smoothstep(0.02f, 0.08f, t) * (1 - Dsp.smoothstep(0.4f, 0.52f, t)) * 0.3f;
			}
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 1200, 0.7f);
			for (int i = 0; i < x.length; i++) x[i] = lp.process(x[i]);
			click(x, sr, 0.56f, 1f, 341);
			put("open", x, sr, 1, 0.5f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(350);
			float[] x = buf(2.4f, sr);
			Dsp.Biquad bp = new Dsp.Biquad();
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float c = 400 + 800 * (float) Math.sin(Math.PI * Math.min(1, t / 2.0f));
				if ((i & 15) == 0) bp.setBandpass(sr, c, 1.2f);
				float env = Dsp.smoothstep(0f, 0.3f, t) * (1 - Dsp.smoothstep(1.7f, 2.0f, t));
				x[i] = bp.process(r.white()) * env * 0.6f + (Dsp.sine(110 * t) + Dsp.sine(220 * t) * 0.3f) * env * 0.25f;
			}
			bell(x, sr, 2.0f, 1568, 0.4f, 0.5f);
			put("elevator", x, sr, 1, 0.55f);
		}
	}

	// ---------------------------------------------------------------- infected voices

	private void infected() {
		int sr = FX_RATE;
		for (int v = 0; v < 8; v++) {
			Dsp.Rand r = new Dsp.Rand(400 + v);
			float dur = r.range(1.2f, 2.2f), base = r.range(70, 110);
			Dsp.Brown jitter = new Dsp.Brown(410 + v);
			int va = r.unit() < 0.5f ? 3 : 4, vb = r.unit() < 0.5f ? 0 : 3;
			float[] g = Dsp.formant(sr, dur, i -> {
				double t = i / (double) sr;
				double contour = 1 + 0.25 * Math.sin(Math.PI * t / dur) - 0.15 * t / dur;
				return base * contour * (1 + 0.05 * Math.sin(2 * Math.PI * 4 * t) + jitter.next() * 0.04);
			}, va, vb, i -> i / (double) (dur * sr), 0.45f, 420 + v);
			for (int i = 0; i < g.length; i++) {
				float t = i / (float) sr;
				g[i] *= Dsp.smoothstep(0f, 0.25f, t) * (1 - Dsp.smoothstep(dur - 0.5f, dur, t));
			}
			drive(g, 2f);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 2500, 0.7f);
			for (int i = 0; i < g.length; i++) g[i] = lp.process(g[i]);
			put("groan", g, sr, 1, 0.8f);
		}
		for (int v = 0; v < 4; v++) {
			final int vv = v;
			float[] g = Dsp.formant(sr, 0.7f, i -> {
				double t = i / (double) sr / 0.7;
				return (90 + vv * 8) * (1 + 0.55 * Math.sin(Math.PI * Math.min(1, t * 1.6)));
			}, 0, 0, i -> 0, 0.6f, 440 + v);
			for (int i = 0; i < g.length; i++) g[i] *= Dsp.smoothstep(0f, 0.05f, i / (float) sr) * (1 - Dsp.smoothstep(0.45f, 0.7f, i / (float) sr));
			put("growl", drive(g, 3f), sr, 1, 0.85f);
		}
		for (int v = 0; v < 3; v++) {
			Dsp.Brown jitter = new Dsp.Brown(460 + v);
			final int vv = v;
			float[] g = Dsp.formant(sr, 1.1f, i -> {
				double t = i / (double) sr / 1.1;
				return (320 + vv * 30) * (1 + 0.6 * Math.sin(Math.PI * Math.min(1, t * 1.3))) * (1 + jitter.next() * 0.08);
			}, 0, 1, i -> i / (1.1 * sr), 0.5f, 470 + v);
			for (int i = 0; i < g.length; i++) g[i] *= Dsp.smoothstep(0f, 0.04f, i / (float) sr) * (1 - Dsp.smoothstep(0.75f, 1.1f, i / (float) sr));
			drive(g, 2.5f);
			Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 300, 0.7f);
			for (int i = 0; i < g.length; i++) g[i] = hp.process(g[i]);
			put("scream", g, sr, 1, 0.85f);
		}
		for (int v = 0; v < 3; v++) {
			Dsp.Rand r = new Dsp.Rand(480 + v);
			float rate = r.range(8, 14);
			float[] g = Dsp.formant(sr, 1.4f, i -> 55 + 6 * Math.sin(i / (double) sr * 3), 4, 3, i -> 0.5 + 0.5 * Math.sin(i / (double) sr * 2), 0.3f, 490 + v);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 1000, 0.7f);
			for (int i = 0; i < g.length; i++) {
				float t = i / (float) sr;
				float bubbles = 0.6f + 0.4f * Dsp.sine(rate * t + 0.3f * Dsp.sine(1.7f * t));
				g[i] = lp.process(g[i]) * bubbles * Dsp.smoothstep(0f, 0.2f, t) * (1 - Dsp.smoothstep(1.0f, 1.4f, t));
			}
			put("gurgle", g, sr, 1, 0.8f);
		}
		for (int v = 0; v < 2; v++) {
			final int vv = v;
			float[] g = Dsp.formant(sr, 1.5f, i -> 200 + vv * 40 + 30 * Math.sin(i / (double) sr * 5), 1, 2, i -> 0.5 + 0.5 * Math.sin(i / (double) sr * 1.5), 0.2f, 500 + v);
			for (int i = 0; i < g.length; i++) {
				float t = i / (float) sr;
				g[i] = g[i] * (0.5f + 0.5f * Dsp.sine(1200 * t)) * (float) Math.sin(Math.PI * t / 1.5f);
			}
			put("glimmer", reverb(g, sr, 0.8f, 0.4f, 1.2f), sr, 1, 0.7f);
		}
	}

	// ---------------------------------------------------------------- story and bosses

	private void story() {
		int sr = FX_RATE;
		{
			float[] x = buf(2.5f, sr);
			float[] notes = {84, 88, 91, 96};
			for (int k = 0; k < notes.length; k++) bell(x, sr, new float[] {0f, 0.12f, 0.24f, 0.38f}[k], Dsp.midi(notes[k]), 1.8f, 0.6f);
			put("cure", reverb(x, sr, 0.8f, 0.4f, 1.0f), sr, 1, 0.6f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(520);
			float[] x = buf(2.4f, sr);
			float[] fr = {55f, 58.27f, 82.41f};
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 400, 0.8f), bp = new Dsp.Biquad();
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float v = 0;
				for (float f : fr) v += Dsp.saw((f * t) % 1f, f / sr);
				float env = Dsp.smoothstep(0f, 1.2f, t) * (1 - Dsp.smoothstep(1.9f, 2.4f, t));
				if ((i & 15) == 0) bp.setBandpass(sr, 300 + 2500 * t / 2.4f, 2f);
				x[i] = lp.process(v) * env * 0.5f + bp.process(r.white()) * env * 0.3f;
			}
			put("turn", x, sr, 1, 0.65f);
		}
		{
			float[] x = buf(6f, sr);
			float base = 196;
			float[] ratio = {0.5f, 1f, 1.2f, 1.5f, 2f, 2.5f, 2.67f, 3f, 4.2f};
			float[] amp = {0.6f, 1f, 0.5f, 0.4f, 0.5f, 0.3f, 0.25f, 0.2f, 0.12f};
			float[] dec = {5f, 4f, 3f, 2.5f, 2.5f, 2f, 1.6f, 1.4f, 1.0f};
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float v = 0;
				for (int k = 0; k < ratio.length; k++) v += Dsp.sine(base * ratio[k] * t) * amp[k] * (float) Math.exp(-t / dec[k]);
				x[i] = v * Math.min(1f, t / 0.003f);
			}
			click(x, sr, 0f, 0.8f, 531);
			put("bell", reverb(x, sr, 0.9f, 0.35f, 2.0f), sr, 1, 0.85f);
		}
		{
			Dsp.Brown b = new Dsp.Brown(540);
			float[] x = buf(1.3f, sr);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 350, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = lp.process(b.next()) * (0.6f + 0.4f * Dsp.sine(9 * t)) * Dsp.smoothstep(0f, 0.1f, t) * (1 - Dsp.smoothstep(1.0f, 1.2f, t));
			}
			click(x, sr, 1.15f, 0.8f, 541);
			put("mirror", x, sr, 1, 0.5f);
		}
		{
			// pylon hum loop: mains hum with a buzzing filtered square and a slow wobble
			int loop = 2 * sr, cross = (int) (0.25f * sr);
			float[] x = new float[loop + cross];
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 1200, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float v = Dsp.sine(60 * t) + 0.5f * Dsp.sine(120 * t) + 0.15f * lp.process(Dsp.square((120 * t) % 1f, 120f / sr));
				x[i] = v * (1 + 0.1f * Dsp.sine(3 * t));
			}
			float[] l = Dsp.loopCrossfade(x, loop, 1, sr, 0.25f);
			put("pylon_hum", l, sr, 1, 0.5f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(560);
			float[] x = buf(1.2f, sr);
			Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 1500, 0.7f);
			float ph = 0;
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float burst = t < 0.15f && r.unit() < 0.3f ? r.white() * 2f : 0f;
				float crack = hp.process(burst);
				ph += (100 + 1900 * (float) Math.exp(-t / 0.08)) / sr;
				x[i] = crack * (float) Math.exp(-t / 0.05) + Dsp.sine(ph % 1f) * (float) Math.exp(-t / 0.3) * 0.6f + Dsp.sine(50 * t) * (float) Math.exp(-t / 0.3);
			}
			put("pylon_break", reverb(x, sr, 0.6f, 0.3f, 0.8f), sr, 1, 0.9f);
		}
		for (int v = 0; v < 3; v++) {
			Dsp.Rand r = new Dsp.Rand(580 + v);
			Dsp.Brown b = new Dsp.Brown(590 + v);
			float[] x = buf(7f, sr);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 160 + v * 30, 0.8f), hp = Dsp.Biquad.highpass(sr, 800, 0.7f);
			float[] swellAt = new float[5], swellW = new float[5];
			for (int k = 0; k < 5; k++) {
				swellAt[k] = r.range(0.3f, 4.5f);
				swellW[k] = r.range(0.4f, 1.2f);
			}
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float env = 0;
				for (int k = 0; k < 5; k++) env += (float) Math.exp(-Math.pow((t - swellAt[k]) / swellW[k], 2));
				env *= 1 - Dsp.smoothstep(5f, 7f, t);
				float crack = v == 0 ? hp.process(r.white()) * (float) Math.exp(-t / 0.08) * 1.5f : 0;
				x[i] = lp.process(b.next()) * env + crack;
			}
			put("thunder", x, sr, 1, 0.9f);
		}
		{
			Dsp.Brown jitter = new Dsp.Brown(600);
			float[] g = Dsp.formant(sr, 2.6f, i -> (48 - 8 * i / (2.6 * sr)) * (1 + jitter.next() * 0.08), 3, 0, i -> i / (2.6 * sr), 0.5f, 601);
			for (int i = 0; i < g.length; i++) {
				float t = i / (float) sr;
				g[i] = g[i] * Dsp.smoothstep(0f, 0.2f, t) * (1 - Dsp.smoothstep(1.8f, 2.6f, t));
			}
			drive(g, 3f);
			for (int i = 0; i < g.length; i++) g[i] += Dsp.sine(35 * i / (float) sr) * 0.4f * (1 - Dsp.smoothstep(1.8f, 2.6f, i / (float) sr));
			put("boss_roar", reverb(g, sr, 0.7f, 0.3f, 1.2f), sr, 1, 0.9f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(610);
			float[] x = buf(2.6f, sr);
			Dsp.Biquad lp = new Dsp.Biquad();
			for (int i = 0; i < 1.5f * sr; i++) {
				float t = i / (float) sr;
				if ((i & 15) == 0) lp.setLowpass(sr, 200 + 3000 * (t / 1.5f) * (t / 1.5f), 0.9f);
				x[i] = lp.process(r.white()) * (t / 1.5f) * (t / 1.5f);
			}
			for (int i = (int) (1.5f * sr); i < x.length; i++) {
				float t = i / (float) sr - 1.5f;
				x[i] += Dsp.sine(45 * t) * (float) Math.exp(-t / 0.6f) * 1.2f;
			}
			put("boss_phase", x, sr, 1, 0.85f);
		}
		orbHum("orb_hum", new float[] {110f, 165f, 220.5f, 880.25f}, new float[] {1f, 0.6f, 0.5f, 0.06f});
		orbHum("orb_hum_restored", new float[] {220f, 277.5f, 330f, 440f, 660.25f}, new float[] {0.8f, 0.5f, 0.6f, 0.5f, 0.08f});
		{
			// the restoration swell played when the wave leaves the orb
			Dsp.Rand r = new Dsp.Rand(640);
			float[] x = buf(14f, sr);
			float[] chord = {60, 64, 67, 74, 72, 79};
			Dsp.Biquad[] lp = new Dsp.Biquad[chord.length * 2];
			for (int k = 0; k < lp.length; k++) lp[k] = new Dsp.Biquad();
			float[] ph = new float[chord.length * 2];
			Dsp.Biquad bp = new Dsp.Biquad();
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float cutoff = 300 + 2700 * Dsp.smoothstep(0f, 10f, t);
				float env = Dsp.smoothstep(0f, 9f, t) * (1 - Dsp.smoothstep(11.5f, 14f, t));
				float v = 0;
				for (int k = 0; k < lp.length; k++) {
					if ((i & 31) == 0) lp[k].setLowpass(sr, cutoff, 0.7f);
					float f = Dsp.midi(chord[k / 2]) * (k % 2 == 0 ? 0.997f : 1.003f);
					ph[k] = (ph[k] + f / sr) % 1f;
					v += lp[k].process(Dsp.saw(ph[k], f / sr));
				}
				if ((i & 15) == 0) bp.setBandpass(sr, 200 + 5800 * Dsp.smoothstep(6f, 10f, t), 1.5f);
				float whoosh = bp.process(r.white()) * Dsp.smoothstep(6f, 9f, t) * (1 - Dsp.smoothstep(9.5f, 10.5f, t));
				x[i] = v * env * 0.12f + whoosh * 0.5f;
			}
			float[] penta = {84, 86, 88, 91, 93, 96};
			for (int k = 0; k < 24; k++) bell(x, sr, r.range(9f, 13.5f), Dsp.midi(penta[r.pick(penta.length)]), 1.5f, 0.12f);
			put("restoration", reverb(x, sr, 0.9f, 0.45f, 3f), sr, 1, 0.9f);
		}
	}

	private void orbHum(String name, float[] freqs, float[] amps) {
		int sr = FX_RATE, loop = 4 * sr;
		float[] x = new float[loop];
		for (int i = 0; i < loop; i++) {
			float t = i / (float) sr;
			float v = 0;
			for (int k = 0; k < freqs.length; k++) v += Dsp.sine(freqs[k] * t) * amps[k];
			x[i] = v * (0.85f + 0.15f * Dsp.sine(0.5f * t));
		}
		put(name, x, sr, 1, 0.5f);
	}

	// ---------------------------------------------------------------- interface

	private void ui() {
		int sr = FX_RATE;
		{
			float[] x = buf(0.03f, sr);
			for (int i = 0; i < x.length; i++) x[i] = Dsp.sine(2600 * i / (float) sr) * (float) Math.exp(-i / (0.008f * sr));
			put("ui_hover", x, sr, 1, 0.22f);
		}
		{
			float[] x = buf(0.07f, sr);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = t < 0.025f ? Dsp.sine(1200 * t) * (float) Math.exp(-t / 0.01) : Dsp.sine(1800 * t) * (float) Math.exp(-(t - 0.025f) / 0.012f);
			}
			put("ui_click", x, sr, 1, 0.4f);
		}
		{
			float[] x = buf(0.08f, sr);
			float ph = 0;
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				ph += (1400 - 500 * t / 0.08f) / sr;
				x[i] = Dsp.sine(ph % 1f) * (float) Math.exp(-t / 0.03);
			}
			put("ui_back", x, sr, 1, 0.35f);
		}
		{
			float[] x = buf(0.7f, sr);
			bell(x, sr, 0f, 880, 0.5f, 0.6f);
			bell(x, sr, 0.1f, 1318, 0.5f, 0.6f);
			put("ui_notice", reverb(x, sr, 0.5f, 0.2f, 0.3f), sr, 1, 0.4f);
		}
		{
			float[] x = buf(1.6f, sr);
			float[] n = {72, 76, 79, 84};
			float[] at = {0f, 0.1f, 0.2f, 0.32f};
			for (int k = 0; k < 4; k++) bell(x, sr, at[k], Dsp.midi(n[k]), 1.2f, 0.6f);
			put("ui_mission", reverb(x, sr, 0.7f, 0.3f, 0.8f), sr, 1, 0.5f);
		}
		{
			float[] x = buf(0.8f, sr);
			bell(x, sr, 0f, Dsp.midi(79), 0.7f, 0.6f);
			bell(x, sr, 0f, Dsp.midi(86), 0.7f, 0.4f);
			put("ui_objective", reverb(x, sr, 0.6f, 0.25f, 0.4f), sr, 1, 0.4f);
		}
		{
			float[] x = buf(1.0f, sr);
			bell(x, sr, 0f, Dsp.midi(76), 0.8f, 0.6f);
			bell(x, sr, 0.18f, Dsp.midi(73), 0.8f, 0.6f);
			put("ui_fail", reverb(x, sr, 0.6f, 0.25f, 0.4f), sr, 1, 0.4f);
		}
		{
			Dsp.Rand r = new Dsp.Rand(700);
			float[] x = buf(0.25f, sr);
			Dsp.Biquad bp = new Dsp.Biquad();
			for (int i = 0; i < x.length; i++) {
				float t = i / 0.25f / sr;
				if ((i & 15) == 0) bp.setBandpass(sr, 600 + 1800 * t, 1.2f);
				x[i] = bp.process(r.white()) * (float) Math.sin(Math.PI * t);
			}
			put("ui_open", x, sr, 1, 0.25f);
		}
	}

	// ---------------------------------------------------------------- ambience loops

	private float[] loopBuffer(float seconds, float cross, int sr) {
		return new float[(int) ((seconds + cross) * sr)];
	}

	private void putLoop(String name, float[] x, float seconds, float cross, int sr, float peak) {
		put(name, Dsp.loopCrossfade(x, (int) (seconds * sr), 1, sr, cross), sr, 1, peak);
	}

	private void ambience() {
		int sr = AMB_RATE;
		rainLoop("rain_loop", 60, 0.5f, 0f, 800);
		rainLoop("storm_loop", 110, 0.75f, 0.5f, 820);
		{
			float len = 16, cross = 1;
			float[] x = loopBuffer(len, cross, sr);
			Dsp.Rand r = new Dsp.Rand(840);
			Dsp.Biquad bp = new Dsp.Biquad();
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float c = 250 + 500 * (0.5f + 0.5f * Dsp.sine(3 * t / len + 0.2f));
				if ((i & 31) == 0) bp.setBandpass(sr, c, 0.7f);
				float gust = 0.35f + 0.65f * (0.5f + 0.5f * Dsp.sine(2 * t / len)) * (0.6f + 0.4f * Dsp.sine(5 * t / len + 0.15f));
				x[i] = bp.process(r.white()) * gust + Dsp.sine(600 * t * (1 + 0.002f * Dsp.sine(0.5f * t))) * gust * 0.02f;
			}
			putLoop("wind_loop", x, len, cross, sr, 0.55f);
		}
		{
			float len = 10, cross = 0.5f;
			float[] x = loopBuffer(len, cross, sr);
			Dsp.Rand r = new Dsp.Rand(860);
			for (int c = 0; c < 5; c++) {
				float carrier = r.range(4200, 5200), period = r.range(0.6f, 1.1f), gain = r.range(0.2f, 0.5f), offset = r.range(0, 1);
				for (float start = offset; start < len + cross; start += period) {
					for (int p = 0; p < 3; p++) {
						int s = (int) ((start + p * 0.033f) * sr);
						for (int i = 0; i < 0.015f * sr && s + i < x.length; i++) {
							float t = i / (float) sr;
							x[s + i] += Dsp.sine(carrier * t) * (float) Math.sin(Math.PI * t / 0.015f) * gain;
						}
					}
				}
			}
			putLoop("crickets_loop", x, len, cross, sr, 0.4f);
		}
		{
			float len = 12, cross = 1;
			float[] x = loopBuffer(len, cross, sr);
			Dsp.Pink p = new Dsp.Pink(880);
			Dsp.Rand r = new Dsp.Rand(881);
			Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 1500, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = hp.process(p.next()) * (0.4f + 0.6f * (0.5f + 0.5f * Dsp.sine(2 * t / len)) * (0.5f + 0.5f * Dsp.sine(5 * t / len + 0.3f)));
			}
			for (int k = 0; k < 4; k++) {
				int s = (int) (r.range(0, len) * sr);
				for (int i = 0; i < 0.02f * sr && s + i < x.length; i++) x[s + i] += r.white() * (float) Math.exp(-i / (0.004f * sr)) * 0.6f;
			}
			putLoop("forest_loop", x, len, cross, sr, 0.4f);
		}
		{
			float len = 16, cross = 1;
			float[] x = loopBuffer(len, cross, sr);
			Dsp.Brown b = new Dsp.Brown(900);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 180, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				x[i] = lp.process(b.next()) * 0.6f + (Dsp.sine(50 * t) + 0.5f * Dsp.sine(100 * t)) * 0.05f;
			}
			float[] creak = new float[(int) (1.2f * sr)];
			for (int i = 0; i < creak.length; i++) {
				float t = i / (float) sr;
				creak[i] = Dsp.sine((320 + 40 * Dsp.sine(6 * t)) * t) * (float) Math.sin(Math.PI * t / 1.2f) * 0.15f;
			}
			creak = reverb(creak, sr, 0.9f, 0.6f, 1.5f);
			Dsp.mix(x, creak, (int) (3.5f * sr), 1f);
			Dsp.mix(x, creak, (int) (10.2f * sr), 0.7f);
			putLoop("city_loop", x, len, cross, sr, 0.45f);
		}
		{
			float len = 12, cross = 1;
			float[] dry = loopBuffer(len, cross, sr);
			Dsp.Rand r = new Dsp.Rand(920);
			for (int k = 0; k < 10; k++) {
				int s = (int) (r.range(0, len) * sr);
				float f0 = r.range(1100, 1500);
				for (int i = 0; i < 0.03f * sr && s + i < dry.length; i++) {
					float t = i / (float) sr;
					dry[s + i] += Dsp.sine((f0 + 800 * t / 0.03f) * t) * (float) Math.exp(-t / 0.01f) * 0.5f;
				}
			}
			float[] wet = reverb(dry, sr, 0.92f, 0.6f, 0f);
			for (int i = 0; i < wet.length; i++) {
				float t = i / (float) sr;
				wet[i] += (Dsp.sine(55 * t) + 0.6f * Dsp.sine(82.5f * t)) * 0.12f;
			}
			putLoop("underground_loop", wet, len, cross, sr, 0.45f);
		}
		{
			float len = 8, cross = 0.5f;
			float[] x = loopBuffer(len, cross, sr);
			Dsp.Pink p = new Dsp.Pink(940);
			Dsp.Rand r = new Dsp.Rand(941);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 400, 0.7f);
			for (int i = 0; i < x.length; i++) x[i] = lp.process(p.next()) * 0.4f;
			int pops = (int) (12 * (len + cross));
			for (int k = 0; k < pops; k++) {
				int s = (int) (r.range(0, len + cross) * sr);
				float g = r.unit() < 0.15f ? 1f : r.range(0.15f, 0.5f), dur = r.range(0.002f, 0.006f);
				Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, r.range(1500, 4000), 1.2f);
				for (int i = 0; i < dur * 4 * sr && s + i < x.length; i++) x[s + i] += bp.process(r.white()) * (float) Math.exp(-i / (dur * sr)) * g * 2f;
			}
			putLoop("campfire_loop", x, len, cross, sr, 0.55f);
		}
		{
			float len = 10, cross = 1;
			float[] x = loopBuffer(len, cross, sr);
			Dsp.Pink p = new Dsp.Pink(960);
			Dsp.Biquad lp = Dsp.Biquad.lowpass(sr, 900, 0.7f);
			for (int i = 0; i < x.length; i++) {
				float t = i / (float) sr;
				float waves = 0.3f + 0.7f * (0.5f + 0.5f * Dsp.sine(4 * t / len)) * (0.6f + 0.4f * Dsp.sine(6 * t / len + 0.4f));
				x[i] = lp.process(p.next()) * waves;
			}
			putLoop("water_loop", x, len, cross, sr, 0.45f);
		}
		// birds: one-shot chirp phrases scattered by the ambience director in daylight
		for (int v = 0; v < 6; v++) {
			int fsr = FX_RATE;
			Dsp.Rand r = new Dsp.Rand(980 + v);
			int notes = 3 + r.pick(6);
			float[] x = buf(2.0f, fsr);
			float at = 0.02f;
			boolean up = r.unit() < 0.5f;
			float base = r.range(2500, 4200), vib = r.range(30, 60);
			for (int k = 0; k < notes && at < 1.8f; k++) {
				float dur = r.range(0.04f, 0.12f);
				int s = (int) (at * fsr);
				float ph = 0;
				for (int i = 0; i < dur * fsr && s + i < x.length; i++) {
					float t = i / (float) fsr, u = t / dur;
					float f = base + (up ? 1 : -1) * 1500 * u + 200 * Dsp.sine(vib * t);
					ph += f / fsr;
					x[s + i] += Dsp.sine(ph % 1f) * (float) Math.sin(Math.PI * u);
				}
				at += dur + r.range(0.03f, 0.08f);
			}
			put("bird", x, fsr, 1, 0.4f);
		}
	}

	private void rainLoop(String name, int dropsPerSecond, float hiss, float rumble, long seed) {
		int sr = AMB_RATE;
		float len = 12, cross = 1;
		float[] x = loopBuffer(len, cross, sr);
		Dsp.Pink p = new Dsp.Pink(seed);
		Dsp.Brown b = new Dsp.Brown(seed + 1);
		Dsp.Rand r = new Dsp.Rand(seed + 2);
		Dsp.Biquad hp = Dsp.Biquad.highpass(sr, 500, 0.7f), lp = Dsp.Biquad.lowpass(sr, 7000, 0.7f), rl = Dsp.Biquad.lowpass(sr, 120, 0.7f);
		for (int i = 0; i < x.length; i++) {
			float t = i / (float) sr;
			x[i] = lp.process(hp.process(p.next())) * hiss + rl.process(b.next()) * rumble * (0.6f + 0.4f * Dsp.sine(3 * t / len));
		}
		int drops = (int) (dropsPerSecond * (len + cross));
		for (int k = 0; k < drops; k++) {
			int s = (int) (r.range(0, len + cross) * sr);
			float f = r.range(2000, 6000), tau = r.range(0.003f, 0.008f), g = r.range(0.15f, 0.4f);
			for (int i = 0; i < tau * 5 * sr && s + i < x.length; i++) x[s + i] += Dsp.sine(f * i / (float) sr) * (float) Math.exp(-i / (tau * sr)) * g;
		}
		for (int k = 0; k < 3 * (len + cross); k++) {
			int s = (int) (r.range(0, len + cross) * sr);
			for (int i = 0; i < 0.025f * sr && s + i < x.length; i++) {
				float t = i / (float) sr;
				x[s + i] += Dsp.sine((400 + 500 * t / 0.025f) * t) * (float) Math.sin(Math.PI * t / 0.025f) * 0.2f;
			}
		}
		putLoop(name, x, len, cross, sr, 0.55f);
	}

	// ---------------------------------------------------------------- dialogue babble

	/**
	 * There is no recorded voice acting: dialogue lines are accompanied by short pitched syllables
	 * (consonant burst + formant vowel), pitched per speaker at playback.
	 */
	private void voice() {
		int sr = FX_RATE;
		for (int vowel = 0; vowel < 5; vowel++) {
			for (int cons = 0; cons < 2; cons++) {
				final int vv = vowel;
				float dur = 0.13f + cons * 0.02f;
				float[] x = Dsp.formant(sr, dur, i -> 180 * (1 + 0.06 * Math.sin(Math.PI * i / (dur * sr))), vv, vv, i -> 0, 0.08f, 1000 + vowel * 10 + cons);
				for (int i = 0; i < x.length; i++) {
					float t = i / (float) sr;
					x[i] *= Dsp.smoothstep(0.012f, 0.03f, t) * (1 - Dsp.smoothstep(dur - 0.04f, dur, t));
				}
				Dsp.Rand r = new Dsp.Rand(1100 + vowel * 10 + cons);
				Dsp.Biquad bp = Dsp.Biquad.bandpass(sr, cons == 0 ? 4500 : 1800, cons == 0 ? 2f : 1f);
				for (int i = 0; i < 0.02f * sr; i++) x[i] += bp.process(r.white()) * (float) Math.exp(-i / (0.006f * sr)) * (cons == 0 ? 0.4f : 0.8f);
				put("voice", x, sr, 1, 0.5f);
			}
		}
	}
}
