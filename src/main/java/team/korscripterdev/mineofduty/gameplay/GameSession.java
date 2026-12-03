package team.korscripterdev.mineofduty.gameplay;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.ai.AiContext;
import team.korscripterdev.mineofduty.ai.decision.HumanBrain;
import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.ai.navigation.NavGrid;
import team.korscripterdev.mineofduty.ai.navigation.PathFinder;
import team.korscripterdev.mineofduty.ai.navigation.PathService;
import team.korscripterdev.mineofduty.ai.relationship.RelationshipGraph;
import team.korscripterdev.mineofduty.boss.AstronomerBoss;
import team.korscripterdev.mineofduty.boss.BossEncounter;
import team.korscripterdev.mineofduty.boss.BossHost;
import team.korscripterdev.mineofduty.boss.ConductorBoss;
import team.korscripterdev.mineofduty.boss.MatriarchBoss;
import team.korscripterdev.mineofduty.boss.WardenBoss;
import team.korscripterdev.mineofduty.community.Community;
import team.korscripterdev.mineofduty.community.CommunityManager;
import team.korscripterdev.mineofduty.core.EventBus;
import team.korscripterdev.mineofduty.core.FixedTimestep;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.dialogue.DialogueDirector;
import team.korscripterdev.mineofduty.engine.animation.CharacterModel;
import team.korscripterdev.mineofduty.engine.animation.CharacterParts;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.engine.renderer.DebugLines;
import team.korscripterdev.mineofduty.engine.scene.PointLight;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.ending.EndingSequence;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.mission.MissionDef;
import team.korscripterdev.mineofduty.mission.MissionEngine;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.npc.NpcIdentity;
import team.korscripterdev.mineofduty.story.RecordLibrary;
import team.korscripterdev.mineofduty.story.StoryFlags;
import team.korscripterdev.mineofduty.survivor.SurvivorDecision;
import team.korscripterdev.mineofduty.world.World;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.zombie.InfectedBrain;
import team.korscripterdev.mineofduty.zombie.InfectedType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A running playthrough. Owns every gameplay system and advances them at a fixed 60 Hz step:
 * player movement, NPC minds under an AI level-of-detail budget, infection and treatment, spawning,
 * communities, survivor decisions, missions, boss encounters and the ending.
 */
public final class GameSession implements AiContext, BossHost, MissionEngine.ActionRunner, MissionEngine.Conditions {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Session");
	public static final float FULL_LOD = 70f, MEDIUM_LOD = 220f, MODEL_RANGE = 115f;

	public record Notice(String ko, String en, String icon, float[] time) {
	}

	private final GameEngine engine;
	private final World world;
	private final GameData data;
	private final EventBus events = new EventBus();
	private final RelationshipGraph relations = new RelationshipGraph();
	private final CommunityManager communities;
	private final StoryFlags flags = new StoryFlags();
	private final MissionEngine missions;
	private final DialogueDirector dialogue;
	private final NavGrid nav;
	private final PathService paths;
	private final Player player;
	private final List<Npc> npcs = new ArrayList<>();
	private final Map<String, Npc> npcById = new HashMap<>();
	private final Map<String, BossEncounter> bosses = new LinkedHashMap<>();
	private final CharacterParts parts;
	private final FixedTimestep fixed = new FixedTimestep(60f, 6);
	private final Rng rng;
	private final List<GameEvents.Noise> noises = new ArrayList<>();
	private final List<Float> noiseTimes = new ArrayList<>();
	public final Map<String, Double> searchedLoot = new HashMap<>();
	public final Map<String, Integer> spawnedPois = new HashMap<>();
	public final Set<String> discovered = new HashSet<>();
	public final Set<String> recordsRead = new HashSet<>();
	private final Map<String, String> statusBeforeTurn = new HashMap<>();
	public final Map<String, Double> decisionDue = new HashMap<>();
	private final List<Notice> notices = new ArrayList<>();
	private final Set<String> insideTriggers = new HashSet<>();
	private final PlayerInput input = new PlayerInput();
	private PointLight flashlight;
	private PointLight muzzleLight;
	private float muzzleTimer;
	private EndingSequence ending;
	private double seconds;
	public double playSeconds;
	private float missionTimer;
	private float spawnTimer;
	private float banterTimer = 40f;
	private float regionBannerTime;
	private String regionBanner = "";
	private String currentRegion = "";
	private boolean aiEnabled = true;
	public boolean gameOver;
	private team.korscripterdev.mineofduty.editor.MapDocument customMap;
	private float aiMillis;
	private int aiFullCount, aiMediumCount, aiLowCount;
	private int npcCounter;
	private float lastHurtFlash;
	private final Vec3 tmp = new Vec3();

	public GameSession(GameEngine engine, World world, GameData data, CharacterParts parts, long seed) {
		this.engine = engine;
		this.world = world;
		this.data = data;
		this.parts = parts;
		this.rng = new Rng(seed ^ 0x5E55L);
		this.communities = new CommunityManager(seed);
		this.player = new Player(data.items);
		this.dialogue = new DialogueDirector(data.barks);
		this.nav = new NavGrid(world.collision, team.korscripterdev.mineofduty.world.generation.Terrain.WATER_LEVEL);
		this.paths = new PathService(new PathFinder(nav));
		this.missions = new MissionEngine(data.missions, events, this, this);
		flags.setListener((f, v) -> events.post(new GameEvents.FlagSet(f, v)));
		communities.setListener((c, key, detail) -> {
			String[] p = detail.split("\\|");
			String ko = p.length > 0 ? p[0] : detail, en = p.length > 1 ? p[1] : ko;
			String ck = c.nameKo, ce = c.nameEn;
			switch (key) {
				case "community.joined" -> notice(ck + ": " + ko + " 합류", ce + ": " + en + " joined", "USERS");
				case "community.left" -> notice(ck + ": " + ko + " 떠남", ce + ": " + en + " left", "USER");
				case "community.developed" -> notice(ck + " 거점이 발전했다 (단계 " + detail + ")", ce + " base developed (level " + detail + ")", "TOOL");
				case "community.received_aid" -> notice(ck + "이(가) " + ko + "의 지원을 받았다", ce + " received aid from " + en, "BOX");
				default -> {
				}
			}
		});
		world.weather.setListener(new WeatherSystem.Listener() {
			@Override
			public void onLightning(float strength) {
				events.post(new GameEvents.Lightning(strength));
			}

			@Override
			public void onWeatherChanged(WeatherSystem.Type from, WeatherSystem.Type to) {
				events.post(new GameEvents.WeatherChanged(from.name(), to.name()));
				Npc speaker = randomPartyMember();
				if (speaker != null) bark(speaker, "weather_" + to.name().toLowerCase(java.util.Locale.ROOT));
			}
		});
		events.subscribe(GameEvents.RecordRead.class, e -> flags.set("record:" + e.record(), true));
		events.subscribe(GameEvents.AreaEntered.class, e -> flags.set("visited:" + e.area(), true));
		events.subscribe(GameEvents.MissionCompleted.class, e -> {
			MissionDef d = missions.def(e.mission());
			if (d != null) notice("임무 완료: " + d.titleKo, "Mission complete: " + d.titleEn, "CHECK");
			flags.set("mission:" + e.mission(), true);
		});
		events.subscribe(GameEvents.MissionStarted.class, e -> {
			MissionDef d = missions.def(e.mission());
			if (d != null && d.kind != MissionDef.Kind.HIDDEN) notice("새 임무: " + d.titleKo, "New mission: " + d.titleEn, "FLAG");
		});
		events.subscribe(GameEvents.ObjectiveCompleted.class, e -> engine.requestCheckpoint());
		for (PointOfInterest poi : world.pois(PointOfInterest.Type.BOSS_ARENA)) {
			BossEncounter b = switch (poi.get("boss", "")) {
				case "conductor" -> new ConductorBoss(poi, poi.position.y);
				case "matriarch" -> new MatriarchBoss(poi);
				case "astronomer" -> new AstronomerBoss(poi);
				case "warden" -> new WardenBoss(poi, poi.position.y);
				default -> null;
			};
			if (b != null) bosses.put(b.id, b);
		}
	}

	// ================================================================== setup

