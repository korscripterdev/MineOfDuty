package team.korscripterdev.mineofduty.console;

import team.korscripterdev.mineofduty.chat.ChatLog;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.zombie.InfectedType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Developer console commands entered in the chat window with a leading '/'. Each returns a message;
 * completions are offered for command names and well-known arguments.
 */
public final class ConsoleCommands {
	private record Command(String usage, String helpKo, String helpEn, BiFunction<GameEngine, String[], String> run) {
	}

	private final Map<String, Command> commands = new LinkedHashMap<>();

	public ConsoleCommands() {
		reg("help", "/help", "명령어 목록", "List commands", (e, a) -> {
			StringBuilder sb = new StringBuilder();
			boolean ko = e.lang().isKorean();
			for (Map.Entry<String, Command> c : commands.entrySet()) sb.append(c.getValue().usage()).append(" — ").append(ko ? c.getValue().helpKo() : c.getValue().helpEn()).append('\n');
			return sb.toString().trim();
		});
		reg("time", "/time <hour>", "시각 변경", "Set the time of day", (e, a) -> {
			e.world().setTimeOfDay(Float.parseFloat(a[1]));
			return "time = " + a[1];
		});
		reg("weather", "/weather <clear|cloudy|rain|storm|fog|snow>", "날씨 변경", "Change the weather", (e, a) -> {
			e.world().weather.set(WeatherSystem.Type.valueOf(a[1].toUpperCase(java.util.Locale.ROOT)), true);
			return "weather = " + a[1];
		});
		reg("give", "/give <item> [count]", "아이템 지급", "Give an item", (e, a) -> {
			GameSession s = need(e);
			int n = a.length > 2 ? Integer.parseInt(a[2]) : 1;
			if (!s.data().items.has(a[1])) return "unknown item " + a[1];
			s.giveItem(a[1], n);
			return "gave " + n + " " + a[1];
		});
		reg("tp", "/tp <x> <z> | <poi>", "순간이동", "Teleport", (e, a) -> {
			GameSession s = need(e);
			float x, z, y;
			if (a.length >= 3) {
				x = Float.parseFloat(a[1]);
				z = Float.parseFloat(a[2]);
				y = e.world().terrain.height(x, z) + 0.5f;
			} else {
				PointOfInterest p = e.world().poi(a[1]);
				if (p == null) return "unknown poi " + a[1];
				x = p.position.x;
				y = p.position.y + 0.5f;
				z = p.position.z + 1.5f;
			}
			s.player().controller.teleport(x, y, z);
			s.player().prevPosition.set(s.player().controller.position);
			e.camera().resetHistory();
			return String.format(java.util.Locale.ROOT, "teleported to %.1f %.1f %.1f", x, y, z);
		});
		reg("heal", "/heal", "체력·감염 회복", "Restore health and cure", (e, a) -> {
			GameSession s = need(e);
			s.player().health = s.player().maxHealth;
			s.player().infection.set(Infection.State.NORMAL, 0, 0);
			s.player().downed = false;
			return "healed";
		});
		reg("spawn", "/spawn <walker|runner|bloater|lurker|glimmer> [count]", "감염체 생성", "Spawn infected", (e, a) -> {
			GameSession s = need(e);
			int n = a.length > 2 ? Integer.parseInt(a[2]) : 1;
			var p = s.player().position();
			float fx = -(float) Math.sin(s.player().yaw) * 8, fz = -(float) Math.cos(s.player().yaw) * 8;
			for (int i = 0; i < n; i++) s.spawnInfected(p.x + fx + i, e.world().terrain.height(p.x + fx + i, p.z + fz), p.z + fz, InfectedType.parse(a[1]));
			return "spawned " + n;
		});
		reg("infect", "/infect <npc> [amount]", "NPC 감염", "Infect an NPC", (e, a) -> {
			Npc n = need(e).npc(a[1]);
			if (n == null) return "unknown npc " + a[1];
			n.infection.expose(a.length > 2 ? Float.parseFloat(a[2]) : 0.3f);
			return a[1] + " infection " + n.infection.state();
		});
		reg("cure", "/cure <npc>", "NPC 즉시 치료", "Cure an NPC immediately", (e, a) -> {
			Npc n = need(e).npc(a[1]);
			if (n == null) return "unknown npc " + a[1];
			need(e).cureByRestoration(n);
			return "cured " + a[1];
		});
		reg("npcs", "/npcs", "근처 NPC 목록", "List nearby NPCs", (e, a) -> {
			GameSession s = need(e);
			StringBuilder sb = new StringBuilder();
			for (Npc n : s.npcs()) {
				if (n.position().distance(s.player().position()) > 150) continue;
				sb.append(n.id).append(" ").append(n.displayName(false)).append(" ").append(n.status).append(" ").append(n.goal).append(" ").append(n.infection.state()).append('\n');
			}
			return sb.length() == 0 ? "none nearby" : sb.toString().trim();
		});
		reg("flag", "/flag <name> [true|false]", "스토리 플래그", "Story flag", (e, a) -> {
			GameSession s = need(e);
			if (a.length > 2) s.flags().set(a[1], Boolean.parseBoolean(a[2]));
			return a[1] + " = " + s.flags().is(a[1]);
		});
		reg("mission", "/mission <start|complete|fail> <id>", "임무 제어", "Mission control", (e, a) -> {
			GameSession s = need(e);
			switch (a[1]) {
				case "start" -> s.missions().start(a[2]);
				case "complete" -> s.missions().complete(a[2]);
				case "fail" -> s.missions().fail(a[2], "console");
				default -> {
					return "usage: /mission <start|complete|fail> <id>";
				}
			}
			return a[1] + " " + a[2];
		});
		reg("save", "/save <slot>", "저장", "Save the game", (e, a) -> e.saveGame(a[1]) ? "saved " + a[1] : "cannot save now");
		reg("noclip", "/noclip", "벽 통과", "Toggle noclip", (e, a) -> {
			var c = need(e).player().controller;
			c.noclip = !c.noclip;
			return "noclip " + c.noclip;
		});
		reg("reloadshaders", "/reloadshaders", "셰이더 다시 불러오기", "Hot-reload shaders", (e, a) -> "shader reload: " + e.shaders().reloadAll() + " failed");
		reg("sound", "/sound <name>", "소리 재생", "Play a sound", (e, a) -> {
			var bank = e.audio().bank();
			if (bank == null) return "audio not loaded";
			if (!bank.has(a[1])) return "unknown sound; known: " + String.join(", ", new java.util.TreeSet<>(bank.names()));
			var v = e.audio().play(a[1], (int) System.nanoTime(), team.korscripterdev.mineofduty.audio.AudioEngine.Category.EFFECTS, null, 1f, 1f, 1, 1, false, 9);
			return v == null ? "could not play (no audio device?)" : "playing " + v.name();
		});
		reg("exportsounds", "/exportsounds", "모든 소리를 WAV로 저장", "Export every sound as WAV", (e, a) -> {
			var bank = e.audio().bank();
			if (bank == null) return "audio not loaded";
			java.nio.file.Path dir = e.paths().cache().resolve("sounds");
			try {
				return "exported " + team.korscripterdev.mineofduty.audio.WavWriter.exportAll(bank, dir) + " files to " + dir;
			} catch (java.io.IOException ex) {
				return "export failed: " + ex.getMessage();
			}
		});
		reg("debug", "/debug", "디버그 화면 전환", "Toggle the debug screen", (e, a) -> {
			e.debugOverlay().toggle();
			return "debug " + e.debugOverlay().visible();
		});
		reg("colliders", "/colliders", "충돌체 표시", "Toggle collider visualization", (e, a) -> {
			e.settings().developer.showColliders = !e.settings().developer.showColliders;
			return "colliders " + e.settings().developer.showColliders;
		});
		reg("navmesh", "/navmesh", "경로 탐색 격자 표시", "Toggle navigation visualization", (e, a) -> {
			e.settings().developer.showNavigation = !e.settings().developer.showNavigation;
			return "navigation " + e.settings().developer.showNavigation;
		});
		reg("wireframe", "/wireframe", "와이어프레임", "Toggle wireframe", (e, a) -> {
			e.settings().developer.wireframe = !e.settings().developer.wireframe;
			e.settings().developer.enabled = true;
			e.applyGraphicsSettings();
			return "wireframe " + e.settings().developer.wireframe;
		});
	}

