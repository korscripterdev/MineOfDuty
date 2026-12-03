package team.korscripterdev.mineofduty.diagnostics;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.boss.BossEncounter;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.editor.EditorScreen;
import team.korscripterdev.mineofduty.editor.MapDocument;
import team.korscripterdev.mineofduty.editor.UserMapsScreen;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.hud.GameplayScreen;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.menu.CreditsScreen;
import team.korscripterdev.mineofduty.menu.MainMenuScreen;
import team.korscripterdev.mineofduty.menu.SettingsScreen;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.screens.ChatScreen;
import team.korscripterdev.mineofduty.screens.CommunityScreen;
import team.korscripterdev.mineofduty.screens.InventoryScreen;
import team.korscripterdev.mineofduty.screens.JournalScreen;
import team.korscripterdev.mineofduty.screens.MapScreen;
import team.korscripterdev.mineofduty.screens.TalkScreen;
import team.korscripterdev.mineofduty.ui.widget.TextField;
import team.korscripterdev.mineofduty.zombie.InfectedBrain;

import java.util.ArrayList;
import java.util.List;

/** The scripted integration scenarios run by {@link SelfTestDriver}. */
public final class SelfTestScenarios {
	private SelfTestScenarios() {
	}

	/** Mutable values shared between the steps of one run. */
	private static final class State {
		Vec3 start = new Vec3();
		Npc companion;
		float musicOffset;
		Npc patient;
		Npc stranger;
		String strangerId;
		final List<String> decisions = new ArrayList<>();
		final List<String> bossesDown = new ArrayList<>();
		int partyBeforeSave;
		Vec3 posBeforeSave = new Vec3();
		int cuGivenBeforeSave;
		boolean subscribed;
	}