	/** Populates a fresh playthrough. */
	public void startNewGame(List<NpcIdentity> companionIdentities) {
		world.setTimeOfDay(8.5f);
		world.setTotalHours(8.5);
		world.weather.setLocked(false);
		world.weather.set(WeatherSystem.Type.CLOUDY, true);
		float[] ps = world.layout.playerStart;
		player.controller.teleport(ps[0], world.terrain.height(ps[0], ps[2]) + 0.1f, ps[2]);
		player.yaw = (float) Math.PI * 0.75f;
		player.inventory.add("pulse_carbine", 1);
		player.inventory.add("pulse_cell", 48);
		player.inventory.add("bandage", 2);
		player.inventory.add("ration", 1);
		player.inventory.add("flashlight", 1);
		player.inventory.setQuick(0, "bandage");
		player.inventory.setQuick(1, "cure_syringe");
		player.inventory.setQuick(2, "ration");
		Vec3 campC = world.poi("camp_center").position;
		Community haven = communities.create("haven", "그린하우스 헤이븐", "Greenhouse Haven", campC.x, campC.y, campC.z);
		haven.playerHome = true;
		haven.food = 24;
		haven.medicine = 2;
		for (NpcIdentity id : companionIdentities) {
			PointOfInterest sp = world.poi("camp_spawn_" + id.companionIndex);
			Npc n = createNpc(id.id, id.id.hashCode(), sp.position.x, sp.position.y, sp.position.z);
			n.identity = id;
			n.armed = true;
			n.syringes = 0;
			n.status = Npc.Status.PARTY;
			n.facing = sp.yaw;
			communities.join(haven, n);
			relations.adjust(n.id, "player", 0.45f, 0.35f, 0.7f, 0);
			relations.adjust("player", n.id, 0.45f, 0.35f, 0.7f, 0);
			relations.setCompanions(n.id, "player", true);
			n.memories.remember(Memory.Type.MET, "player", "memory.survived_together", 0.9f, 0.8f, world.totalHours(), true);
		}
		for (NpcIdentity a : companionIdentities) {
			for (NpcIdentity b : companionIdentities) {
				if (a != b) relations.adjust(a.id, b.id, 0.35f + affinitySeed(a, b), 0.4f, 0.75f, 0);
			}
		}
		Vec3 farm = world.poi("farm_center").position;
		Community meadow = communities.create("meadowlight", "메도라이트", "Meadowlight", farm.x, farm.y, farm.z);
		meadow.food = 40;
		meadow.morale = 0.7f;
		meadow.trustPlayer = 0.3f;
		for (PointOfInterest p : world.pois(PointOfInterest.Type.NPC_SPAWN)) {
			String role = p.get("role", "");
			if (role.equals("meadowlight")) {
				Npc n = createNpc("meadow_" + p.get("index", "0"), (p.id + world.seed).hashCode(), p.position.x, p.position.y, p.position.z);
				n.identity = data.survivors.create(n.id, n.seed);
				n.armed = p.get("index", "0").equals("0");
				n.status = Npc.Status.HOME;
				communities.join(meadow, n);
			} else if (role.equals("stranded")) {
				Npc n = createNpc("stranded_" + p.get("index", "0"), (p.id + world.seed).hashCode(), p.position.x, p.position.y, p.position.z);
				n.identity = data.survivors.create(n.id, n.seed);
				n.status = Npc.Status.STRANDED;
				n.home.set(p.position);
				n.fatigue = 0.6f;
				n.mood = -0.4f;
			}
		}
		for (Npc a : npcs) {
			if (!"meadowlight".equals(a.community)) continue;
			for (Npc b : npcs) if (a != b && "meadowlight".equals(b.community)) relations.adjust(a.id, b.id, 0.3f, 0.45f, 0.6f, 0);
		}
		missions.startAvailable();
	}

	/**
	 * Starts a user map: the player at the map spawn with a basic kit, survivors and infected spawned
	 * from its markers, its time and weather. Campaign missions and the world encounter spawns stay off
	 * so the map plays as its author placed it.
	 */
	public void startCustomMap(team.korscripterdev.mineofduty.editor.MapDocument d) {
		customMap = d;
		world.setTimeOfDay(d.timeOfDay);
		world.setTotalHours(d.timeOfDay);
		world.weather.setLocked(false);
		world.weather.set(WeatherSystem.Type.valueOf(d.weather), true);
		team.korscripterdev.mineofduty.editor.MapDocument.Marker sp = d.spawn();
		player.controller.teleport(sp.x(), sp.y() + 0.1f, sp.z());
		player.yaw = sp.yaw();
		input.lookYaw = sp.yaw();
		player.inventory.add("pulse_carbine", 1);
		player.inventory.add("pulse_cell", 96);
		player.inventory.add("cure_syringe", 3);
		player.inventory.add("bandage", 3);
		player.inventory.add("ration", 2);
		player.inventory.add("flashlight", 1);
		player.inventory.setQuick(0, "bandage");
		player.inventory.setQuick(1, "cure_syringe");
		player.inventory.setQuick(2, "ration");
		Community home = communities.create("haven", d.name.isEmpty() ? "거점" : d.name, d.name.isEmpty() ? "Haven" : d.name, sp.x(), sp.y(), sp.z());
		home.playerHome = true;
		home.food = 12;
		int i = 0;
		for (team.korscripterdev.mineofduty.editor.MapDocument.Marker m : d.markers) {
			i++;
			switch (m.type()) {
				case "spawn" -> {
				}
				case "survivor" -> {
					Npc n = spawnSurvivor("map", m.x(), m.y(), m.z(), (long) i * 7919L ^ d.name.hashCode());
					n.facing = m.yaw();
					n.home.set(m.x(), m.y(), m.z());
				}
				default -> {
					Npc n = spawnInfected(m.x(), m.y(), m.z(), InfectedType.parse(m.type()));
					n.facing = m.yaw();
					n.home.set(m.x(), m.y(), m.z());
				}
			}
		}
	}

	/** The user map being played, or null in the campaign. */
	public team.korscripterdev.mineofduty.editor.MapDocument customMap() {
		return customMap;
	}

	private static float affinitySeed(NpcIdentity a, NpcIdentity b) {
		// personality chemistry: similar humor and shared tastes bring people closer
		float s = 0.15f - Math.abs(a.personality.humor - b.personality.humor) * 0.2f;
		for (String l : a.likes) if (b.likes.contains(l)) s += 0.1f;
		for (String l : a.likes) if (b.dislikes.contains(l)) s -= 0.1f;
		return s;
	}

	public Npc createNpc(String id, long seed, float x, float y, float z) {
		Npc n = new Npc(id, seed);
		n.controller.teleport(x, y + 0.05f, z);
		n.prevPosition.set(n.controller.position);
		n.home.set(x, y, z);
		n.infection.resistance = 0.15f;
		addNpc(n);
		return n;
	}

	public void addNpc(Npc n) {
		npcs.add(n);
		npcById.put(n.id, n);
		world.collision.addBody(n.body);
	}

	public void removeNpc(Npc n) {
		npcs.remove(n);
		npcById.remove(n.id);
		world.collision.removeBody(n.body);
		if (n.model != null) n.model.removeFromScene();
		n.model = null;
	}

	// ================================================================== frame update

	public void update(float frameDt) {
		if (gameOver) return;
		long t0 = System.nanoTime();
		seconds += frameDt;
		playSeconds += frameDt;
		int steps = fixed.advance(frameDt);
		for (int i = 0; i < steps; i++) step(fixed.step());
		input.clearEdges();
		paths.update(1_500_000L);
		dialogue.update(frameDt, world.totalHours());
		for (int i = notices.size() - 1; i >= 0; i--) {
			notices.get(i).time()[0] -= frameDt;
			if (notices.get(i).time()[0] <= 0) notices.remove(i);
		}
		regionBannerTime -= frameDt;
		lastHurtFlash = Math.max(0, lastHurtFlash - frameDt * 2f);
		if (ending != null) {
			ending.update(frameDt);
			if (ending.done()) finishEnding();
		}
		syncVisuals(frameDt);
		aiMillis = (System.nanoTime() - t0) / 1e6f;
	}

	private void step(float dt) {
		float hours = dt / world.secondsPerHour;
		player.prevPosition.set(player.controller.position);
		stepPlayer(dt, hours);
		for (Npc n : npcs) n.prevPosition.set(n.controller.position);
		stepAi(dt, hours);
		for (int i = noises.size() - 1; i >= 0; i--) {
			noiseTimes.set(i, noiseTimes.get(i) - dt);
			if (noiseTimes.get(i) <= 0) {
				noises.remove(i);
				noiseTimes.remove(i);
			}
		}
		spawnTimer -= dt;
		if (spawnTimer <= 0) {
			spawnTimer = 1f;
			updateSpawns();
			updateTriggers();
		}
		communities.update(world.totalHours(), this::npc);
		updateDecisions();
		missionTimer -= dt;
		if (missionTimer <= 0) {
			missionTimer = 0.25f;
			if (customMap == null) missions.update();
		}
		for (BossEncounter b : bosses.values()) b.update(this, dt);
		blockWardenBarrier();
		banterTimer -= dt;
		if (banterTimer <= 0) {
			banterTimer = 70f + rng.nextFloat() * 80f;
			banter();
		}
	}

	// ================================================================== player

	public PlayerInput input() {
		return input;
	}

	private void stepPlayer(float dt, float hours) {
		Player p = player;
		if (p.infection.update(hours, dt)) {
			playerDown("infection");
		}
		if (p.downed) {
			p.downedTimer -= dt;
			p.controller.step(world.collision, dt, 0, 0, 0, false);
			if (p.downedTimer <= 0) {
				Npc reviver = null;
				for (Npc n : npcs) if (n.inParty() && n.alive() && n.position().distance(p.position()) < 35f) reviver = n;
				if (reviver != null) {
					p.downed = false;
					p.health = 35f;
					if (p.infection.isTurned()) p.infection.set(Infection.State.EARLY, 0.3f, 0);
					bark(reviver, "revive");
					notice(reviver.identity.nameKo + "이(가) 당신을 일으켰다", reviver.identity.nameEn + " got you back on your feet", "HEART");
				} else {
					gameOver = true;
				}
			}
			return;
		}
		p.yaw = input.lookYaw;
		p.pitch = MathUtil.clamp(input.lookPitch, -1.45f, 1.45f);
		float fwd = input.forward, str = input.strafe;
		float len = (float) Math.sqrt(fwd * fwd + str * str);
		float wx = 0, wz = 0;
		if (len > 0.01f) {
			fwd /= Math.max(1f, len);
			str /= Math.max(1f, len);
			float sy = (float) Math.sin(p.yaw), cy = (float) Math.cos(p.yaw);
			wx = -sy * fwd + cy * str;
			wz = -cy * fwd - sy * str;
			float l = (float) Math.sqrt(wx * wx + wz * wz);
			if (l > 1e-4f) {
				wx /= l;
				wz /= l;
			}
		}
		boolean busy = p.busy();
		boolean sprinting = input.sprint && fwd > 0.1f && p.stamina > 0.05f && !input.crouch && !input.aim && !busy;
		p.controller.crouching = input.crouch;
		float speed = busy ? 0f : (sprinting ? 6.4f : (input.crouch ? 1.9f : (input.aim ? 2.6f : 4.1f)));
		p.stamina = MathUtil.clamp(p.stamina + (sprinting ? -dt * 0.14f : dt * 0.1f), 0f, 1f);
		p.controller.step(world.collision, dt, busy ? 0 : wx, busy ? 0 : wz, speed, input.jump && !busy);
		p.facing = p.yaw;
		p.syncBody();
		if (p.controller.onGround && p.controller.fallDistance > 6f) {
			p.health -= (p.controller.fallDistance - 6f) * 9f;
			p.controller.fallDistance = 0;
			if (p.health <= 0) playerDown("fall");
		}
		if (len > 0.1f && p.controller.onGround && sprinting) noise(p.position(), 14f);
		p.fireCooldown = Math.max(0, p.fireCooldown - dt);
		p.recoil = Math.max(0, p.recoil - dt * 6f);
		p.aimBlend = MathUtil.approach(p.aimBlend, input.aim && !busy ? 1f : 0f, dt * 6f);
		if (p.reloadTimer > 0) {
			p.reloadTimer -= dt;
			if (p.reloadTimer <= 0) finishReload();
		}
		if (input.fire && !busy) fire();
		if (p.treatingTimer > 0) {
			p.treatingTimer -= dt;
			Npc t = npcById.get(p.treatingTarget);
			if (t == null || t.position().distance(p.position()) > 3.5f) {
				p.treatingTimer = 0;
			}
		}
		// keep the player out of deep water: swim back to shore gently
		float ground = world.terrain.height(p.position().x, p.position().z);
		if (ground < team.korscripterdev.mineofduty.world.generation.Terrain.WATER_LEVEL - 1.4f && p.position().y < team.korscripterdev.mineofduty.world.generation.Terrain.WATER_LEVEL) {
			p.controller.position.y = team.korscripterdev.mineofduty.world.generation.Terrain.WATER_LEVEL - 1.2f;
			p.controller.velocity.y = Math.max(p.controller.velocity.y, 0);
		}
	}

