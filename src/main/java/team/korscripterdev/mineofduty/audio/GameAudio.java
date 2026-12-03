package team.korscripterdev.mineofduty.audio;

import team.korscripterdev.mineofduty.audio.AudioEngine.Category;
import team.korscripterdev.mineofduty.audio.AudioEngine.Voice;
import team.korscripterdev.mineofduty.boss.BossEncounter;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.dialogue.DialogueDirector;
import team.korscripterdev.mineofduty.editor.EditorScreen;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.ending.EndingSequence;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.menu.CreditsScreen;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.screens.GameOverScreen;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.world.World;
import team.korscripterdev.mineofduty.world.generation.Terrain;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.zombie.InfectedType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Decides what the player hears: music by mood (with crossfades), ambience from weather, region,
 * time of day and shelter, footsteps, infected voices, boss and orb sounds, gameplay events, UI clicks
 * and the pitched babble that accompanies subtitles. All playback goes through {@link AudioEngine}.
 */
public final class GameAudio implements UiContext.Sounds {
	private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("MineOfDuty/Audio");
	private final GameEngine engine;
	private final AudioEngine audio;
	private final Dsp.Rand rand = new Dsp.Rand(0xA0D10L);

	// music
	private String musicState = "";
	private Voice music, musicOld;
	private float dangerHold;

	// ambience
	private final Map<String, Voice> loops = new LinkedHashMap<>();
	private final Map<String, Float> loopTargets = new HashMap<>();
	private float shelterTimer, indoor;
	private float birdTimer = 3f;
	private Voice campfire;
	private Voice orb;
	private boolean orbRestored;
	private final Map<String, Voice> pylons = new HashMap<>();
	private final Map<String, Boolean> pylonActive = new HashMap<>();

	// session tracking
	private GameSession session;
	private final Vec3 lastStep = new Vec3();
	private float stepDistance;
	private boolean wasOnGround = true;
	private float lastFallSpeed;
	private float hurtTimer;
	private final Map<Npc, float[]> npcState = new WeakHashMap<>();
	private final Map<String, Integer> bossPhase = new HashMap<>();
	private final Map<String, BossEncounter.State> bossState = new HashMap<>();
	private boolean restorationPlayed;
	private final List<float[]> thunder = new ArrayList<>();

	// dialogue babble
	private DialogueDirector.Subtitle lastSubtitle;
	private final List<float[]> syllables = new ArrayList<>();

	public GameAudio(GameEngine engine, AudioEngine audio) {
		this.engine = engine;
		this.audio = audio;
	}

	public String musicState() {
		return musicState;
	}

	public Map<String, Voice> loops() {
		return loops;
	}

	public Voice music() {
		return music;
	}

	// ---------------------------------------------------------------- UI

	@Override
	public void hover() {
		ui("ui_hover", 0.6f);
	}

	@Override
	public void click() {
		ui("ui_click", 1f);
	}

	@Override
	public void back() {
		ui("ui_back", 1f);
	}

	public void ui(String name, float volume) {
		audio.play(name, 0, Category.UI, null, volume, 1f, 1, 1, false, 5);
	}

	// ---------------------------------------------------------------- frame

	public void update(float dt, boolean paused) {
		Screen top = engine.screens().top();
		GameSession s = engine.session();
		if (s != session) attach(s);
		boolean showWorld = top != null && top.showsWorld() && engine.world() != null && engine.isLoaded();
		updateMusic(dt, top, s);
		if (showWorld) updateAmbience(dt, s);
		else fadeAllLoops(1.5f);
		if (s != null && !paused) {
			updatePlayer(dt, s);
			updateNpcs(dt, s);
			updateBosses(s);
			updateEnding(s);
		}
		if (s == null) {
			stopPylons();
			stopVoice(campfire);
			campfire = null;
		}
		updateThunder(dt);
		updateVoice(dt, s);
		hurtTimer = Math.max(0, hurtTimer - dt);
	}

