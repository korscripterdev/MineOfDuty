package team.korscripterdev.mineofduty.audio;

import org.lwjgl.openal.AL10;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.settings.GameSettings;

import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays the game's sounds through Minecraft's OpenAL device and context (shared, created by vanilla).
 * All sources are head-relative: positions are transformed into camera space here and distance
 * attenuation is computed here, so vanilla listener state can never move or mute our sounds.
 * When the device changes, vanilla destroys the context; every source and buffer is released before
 * that and recreated afterwards from the PCM kept in memory. Without a device, every call is a no-op.
 */
public final class AudioEngine {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Audio");
	public static final int MAX_SOURCES = 48;

	public enum Category { MUSIC, AMBIENT, EFFECTS, VOICE, UI }

	/** A playing (or paused) sound. Keep the handle to move, fade or stop it. */
	public final class Voice {
		final Pcm pcm;
		final Category category;
		final boolean loop;
		final int priority;
		final Vec3 position;
		float volume, pitch, refDistance, maxDistance;
		float fade = 1f, fadeTarget = 1f, fadeSpeed;
		boolean stopAfterFade;
		int source = -1;
		boolean pausedByWorld;
		final long serial;
		float lastGain;

		Voice(Pcm pcm, Category category, Vec3 position, float volume, float pitch, float ref, float max, boolean loop, int priority) {
			this.pcm = pcm;
			this.category = category;
			this.position = position == null ? null : position.copy();
			this.volume = volume;
			this.pitch = pitch;
			this.refDistance = ref;
			this.maxDistance = max;
			this.loop = loop;
			this.priority = priority;
			this.serial = ++serials;
		}

		public boolean alive() {
			return source >= 0;
		}

		public Voice setVolume(float v) {
			volume = v;
			return this;
		}

		public Voice setPitch(float p) {
			pitch = p;
			return this;
		}

		public Voice setPosition(Vec3 p) {
			if (position != null && p != null) position.set(p);
			return this;
		}

		/** Fades to {@code target} over {@code seconds}; {@code stop} releases the source at the end. */
		public Voice fadeTo(float target, float seconds, boolean stop) {
			fadeTarget = target;
			fadeSpeed = seconds <= 0 ? Float.MAX_VALUE : Math.abs(target - fade) / seconds;
			stopAfterFade = stop;
			return this;
		}

		public float fade() {
			return fade;
		}

		public void stop() {
			release(this);
		}

		public String name() {
			return pcm.name;
		}
	}

	private SoundBank bank;
	private volatile boolean contextPending;
	private boolean ready;
	private boolean disabled;
	private int failures;
	private long serials;
	private final List<Integer> freeSources = new ArrayList<>();
	private final List<Integer> allSources = new ArrayList<>();
	private final List<Voice> voices = new ArrayList<>();
	private final Map<Pcm, Integer> buffers = new IdentityHashMap<>();
	private long bufferBytes;
	private final float[] categoryGain = {1, 1, 1, 1, 1};
	private float master = 1f;
	private boolean worldPaused;
	private final Vec3 camPos = new Vec3(), right = new Vec3(), up = new Vec3(), fwd = new Vec3();
	private int dropped;

	// ---------------------------------------------------------------- lifecycle

	public void setBank(SoundBank b) {
		bank = b;
	}

	public SoundBank bank() {
		return bank;
	}

	/** Vanilla created the OpenAL context (any thread). Sources are made on the next update. */
	public void contextCreated() {
		contextPending = true;
	}

	/** Vanilla is about to destroy the context: release everything now while it is still valid. */
	public void contextLost() {
		contextPending = false;
		if (!ready) return;
		try {
			for (Voice v : new ArrayList<>(voices)) {
				AL10.alSourceStop(v.source);
				AL10.alSourcei(v.source, AL10.AL_BUFFER, 0);
				v.source = -1;
			}
			voices.clear();
			for (int s : allSources) AL10.alDeleteSources(s);
			for (int b : buffers.values()) AL10.alDeleteBuffers(b);
		} catch (Throwable t) {
			LOG.warn("Releasing audio objects failed: {}", t.toString());
		}
		allSources.clear();
		freeSources.clear();
		buffers.clear();
		bufferBytes = 0;
		ready = false;
	}

	public void shutdown() {
		contextLost();
	}

	public boolean available() {
		return ready && bank != null && !disabled;
	}