	private void playerDown(String cause) {
		if (player.downed) return;
		player.downed = true;
		player.downedTimer = 6f;
		player.health = 0;
		events.post(new GameEvents.PlayerDowned(cause));
		notice("쓰러졌다…", "You are down...", "WARNING");
	}

	@Override
	public void hurtPlayer(float damage, float infection, Npc source) {
		hurtPlayer(damage, infection);
	}

	@Override
	public void hurtPlayer(float damage, float infection) {
		if (player.downed || ending != null) return;
		float scale = switch (engine.settings().gameplay.difficulty) {
			case "STORY" -> 0.5f;
			case "HARD" -> 1.4f;
			default -> 1f;
		};
		player.health -= damage * scale;
		lastHurtFlash = 1f;
		events.post(GameEvents.Sound.local(infection > 0 ? "bite" : "hurt", 1f));
		if (infection > 0) {
			boolean wasInfected = player.infection.isInfected();
			player.infection.expose(infection * scale);
			if (!wasInfected && player.infection.isInfected()) notice("감염되었다! 치료 주사기가 필요하다.", "You are infected! You need a cure syringe.", "BIOHAZARD");
		}
		if (player.health <= 0) playerDown("attack");
	}

	public float hurtFlash() {
		return lastHurtFlash;
	}

	private void fire() {
		Player p = player;
		if (!p.hasWeapon() || p.fireCooldown > 0 || p.reloadTimer > 0) return;
		if (p.magazine <= 0) {
			if (!p.inventory.has("pulse_cell", 1)) {
				p.fireCooldown = 0.35f;
				events.post(GameEvents.Sound.local("dry_fire", 0.8f));
			}
			reload();
			return;
		}
		p.fireCooldown = 0.17f;
		events.post(GameEvents.Sound.local("shot", 0.85f));
		p.magazine--;
		p.recoil = Math.min(1f, p.recoil + 0.35f);
		Vec3 eye = p.eyePosition(new Vec3());
		float spread = (1f - p.aimBlend) * 0.012f + (p.controller.velocity.horizontalLength() > 3f ? 0.01f : 0f);
		float yaw = p.yaw + (rng.nextFloat() - 0.5f) * spread, pitch = p.pitch + (rng.nextFloat() - 0.5f) * spread;
		Vec3 dir = new Vec3(-(float) Math.sin(yaw) * (float) Math.cos(pitch), (float) Math.sin(pitch), -(float) Math.cos(yaw) * (float) Math.cos(pitch));
		noise(p.position(), 45f);
		muzzleTimer = 0.06f;
		shoot(eye, dir, "player", 34f);
	}

	/** Resolves a pulse shot: boss devices first, then characters and geometry. */
	private void shoot(Vec3 eye, Vec3 dir, String shooter, float damage) {
		float maxDist = 120f;
		for (BossEncounter b : bosses.values()) {
			float t = b.shot(this, eye, dir, maxDist);
			if (t >= 0) {
				impact(eye.copy().addScaled(dir, t));
				return;
			}
		}
		Object ignore = shooter.equals("player") ? player : npcById.get(shooter);
		CollisionWorld.RayHit hit = world.collision.raycast(eye, dir, maxDist, true, ignore);
		if (hit == null) return;
		impact(hit.point());
		if (hit.body() != null && hit.body().owner instanceof Npc n && n.isTurned() && !n.downed) {
			float effective = damage * (100f / n.infectedType.toughness);
			n.health -= effective;
			n.animator.triggerHit();
			n.perception.lastKnown.set(eye);
			n.perception.heardAt.set(eye);
			n.perception.heardAge = 0;
			if (n.health <= 0) {
				n.health = 0.01f;
				InfectedBrain.down(n, this, shooter);
			}
		}
	}

	private void impact(Vec3 at) {
		events.post(GameEvents.Sound.at("impact", at, 0.7f));
		ParticleSystem ps = particles();
		if (ps != null) ps.emit(ParticleSystem.ENERGY, at, new Vec3(0, 1.2f, 0), 2.5f, 6);
	}

	public void reload() {
		Player p = player;
		if (p.reloadTimer > 0 || p.magazine >= Player.MAGAZINE_SIZE || !p.inventory.has("pulse_cell", 1)) return;
		p.reloadTimer = 1.6f;
		events.post(GameEvents.Sound.local("reload", 0.8f));
	}

	private void finishReload() {
		Player p = player;
		int need = Player.MAGAZINE_SIZE - p.magazine;
		int have = Math.min(need, p.inventory.count("pulse_cell"));
		p.inventory.remove("pulse_cell", have, false);
		p.magazine += have;
	}

	@Override
	public void npcShoot(Npc shooter, Npc target) {
		Vec3 eye = shooter.eyePosition(new Vec3());
		Vec3 aim = target.position().copy().add(0, 1.2f, 0).sub(eye);
		float dist = aim.length();
		aim.normalize();
		float miss = (1f - shooter.identity.fighter) * 0.08f + dist * 0.0015f;
		aim.add((rng.nextFloat() - 0.5f) * miss, (rng.nextFloat() - 0.5f) * miss, (rng.nextFloat() - 0.5f) * miss).normalize();
		shooter.animator.triggerAttack();
		events.post(GameEvents.Sound.at("shot", eye, 0.8f));
		noise(shooter.position(), 40f);
		shoot(eye, aim, shooter.id, 26f);
	}

	// ================================================================== AI scheduling

	private void stepAi(float dt, float hours) {
		if (!aiEnabled) return;
		long start = System.nanoTime();
		long budget = engine.settings().developer.aiBudgetMicros * 1000L;
		Vec3 pp = player.position();
		aiFullCount = aiMediumCount = aiLowCount = 0;
		for (Npc n : new ArrayList<>(npcs)) {
			if (!n.alive()) continue;
			// infection progression for everyone
			if (n.infection.update(hours, dt)) onTurned(n);
			if (n.infection.state() == Infection.State.RECOVERING && n.downed) n.downed = false;
			if (!n.isTurned() && n.infection.state() == Infection.State.RECOVERING && "treating".equals(n.goal)) onCured(n, n.goalDetail);
			n.fatigue = MathUtil.saturate(n.fatigue + hours * (isNight() ? 0.05f : 0.03f));
			n.hunger = MathUtil.saturate(n.hunger + hours * 0.04f);
			n.talkCooldown = Math.max(0, n.talkCooldown - dt);
			float d = n.position().distance(pp);
			boolean sameLevel = Math.abs(n.position().y - pp.y) < 25f;
			n.lod = d < FULL_LOD && sameLevel ? Npc.Lod.FULL : (d < MEDIUM_LOD ? Npc.Lod.MEDIUM : Npc.Lod.LOW);
			boolean overBudget = System.nanoTime() - start > budget;
			switch (n.lod) {
				case FULL -> {
					aiFullCount++;
					if (overBudget) {
						n.controller.step(world.collision, dt, 0, 0, 0, false);
						break;
					}
					think(n, dt, 0.5f);
					moveFull(n, dt);
				}
				case MEDIUM -> {
					aiMediumCount++;
					n.lowSimTimer += dt;
					if (n.lowSimTimer < 0.25f || overBudget) break;
					float sdt = n.lowSimTimer;
					n.lowSimTimer = 0;
					think(n, sdt, 1.5f);
					moveSimple(n, sdt);
				}
				default -> {
					aiLowCount++;
					n.lowSimTimer += dt;
					if (n.lowSimTimer < 2f || overBudget) break;
					float sdt = n.lowSimTimer;
					n.lowSimTimer = 0;
					think(n, sdt, 4f);
					moveSimple(n, sdt);
				}
			}
			n.syncBody();
		}
	}