	private void attach(GameSession s) {
		session = s;
		// danger from a previous session (e.g. a test play) must not carry into the new one
		hurtTimer = 0;
		dangerHold = 0;
		thunder.clear();
		syllables.clear();
		npcState.clear();
		bossPhase.clear();
		bossState.clear();
		restorationPlayed = false;
		stopPylons();
		if (s == null) return;
		lastStep.set(s.player().position());
		var ev = s.events();
		ev.subscribe(GameEvents.Sound.class, e -> {
			if (session != s) return;
			Vec3 at = e.positional() ? new Vec3(e.x(), e.y(), e.z()) : null;
			effect(e.name(), at, e.volume(), e.pitch());
			if (e.name().equals("hurt")) hurtTimer = 6f;
		});
		ev.subscribe(GameEvents.InfectedDowned.class, e -> atNpc(s, e.npc(), "down", 0.9f));
		ev.subscribe(GameEvents.NpcCured.class, e -> atNpc(s, e.npc(), "cure", 1f));
		ev.subscribe(GameEvents.NpcTurned.class, e -> atNpc(s, e.npc(), "turn", 1f));
		ev.subscribe(GameEvents.ItemCollected.class, e -> {
			if (e.count() > 0) ui("pickup", 0.8f);
		});
		ev.subscribe(GameEvents.ItemUsed.class, e -> {
			if (e.item().equals("cure_syringe") || e.item().equals("medkit") || e.item().equals("bandage") || e.item().equals("antiseptic")) effect("syringe", null, 0.8f, 1f);
		});
		ev.subscribe(GameEvents.RecordRead.class, e -> ui("page", 0.9f));
		ev.subscribe(GameEvents.MissionStarted.class, e -> ui("ui_notice", 0.8f));
		ev.subscribe(GameEvents.ObjectiveCompleted.class, e -> ui("ui_objective", 0.9f));
		ev.subscribe(GameEvents.MissionCompleted.class, e -> ui("ui_mission", 1f));
		ev.subscribe(GameEvents.MissionFailed.class, e -> ui("ui_fail", 1f));
		ev.subscribe(GameEvents.PlayerDowned.class, e -> effect("hurt", null, 1f, 0.8f));
		ev.subscribe(GameEvents.Lightning.class, e -> {
			// sound travels ~340 m/s: weaker flashes are further away and arrive later
			float delay = 0.3f + (1f - Math.min(1f, e.strength())) * 3f;
			thunder.add(new float[] {delay, e.strength()});
		});
	}

	private void atNpc(GameSession s, String id, String sound, float volume) {
		Npc n = s.npc(id);
		effect(sound, n == null ? null : n.position().copy().add(0, 1f, 0), volume, 1f);
	}

	/** Plays a world effect; {@code at == null} plays it at the listener. */
	public Voice effect(String name, Vec3 at, float volume, float pitch) {
		float ref = 3f, max = 60f;
		int prio = 3;
		switch (name) {
			case "shot" -> {
				ref = 6f;
				max = 140f;
				prio = 6;
			}
			case "thunder", "boss_roar", "boss_phase", "pylon_break", "bell" -> {
				ref = 25f;
				max = 600f;
				prio = 8;
			}
			case "impact" -> max = 45f;
			case "step_soft", "step_hard", "step_water", "land" -> {
				ref = 2f;
				max = 25f;
				prio = 1;
			}
			case "cure", "turn" -> {
				ref = 6f;
				max = 80f;
				prio = 7;
			}
			default -> {
			}
		}
		return audio.play(name, rand.pick(1 << 16), Category.EFFECTS, at, volume, pitch * rand.range(0.96f, 1.04f), ref, max, false, prio);
	}

	// ---------------------------------------------------------------- music

