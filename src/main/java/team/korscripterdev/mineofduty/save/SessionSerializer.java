package team.korscripterdev.mineofduty.save;

import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.ai.relationship.RelationshipGraph;
import team.korscripterdev.mineofduty.boss.BossEncounter;
import team.korscripterdev.mineofduty.community.Community;
import team.korscripterdev.mineofduty.dialogue.DialogueDirector;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.inventory.Inventory;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.world.World;
import team.korscripterdev.mineofduty.zombie.InfectedType;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Converts a running {@link GameSession} to {@link SaveData} and back. */
public final class SessionSerializer {
	private SessionSerializer() {
	}

	public static SaveData snapshot(GameSession s, String gameVersion) {
		SaveData d = new SaveData();
		World w = s.world();
		d.gameVersion = gameVersion;
		d.savedAt = System.currentTimeMillis();
		d.playSeconds = s.playSeconds;
		d.worldSeed = w.seed;
		d.timeOfDay = w.timeOfDay();
		d.totalHours = w.totalHours();
		d.weather = w.weather.save();
		d.infection = w.infection();
		d.endingComplete = s.flags().is("ending_complete");
		d.discovered.addAll(s.discovered);
		d.searchedLoot.putAll(s.searchedLoot);
		d.spawnedPois.putAll(s.spawnedPois);
		d.locationKey = "region." + s.currentRegion();
		Player p = s.player();
		SaveData.PlayerData pd = d.player;
		pd.x = p.position().x;
		pd.y = p.position().y;
		pd.z = p.position().z;
		pd.yaw = p.yaw;
		pd.pitch = p.pitch;
		pd.health = Math.max(1f, p.health);
		pd.stamina = p.stamina;
		pd.infectionState = p.infection.state().name();
		pd.infectionProgress = p.infection.progress();
		pd.infectionTimer = p.infection.timer();
		pd.magazine = p.magazine;
		Inventory inv = p.inventory;
		for (int i = 0; i < inv.size(); i++) {
			Inventory.Stack st = inv.slot(i);
			if (st != null) pd.inventory.add(new String[] {String.valueOf(i), st.item, String.valueOf(st.count)});
		}
		for (int i = 0; i < 4; i++) pd.quick[i] = inv.quick(i);
		pd.favorites.addAll(inv.favorites());
		for (Npc n : s.npcs()) {
			// infected strangers that were never met are respawned from their points of interest
			SaveData.NpcData nd = new SaveData.NpcData();
			nd.id = n.id;
			nd.seed = n.seed;
			nd.identity = n.identity;
			nd.x = n.position().x;
			nd.y = n.position().y;
			nd.z = n.position().z;
			nd.facing = n.facing;
			nd.health = n.health;
			nd.infectionState = n.infection.state().name();
			nd.infectionProgress = n.infection.progress();
			nd.infectionTimer = n.infection.timer();
			nd.infectedType = n.infectedType.name();
			nd.downed = n.downed;
			nd.downedTimer = n.downedTimer;
			nd.status = n.status.name();
			nd.statusBeforeTurn = s.statusBeforeTurn().get(n.id);
			nd.community = n.community;
			nd.homeX = n.home.x;
			nd.homeY = n.home.y;
			nd.homeZ = n.home.z;
			nd.fatigue = n.fatigue;
			nd.mood = n.mood;
			nd.stress = n.stress;
			nd.hunger = n.hunger;
			nd.syringes = n.syringes;
			nd.food = n.food;
			nd.supplies = n.supplies;
			nd.armed = n.armed;
			nd.orderedToWait = n.orderedToWait;
			nd.goal = n.goal;
			nd.memories.addAll(n.memories.all());
			Double due = s.decisionDue.get(n.id);
			nd.decisionDue = due == null ? -1 : due;
			d.npcs.add(nd);
		}
		for (Map.Entry<String, Map<String, RelationshipGraph.Relation>> e : s.relations().raw().entrySet()) {
			for (Map.Entry<String, RelationshipGraph.Relation> r : e.getValue().entrySet()) {
				SaveData.RelationData rd = new SaveData.RelationData();
				rd.affinity = r.getValue().affinity;
				rd.trust = r.getValue().trust;
				rd.familiarity = r.getValue().familiarity;
				rd.rivalry = r.getValue().rivalry;
				rd.companions = r.getValue().companions;
				d.relations.computeIfAbsent(e.getKey(), k -> new java.util.HashMap<>()).put(r.getKey(), rd);
			}
		}
		for (Community c : s.communities().all()) {
			SaveData.CommunityData cd = new SaveData.CommunityData();
			cd.id = c.id;
			cd.nameKo = c.nameKo;
			cd.nameEn = c.nameEn;
			cd.x = c.center.x;
			cd.y = c.center.y;
			cd.z = c.center.z;
			cd.members.addAll(c.members);
			cd.roles.putAll(c.roles);
			cd.food = c.food;
			cd.medicine = c.medicine;
			cd.scrap = c.scrap;
			cd.morale = c.morale;
			cd.trustPlayer = c.trustPlayer;
			cd.development = c.development;
			cd.developmentProgress = c.developmentProgress;
			cd.goal = c.goal;
			cd.log.addAll(c.log);
			cd.playerHome = c.playerHome;
			d.communities.add(cd);
		}
		d.communityClock = s.communities().lastHour();
		d.flags.putAll(s.flags().raw());
		d.missions.addAll(s.missions().saveActive());
		d.missionsCompleted.addAll(s.missions().completed());
		d.missionsFailed.addAll(s.missions().failed());
		d.trackedMission = s.missions().tracked();
		d.recordsRead.addAll(s.recordsRead);
		List<DialogueDirector.LogEntry> log = s.dialogue().log();
		for (int i = Math.max(0, log.size() - 150); i < log.size(); i++) {
			DialogueDirector.LogEntry e = log.get(i);
			d.dialogueLog.add(new String[] {String.valueOf(e.hour()), e.speakerKo(), e.speakerEn(), e.ko(), e.en()});
		}
		for (BossEncounter b : s.bosses().values()) d.bosses.put(b.id, b.save());
		return d;
	}