	private void think(Npc n, float dt, float decideInterval) {
		n.attackCooldown = Math.max(0, n.attackCooldown - dt);
		if (n.isTurned()) {
			InfectedBrain.think(n, this, dt);
			return;
		}
		if (n.identity == null || n.scripted) return;
		if (n.status == Npc.Status.STRANDED) {
			n.stop();
			n.animator.sitting = true;
			return;
		}
		if (n.status == Npc.Status.TRAVELING && !n.goalDetail.isEmpty()) {
			Npc leader = npcById.get(n.goalDetail);
			if (leader != null) {
				if (leader.position().distance(n.position()) > 3f) n.moveTo(leader.position(), leader.position().distance(n.position()) > 8 ? 3.4f : 1.8f, this);
				else n.stop();
			}
			return;
		}
		if (n.infection.state() == Infection.State.TREATING) {
			n.stop();
			n.animator.downed = true;
			return;
		}
		n.animator.downed = false;
		// sight: humans watch for infected
		List<team.korscripterdev.mineofduty.entity.Actor> cand = new ArrayList<>();
		for (Npc o : npcs) if (o.isTurned() && !o.downed && o.position().distance(n.position()) < 35f) cand.add(o);
		float range = isNight() ? 18f : 32f;
		n.perception.update(dt, n, n.facing, cand, world.collision, 0.2f, range, 1f, noises, a -> a instanceof Npc o && o.isTurned() && !o.downed);
		n.brainTimer -= dt;
		if (n.brainTimer <= 0) {
			n.brainTimer = decideInterval * (0.8f + rng.nextFloat() * 0.4f);
			HumanBrain.decide(n, this);
		}
		HumanBrain.act(n, this, dt);
	}

	private void moveFull(Npc n, float dt) {
		float[] dir = n.steer(npcs, player);
		boolean moving = dir[0] != 0 || dir[1] != 0;
		float speed = moving ? n.moveSpeed : 0f;
		if (n.downed || n.infection.state() == Infection.State.TREATING) speed = 0;
		n.controller.crouching = n.crouching;
		n.controller.step(world.collision, dt, moving ? dir[0] : 0, moving ? dir[1] : 0, speed, false);
		n.updateFacing(dir[0], dir[1], dt);
		n.checkStuck(dt);
	}

	/** Kinematic travel for distant NPCs: follow the path without collision and stick to the ground. */
	private void moveSimple(Npc n, float dt) {
		if (n.downed) return;
		float[] dir = n.steer(List.of(), null);
		if (dir[0] == 0 && dir[1] == 0) return;
		Vec3 p = n.controller.position;
		p.x += dir[0] * n.moveSpeed * dt;
		p.z += dir[1] * n.moveSpeed * dt;
		float g = world.collision.groundHeight(p.x, p.z, p.y + 1f, 0.3f);
		if (g > -9000f) p.y = g;
		n.facing = (float) Math.atan2(-dir[0], -dir[1]);
	}

	// ================================================================== infection and treatment

	private void onTurned(Npc n) {
		statusBeforeTurn.put(n.id, n.status.name());
		n.downed = false;
		n.health = n.maxHealth;
		n.stop();
		n.brainState = null;
		n.infectedType = InfectedType.WALKER;
		n.perception.forget();
		events.post(new GameEvents.NpcTurned(n.id));
		if (n.identity != null) {
			notice(n.identity.nameKo + "이(가) 완전히 감염되었다…", n.identity.nameEn + " has fully turned...", "BIOHAZARD");
			for (Npc o : npcs) {
				if (o != n && o.isHuman() && o.position().distance(n.position()) < 30f && o.identity != null) {
					bark(o, "companion_turned");
					o.stress = Math.min(1f, o.stress + 0.4f);
					o.memories.remember(Memory.Type.LOST_SOMEONE, n.id, "memory.turned", 0.8f, -0.8f, world.totalHours(), false);
				}
			}
		}
	}

	/** Whether the player could give {@code n} a cure right now. */
	public boolean canPlayerCure(Npc n) {
		return n.infection.canTreat(n.downed) && player.inventory.has("cure_syringe", 1) && !player.busy();
	}

	/** The player gives a cure dose. */
	public boolean playerCure(Npc n) {
		if (!canPlayerCure(n)) return false;
		player.inventory.remove("cure_syringe", 1, false);
		beginTreatment(n, "player");
		player.treatingTimer = Infection.TREATMENT_SECONDS;
		player.treatingTarget = n.id;
		events.post(new GameEvents.ItemUsed("cure_syringe", n.id));
		return true;
	}

	@Override
	public boolean npcCures(Npc medic, Npc patient) {
		if (!patient.infection.canTreat(patient.downed)) return false;
		if (medic.syringes <= 0) return false;
		medic.syringes--;
		beginTreatment(patient, medic.id);
		bark(medic, "treating");
		return true;
	}

	private void beginTreatment(Npc n, String by) {
		n.infection.startTreatment(true);
		n.goal = "treating";
		n.goalDetail = by;
		n.stop();
		ParticleSystem ps = particles();
		if (ps != null) ps.emit(ParticleSystem.CURE, n.position().copy().add(0, 1, 0), new Vec3(0, 0.8f, 0), 1.2f, 30);
	}

	/** Treatment finished: the person is human again (with a new identity if they were an unknown infected). */
	private void onCured(Npc n, String by) {
		boolean unknown = n.identity == null;
		if (unknown) n.identity = data.survivors.create(n.id, n.seed);
		n.goal = "recovering";
		n.goalDetail = "";
		n.downed = false;
		n.health = Math.max(n.health, 40f);
		n.brainState = null;
		n.perception.forget();
		n.animator.downed = false;
		if (n.model != null) {
			n.model.removeFromScene();
			n.model = null;
		}
		n.memories.remember(Memory.Type.CURED, by, "memory.cured_by", 1f, 1f, world.totalHours(), true);
		relations.adjust(n.id, by, 0.45f, 0.35f, 0.3f, 0);
		if (!by.equals("player")) relations.adjust(n.id, "player", 0.1f, 0.05f, 0.05f, 0);
		flags.increment("cures", 1);
		String prev = statusBeforeTurn.remove(n.id);
		if (n.isCompanion() || (prev != null && !unknown)) {
			n.status = prev != null ? Npc.Status.valueOf(prev) : Npc.Status.HOME;
			if (n.status == Npc.Status.MISSING || n.status == Npc.Status.STRANDED) n.status = Npc.Status.HOME;
		} else {
			n.status = Npc.Status.INDEPENDENT;
			n.home.set(n.position());
			decisionDue.put(n.id, world.totalHours() + 0.25);
		}
		events.post(new GameEvents.NpcCured(n.id, by, unknown));
		bark(n, unknown ? "cured_stranger" : "cured_companion");
		String nm = n.identity.nameKo, ne = n.identity.nameEn;
		notice(unknown ? "치료 성공: " + nm + "(이)라는 사람이 돌아왔다" : nm + "이(가) 회복되었다", unknown ? "Cured: a person named " + ne + " is back" : ne + " has recovered", "SYRINGE");
		for (Npc o : npcs) if (o != n && o.isHuman() && o.identity != null && o.position().distance(n.position()) < 20f) bark(o, "witness_cure");
		if (by.equals("player") && unknown) spawnCureLoot(n);
	}

	private void spawnCureLoot(Npc n) {
		if (n.infectedType == InfectedType.GLIMMER) {
			player.inventory.add("antiseptic", 2);
			notice("빛나는 감염체에게서 항감염 앰플을 얻었다", "The glimmer left behind antiviral ampoules", "SPARKLE");
		}
	}

	/** Called by the ending's restoration wave. */
	public void cureByRestoration(Npc n) {
		if (n.isTurned()) {
			n.infection.set(Infection.State.RECOVERING, 0, 1f);
			onCured(n, "restoration");
		} else if (n.infection.isInfected()) {
			n.infection.set(Infection.State.RECOVERING, 0, 1f);
		}
	}

	// ================================================================== survivor decisions

	private void updateDecisions() {
		double now = world.totalHours();
		for (Map.Entry<String, Double> e : new ArrayList<>(decisionDue.entrySet())) {
			if (e.getValue() > now) continue;
			decisionDue.remove(e.getKey());
			Npc n = npcById.get(e.getKey());
			if (n == null || !n.isHuman() || n.identity == null) continue;
			applyDecision(n, decide(n));
		}
		// periodic re-evaluation for community members (once per in-game day each)
		if (rng.chance(0.002f)) {
			Npc n = npcs.get(rng.nextInt(npcs.size()));
			if (n.isHuman() && n.identity != null && !n.isCompanion() && !n.community.isEmpty() && n.status != Npc.Status.PARTY) {
				SurvivorDecision.Choice c = decide(n);
				if (c == SurvivorDecision.Choice.BETRAY || c == SurvivorDecision.Choice.INDEPENDENT || c == SurvivorDecision.Choice.JOIN_OTHER_COMMUNITY) applyDecision(n, c);
			}
		}
	}

	public SurvivorDecision.Choice decide(Npc n) {
		Community haven = communities.get("haven"), meadow = communities.get("meadowlight");
		RelationshipGraph.Relation r = relations.get(n.id, "player");
		int party = 0;
		for (Npc o : npcs) if (o.inParty()) party++;
		boolean curedByPlayer = n.memories.has(Memory.Type.CURED, "player");
		boolean recent = n.memories.about("player", world.totalHours()).stream().anyMatch(m -> m.type == Memory.Type.CURED && world.totalHours() - m.hour < 2);
		SurvivorDecision.Situation s = new SurvivorDecision.Situation(n.identity.personality, r.trust, r.affinity, n.memories.feelingAbout("player", world.totalHours()),
				curedByPlayer, "haven".equals(n.community), haven == null ? 0 : haven.morale, haven == null ? 0 : haven.food / Math.max(1, haven.size() * 2f),
				meadow == null ? 0 : meadow.morale, meadow != null && !"meadowlight".equals(n.community), party, recent);
		return SurvivorDecision.decide(s, new Rng(n.seed ^ (long) (world.totalHours() * 7)));
	}