	private void updateMusic(float dt, Screen top, GameSession s) {
		String want;
		float gain;
		if (top instanceof EditorScreen) {
			want = "music_day";
			gain = 0.45f;
		} else if (s == null) {
			want = "music_menu";
			gain = 0.9f;
		} else if (s.endingActive() || top instanceof CreditsScreen) {
			want = "music_ending";
			gain = 1f;
		} else if (bossFight(s)) {
			want = "music_boss";
			gain = 0.9f;
		} else if (danger(s, dt)) {
			want = "music_danger";
			gain = 0.8f;
		} else if (s.flag("ending_complete")) {
			want = "music_restored";
			gain = 0.7f;
		} else if (s.isNight()) {
			want = "music_night";
			gain = 0.7f;
		} else {
			want = "music_day";
			gain = 0.6f;
		}
		if (top instanceof GameOverScreen) gain *= 0.4f;
		if (!want.equals(musicState) || music == null || !music.alive()) {
			boolean fast = want.equals("music_danger") || want.equals("music_boss");
			if (music != null && music.alive()) music.fadeTo(0f, fast ? 1.2f : 3f, true);
			musicOld = music;
			music = audio.play(want, 0, Category.MUSIC, null, gain, 1f, 1, 1, true, 9);
			if (music != null) {
				music.fade = 0f;
				music.fadeTo(1f, fast ? 1.2f : 3f, false);
				if (!want.equals(musicState)) LOG.info("Music -> {}", want);
				musicState = want;
			} else {
				musicState = "";
			}
		} else {
			music.setVolume(gain);
		}
	}

	private static boolean bossFight(GameSession s) {
		for (BossEncounter b : s.bosses().values()) if (b.state == BossEncounter.State.ACTIVE) return true;
		return false;
	}

	private boolean danger(GameSession s, float dt) {
		boolean now = hurtTimer > 0;
		Vec3 p = s.player().position();
		for (Npc n : s.npcs()) {
			if (now) break;
			if (n.isTurned() && !n.downed && n.perception.target != null && n.position().distance(p) < 30f) now = true;
		}
		if (now) dangerHold = 8f;
		else dangerHold = Math.max(0, dangerHold - dt);
		return dangerHold > 0;
	}

	// ---------------------------------------------------------------- ambience