	public static SelfTestDriver build(GameEngine engine) {
		SelfTestDriver t = new SelfTestDriver(engine);
		State st = new State();
		t.waitUntil("main menu", () -> engine.screens().top() instanceof MainMenuScreen)
				.frames(90)
				.expect("custom main menu replaces vanilla title screen", () -> engine.screens().top() instanceof MainMenuScreen)
				.screenshot("01-main-menu");

		// ------------------------------------------------------------ audio on the real OpenAL device
		t.expect("audio device and sound bank ready", () -> engine.audio().available() && engine.audio().bank().all().size() > 90)
				.waitFor("menu music", () -> "music_menu".equals(engine.gameAudio().musicState()), 10)
				.expect("menu music is playing", () -> engine.audio().isPlaying(engine.gameAudio().music()))
				.run("note music position", e -> st.musicOffset = e.audio().offsetSeconds(e.gameAudio().music()))
				.seconds(1.5f)
				.expect("music playback advances in OpenAL", () -> engine.audio().offsetSeconds(engine.gameAudio().music()) > st.musicOffset + 0.8f)
				.run("press a menu button sound", e -> e.gameAudio().click())
				.expect("UI click plays", () -> voices(engine, "ui_click") > 0)
				.run("audio device goes away", GameEngine::onAudioContextLost)
				.expect("audio releases its sources and buffers on device loss", () -> !engine.audio().available() && engine.audio().sourcesInUse() == 0
						&& engine.audio().buffersUploaded() == 0)
				.run("audio device returns", GameEngine::onAudioContextCreated)
				.frames(5)
				.expect("audio recovers and the music restarts", () -> engine.audio().available() && engine.audio().isPlaying(engine.gameAudio().music()));

		// ------------------------------------------------------------ settings and Hangul input
		t.run("open settings", e -> e.screens().push(new SettingsScreen()))
				.frames(30)
				.screenshot("02-settings")
				.run("close settings", e -> e.screens().pop())
				.frames(10);

		// ------------------------------------------------------------ map editor and Play-in-Editor
		t.run("open the editor on a new map", e -> {
					MapDocument d = new MapDocument();
					d.name = "Self-test map";
					e.openEditor("selftest_map", d);
				})
				.waitFor("editor open", () -> engine.screens().top() instanceof EditorScreen, 20)
				.seconds(3)
				.run("place props and markers", e -> {
					EditorScreen ed = (EditorScreen) e.screens().top();
					float[] ps = e.world().layout.playerStart;
					float x = ps[0] + 6, z = ps[2] - 8;
					float y = e.world().terrain.height(x, z);
					String prop = e.props().names().stream().filter(n -> n.startsWith("car")).findFirst().orElse(e.props().names().get(0));
					ed.placeAt("marker:spawn", new Vec3(x, y, z + 10));
					ed.placeAt(prop, new Vec3(x, y, z));
					ed.placeAt(prop, new Vec3(x + 5, y, z));
					ed.placeAt("marker:survivor", new Vec3(x - 4, y, z + 4));
					ed.placeAt("marker:runner", new Vec3(x + 10, y, z - 10));
				})
				.expect("editor placed two props", () -> engine.mapRuntime().instances().size() == 2)
				.run("undo the last prop", e -> {
					EditorScreen ed = (EditorScreen) e.screens().top();
					ed.undo();
					ed.undo();
				})
				.expect("undo removes edits", () -> engine.mapRuntime().instances().size() == 2 && ((EditorScreen) engine.screens().top()).document().markers.size() == 1)
				.run("redo", e -> {
					EditorScreen ed = (EditorScreen) e.screens().top();
					ed.redo();
					ed.redo();
				})
				.expect("redo restores edits", () -> ((EditorScreen) engine.screens().top()).document().markers.size() == 3)
				.seconds(1)
				.screenshot("00a-editor")
				.expect("editor saves the map", () -> ((EditorScreen) engine.screens().top()).save() && engine.maps().exists("selftest_map"))
				.expect("saved map loads back with its content", () -> {
					try {
						MapDocument d = engine.maps().load("selftest_map");
						return d.objects.size() == 2 && d.markers.size() == 3 && d.spawn() != null;
					} catch (java.io.IOException ex) {
						return false;
					}
				})
				.run("test play", e -> ((EditorScreen) e.screens().top()).testPlay())
				.waitFor("play-in-editor session", () -> engine.session() != null && engine.screens().top() instanceof GameplayScreen, 20)
				.seconds(3)
				.expect("play-in-editor runs the user map", () -> engine.playingFromEditor() && engine.session().customMap() != null)
				.expect("player starts at the map spawn", () -> {
					var sp = engine.session().customMap().spawn();
					return engine.session().player().position().horizontalDistance(sp.x(), sp.z()) < 2.5f;
				})
				.expect("map markers spawned a survivor and an infected", () -> engine.session().npcs().stream().filter(n -> n.identity != null).count() == 1
						&& engine.session().npcs().stream().filter(Npc::isTurned).count() == 1)
				.expect("campaign missions stay off in user maps", () -> engine.session().missions().active().isEmpty())
				.expect("user maps never write campaign saves", () -> !engine.saveGame("selftest_should_not_exist"))
				.screenshot("00b-editor-test-play")
				.run("return to the editor", GameEngine::returnToEditor)
				.waitFor("editor again", () -> engine.screens().top() instanceof EditorScreen, 20)
				.expect("map objects survive the test play", () -> engine.mapRuntime().instances().size() == 2)
				.run("leave the editor", e -> e.screens().top().onBack())
				.waitFor("user maps list", () -> engine.screens().top() instanceof UserMapsScreen, 20)
				.frames(20)
				.expect("map list shows the saved map", () -> engine.maps().list().stream().anyMatch(m -> m.id().equals("selftest_map") && m.valid()))
				.expect("leaving the editor removes its props from the world", () -> engine.mapRuntime().instances().isEmpty())
				.screenshot("00c-user-maps")
				.run("clean up", e -> {
					try {
						e.maps().delete("selftest_map");
					} catch (java.io.IOException ex) {
						throw new java.io.UncheckedIOException(ex);
					}
					e.returnToMenu();
				})
				.waitFor("main menu again", () -> engine.screens().top() instanceof MainMenuScreen, 20)
				.frames(30);

		// ------------------------------------------------------------ new game
		t.run("new game", GameEngine::newGame)
				.waitFor("session started", () -> engine.session() != null && engine.screens().top() instanceof GameplayScreen, 30)
				.seconds(4)
				.expect("five original companions in the party", () -> companions(engine).size() == 5)
				.expect("first main mission is active", () -> engine.session().missions().isActive("m01_first_light"))
				.expect("player starts armed", () -> engine.session().player().hasWeapon())
				.expect("daytime exploration music", () -> "music_day".equals(engine.gameAudio().musicState()), () -> "music=" + engine.gameAudio().musicState()
						+ " hour=" + engine.world().timeOfDay())
				.expect("ambience loops play at the camp", () -> engine.gameAudio().loops().values().stream().anyMatch(v -> engine.audio().isPlaying(v)))
				.run("press fire", e -> e.input().inject(new InputSystem.Event(InputSystem.Type.BUTTON, GLFW.GLFW_MOUSE_BUTTON_LEFT, 0, GLFW.GLFW_PRESS, 0, 0, 0, 0)))
				.frames(4)
				.run("release fire", e -> e.input().inject(new InputSystem.Event(InputSystem.Type.BUTTON, GLFW.GLFW_MOUSE_BUTTON_LEFT, 0, GLFW.GLFW_RELEASE, 0, 0, 0, 0)))
				.expect("firing the carbine plays a pulse shot", () -> voices(engine, "shot") > 0)
				.screenshot("03-camp-start");

		// ------------------------------------------------------------ movement through real key events
		t.run("remember start", e -> st.start.set(e.session().player().position()))
				.run("press W", e -> key(e, GLFW.GLFW_KEY_W, GLFW.GLFW_PRESS))
				.seconds(2)
				.run("release W", e -> key(e, GLFW.GLFW_KEY_W, GLFW.GLFW_RELEASE))
				.expect("player walks forward with the W key", () -> engine.session().player().position().horizontalDistance(st.start) > 3f)
				.seconds(1)
				.expect("companions follow the player", () -> companions(engine).stream().allMatch(n -> n.position().horizontalDistance(engine.session().player().position()) < 25f));

		// ------------------------------------------------------------ UI screens in a session
		t.run("talk to a companion", e -> {
					st.companion = companions(e).get(0);
					e.screens().push(new TalkScreen(st.companion));
				})
				.frames(30)
				.screenshot("04-talk")
				.run("close talk", e -> e.screens().pop())
				.run("open inventory", e -> e.screens().push(new InventoryScreen()))
				.frames(30)
				.screenshot("05-inventory")
				.run("close inventory", e -> e.screens().pop())
				.run("open journal", e -> e.screens().push(new JournalScreen()))
				.frames(30)
				.screenshot("06-journal")
				.run("close journal", e -> e.screens().pop())
				.run("open map", e -> e.screens().push(new MapScreen()))
				.frames(60)
				.screenshot("07-map")
				.run("close map", e -> e.screens().pop())
				.run("open community", e -> e.screens().push(new CommunityScreen("haven")))
				.frames(30)
				.screenshot("08-community")
				.run("close community", e -> e.screens().pop());

		// ------------------------------------------------------------ Hangul input through the chat field
		t.run("open chat", e -> e.screens().push(new ChatScreen()))
				.frames(5)
				.run("type dubeolsik 'gksrmf'", e -> {
					e.ui().ime().setKorean(true);
					for (char c : "gksrmf".toCharArray()) {
						int k = GLFW.GLFW_KEY_A + (c - 'a');
						key(e, k, GLFW.GLFW_PRESS);
						e.input().inject(new InputSystem.Event(InputSystem.Type.CHAR, 0, 0, 0, 0, c, 0, 0));
						key(e, k, GLFW.GLFW_RELEASE);
					}
				})
				.frames(5)
				.expect("dubeolsik keys compose 한글", () -> engine.ui().focused() instanceof TextField f && f.buffer().displayText().equals("한글"))
				.screenshot("09-chat-hangul")
				.run("close chat", e -> {
					if (e.ui().focused() instanceof TextField f) f.setText("");
					e.ui().ime().setKorean(false);
					e.screens().pop();
				})
				.frames(5);

		// ------------------------------------------------------------ a medic companion treats an infected teammate
		t.everyFrame(e -> {
					if (e.session() != null) keepAlive(e);
				})
				.run("infect a non-medic companion", e -> {
					st.patient = companions(e).stream().filter(n -> n.identity.medic < 0.5f).findFirst().orElseThrow();
					st.patient.infection.set(Infection.State.PROGRESSING, 0.5f, 0);
				})
				.waitFor("a medic companion starts treatment", () -> st.patient.infection.state() == Infection.State.TREATING
						|| st.patient.infection.state() == Infection.State.RECOVERING, 60)
				.expect("medic companion fetched camp medicine and treated the teammate", () -> st.patient.infection.state() == Infection.State.TREATING
						|| st.patient.infection.state() == Infection.State.RECOVERING)
				.seconds(6);

		// ------------------------------------------------------------ a companion turns and the player cures them
		t.run("no medicine left anywhere", e -> {
					var haven = e.session().communities().get("haven");
					if (haven != null) haven.medicine = 0;
					for (Npc n : e.session().npcs()) n.syringes = 0;
					e.session().giveItem("cure_syringe", 4);
					st.companion = companions(e).stream().filter(n -> n != st.patient).findFirst().orElseThrow();
					st.companion.infection.set(Infection.State.PROGRESSING, 0.995f, 0);
				})
				.waitFor("companion turns", () -> st.companion.isTurned(), 40)
				.expect("turned companion is hostile infected", () -> st.companion.isTurned())
				.run("down the companion through the pulse downing path", e -> {
					st.companion.health = 0.01f;
					InfectedBrain.down(st.companion, e.session(), "player");
				})
				.expect("player can cure the downed companion", () -> engine.session().playerCure(st.companion))
				.waitFor("companion recovers", () -> st.companion.isHuman() && st.companion.infection.state() != Infection.State.TREATING, 20)
				.expect("cured companion keeps identity and rejoins the party", () -> st.companion.isHuman() && st.companion.identity != null
						&& st.companion.identity.companionIndex >= 0 && st.companion.status == Npc.Status.PARTY)
				.seconds(3);

		// ------------------------------------------------------------ an unknown infected is cured and decides
		t.run("listen for decisions", e -> {
					if (st.subscribed) return;
					st.subscribed = true;
					e.session().events().subscribe(GameEvents.NpcDecision.class, d -> st.decisions.add(d.npc() + ":" + d.decision()));
					e.session().events().subscribe(GameEvents.BossDefeated.class, b -> st.bossesDown.add(b.boss()));
				})
				.run("spawn an infected stranger", e -> {
					GameSession s = e.session();
					Vec3 p = s.player().position();
					st.stranger = s.spawnInfected(p.x + 4f, p.y, p.z, team.korscripterdev.mineofduty.zombie.InfectedType.WALKER);
					st.strangerId = st.stranger.id;
				})
				.frames(10)
				.run("down the stranger", e -> {
					st.stranger.health = 0.01f;
					InfectedBrain.down(st.stranger, e.session(), "player");
				})
				.expect("stranger has no identity while infected", () -> st.stranger.identity == null)
				.expect("player can cure the downed stranger", () -> engine.session().playerCure(st.stranger))
				.waitFor("stranger recovers", () -> st.stranger.isHuman() && st.stranger.identity != null, 20)
				.expect("cured stranger becomes a new named survivor", () -> st.stranger.identity != null && !st.stranger.identity.nameKo.isEmpty())
				.screenshot("10-cured-stranger")
				.waitFor("stranger decides what to do", () -> st.decisions.stream().anyMatch(d -> d.startsWith(st.strangerId + ":")), 60)
				.expect("the survivor made an independent decision", () -> st.decisions.stream().anyMatch(d -> d.startsWith(st.strangerId + ":")));

		// ------------------------------------------------------------ save and load
		t.run("save", e -> {
					st.partyBeforeSave = e.session().party().size();
					st.posBeforeSave.set(e.session().player().position());
					st.cuGivenBeforeSave = e.session().flags().count("cures");
				})
				.expect("save to slot", () -> engine.saveGame("selftest"))
				.run("move away before loading", e -> e.session().player().controller.teleport(st.posBeforeSave.x + 50, st.posBeforeSave.y + 5, st.posBeforeSave.z))
				.expect("load slot", () -> engine.loadGame("selftest"))
				.seconds(3)
				.expect("load restores the player position", () -> engine.session().player().position().horizontalDistance(st.posBeforeSave) < 1.5f)
				.expect("load restores the party", () -> engine.session().party().size() == st.partyBeforeSave)
				.expect("load restores story counters", () -> engine.session().flags().count("cures") == st.cuGivenBeforeSave)
				.expect("load restores the cured survivor", () -> engine.session().npc(st.strangerId) != null && engine.session().npc(st.strangerId).identity != null)
				.run("re-subscribe after load", e -> {
					e.session().events().subscribe(GameEvents.BossDefeated.class, b -> st.bossesDown.add(b.boss()));
				});

		// ------------------------------------------------------------ places
		t.run("go to the Helix Institute", e -> teleport(e, "lab_entrance", 0, 14))
				.seconds(5)
				.screenshot("11-helix-institute")
				.run("go to the hospital", e -> teleport(e, "hospital_entrance", 0, 16))
				.seconds(5)
				.screenshot("12-st-aurora");

		// ------------------------------------------------------------ bosses, fought through the real controls
		// The player aims with the camera and holds the bound fire button; bells and mirrors are used
		// through the normal interaction search. Only aiming and teleporting between spots are scripted.
		t.run("ammunition for four boss fights", e -> e.session().giveItem("pulse_cell", 400))
				.run("enter the Ninefold arena", e -> teleport(e, "conductor_arena", 0, 18))
				.waitFor("conductor activates", () -> active(engine, "conductor"), 20)
				.seconds(2)
				.screenshot("13-boss-conductor")
				.expect("boss music during the fight", () -> "music_boss".equals(engine.gameAudio().musicState()))
				.expect("the conductor's pylons hum", () -> voices(engine, "pylon_hum") > 0)
				.run("hold fire", e -> fire(e, true))
				.repeatUntil("defeat the conductor: break the pylons, then shoot it", e -> shootDevicesThenBoss(e, "conductor"), () -> defeated(engine, "conductor"), 120)
				.run("release fire", e -> fire(e, false))
				.expect("conductor defeated", () -> defeated(engine, "conductor"))
				.expect("boss defeat event reached the mission system", () -> st.bossesDown.contains("conductor"))
				.expect("conductor drops the resonance core", () -> engine.session().player().inventory.has("resonance_core", 1))

				.run("go down to the flooded platform", e -> standBy(e, boss(e, "matriarch").devices.get(0).position, -1.6f))
				.waitFor("matriarch activates", () -> active(engine, "matriarch"), 20)
				.seconds(2)
				.screenshot("13b-boss-matriarch")
				.run("hold fire", e -> fire(e, true))
				.repeatUntil("defeat the matriarch: ring a bell, shoot her while she surfaces", SelfTestScenarios::fightMatriarch, () -> defeated(engine, "matriarch"), 200)
				.run("release fire", e -> fire(e, false))
				.expect("matriarch defeated", () -> defeated(engine, "matriarch"))
				.expect("matriarch drops the tide pearl", () -> engine.session().player().inventory.has("tide_pearl", 1))

				.run("climb to the observatory", e -> standBy(e, boss(e, "astronomer").devices.get(0).position, -2.2f))
				.waitFor("astronomer activates", () -> active(engine, "astronomer"), 20)
				.seconds(2)
				.screenshot("13c-boss-astronomer")
				.run("hold fire", e -> fire(e, true))
				.repeatUntil("defeat the astronomer: align the mirrors, shoot while the armor burns", SelfTestScenarios::fightAstronomer, () -> defeated(engine, "astronomer"), 200)
				.run("release fire", e -> fire(e, false))
				.expect("astronomer defeated", () -> defeated(engine, "astronomer"))
				.expect("astronomer drops the star lens", () -> engine.session().player().inventory.has("star_lens", 1))

				.run("restock ammunition", e -> e.session().giveItem("pulse_cell", 300))
				.run("approach the Spire", e -> teleport(e, "warden_arena", 0, 30))
				.waitFor("warden activates once the three relics are held", () -> active(engine, "warden"), 20)
				.seconds(2)
				.screenshot("13d-boss-warden")
				.run("hold fire", e -> fire(e, true))
				.repeatUntil("defeat the warden: sever the roots, then shoot it", e -> shootDevicesThenBoss(e, "warden"), () -> defeated(engine, "warden"), 240)
				.run("release fire", e -> fire(e, false))
				.expect("warden defeated", () -> defeated(engine, "warden"), () -> {
					BossEncounter b = boss(engine, "warden");
					long alive = b.devices.stream().filter(d -> d.active).count();
					var p = engine.session().player();
					return String.format(java.util.Locale.ROOT, "phase=%d roots=%d hp=%.2f vulnerable=%b ammo=%d+%d", b.phase, alive, b.health, b.vulnerable, p.magazine,
							p.inventory.count("pulse_cell"));
				})
				.expect("warden drops the restoration core", () -> engine.session().player().inventory.has("restoration_core", 1))
				.expect("all four boss defeats reached the mission system", () -> st.bossesDown.containsAll(java.util.List.of("conductor", "matriarch", "astronomer", "warden")));

		// ------------------------------------------------------------ ending, through the lift and the orb
		t.run("walk up to the Spire lift", e -> standBy(e, e.world().poi("spire_lift").position, 0f))
				.frames(5)
				.expect("the lift is usable after the warden falls", () -> {
					var it = engine.session().findInteraction();
					return it != null && it.kind() == team.korscripterdev.mineofduty.gameplay.Interaction.Kind.ELEVATOR && it.enabled();
				})
				.run("ride the lift", e -> e.session().interact(e.session().findInteraction()))
				.frames(5)
				.expect("the lift carries the player to the top", () -> engine.session().player().position().distance(engine.world().poi("spire_top").position) < 4f)
				.run("walk under the Earth orb and look up", e -> {
					Vec3 orb = e.world().poi("earth_orb").position, floor = e.world().poi("spire_top").position;
					e.session().player().controller.teleport(orb.x, floor.y + 0.2f, orb.z + 3f);
					e.session().player().prevPosition.set(e.session().player().controller.position);
					aim(e, orb);
				})
				.seconds(3)
				.screenshot("14-spire-orb")
				.expect("the orb accepts the restoration core", () -> {
					var it = engine.session().findInteraction();
					return it != null && it.kind() == team.korscripterdev.mineofduty.gameplay.Interaction.Kind.ORB && it.enabled();
				})
				.run("insert the restoration core", e -> e.session().interact(e.session().findInteraction()))
				.expect("ending sequence running", () -> engine.session().endingActive())
				.seconds(8)
				.screenshot("15-ending-orb")
				.seconds(14)
				.screenshot("16-ending-wave")
				.expect("ending music plays", () -> "music_ending".equals(engine.gameAudio().musicState()))
				.expect("the restoration swell plays with the wave", () -> voices(engine, "restoration") > 0)
				.seconds(12)
				.screenshot("17-ending-restored")
				.waitFor("ending finishes", () -> engine.session() != null && !engine.session().endingActive(), 90)
				.expect("ending complete flag", () -> engine.session().flag("ending_complete"))
				.expect("world infection cleared", () -> engine.session().world().infection() < 0.05f)
				.expect("credits roll after the ending", () -> engine.screens().top() instanceof CreditsScreen)
				.seconds(3)
				.screenshot("18-credits")
				.run("skip credits", e -> e.screens().top().onBack())
				.seconds(2)
				.expect("free roam continues after the ending", () -> engine.screens().top() instanceof GameplayScreen && engine.session() != null)
				.screenshot("19-post-ending");
		return t;
	}