	public void applyDecision(Npc n, SurvivorDecision.Choice c) {
		Community haven = communities.get("haven"), meadow = communities.get("meadowlight");
		String nm = n.identity.nameKo, ne = n.identity.nameEn;
		switch (c) {
			case JOIN_PARTY -> {
				if (haven != null) communities.join(haven, n);
				n.status = Npc.Status.PARTY;
				relations.setCompanions(n.id, "player", true);
				notice(nm + "이(가) 동행하기로 했다", ne + " decided to travel with you", "USERS");
				bark(n, "decision_join");
			}
			case JOIN_PLAYER_COMMUNITY -> {
				if (haven != null) communities.join(haven, n);
				n.status = Npc.Status.HOME;
				bark(n, "decision_camp");
			}
			case JOIN_OTHER_COMMUNITY -> {
				if (meadow != null) communities.join(meadow, n);
				n.status = Npc.Status.HOME;
				notice(nm + "이(가) 메도라이트로 향했다", ne + " set off for Meadowlight", "MAP");
				bark(n, "decision_other");
			}
			case INDEPENDENT -> {
				communities.leave(n, "independent");
				n.status = Npc.Status.INDEPENDENT;
				float a = rng.nextFloat() * 6.28f;
				n.home.set(n.position().x + (float) Math.cos(a) * 200f, 0, n.position().z + (float) Math.sin(a) * 200f);
				n.home.y = world.terrain.height(n.home.x, n.home.z);
				bark(n, "decision_alone");
			}
			case LEAVE_FOR_A_WHILE -> {
				n.status = Npc.Status.INDEPENDENT;
				decisionDue.put(n.id, world.totalHours() + 8 + rng.nextFloat() * 10);
				bark(n, "decision_later");
			}
			case STAY -> {
			}
			case BETRAY -> {
				Community from = communities.get(n.community);
				if (from != null) {
					float taken = Math.min(from.food, 6f);
					from.food -= taken;
					from.morale = Math.max(0, from.morale - 0.2f);
					from.addLog("community.betrayed:" + nm + "|" + ne);
				}
				communities.leave(n, "betrayal");
				n.status = Npc.Status.INDEPENDENT;
				relations.adjust("player", n.id, -0.4f, -0.5f, 0, 0.3f);
				for (Npc o : npcs) if (o.isHuman() && o != n && o.identity != null && "haven".equals(o.community)) {
					relations.adjust(o.id, n.id, -0.5f, -0.6f, 0, 0.4f);
					o.memories.remember(Memory.Type.HARMED_BY, n.id, "memory.betrayed", 0.85f, -0.9f, world.totalHours(), true);
				}
				notice(nm + "이(가) 식량을 챙겨 몰래 떠났다", ne + " slipped away with some of the food", "WARNING");
			}
		}
		events.post(new GameEvents.NpcDecision(n.id, c.name()));
	}

	// ================================================================== spawning and triggers

	private void updateSpawns() {
		if (ending != null || world.infection() < 0.05f || customMap != null) return;
		Vec3 pp = player.position();
		for (PointOfInterest poi : world.pois(PointOfInterest.Type.ZOMBIE_SPAWN)) {
			if (spawnedPois.containsKey(poi.id)) continue;
			if (poi.position.distance(pp) > 140f) continue;
			int count = (int) poi.getFloat("count", 2);
			String[] types = poi.get("types", "walker").split(",");
			for (int i = 0; i < count; i++) {
				float a = i * 2.4f, r = i == 0 ? 0 : 2.5f;
				float x = poi.position.x + (float) Math.cos(a) * r, z = poi.position.z + (float) Math.sin(a) * r;
				float y = poi.position.y;
				Npc n = spawnInfected(x, y, z, InfectedType.parse(types[i % types.length]));
				if ("subject_zero".equals(poi.get("story", ""))) {
					removeNpc(n);
					n = new Npc("subject_zero", 0x5B1EC7L);
					n.controller.teleport(x, y + 0.05f, z);
					n.home.set(x, y, z);
					n.infection.set(Infection.State.FULL, 1f, 0);
					n.infectedType = InfectedType.GLIMMER;
					addNpc(n);
				}
			}
			spawnedPois.put(poi.id, count);
		}
	}

	@Override
	public Npc spawnInfected(float x, float y, float z, InfectedType type) {
		Npc n = createNpc("inf_" + (npcCounter++) + "_" + Long.toHexString(rng.nextLong() & 0xFFFFFF), rng.nextLong(), x, y, z);
		n.infection.set(Infection.State.FULL, 1f, 0);
		n.infectedType = type;
		n.maxHealth = 100f;
		n.health = 100f;
		return n;
	}

	private void updateTriggers() {
		Vec3 pp = player.position();
		for (PointOfInterest poi : world.pois(PointOfInterest.Type.TRIGGER)) {
			float r = poi.getFloat("radius", 20f);
			boolean in = poi.position.distance(pp) < r;
			if (in && insideTriggers.add(poi.id)) events.post(new GameEvents.AreaEntered(poi.get("area", poi.id), "player"));
			if (!in) insideTriggers.remove(poi.id);
		}
		Region r = world.layout.regionAt(pp.x, pp.z);
		if (!r.id().equals(currentRegion)) {
			currentRegion = r.id();
			regionBanner = r.id();
			regionBannerTime = 4.5f;
			if (discovered.add(r.id())) {
				events.post(new GameEvents.PlaceDiscovered(r.id()));
				events.post(new GameEvents.AreaEntered(r.id(), "player"));
				Npc s = randomPartyMember();
				if (s != null) bark(s, "discover_" + r.kind().name().toLowerCase(java.util.Locale.ROOT));
				for (Npc n : npcs) if (n.inParty()) n.memories.remember(Memory.Type.DISCOVERED_PLACE, r.id(), "memory.discovered", 0.5f, 0.3f, world.totalHours(), false);
				engine.requestCheckpoint();
			}
		}
		// survivors the party walks past are remembered so companions can go back for them later
		for (Npc n : npcs) {
			if (n.status != Npc.Status.STRANDED || n.position().distance(pp) > 25f) continue;
			for (Npc c : npcs) if (c.inParty()) c.memories.remember(Memory.Type.DISCOVERED_PLACE, "stranded:" + n.id, "memory.saw_stranded", 0.7f, 0.2f, world.totalHours(), false);
		}
	}

	private void blockWardenBarrier() {
		BossEncounter w = bosses.get("warden");
		if (w == null || w.state != BossEncounter.State.DORMANT) return;
		boolean relics = flags.is("conductor_defeated") && flags.is("matriarch_defeated") && flags.is("astronomer_defeated");
		if (relics) return;
		Vec3 pp = player.position();
		float d = pp.horizontalDistance(w.arena);
		if (d < w.radius && d > w.radius - 6f) {
			Vec3 out = pp.copy().sub(w.arena);
			out.y = 0;
			out.normalize().mul(w.radius + 0.5f);
			player.controller.position.x = w.arena.x + out.x;
			player.controller.position.z = w.arena.z + out.z;
			if (rng.chance(0.05f)) notice("보랏빛 장벽이 길을 막는다. 세 개의 유물이 필요하다.", "A violet barrier bars the way. Three relics are needed.", "LOCK");
		}
	}

	// ================================================================== interactions

	/** The best interaction in front of the player, or null. */
	public Interaction findInteraction() {
		if (player.busy()) return null;
		Vec3 eye = player.eyePosition(new Vec3());
		Vec3 look = new Vec3(-(float) Math.sin(player.yaw) * (float) Math.cos(player.pitch), (float) Math.sin(player.pitch), -(float) Math.cos(player.yaw) * (float) Math.cos(player.pitch));
		Interaction best = null;
		float bestScore = 0.55f;
		for (Npc n : npcs) {
			if (!n.alive()) continue;
			Vec3 c = n.position().copy().add(0, n.downed ? 0.3f : 1.1f, 0);
			float s = score(eye, look, c, 3.2f);
			if (s <= bestScore) continue;
			if (n.isTurned()) {
				if (!n.downed) continue;
				boolean can = canPlayerCure(n);
				best = new Interaction(Interaction.Kind.CURE, n.id, c, "interact.cure", n.displayName(engine.lang().isKorean()), can,
						player.inventory.has("cure_syringe", 1) ? "interact.cannot" : "interact.need_syringe");
			} else if (n.infection.isInfected() && n.infection.canTreat(false)) {
				best = new Interaction(Interaction.Kind.CURE, n.id, c, "interact.cure", n.displayName(engine.lang().isKorean()), canPlayerCure(n), "interact.need_syringe");
			} else if (n.infection.state() == Infection.State.TREATING) {
				continue;
			} else {
				best = new Interaction(Interaction.Kind.TALK, n.id, c, "interact.talk", n.displayName(engine.lang().isKorean()), n.identity != null, "");
			}
			bestScore = s;
		}
		for (PointOfInterest poi : world.allPois().values()) {
			// large objects (the orb hangs above the platform) declare extra reach measured from their centre
			float reach = poi.getFloat("reach", 0f);
			if (poi.position.distance(eye) > 4f + reach) continue;
			Interaction.Kind kind;
			String label;
			boolean enabled = true;
			String reason = "";
			switch (poi.type) {
				case LOOT -> {
					if (isSearched(poi)) continue;
					kind = Interaction.Kind.SEARCH;
					label = "interact.search";
				}
				case SYRINGE_CASE -> {
					if (isSearched(poi)) continue;
					kind = Interaction.Kind.TAKE_SYRINGES;
					label = "interact.take_syringes";
				}
				case RECORD, TERMINAL -> {
					kind = Interaction.Kind.READ;
					label = poi.type == PointOfInterest.Type.TERMINAL ? "interact.terminal" : "interact.read";
				}
				case BED, CAMPFIRE -> {
					kind = Interaction.Kind.REST;
					label = poi.type == PointOfInterest.Type.BED ? "interact.sleep" : "interact.campfire";
				}
				case STASH -> {
					kind = Interaction.Kind.STASH;
					label = "interact.stash";
				}
				case ELEVATOR -> {
					kind = Interaction.Kind.ELEVATOR;
					label = poi.get("label", "elevator.use");
					String req = poi.get("requires", "");
					if (poi.id.equals("lab_elevator_up") && !player.inventory.has("helix_keycard", 1)) {
						enabled = false;
						reason = "interact.need_keycard";
					}
					if (req.startsWith("flag:") && !flags.is(req.substring(5))) {
						enabled = false;
						reason = "interact.lift_locked";
					}
				}
				case ORB -> {
					kind = Interaction.Kind.ORB;
					label = "interact.orb";
					enabled = player.inventory.has("restoration_core", 1) && ending == null && world.infection() > 0.5f;
					reason = world.infection() <= 0.5f ? "interact.orb_restored" : "interact.need_core";
				}
				default -> {
					continue;
				}
			}
			float s = score(eye, look, poi.position, 3.4f + reach) + 0.05f;
			if (s > bestScore) {
				bestScore = s;
				best = new Interaction(kind, poi.id, poi.position, label, "", enabled, reason);
			}
		}
		for (BossEncounter b : bosses.values()) {
			if (b.state != BossEncounter.State.ACTIVE) continue;
			for (BossEncounter.Device d : b.devices) {
				if (!(b instanceof MatriarchBoss) && !(b instanceof AstronomerBoss)) break;
				float s = score(eye, look, d.position, 3.6f) + 0.1f;
				if (s > bestScore) {
					bestScore = s;
					boolean bell = b instanceof MatriarchBoss;
					best = new Interaction(bell ? Interaction.Kind.BELL : Interaction.Kind.MIRROR, b.id + "|" + d.id, d.position, bell ? "interact.bell" : "interact.mirror", "",
							!bell || d.charge <= 0, "interact.bell_cooldown");
				}
			}
		}
		return best;
	}