	private void updateAmbience(float dt, GameSession s) {
		World w = engine.world();
		Vec3 cam = engine.camera().position;
		shelterTimer -= dt;
		if (shelterTimer <= 0) {
			shelterTimer = 0.4f;
			CollisionWorld.RayHit hit = w.collision.raycast(cam, new Vec3(0, 1, 0), 25f, false, null);
			float target = hit != null && !hit.terrain() ? 1f : 0f;
			indoor += (target - indoor) * 0.5f;
		}
		float ground = w.terrain.height(cam.x, cam.z);
		float under = cam.y < ground - 4f ? 1f : 0f;
		float open = (1f - indoor * 0.65f) * (1f - under * 0.9f);
		WeatherSystem ws = w.weather;
		boolean storm = ws.current() == WeatherSystem.Type.STORM;
		float rain = ws.rain();
		float night = isNight(w) ? 1f : 0f;
		Region.Kind kind = regionKind(w, cam);
		boolean nature = kind == Region.Kind.FOREST || kind == Region.Kind.CAMP || kind == Region.Kind.FARMLAND || kind == Region.Kind.WILDS || kind == Region.Kind.LAKE || kind == Region.Kind.MOUNTAIN;
		boolean urban = kind == Region.Kind.CITY || kind == Region.Kind.HOSPITAL || kind == Region.Kind.LAB || kind == Region.Kind.POWER_PLANT || kind == Region.Kind.BRIDGE;
		loopTargets.clear();
		loopTargets.put("rain_loop", storm ? 0f : rain * open);
		loopTargets.put("storm_loop", storm ? Math.max(0.4f, rain) * open : 0f);
		float altitude = Math.max(0f, Math.min(1f, (cam.y - 80f) / 200f));
		loopTargets.put("wind_loop", (0.18f + ws.windStrength() * 0.35f + altitude * 0.5f + (kind == Region.Kind.MOUNTAIN ? 0.3f : 0f)) * open);
		loopTargets.put("crickets_loop", nature && rain < 0.1f ? night * 0.7f * open : 0f);
		loopTargets.put("forest_loop", nature ? (0.55f - night * 0.25f) * open : 0f);
		loopTargets.put("city_loop", urban ? 0.6f * (1f - under) : 0f);
		loopTargets.put("water_loop", (kind == Region.Kind.LAKE || kind == Region.Kind.BRIDGE) ? 0.55f * open : 0f);
		loopTargets.put("underground_loop", under * 0.8f);
		for (Map.Entry<String, Float> e : loopTargets.entrySet()) loop(e.getKey(), e.getValue(), dt);
		// birds by day in the wild (more of them once the Earth is restored)
		birdTimer -= dt;
		if (birdTimer <= 0) {
			boolean restored = w.infection() < 0.5f;
			birdTimer = restored ? rand.range(2f, 6f) : rand.range(5f, 14f);
			if (nature && night < 0.5f && rain < 0.2f && under < 0.5f && indoor < 0.5f) {
				float a = rand.range(0, Dsp.TAU), d = rand.range(15, 40);
				Vec3 at = new Vec3(cam.x + (float) Math.cos(a) * d, cam.y + rand.range(6, 18), cam.z + (float) Math.sin(a) * d);
				audio.play("bird", rand.pick(1 << 16), Category.AMBIENT, at, rand.range(0.4f, 0.8f), rand.range(0.9f, 1.15f), 8f, 70f, false, 1);
			}
		}
		// campfire crackle at the nearest fire
		PointOfInterest fire = null;
		float best = 30f;
		for (PointOfInterest p : w.pois(PointOfInterest.Type.CAMPFIRE)) {
			float d = p.position.distance(cam);
			if (d < best) {
				best = d;
				fire = p;
			}
		}
		if (fire != null) {
			if (campfire == null || !campfire.alive()) campfire = audio.play("campfire_loop", 0, Category.AMBIENT, fire.position, 0.8f, 1f, 2.5f, 32f, true, 4);
			if (campfire != null) campfire.setPosition(fire.position);
		} else if (campfire != null) {
			campfire.stop();
			campfire = null;
		}
		// the Earth orb hums; after the restoration it sings in a major key
		PointOfInterest orbPoi = w.poi("earth_orb");
		boolean restored = w.infection() < 0.5f;
		if (orbPoi != null && orbPoi.position.distance(cam) < 160f) {
			if (orb == null || !orb.alive() || orbRestored != restored) {
				if (orb != null) orb.fadeTo(0, 2f, true);
				orb = audio.play(restored ? "orb_hum_restored" : "orb_hum", 0, Category.AMBIENT, orbPoi.position, 1f, 1f, 12f, 170f, true, 6);
				orbRestored = restored;
				if (orb != null) {
					orb.fade = 0;
					orb.fadeTo(1, 2f, false);
				}
			}
		} else if (orb != null) {
			orb.fadeTo(0, 1.5f, true);
			orb = null;
		}
	}

	private static boolean isNight(World w) {
		float h = w.timeOfDay();
		return h < 5.5f || h > 19.5f;
	}

	private static Region.Kind regionKind(World w, Vec3 p) {
		Region best = null;
		float bi = 0.2f;
		for (Region r : w.layout.regions) {
			float i = r.influence(p.x, p.z);
			if (i > bi) {
				bi = i;
				best = r;
			}
		}
		return best == null ? Region.Kind.WILDS : best.kind();
	}

	private void loop(String name, float target, float dt) {
		Voice v = loops.get(name);
		if (target <= 0.01f) {
			if (v != null) {
				v.fadeTo(0f, 2f, true);
				loops.remove(name);
			}
			return;
		}
		if (v == null || !v.alive()) {
			v = audio.play(name, 0, Category.AMBIENT, null, target, 1f, 1, 1, true, 4);
			if (v == null) return;
			v.fade = 0;
			v.fadeTo(1f, 2f, false);
			loops.put(name, v);
		}
		// smooth volume changes (weather ramps, walking indoors)
		v.volume += (target - v.volume) * Math.min(1f, dt * 1.5f);
	}

	private void fadeAllLoops(float seconds) {
		for (Iterator<Voice> it = loops.values().iterator(); it.hasNext(); ) {
			it.next().fadeTo(0f, seconds, true);
			it.remove();
		}
		if (campfire != null) {
			campfire.fadeTo(0, seconds, true);
			campfire = null;
		}
		if (orb != null) {
			orb.fadeTo(0, seconds, true);
			orb = null;
		}
	}