	/** Applies saved state to a freshly constructed session (no new-game population). */
	public static void restore(GameSession s, SaveData d) {
		World w = s.world();
		w.setTimeOfDay(d.timeOfDay);
		w.setTotalHours(d.totalHours);
		if (d.weather != null) w.weather.load(d.weather);
		w.setInfection(d.infection);
		if (d.endingComplete) w.setRestorationRadius(team.korscripterdev.mineofduty.ending.EndingSequence.WAVE_RADIUS);
		s.discovered.addAll(d.discovered);
		s.searchedLoot.putAll(d.searchedLoot);
		s.spawnedPois.putAll(d.spawnedPois);
		s.playSeconds = d.playSeconds;
		Player p = s.player();
		SaveData.PlayerData pd = d.player;
		p.controller.teleport(pd.x, pd.y, pd.z);
		p.prevPosition.set(p.controller.position);
		p.yaw = pd.yaw;
		p.pitch = pd.pitch;
		s.input().lookYaw = pd.yaw;
		s.input().lookPitch = pd.pitch;
		p.health = pd.health;
		p.stamina = pd.stamina;
		p.infection.set(parseInfection(pd.infectionState), pd.infectionProgress, pd.infectionTimer);
		p.magazine = pd.magazine;
		Inventory inv = p.inventory;
		inv.clear();
		for (String[] st : pd.inventory) {
			int slot = Integer.parseInt(st[0]);
			if (slot >= 0 && slot < inv.size() && s.data().items.has(st[1])) inv.set(slot, st[1], Integer.parseInt(st[2]));
		}
		if (pd.quick != null) for (int i = 0; i < Math.min(4, pd.quick.length); i++) inv.setQuick(i, pd.quick[i]);
		for (String f : pd.favorites) if (s.data().items.has(f)) inv.favorites().add(f);
		int maxCounter = 0;
		for (SaveData.NpcData nd : d.npcs) {
			Npc n = new Npc(nd.id, nd.seed);
			n.identity = nd.identity;
			n.controller.teleport(nd.x, nd.y, nd.z);
			n.prevPosition.set(n.controller.position);
			n.facing = nd.facing;
			n.health = nd.health;
			n.infection.set(parseInfection(nd.infectionState), nd.infectionProgress, nd.infectionTimer);
			try {
				n.infectedType = InfectedType.valueOf(nd.infectedType);
			} catch (RuntimeException e) {
				n.infectedType = InfectedType.WALKER;
			}
			n.downed = nd.downed;
			n.downedTimer = nd.downedTimer;
			try {
				n.status = Npc.Status.valueOf(nd.status);
			} catch (RuntimeException e) {
				n.status = Npc.Status.HOME;
			}
			if (nd.statusBeforeTurn != null) s.statusBeforeTurn().put(n.id, nd.statusBeforeTurn);
			n.community = nd.community == null ? "" : nd.community;
			n.home.set(nd.homeX, nd.homeY, nd.homeZ);
			n.fatigue = nd.fatigue;
			n.mood = nd.mood;
			n.stress = nd.stress;
			n.hunger = nd.hunger;
			n.syringes = nd.syringes;
			n.food = nd.food;
			n.supplies = nd.supplies;
			n.armed = nd.armed;
			n.orderedToWait = nd.orderedToWait;
			n.goal = nd.goal == null ? "idle" : nd.goal;
			for (Memory m : nd.memories) n.memories.all().add(m);
			if (nd.decisionDue >= 0) s.decisionDue.put(n.id, nd.decisionDue);
			s.addNpc(n);
			if (n.id.startsWith("inf_") || n.id.startsWith("survivor_")) {
				try {
					String num = n.id.split("_")[1];
					maxCounter = Math.max(maxCounter, Integer.parseInt(num) + 1);
				} catch (RuntimeException ignored) {
					// ids from older formats simply do not advance the counter
				}
			}
		}
		s.setNpcCounter(maxCounter);
		for (Map.Entry<String, Map<String, SaveData.RelationData>> e : d.relations.entrySet()) {
			for (Map.Entry<String, SaveData.RelationData> r : e.getValue().entrySet()) {
				RelationshipGraph.Relation rel = s.relations().get(e.getKey(), r.getKey());
				rel.affinity = r.getValue().affinity;
				rel.trust = r.getValue().trust;
				rel.familiarity = r.getValue().familiarity;
				rel.rivalry = r.getValue().rivalry;
				rel.companions = r.getValue().companions;
			}
		}
		for (SaveData.CommunityData cd : d.communities) {
			Community c = s.communities().create(cd.id, cd.nameKo, cd.nameEn, cd.x, cd.y, cd.z);
			c.members.addAll(cd.members);
			c.roles.putAll(cd.roles);
			c.food = cd.food;
			c.medicine = cd.medicine;
			c.scrap = cd.scrap;
			c.morale = cd.morale;
			c.trustPlayer = cd.trustPlayer;
			c.development = cd.development;
			c.developmentProgress = cd.developmentProgress;
			c.goal = cd.goal == null ? "survive" : cd.goal;
			c.log.addAll(cd.log);
			c.playerHome = cd.playerHome;
		}
		s.communities().setLastHour(d.communityClock);
		s.flags().load(d.flags);
		s.missions().load(d.missions, new HashSet<>(d.missionsCompleted), new HashSet<>(d.missionsFailed), d.trackedMission);
		s.recordsRead.addAll(d.recordsRead);
		for (String[] e : d.dialogueLog) {
			if (e.length == 5) s.dialogue().log().add(new DialogueDirector.LogEntry(Double.parseDouble(e[0]), e[1], e[2], e[3], e[4]));
		}
		for (Map.Entry<String, String> b : d.bosses.entrySet()) {
			BossEncounter be = s.bosses().get(b.getKey());
			if (be != null) be.load(b.getValue());
		}
	}

	private static Infection.State parseInfection(String s) {
		try {
			return Infection.State.valueOf(s);
		} catch (RuntimeException e) {
			return Infection.State.NORMAL;
		}
	}
}