	private static float score(Vec3 eye, Vec3 look, Vec3 target, float range) {
		float dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
		float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (d > range || d < 1e-3f) return 0;
		float dot = (dx * look.x + dy * look.y + dz * look.z) / d;
		return dot - d * 0.04f;
	}

	public boolean isSearched(PointOfInterest poi) {
		return searchedLoot.containsKey(poi.id);
	}

	/** Executes an interaction. Returns a screen-level request: "talk:<id>", "read:<id>", "stash", "rest", or "". */
	public String interact(Interaction it) {
		if (it == null || !it.enabled()) return "";
		events.post(new GameEvents.Interacted(it.targetId()));
		player.animator.triggerInteract();
		switch (it.kind()) {
			case TALK -> {
				return "talk:" + it.targetId();
			}
			case CURE -> {
				Npc n = npcById.get(it.targetId());
				if (n != null) playerCure(n);
				return "";
			}
			case SEARCH -> {
				PointOfInterest poi = world.poi(it.targetId());
				events.post(GameEvents.Sound.at("search", poi.position, 0.9f));
				Map<String, Integer> found = data.loot.roll(poi.get("table", "urban"), (poi.id.hashCode() * 31L) ^ world.seed);
				searchedLoot.put(poi.id, world.totalHours());
				if (found.isEmpty()) notice("아무것도 없다", "Nothing useful", "BOX");
				for (Map.Entry<String, Integer> e : found.entrySet()) giveItem(e.getKey(), e.getValue());
				return "";
			}
			case TAKE_SYRINGES -> {
				PointOfInterest poi = world.poi(it.targetId());
				giveItem("cure_syringe", (int) poi.getFloat("count", 1));
				searchedLoot.put(poi.id, world.totalHours());
				Npc s = randomPartyMember();
				if (s != null) bark(s, "found_cure");
				return "";
			}
			case READ -> {
				PointOfInterest poi = world.poi(it.targetId());
				String rec = poi.get("record", "");
				readRecord(rec);
				return "read:" + rec;
			}
			case REST -> {
				return "rest:" + it.targetId();
			}
			case STASH -> {
				events.post(GameEvents.Sound.at("open", world.poi(it.targetId()).position, 0.8f));
				return "stash:" + world.poi(it.targetId()).get("community", "haven");
			}
			case ELEVATOR -> {
				events.post(GameEvents.Sound.local("elevator", 0.8f));
				useElevator(world.poi(it.targetId()));
				return "";
			}
			case ORB -> {
				startEnding();
				return "ending";
			}
			case BELL, MIRROR -> {
				String[] p = it.targetId().split("\\|");
				BossEncounter b = bosses.get(p[0]);
				if (b != null && b.interact(this, p[1])) {
					for (BossEncounter.Device d : b.devices) {
						if (d.id.equals(p[1])) events.post(GameEvents.Sound.at(it.kind() == Interaction.Kind.BELL ? "bell" : "mirror", d.position, 1f));
					}
				}
				return "";
			}
			default -> {
				return "";
			}
		}
	}

	public void readRecord(String rec) {
		if (rec.isEmpty()) return;
		boolean first = recordsRead.add(rec);
		events.post(new GameEvents.RecordRead(rec));
		RecordLibrary.Record r = data.records.get(rec);
		if (first && r != null && !r.flag().isEmpty()) flags.set(r.flag(), true);
	}

	private void useElevator(PointOfInterest from) {
		PointOfInterest to = world.poi(from.get("target", ""));
		if (to == null) return;
		Vec3 t = to.position;
		player.controller.teleport(t.x, t.y + 0.2f, t.z + 1.2f);
		player.prevPosition.set(player.controller.position);
		engine.camera().resetHistory();
		int k = 0;
		for (Npc n : npcs) {
			if (!n.inParty()) continue;
			float a = k++ * 1.1f;
			n.controller.teleport(t.x + (float) Math.cos(a) * 1.5f, t.y + 0.2f, t.z + 1.5f + (float) Math.sin(a) * 1.5f);
			n.prevPosition.set(n.controller.position);
			n.stop();
		}
		nav.clear();
		paths.clear();
		noise(t, 10f);
	}

	/** Sleeping or resting: passes time when no infected are close, heals and saves. Returns false when unsafe. */
	public boolean rest(float hours) {
		for (Npc n : npcs) if (n.isTurned() && !n.downed && n.position().distance(player.position()) < 40f) return false;
		world.setTimeOfDay(world.timeOfDay() + hours);
		world.setTotalHours(world.totalHours() + hours);
		player.heal(hours * 12f);
		player.stamina = 1f;
		for (Npc n : npcs) if (n.isHuman()) n.fatigue = Math.max(0, n.fatigue - hours * 0.12f);
		player.infection.update(hours, 0);
		for (Npc n : npcs) n.infection.update(hours, 0);
		return true;
	}

	public void useItem(String item) {
		if (!player.inventory.has(item, 1)) return;
		var def = data.items.get(item);
		switch (def.useEffect()) {
			case "heal" -> {
				if (player.health >= player.maxHealth) return;
				player.heal(def.useValue());
			}
			case "eat" -> {
				player.heal(def.useValue() * 0.5f);
				player.stamina = Math.min(1f, player.stamina + 0.5f);
			}
			case "slow_infection" -> {
				if (!player.infection.isInfected() || player.infection.isTurned()) return;
				float prog = Math.max(0, player.infection.progress() - def.useValue());
				player.infection.set(prog <= 0 ? Infection.State.NORMAL : player.infection.state(), prog, 0);
			}
			case "cure" -> {
				if (!player.infection.isInfected()) {
					Interaction it = findInteraction();
					if (it != null && it.kind() == Interaction.Kind.CURE) interact(it);
					return;
				}
				player.infection.set(Infection.State.RECOVERING, 0, Infection.RECOVERY_HOURS);
				notice("감염이 치료되었다", "Your infection is cured", "SYRINGE");
			}
			default -> {
				return;
			}
		}
		player.inventory.remove(item, 1, false);
		events.post(new GameEvents.ItemUsed(item, "player"));
	}

	/** Gives an item to a companion (gift or supplies). */
	public boolean giveToNpc(Npc n, String item) {
		if (!player.inventory.has(item, 1) || data.items.get(item).storyProtected()) return false;
		player.inventory.remove(item, 1, false);
		switch (item) {
			case "cure_syringe" -> n.syringes++;
			case "ration", "canned_peaches" -> {
				n.food++;
				n.hunger = Math.max(0, n.hunger - 0.5f);
			}
			default -> n.supplies++;
		}
		boolean liked = item.equals("canned_peaches") || (n.identity != null && n.identity.likes.contains(item.equals("seed_packet") ? "plants" : item));
		relations.adjust(n.id, "player", liked ? 0.12f : 0.05f, 0.04f, 0.02f, 0);
		n.mood = Math.min(1f, n.mood + (liked ? 0.2f : 0.08f));
		n.memories.remember(Memory.Type.GIFT, "player", "memory.gift:" + item, liked ? 0.5f : 0.3f, 0.7f, world.totalHours(), false);
		bark(n, liked ? "gift_loved" : "gift");
		return true;
	}

	// ================================================================== companions, dialogue

	private Npc randomPartyMember() {
		List<Npc> party = new ArrayList<>();
		for (Npc n : npcs) if (n.inParty() && n.identity != null && n.position().distance(player.position()) < 30f) party.add(n);
		return party.isEmpty() ? null : party.get(rng.nextInt(party.size()));
	}