	private void stopVoice(Voice v) {
		if (v != null) v.stop();
	}

	// ---------------------------------------------------------------- player and NPCs

	private void updatePlayer(float dt, GameSession s) {
		Player p = s.player();
		var c = p.controller;
		Vec3 pos = p.position();
		if (c.onGround && !wasOnGround && lastFallSpeed < -5f) effect("land", pos, Math.min(1f, -lastFallSpeed / 12f), 1f);
		wasOnGround = c.onGround;
		lastFallSpeed = c.velocity.y;
		if (c.onGround && !p.downed) {
			stepDistance += pos.horizontalDistance(lastStep);
			float speed = c.velocity.horizontalLength();
			float stride = speed > 5.5f ? 1.9f : (c.crouching ? 0.95f : 1.55f);
			if (stepDistance > stride) {
				stepDistance = 0;
				float vol = speed > 5.5f ? 0.9f : (c.crouching ? 0.3f : 0.6f);
				effect(surface(s.world(), pos), pos, vol, 1f);
			}
		}
		lastStep.set(pos);
	}

	private static String surface(World w, Vec3 pos) {
		float ground = w.terrain.height(pos.x, pos.z);
		if (ground < Terrain.WATER_LEVEL + 0.1f && pos.y < Terrain.WATER_LEVEL + 0.4f) return "step_water";
		if (pos.y - ground > 0.25f) return "step_hard";
		if (w.weather.puddles() > 0.6f && w.weather.rain() > 0.4f) return "step_water";
		Region.Kind k = regionKind(w, pos);
		return k == Region.Kind.CITY || k == Region.Kind.LAB || k == Region.Kind.HOSPITAL || k == Region.Kind.POWER_PLANT || k == Region.Kind.TOWER || k == Region.Kind.BRIDGE ? "step_hard" : "step_soft";
	}

	/** Per NPC: [0] distance since last step, [1] voice timer, [2] was aggressive (0/1). */
	private void updateNpcs(float dt, GameSession s) {
		Vec3 p = s.player().position();
		for (Npc n : s.npcs()) {
			if (!n.alive()) continue;
			float d = n.position().distance(p);
			if (d > 40f) continue;
			float[] st = npcState.computeIfAbsent(n, k -> new float[] {0, rand.range(1f, 6f), 0});
			Vec3 pos = n.position();
			float speed = n.controller.velocity.horizontalLength();
			if (!n.downed && speed > 0.5f && d < 25f) {
				st[0] += speed * dt;
				if (st[0] > 1.6f) {
					st[0] = 0;
					audio.play(surface(s.world(), pos), rand.pick(1 << 16), Category.EFFECTS, pos, n.isTurned() ? 0.35f : 0.3f, rand.range(0.92f, 1.08f), 2f, 22f, false, 0);
				}
			}
			if (!n.isTurned() || n.downed) {
				st[2] = 0;
				continue;
			}
			boolean aggro = n.perception.target != null;
			Vec3 mouth = pos.copy().add(0, 1.6f, 0);
			float pitch = 1f / n.infectedType.scale * rand.range(0.92f, 1.08f);
			if (aggro && st[2] == 0) {
				String alert = n.infectedType == InfectedType.RUNNER ? "scream" : (n.infectedType == InfectedType.GLIMMER ? "glimmer" : "growl");
				audio.play(alert, rand.pick(1 << 16), Category.EFFECTS, mouth, 1f, pitch, 4f, 70f, false, 5);
				st[1] = rand.range(2f, 4f);
			}
			st[2] = aggro ? 1 : 0;
			st[1] -= dt;
			if (st[1] <= 0) {
				st[1] = aggro ? rand.range(2f, 4f) : rand.range(4f, 10f);
				String idle = switch (n.infectedType) {
					case BLOATER -> "gurgle";
					case GLIMMER -> "glimmer";
					default -> aggro ? "growl" : "groan";
				};
				audio.play(idle, rand.pick(1 << 16), Category.EFFECTS, mouth, aggro ? 0.9f : 0.7f, pitch, 3f, 45f, false, 2);
			}
		}
	}