	// ---------------------------------------------------------------- helpers

	private static List<Npc> companions(GameEngine e) {
		List<Npc> out = new ArrayList<>();
		for (Npc n : e.session().npcs()) if (n.isCompanion()) out.add(n);
		return out;
	}

	private static long voices(GameEngine e, String sound) {
		return e.audio().voices().stream().filter(v -> v.name().startsWith(sound + "#")).count();
	}

	private static void key(GameEngine e, int key, int action) {
		e.input().inject(new InputSystem.Event(InputSystem.Type.KEY, key, GLFW.glfwGetKeyScancode(key), action, 0, 0, 0, 0));
	}

	private static void keepAlive(GameEngine e) {
		var p = e.session().player();
		p.health = p.maxHealth;
		p.downed = false;
		p.infection.set(Infection.State.NORMAL, 0, 0);
	}

	private static BossEncounter boss(GameEngine e, String id) {
		return e.session() == null ? null : e.session().bosses().get(id);
	}

	/** Places the player {@code (dx, dz)} away from a point of interest, looking at it. */
	private static void teleport(GameEngine e, String poi, float dx, float dz) {
		GameSession s = e.session();
		Vec3 c = s.world().poi(poi).position;
		float x = c.x + dx, z = c.z + dz;
		float ground = s.world().terrain.height(x, z);
		float y = Math.max(c.y, ground) + 0.3f;
		s.player().controller.teleport(x, y, z);
		float yaw = (float) Math.atan2(dx, dz);
		s.player().yaw = yaw;
		s.input().lookYaw = yaw;
		s.input().lookPitch = 0;
		for (Npc n : s.party()) n.controller.teleport(x + (n.seed % 5) * 0.8f - 1.6f, y, z + 2f);
	}