	public List<Npc> party() {
		List<Npc> out = new ArrayList<>();
		for (Npc n : npcs) if (n.status == Npc.Status.PARTY && n.identity != null) out.add(n);
		return out;
	}

	private void banter() {
		if (!engine.settings().gameplay.companionBanter) return;
		Npc a = randomPartyMember();
		if (a == null) return;
		Region r = world.layout.regionAt(player.position().x, player.position().z);
		String trigger = isNight() ? "travel_night" : (world.environment.rain > 0.3f ? "travel_rain" : "travel_" + r.kind().name().toLowerCase(java.util.Locale.ROOT));
		if (!dialogue.hasTrigger(trigger)) trigger = "travel";
		bark(a, trigger);
		// a companion who is close to the speaker may answer
		for (Npc b : npcs) {
			if (b == a || !b.inParty() || b.identity == null) continue;
			if (relations.type(b.id, a.id) == RelationshipGraph.Type.FRIEND || rng.chance(0.35f)) {
				final Npc speaker = b;
				dialogueDelay(2.5f, () -> bark(speaker, "banter_reply"));
				relations.adjustMutual(a.id, b.id, 0.01f, 0.005f, 0.01f);
				break;
			}
		}
	}

	private final List<float[]> delayedTimes = new ArrayList<>();
	private final List<Runnable> delayed = new ArrayList<>();

	private void dialogueDelay(float seconds, Runnable r) {
		delayedTimes.add(new float[] {seconds});
		delayed.add(r);
	}

	private void runDelayed(float dt) {
		for (int i = delayed.size() - 1; i >= 0; i--) {
			delayedTimes.get(i)[0] -= dt;
			if (delayedTimes.get(i)[0] <= 0) {
				Runnable r = delayed.remove(i);
				delayedTimes.remove(i);
				r.run();
			}
		}
	}

	@Override
	public void bark(Npc speaker, String trigger) {
		if (speaker.identity == null || speaker.isTurned()) return;
		if (speaker.position().distance(player.position()) > 40f && !trigger.startsWith("ending")) return;
		NpcIdentity id = speaker.identity;
		DialogueDirector.Speaker who = new DialogueDirector.Speaker() {
			@Override
			public String id() {
				return id.id;
			}

			@Override
			public boolean originalCompanion() {
				return id.isOriginalCompanion();
			}

			@Override
			public String nameKo() {
				return id.nameKo;
			}

			@Override
			public String nameEn() {
				return id.nameEn;
			}

			@Override
			public boolean hasTrait(String trait) {
				return id.personality.has(trait, 0.65f);
			}

			@Override
			public float voicePitch() {
				return id.voicePitch;
			}
		};
		dialogue.say(who, trigger, seconds, c -> condition(speaker, c.getKey(), c.getValue()), trigger.startsWith("ending") || trigger.startsWith("cured"));
	}

	/** Dialogue line conditions. */
	private boolean condition(Npc n, String key, String value) {
		return switch (key) {
			case "flag" -> flags.is(value);
			case "notFlag" -> !flags.is(value);
			case "trustMin" -> relations.get(n.id, "player").trust >= Float.parseFloat(value);
			case "moodBelow" -> n.mood < Float.parseFloat(value);
			case "moodAbove" -> n.mood > Float.parseFloat(value);
			case "night" -> isNight() == Boolean.parseBoolean(value);
			case "weather" -> world.weather.current().name().equalsIgnoreCase(value);
			case "infected" -> n.infection.isInfected() == Boolean.parseBoolean(value);
			case "memory" -> n.memories.has(Memory.Type.valueOf(value), "player");
			case "partySizeMin" -> party().size() >= Integer.parseInt(value);
			case "cures" -> flags.count("cures") >= Integer.parseInt(value);
			case "restored" -> (world.infection() < 0.5f) == Boolean.parseBoolean(value);
			default -> true;
		};
	}

	/** Each original companion speaks a final line chosen from their memories of the journey. */
	public void companionFarewells() {
		float delay = 0;
		for (Npc n : npcs) {
			if (!n.isCompanion() || !n.isHuman()) continue;
			final Npc s = n;
			dialogueDelay(delay, () -> bark(s, "ending"));
			delay += 5.5f;
		}
	}

	// ================================================================== ending

	public void startEnding() {
		if (ending != null || !player.inventory.has("restoration_core", 1)) return;
		player.inventory.remove("restoration_core", 1, true);
		events.post(new GameEvents.EndingStarted());
		// lines queued by earlier fights must not play over the finale
		delayed.clear();
		delayedTimes.clear();
		dialogue.clearQueue();
		dialogue.skipCurrent();
		ending = new EndingSequence(this);
		engine.setCameraDriver(ending.cinematic());
		aiEnabled = false;
		for (Npc n : npcs) {
			if (n.isCompanion() && n.isHuman()) {
				// the companions are with the player at the top for the finale
				float a = n.identity.companionIndex * 1.25f;
				Vec3 o = world.poi("earth_orb").position;
				n.controller.teleport(o.x + (float) Math.cos(a) * 8f, o.y - 7f, o.z + (float) Math.sin(a) * 8f);
				n.hasLookTarget = true;
				n.lookTarget.set(o);
			}
		}
	}

	public EndingSequence ending() {
		return ending;
	}

	public void skipEnding() {
		if (ending != null) ending.skip();
	}

	private void finishEnding() {
		if (ending == null) return;
		flags.set("ending_complete", true);
		events.post(new GameEvents.OrbRestored());
		ending = null;
		aiEnabled = true;
		world.weather.setLocked(false);
		engine.onEndingFinished();
	}

	public boolean endingActive() {
		return ending != null;
	}

	// ================================================================== visuals

	private void syncVisuals(float dt) {
		runDelayed(dt);
		Scene scene = world.scene;
		float alpha = fixed.alpha();
		Vec3 pp = player.position();
		for (Npc n : npcs) {
			boolean want = n.alive() && n.position().distance(pp) < MODEL_RANGE && Math.abs(n.position().y - pp.y) < 30f;
			if (want && n.model == null && parts != null) {
				n.model = new CharacterModel(scene, world.materials, parts, appearanceFor(n));
			}
			if (n.model == null) continue;
			if (want) n.model.addToScene();
			else {
				n.model.removeFromScene();
				continue;
			}
			team.korscripterdev.mineofduty.engine.animation.CharacterAnimator an = n.animator;
			an.speed = n.controller.velocity.horizontalLength();
			if (n.lod != Npc.Lod.FULL) an.speed = n.hasMoveTarget ? n.moveSpeed : 0;
			an.crouch = n.crouching;
			an.aiming = n.aiming && n.isHuman();
			an.infectedGait = n.isTurned();
			an.downed = n.downed || n.infection.state() == Infection.State.TREATING;
			an.kneeling = an.kneeling && !an.downed;
			if (n.hasLookTarget) {
				float yawTo = (float) Math.atan2(-(n.lookTarget.x - n.position().x), -(n.lookTarget.z - n.position().z));
				an.headYaw = MathUtil.angleDelta(n.facing, yawTo);
				an.headPitch = (float) Math.atan2(n.lookTarget.y + 1.5f - (n.position().y + 1.6f), Math.max(0.5f, n.position().horizontalDistance(n.lookTarget)));
			} else {
				an.headYaw *= 0.9f;
				an.headPitch *= 0.9f;
			}
			an.update(dt, n.model.rig);
			n.model.setInfectedLook(n.isTurned() ? 1f : n.infection.progress());
			n.model.showWeapon(n.armed && n.isHuman());
			n.model.pose(n.renderPosition(alpha, tmp), n.facing, n.position().y < world.terrain.height(n.position().x, n.position().z) - 5f ? 0f : 1f);
		}
		for (BossEncounter b : bosses.values()) {
			boolean want = b.state == BossEncounter.State.ACTIVE && parts != null;
			if (want && b.model == null) b.model = new CharacterModel(scene, world.materials, parts, b.appearance());
			if (b.model == null) continue;
			if (!want) {
				b.model.removeFromScene();
				continue;
			}
			b.model.addToScene();
			b.animator.update(dt, b.model.rig);
			b.model.setInfectedLook(1f);
			b.model.pose(b.position, b.facing, 1f);
		}
		updateLights(dt);
	}

	private CharacterModel.Appearance appearanceFor(Npc n) {
		if (n.identity != null) return n.identity.appearance();
		NpcIdentity ghost = data.survivors.create(n.id, n.seed);
		CharacterModel.Appearance a = ghost.appearance();
		float s = n.infectedType.scale;
		return new CharacterModel.Appearance(a.skin(), a.hair(), darken(a.shirt()), darken(a.pants()), a.shoes(), a.height() * s, a.longHair(), false);
	}

	private static int darken(int rgb) {
		return ((((rgb >> 16) & 255) * 6 / 10) << 16) | ((((rgb >> 8) & 255) * 6 / 10) << 8) | ((rgb & 255) * 6 / 10);
	}

	private void updateLights(float dt) {
		Scene scene = world.scene;
		if (player.flashlightOn && player.inventory.has("flashlight", 1)) {
			if (flashlight == null) {
				flashlight = new PointLight().color(0xFFF2D8).power(55f, 26f);
				flashlight.spot = true;
				flashlight.coneCos = 0.88f;
				scene.addLight(flashlight);
			}
			Camera c = engine.camera();
			flashlight.position.set(c.position).add(0, -0.15f, 0);
			c.forward(flashlight.direction);
			flashlight.enabled = true;
		} else if (flashlight != null) {
			flashlight.enabled = false;
		}
		muzzleTimer -= dt;
		if (muzzleLight == null) {
			muzzleLight = new PointLight().color(0x8AE9FF).power(30f, 7f);
			scene.addLight(muzzleLight);
		}
		muzzleLight.enabled = muzzleTimer > 0;
		if (muzzleTimer > 0) muzzleLight.position.set(engine.camera().position).addScaled(engine.camera().forward(new Vec3()), 0.8f);
	}