	private void updateBosses(GameSession s) {
		for (BossEncounter b : s.bosses().values()) {
			BossEncounter.State prev = bossState.put(b.id, b.state);
			Vec3 at = b.position.copy().add(0, 2f, 0);
			if (prev != null && prev != b.state) {
				if (b.state == BossEncounter.State.ACTIVE) effect("boss_roar", at, 1f, 1f);
				if (b.state == BossEncounter.State.DEFEATED) effect("boss_phase", at, 1f, 0.8f);
			}
			Integer ph = bossPhase.put(b.id, b.phase);
			if (ph != null && ph != b.phase && b.state == BossEncounter.State.ACTIVE) effect("boss_phase", at, 1f, 1f);
			for (BossEncounter.Device d : b.devices) {
				String key = b.id + "|" + d.id;
				boolean active = b.state == BossEncounter.State.ACTIVE && d.active;
				Boolean was = pylonActive.put(key, d.active);
				if (b.id.equals("conductor")) {
					Voice v = pylons.get(key);
					if (active && (v == null || !v.alive())) pylons.put(key, audio.play("pylon_hum", 0, Category.EFFECTS, d.position, 0.8f, 1f, 4f, 60f, true, 4));
					else if (!active && v != null) {
						v.stop();
						pylons.remove(key);
					}
					if (was != null && was && !d.active && b.state == BossEncounter.State.ACTIVE) effect("pylon_break", d.position, 1f, 1f);
				}
			}
		}
	}

	private void stopPylons() {
		for (Voice v : pylons.values()) if (v != null) v.stop();
		pylons.clear();
		pylonActive.clear();
	}

	private void updateEnding(GameSession s) {
		EndingSequence e = s.ending();
		if (e == null) {
			restorationPlayed = false;
			return;
		}
		if (!restorationPlayed && e.time() >= EndingSequence.WAVE_START - 6f) {
			restorationPlayed = true;
			audio.play("restoration", 0, Category.EFFECTS, null, 1f, 1f, 1, 1, false, 9);
		}
	}

	private void updateThunder(float dt) {
		for (Iterator<float[]> it = thunder.iterator(); it.hasNext(); ) {
			float[] t = it.next();
			t[0] -= dt;
			if (t[0] <= 0) {
				it.remove();
				// variant 0 has the sharp crack of a close strike
				int variant = t[1] > 0.8f ? 0 : 1 + rand.pick(2);
				audio.play("thunder", variant, Category.AMBIENT, null, 0.6f + 0.4f * Math.min(1f, t[1]), rand.range(0.9f, 1.05f), 1, 1, false, 7);
			}
		}
	}

	// ---------------------------------------------------------------- dialogue babble

	private void updateVoice(float dt, GameSession s) {
		DialogueDirector.Subtitle sub = s == null ? null : s.dialogue().current();
		if (sub != null && sub != lastSubtitle && engine.settings().ui.voicePlayback) {
			String text = engine.lang().isKorean() ? sub.ko() : sub.en();
			int n = Math.max(2, Math.min(14, text.length() / (engine.lang().isKorean() ? 2 : 4)));
			float at = 0.05f;
			syllables.clear();
			for (int i = 0; i < n; i++) {
				syllables.add(new float[] {at, sub.voicePitch() * rand.range(0.92f, 1.1f)});
				at += rand.range(0.09f, 0.14f) + (rand.unit() < 0.15f ? 0.12f : 0f);
			}
		}
		lastSubtitle = sub;
		for (Iterator<float[]> it = syllables.iterator(); it.hasNext(); ) {
			float[] sy = it.next();
			sy[0] -= dt;
			if (sy[0] <= 0) {
				it.remove();
				audio.play("voice", rand.pick(1 << 16), Category.VOICE, null, 0.55f, Math.max(0.5f, sy[1]), 1, 1, false, 5);
			}
		}
	}
}