	/** Uses the boss's own shot handling: devices first, then the boss while it is exposed. */
	private static boolean active(GameEngine e, String id) {
		BossEncounter b = boss(e, id);
		return b != null && b.state == BossEncounter.State.ACTIVE;
	}

	private static boolean defeated(GameEngine e, String id) {
		BossEncounter b = boss(e, id);
		return b != null && b.state == BossEncounter.State.DEFEATED;
	}

	private static void fire(GameEngine e, boolean down) {
		e.input().inject(new InputSystem.Event(InputSystem.Type.BUTTON, GLFW.GLFW_MOUSE_BUTTON_LEFT, 0, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0, 0, 0, 0));
	}

	/** Points the player's view (and so the weapon) at a world position. */
	private static void aim(GameEngine e, Vec3 target) {
		GameSession s = e.session();
		Vec3 eye = s.player().eyePosition(new Vec3());
		float dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
		float yaw = (float) Math.atan2(-dx, -dz), pitch = (float) Math.atan2(dy, Math.sqrt(dx * dx + dz * dz));
		s.player().yaw = yaw;
		s.player().pitch = pitch;
		s.input().lookYaw = yaw;
		s.input().lookPitch = pitch;
	}

	/** Stands the player 1.5 m in front of a point (feet {@code dy} below it) and looks at it. */
	private static void standBy(GameEngine e, Vec3 p, float dy) {
		GameSession s = e.session();
		s.player().controller.teleport(p.x, p.y + dy + 0.3f, p.z + 1.5f);
		s.player().prevPosition.set(s.player().controller.position);
		aim(e, p);
	}