	public void detachVisuals() {
		for (Npc n : npcs) if (n.model != null) n.model.removeFromScene();
		for (BossEncounter b : bosses.values()) if (b.model != null) b.model.removeFromScene();
		if (flashlight != null) world.scene.removeLight(flashlight);
		if (muzzleLight != null) world.scene.removeLight(muzzleLight);
	}

	// ================================================================== notifications

	public void notice(String ko, String en, String icon) {
		notices.add(new Notice(ko, en, icon, new float[] {5f}));
		if (notices.size() > 5) notices.remove(0);
	}

	public List<Notice> notices() {
		return notices;
	}

	public String regionBanner() {
		return regionBannerTime > 0 ? regionBanner : "";
	}

	public float regionBannerTime() {
		return regionBannerTime;
	}

	// ================================================================== AiContext / BossHost

	@Override
	public World world() {
		return world;
	}

	@Override
	public Player player() {
		return player;
	}

	@Override
	public List<Npc> npcs() {
		return npcs;
	}

	@Override
	public Npc npc(String id) {
		return npcById.get(id);
	}

	@Override
	public double hours() {
		return world.totalHours();
	}

	@Override
	public boolean isNight() {
		float t = world.timeOfDay();
		return t < 5.5f || t > 20f;
	}

	@Override
	public PathService paths() {
		return paths;
	}

	@Override
	public NavGrid nav() {
		return nav;
	}

	@Override
	public EventBus events() {
		return events;
	}

	@Override
	public RelationshipGraph relations() {
		return relations;
	}

	@Override
	public CommunityManager communities() {
		return communities;
	}

	@Override
	public Rng rng() {
		return rng;
	}

	@Override
	public List<GameEvents.Noise> recentNoises() {
		return noises;
	}

	@Override
	public void noise(Vec3 at, float radius) {
		noises.add(new GameEvents.Noise(at.x, at.y, at.z, radius, ""));
		noiseTimes.add(1f);
	}

	@Override
	public Npc spawnSurvivor(String role, float x, float y, float z, long seed) {
		Npc n = createNpc("survivor_" + (npcCounter++), seed, x, y, z);
		n.identity = data.survivors.create(n.id, seed);
		n.status = Npc.Status.STRANDED;
		return n;
	}

	@Override
	public List<PointOfInterest> unsearchedLoot() {
		List<PointOfInterest> out = new ArrayList<>();
		for (PointOfInterest p : world.pois(PointOfInterest.Type.LOOT)) if (!isSearched(p)) out.add(p);
		return out;
	}

	@Override
	public int searchLoot(PointOfInterest poi, Npc who) {
		if (isSearched(poi)) return 0;
		searchedLoot.put(poi.id, world.totalHours());
		return 2 + rng.nextInt(3);
	}

	@Override
	public boolean aiEnabled() {
		return aiEnabled;
	}

	public void setAiEnabled(boolean v) {
		aiEnabled = v;
	}

	@Override
	public ParticleSystem particles() {
		return engine.renderer() == null ? null : engine.renderer().particles();
	}

	@Override
	public DebugLines lines() {
		return engine.renderer() == null ? null : engine.renderer().debugLines();
	}

	@Override
	public void giveItem(String item, int count) {
		int left = player.inventory.add(item, count);
		var def = data.items.get(item);
		notice("획득: " + def.nameKo() + " ×" + (count - left), "Acquired: " + def.nameEn() + " ×" + (count - left), def.icon());
		events.post(new GameEvents.ItemCollected(item, count - left, "world"));
		if (left > 0) notice("가방이 가득 찼다", "Your pack is full", "WARNING");
	}

	@Override
	public void setFlag(String flag, boolean value) {
		flags.set(flag, value);
	}

	@Override
	public boolean flag(String flag) {
		return flags.is(flag);
	}

	@Override
	public void announce(String speakerKo, String speakerEn, String ko, String en) {
		dialogue.subtitle(speakerKo, speakerEn, ko, en, 0.8f);
	}

	@Override
	public void defeated(String boss) {
		events.post(new GameEvents.BossDefeated(boss));
		engine.requestCheckpoint();
		Npc s = randomPartyMember();
		if (s != null) dialogueDelay(4f, () -> bark(s, "boss_defeated"));
	}

	@Override
	public double seconds() {
		return seconds;
	}

	// ================================================================== MissionEngine hooks

	@Override
	public void run(MissionDef.Action a, MissionDef mission) {
		switch (a.type()) {
			case "set_flag" -> flags.set(a.arg("flag", ""), Boolean.parseBoolean(a.arg("value", "true")));
			case "give_item" -> giveItem(a.arg("item", ""), Integer.parseInt(a.arg("count", "1")));
			case "take_item" -> player.inventory.remove(a.arg("item", ""), Integer.parseInt(a.arg("count", "1")), true);
			case "start_mission" -> missions.start(a.arg("mission", ""));
			case "bark" -> {
				Npc n = npcById.get(a.arg("npc", ""));
				if (n == null && "party".equals(a.arg("npc", ""))) n = randomPartyMember();
				if (n != null) bark(n, a.arg("trigger", "idle"));
			}
			case "subtitle" -> dialogue.subtitle(a.arg("speakerKo", ""), a.arg("speakerEn", ""), a.arg("ko", ""), a.arg("en", ""), 1f);
			case "notice" -> notice(a.arg("ko", ""), a.arg("en", ""), a.arg("icon", "INFO"));
			case "infect" -> {
				Npc n = npcById.get(a.arg("npc", ""));
				if (n != null && n.isHuman()) {
					n.infection.expose(Float.parseFloat(a.arg("amount", "0.2")));
					events.post(new GameEvents.NpcInfected(n.id, n.infection.state().name()));
					bark(n, "bitten");
				}
			}
			case "spawn_infected" -> {
				PointOfInterest p = world.poi(a.arg("poi", ""));
				if (p != null) for (int i = 0; i < Integer.parseInt(a.arg("count", "1")); i++)
					spawnInfected(p.position.x + i * 1.5f, p.position.y, p.position.z, InfectedType.parse(a.arg("type", "walker")));
			}
			case "weather" -> world.weather.set(WeatherSystem.Type.valueOf(a.arg("type", "CLOUDY")), Boolean.parseBoolean(a.arg("instant", "false")));
			case "time" -> world.setTimeOfDay(Float.parseFloat(a.arg("hour", "12")));
			case "npc_status" -> {
				Npc n = npcById.get(a.arg("npc", ""));
				if (n != null) n.status = Npc.Status.valueOf(a.arg("status", "HOME"));
			}
			case "relation" -> relations.adjust(a.arg("npc", ""), "player", Float.parseFloat(a.arg("affinity", "0")), Float.parseFloat(a.arg("trust", "0")), 0.05f, 0);
			case "community_trust" -> {
				Community c = communities.get(a.arg("community", ""));
				if (c != null) c.trustPlayer = MathUtil.saturate(c.trustPlayer + Float.parseFloat(a.arg("amount", "0.1")));
			}
			case "give_npc_syringes" -> {
				for (Npc n : npcs) if (n.isCompanion() && n.identity.medic > 0.8f) n.syringes += Integer.parseInt(a.arg("count", "1"));
			}
			case "checkpoint" -> engine.requestCheckpoint();
			default -> LOG.warn("Unknown mission action {} in {}", a.type(), mission.id);
		}
	}

	@Override
	public int itemCount(String item) {
		return player.inventory.count(item);
	}

	@Override
	public boolean playerInArea(String area) {
		for (PointOfInterest p : world.pois(PointOfInterest.Type.TRIGGER)) {
			if (area.equals(p.get("area", "")) && p.position.distance(player.position()) < p.getFloat("radius", 20)) return true;
		}
		return world.layout.regionAt(player.position().x, player.position().z).id().equals(area);
	}

	@Override
	public int communitySize(String community) {
		Community c = communities.get(community);
		return c == null ? 0 : c.size();
	}

	@Override
	public boolean npcAlive(String npc) {
		Npc n = npcById.get(npc);
		return n != null && n.alive();
	}

	@Override
	public boolean npcAt(String npc, String area) {
		Npc n = npcById.get(npc);
		if (n == null) return false;
		Region r = world.layout.regionAt(n.position().x, n.position().z);
		return r.id().equals(area);
	}

	@Override
	public boolean npcInfected(String npc) {
		Npc n = npcById.get(npc);
		return n != null && (n.infection.isInfected() || n.infection.state() == Infection.State.TREATING);
	}

	// ================================================================== accessors

	public GameData data() {
		return data;
	}

	public StoryFlags flags() {
		return flags;
	}

	public MissionEngine missions() {
		return missions;
	}

	public DialogueDirector dialogue() {
		return dialogue;
	}

	public Map<String, BossEncounter> bosses() {
		return bosses;
	}

	public Camera camera() {
		return engine.camera();
	}

	public boolean engineHasRenderer() {
		return engine.renderer() != null;
	}

	public GameEngine engine() {
		return engine;
	}

	public float renderAlpha() {
		return fixed.alpha();
	}

	public float aiMillis() {
		return aiMillis;
	}

	public int[] aiCounts() {
		return new int[] {aiFullCount, aiMediumCount, aiLowCount};
	}

	public Map<String, String> statusBeforeTurn() {
		return statusBeforeTurn;
	}

	public int npcCounter() {
		return npcCounter;
	}

	public void setNpcCounter(int c) {
		npcCounter = c;
	}

	public void setSeconds(double s) {
		seconds = s;
	}

	public String currentRegion() {
		return currentRegion;
	}
}