	private void init() {
		contextPending = false;
		try {
			AL10.alGetError();
			// our sources do their own attenuation; keep the shared listener at unity gain
			AL10.alListenerf(AL10.AL_GAIN, 1f);
			for (int i = 0; i < MAX_SOURCES; i++) {
				int s = AL10.alGenSources();
				if (AL10.alGetError() != AL10.AL_NO_ERROR) break;
				AL10.alSourcei(s, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
				AL10.alSourcef(s, AL10.AL_ROLLOFF_FACTOR, 0f);
				AL10.alSourcef(s, AL10.AL_REFERENCE_DISTANCE, 1f);
				allSources.add(s);
				freeSources.add(s);
			}
			ready = !allSources.isEmpty();
			LOG.info("Audio ready: {} sources", allSources.size());
		} catch (Throwable t) {
			fail("init", t);
		}
	}

	private void fail(String where, Throwable t) {
		failures++;
		LOG.error("Audio error in {} ({}/3): {}", where, failures, t.toString());
		if (failures >= 3) {
			disabled = true;
			LOG.error("Audio disabled after repeated errors; the game continues without sound.");
		}
	}

	// ---------------------------------------------------------------- playback

	/** Plays a variant of a named sound (non-positional when {@code at} is null). Returns null if nothing plays. */
	public Voice play(String name, int salt, Category c, Vec3 at, float volume, float pitch, float ref, float max, boolean loop, int priority) {
		if (!available()) return null;
		Pcm p = bank.pick(name, salt);
		return p == null ? null : play(p, c, at, volume, pitch, ref, max, loop, priority);
	}

	public Voice play(Pcm pcm, Category c, Vec3 at, float volume, float pitch, float ref, float max, boolean loop, int priority) {
		if (!available() || pcm == null) return null;
		if (at != null && !loop && at.distance(camPos) > max) return null;
		try {
			int buffer = buffer(pcm);
			if (buffer < 0) return null;
			int src = acquire(priority);
			if (src < 0) {
				dropped++;
				return null;
			}
			Voice v = new Voice(pcm, c, at, volume, pitch, ref, max, loop, priority);
			v.source = src;
			AL10.alSourcei(src, AL10.AL_BUFFER, buffer);
			AL10.alSourcei(src, AL10.AL_LOOPING, loop ? AL10.AL_TRUE : AL10.AL_FALSE);
			apply(v);
			AL10.alSourcePlay(src);
			voices.add(v);
			return v;
		} catch (Throwable t) {
			fail("play " + pcm.name, t);
			return null;
		}
	}

	private int buffer(Pcm p) {
		Integer b = buffers.get(p);
		if (b != null) return b;
		int id = AL10.alGenBuffers();
		ShortBuffer data = MemoryUtil.memAllocShort(p.samples.length);
		try {
			data.put(p.samples).flip();
			AL10.alBufferData(id, p.channels == 2 ? AL10.AL_FORMAT_STEREO16 : AL10.AL_FORMAT_MONO16, data, p.sampleRate);
		} finally {
			MemoryUtil.memFree(data);
		}
		if (AL10.alGetError() != AL10.AL_NO_ERROR) {
			AL10.alDeleteBuffers(id);
			return -1;
		}
		buffers.put(p, id);
		bufferBytes += p.samples.length * 2L;
		return id;
	}

	private int acquire(int priority) {
		if (!freeSources.isEmpty()) return freeSources.remove(freeSources.size() - 1);
		Voice victim = null;
		for (Voice v : voices) {
			if (v.priority >= priority) continue;
			if (victim == null || v.priority < victim.priority || (v.priority == victim.priority && v.lastGain < victim.lastGain)) victim = v;
		}
		if (victim == null) return -1;
		int s = victim.source;
		AL10.alSourceStop(s);
		AL10.alSourcei(s, AL10.AL_BUFFER, 0);
		victim.source = -1;
		voices.remove(victim);
		return s;
	}

	private void release(Voice v) {
		if (v.source < 0) return;
		try {
			AL10.alSourceStop(v.source);
			AL10.alSourcei(v.source, AL10.AL_BUFFER, 0);
		} catch (Throwable t) {
			fail("stop", t);
		}
		freeSources.add(v.source);
		v.source = -1;
		voices.remove(v);
	}

	public void stopAll(Category c) {
		for (Voice v : new ArrayList<>(voices)) if (c == null || v.category == c) release(v);
	}

	// ---------------------------------------------------------------- per frame

	/** Updates listener frame, volumes, fades and spatial positions; reclaims finished sources. */
	public void update(Camera cam, float dt, GameSettings.Audio settings, boolean pauseWorld) {
		if (contextPending && !disabled) init();
		camPos.set(cam.position);
		cam.forward(fwd);
		cam.right(right);
		up.set(right).cross(fwd).normalize();
		if (up.y < 0) up.negate();
		master = settings.master;
		categoryGain[Category.MUSIC.ordinal()] = settings.music;
		categoryGain[Category.AMBIENT.ordinal()] = settings.ambient;
		categoryGain[Category.EFFECTS.ordinal()] = settings.effects;
		categoryGain[Category.VOICE.ordinal()] = settings.voice;
		categoryGain[Category.UI.ordinal()] = settings.ui;
		if (!available()) return;
		try {
			AL10.alListenerf(AL10.AL_GAIN, 1f);
			for (Voice v : new ArrayList<>(voices)) {
				if (v.fade != v.fadeTarget) {
					float step = v.fadeSpeed * dt;
					v.fade = v.fade < v.fadeTarget ? Math.min(v.fadeTarget, v.fade + step) : Math.max(v.fadeTarget, v.fade - step);
				}
				if (v.stopAfterFade && v.fade == v.fadeTarget && v.fadeTarget <= 0.001f) {
					release(v);
					continue;
				}
				boolean pausable = v.category != Category.MUSIC && v.category != Category.UI;
				if (pausable && pauseWorld && !v.pausedByWorld) {
					AL10.alSourcePause(v.source);
					v.pausedByWorld = true;
				} else if (v.pausedByWorld && !pauseWorld) {
					AL10.alSourcePlay(v.source);
					v.pausedByWorld = false;
				}
				if (!v.loop && !v.pausedByWorld && AL10.alGetSourcei(v.source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) {
					release(v);
					continue;
				}
				apply(v);
			}
			worldPaused = pauseWorld;
		} catch (Throwable t) {
			fail("update", t);
		}
	}

	private void apply(Voice v) {
		float gain = master * categoryGain[v.category.ordinal()] * v.volume * v.fade;
		if (v.position == null) {
			AL10.alSource3f(v.source, AL10.AL_POSITION, 0, 0, 0);
		} else {
			float rx = v.position.x - camPos.x, ry = v.position.y - camPos.y, rz = v.position.z - camPos.z;
			float d = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
			gain *= attenuation(d, v.refDistance, v.maxDistance);
			float x = rx * right.x + ry * right.y + rz * right.z;
			float y = rx * up.x + ry * up.y + rz * up.z;
			float z = -(rx * fwd.x + ry * fwd.y + rz * fwd.z);
			AL10.alSource3f(v.source, AL10.AL_POSITION, x, y, z);
		}
		v.lastGain = gain;
		AL10.alSourcef(v.source, AL10.AL_GAIN, Math.max(0f, Math.min(1f, gain)));
		AL10.alSourcef(v.source, AL10.AL_PITCH, Math.max(0.25f, Math.min(4f, v.pitch)));
	}

	/** Inverse-distance falloff past {@code ref}, faded to silence approaching {@code max}. */
	public static float attenuation(float d, float ref, float max) {
		if (d >= max) return 0f;
		float g = d <= ref ? 1f : ref / (ref + (d - ref));
		float edge = max * 0.75f;
		if (d > edge) g *= 1f - (d - edge) / (max - edge);
		return g;
	}

	// ---------------------------------------------------------------- diagnostics

	public int sourcesInUse() {
		return voices.size();
	}

	public int sourcesTotal() {
		return allSources.size();
	}

	public int buffersUploaded() {
		return buffers.size();
	}

	public long bufferBytes() {
		return bufferBytes;
	}

	public int dropped() {
		return dropped;
	}

	public boolean disabled() {
		return disabled;
	}

	public List<Voice> voices() {
		return voices;
	}

	/** True if the source behind this voice is currently playing in OpenAL (used by tests). */
	public boolean isPlaying(Voice v) {
		if (v == null || v.source < 0 || !ready) return false;
		return AL10.alGetSourcei(v.source, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING;
	}

	/** Playback position in seconds as reported by OpenAL (used by tests to see time advancing). */
	public float offsetSeconds(Voice v) {
		if (v == null || v.source < 0 || !ready) return -1f;
		return AL10.alGetSourcef(v.source, org.lwjgl.openal.AL11.AL_SEC_OFFSET);
	}
}