	private static Vec3 bossTarget(BossEncounter b) {
		return new Vec3(b.position.x, b.position.y + 1.7f, b.position.z);
	}

	/** Conductor and Warden: shoot the live devices first, then the exposed boss. */
	private static void shootDevicesThenBoss(GameEngine e, String id) {
		BossEncounter b = boss(e, id);
		if (b == null || b.state != BossEncounter.State.ACTIVE) return;
		if (!b.vulnerable) {
			for (BossEncounter.Device d : b.devices) {
				if (d.active) {
					aim(e, d.position);
					return;
				}
			}
		}
		aim(e, bossTarget(b));
	}

	/** Ring a cooled-down bell through the interaction search, then shoot her while she surfaces. */
	private static void fightMatriarch(GameEngine e) {
		BossEncounter b = boss(e, "matriarch");
		if (b == null || b.state != BossEncounter.State.ACTIVE) return;
		if (b.vulnerable) {
			aim(e, bossTarget(b));
			return;
		}
		GameSession s = e.session();
		for (BossEncounter.Device d : b.devices) {
			if (d.charge > 0) continue;
			standBy(e, d.position, -1.6f);
			var it = s.findInteraction();
			if (it != null && it.kind() == team.korscripterdev.mineofduty.gameplay.Interaction.Kind.BELL && it.enabled()) s.interact(it);
			return;
		}
	}

	/** Turn wrong mirrors one step at a time through the interaction search, then shoot while burning. */
	private static void fightAstronomer(GameEngine e) {
		BossEncounter b = boss(e, "astronomer");
		if (!(b instanceof team.korscripterdev.mineofduty.boss.AstronomerBoss a) || b.state != BossEncounter.State.ACTIVE) return;
		if (b.vulnerable) {
			aim(e, bossTarget(b));
			return;
		}
		GameSession s = e.session();
		for (int i = 0; i < b.devices.size(); i++) {
			if (a.mirrorCorrect(i)) continue;
			BossEncounter.Device d = b.devices.get(i);
			standBy(e, d.position, -2.2f);
			var it = s.findInteraction();
			if (it != null && it.kind() == team.korscripterdev.mineofduty.gameplay.Interaction.Kind.MIRROR && it.targetId().endsWith("|" + d.id)) s.interact(it);
			return;
		}
	}

}