	private void reg(String name, String usage, String ko, String en, BiFunction<GameEngine, String[], String> run) {
		commands.put(name, new Command(usage, ko, en, run));
	}

	private static GameSession need(GameEngine e) {
		if (e.session() == null) throw new IllegalStateException("no game in progress");
		return e.session();
	}

	public void execute(GameEngine engine, String line, ChatLog log) {
		String[] a = line.substring(1).trim().split("\\s+");
		Command c = commands.get(a[0].toLowerCase(java.util.Locale.ROOT));
		if (c == null) {
			log.add(ChatLog.Kind.ERROR, "", "unknown command /" + a[0] + " (/help)");
			return;
		}
		try {
			log.add(ChatLog.Kind.COMMAND, "", c.run().apply(engine, a));
		} catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
			log.add(ChatLog.Kind.ERROR, "", "usage: " + c.usage());
		} catch (RuntimeException e) {
			log.add(ChatLog.Kind.ERROR, "", e.getMessage() == null ? e.toString() : e.getMessage());
		}
	}

	/** Completions for the text typed so far (command names, items, points of interest, weather types). */
	public List<String> complete(GameEngine engine, String text) {
		List<String> out = new ArrayList<>();
		if (!text.startsWith("/")) return out;
		String[] parts = text.substring(1).split(" ", -1);
		if (parts.length == 1) {
			for (String c : commands.keySet()) if (c.startsWith(parts[0].toLowerCase(java.util.Locale.ROOT))) out.add("/" + c);
			return out;
		}
		String prefix = parts[parts.length - 1];
		String base = text.substring(0, text.length() - prefix.length());
		List<String> options = new ArrayList<>();
		switch (parts[0]) {
			case "give" -> {
				if (parts.length == 2 && engine.gameData() != null) engine.gameData().items.all().forEach(d -> options.add(d.id()));
			}
			case "tp" -> {
				if (parts.length == 2 && engine.world() != null) options.addAll(engine.world().allPois().keySet());
			}
			case "weather" -> {
				for (WeatherSystem.Type t : WeatherSystem.Type.values()) options.add(t.name().toLowerCase(java.util.Locale.ROOT));
			}
			case "spawn" -> {
				for (InfectedType t : InfectedType.values()) options.add(t.key);
			}
			case "infect", "cure" -> {
				if (engine.session() != null) for (Npc n : engine.session().npcs()) if (n.identity != null) options.add(n.id);
			}
			case "mission" -> {
				if (parts.length == 2) options.addAll(List.of("start", "complete", "fail"));
				else if (engine.session() != null) engine.session().missions().all().forEach(d -> options.add(d.id));
			}
			default -> {
			}
		}
		options.sort(String::compareTo);
		for (String o : options) if (o.startsWith(prefix)) out.add(base + o);
		return out;
	}
}
