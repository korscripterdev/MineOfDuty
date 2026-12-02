package team.korscripterdev.mineofduty.mission;

import team.korscripterdev.mineofduty.core.EventBus;
import team.korscripterdev.mineofduty.gameplay.GameEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs missions from data. Each active mission is at one stage; a stage completes when all (or any) of
 * its required objectives are done. Objectives advance from gameplay events or from polled conditions
 * supplied by the game ({@link Conditions}); story actions are delegated to an {@link ActionRunner}, so new
 * missions need no engine changes. Failed missions can be retried; the session restores the checkpoint.
 */
public final class MissionEngine {
	public interface ActionRunner {
		void run(MissionDef.Action action, MissionDef mission);
	}

	/** Polled checks the engine cannot derive from events alone. */
	public interface Conditions {
		boolean flag(String flag);

		int itemCount(String item);

		boolean playerInArea(String area);

		int communitySize(String community);

		double hours();

		boolean npcAlive(String npc);

		boolean npcAt(String npc, String area);

		boolean npcInfected(String npc);
	}

	public static final class Active {
		public final MissionDef def;
		public int stage;
		public final Map<String, Integer> progress = new HashMap<>();
		public double startedAt;
		public double stageStartedAt;

		Active(MissionDef def) {
			this.def = def;
		}

		public MissionDef.Stage currentStage() {
			return def.stages.get(Math.min(stage, def.stages.size() - 1));
		}

		public int progress(MissionDef.Objective o) {
			return progress.getOrDefault(stage + ":" + o.id(), 0);
		}

		public boolean done(MissionDef.Objective o) {
			return progress(o) >= o.count();
		}
	}

	private final Map<String, MissionDef> defs = new LinkedHashMap<>();
	private final Map<String, Active> active = new LinkedHashMap<>();
	private final Set<String> completed = new LinkedHashSet<>();
	private final Set<String> failed = new LinkedHashSet<>();
	private final EventBus events;
	private final ActionRunner runner;
	private final Conditions conditions;
	private String tracked;

	public MissionEngine(List<MissionDef> missions, EventBus events, ActionRunner runner, Conditions conditions) {
		for (MissionDef d : missions) {
			if (defs.put(d.id, d) != null) throw new IllegalArgumentException("duplicate mission " + d.id);
		}
		this.events = events;
		this.runner = runner;
		this.conditions = conditions;
		events.subscribe(GameEvents.AreaEntered.class, e -> advance("reach", "area", e.area(), 1));
		events.subscribe(GameEvents.NpcTalked.class, e -> {
			advance("talk", "npc", e.npc(), 1);
			advance("talk", "npc", "any", 1);
			advance("talk", "topic", e.topic(), 1);
		});
		events.subscribe(GameEvents.Interacted.class, e -> advance("interact", "poi", e.poi(), 1));
		events.subscribe(GameEvents.RecordRead.class, e -> {
			advance("read", "record", e.record(), 1);
			advance("read", "record", "any", 1);
		});
		events.subscribe(GameEvents.NpcCured.class, e -> {
			advance("cure", "npc", e.npc(), 1);
			advance("cure", "npc", "any", 1);
			if (e.formerlyInfectedUnknown()) advance("cure", "npc", "stranger", 1);
		});
		events.subscribe(GameEvents.BossDefeated.class, e -> advance("defeat", "boss", e.boss(), 1));
		events.subscribe(GameEvents.FlagSet.class, e -> {
			if (e.value()) advance("flag", "flag", e.flag(), 1);
		});
		events.subscribe(GameEvents.InfectedDowned.class, e -> advance("down", "npc", "any", 1));
		events.subscribe(GameEvents.SurvivorRescued.class, e -> {
			advance("rescue", "npc", e.survivor(), 1);
			advance("rescue", "npc", "any", 1);
		});
		events.subscribe(GameEvents.ItemUsed.class, e -> advance("use", "item", e.item(), 1));
	}

	public MissionDef def(String id) {
		return defs.get(id);
	}

	public List<MissionDef> all() {
		return new ArrayList<>(defs.values());
	}

	public Map<String, Active> active() {
		return active;
	}

	public boolean isActive(String id) {
		return active.containsKey(id);
	}

	public boolean isCompleted(String id) {
		return completed.contains(id);
	}

	public Set<String> completed() {
		return completed;
	}

	public Set<String> failed() {
		return failed;
	}

	public String tracked() {
		if (tracked != null && active.containsKey(tracked)) return tracked;
		for (Active a : active.values()) if (a.def.kind == MissionDef.Kind.MAIN) return a.def.id;
		return active.isEmpty() ? null : active.keySet().iterator().next();
	}

	public void track(String id) {
		tracked = id;
	}

	public boolean requirementsMet(MissionDef d) {
		for (String r : d.requires) {
			if (r.startsWith("mission:") && !completed.contains(r.substring(8))) return false;
			if (r.startsWith("flag:") && !conditions.flag(r.substring(5))) return false;
			if (r.startsWith("!flag:") && conditions.flag(r.substring(6))) return false;
		}
		return true;
	}

	public boolean start(String id) {
		MissionDef d = defs.get(id);
		if (d == null || active.containsKey(id) || completed.contains(id)) return false;
		Active a = new Active(d);
		a.startedAt = conditions.hours();
		a.stageStartedAt = a.startedAt;
		active.put(id, a);
		failed.remove(id);
		events.post(new GameEvents.MissionStarted(id));
		for (MissionDef.Action act : d.onStart) runner.run(act, d);
		return true;
	}

	/** Starts every auto-start mission whose requirements are met. */
	public void startAvailable() {
		for (MissionDef d : defs.values()) {
			if (d.autoStart && !active.containsKey(d.id) && !completed.contains(d.id) && !failed.contains(d.id) && requirementsMet(d)) start(d.id);
		}
	}

	private void advance(String type, String key, String value, int amount) {
		for (Active a : new ArrayList<>(active.values())) {
			for (MissionDef.Objective o : a.currentStage().objectives()) {
				if (!o.type().equals(type) || a.done(o)) continue;
				if (!value.equals(o.param(key, ""))) continue;
				a.progress.merge(a.stage + ":" + o.id(), amount, Integer::sum);
				if (a.done(o)) events.post(new GameEvents.ObjectiveCompleted(a.def.id, o.id()));
			}
			checkStage(a);
		}
	}

	/** Polls condition-based objectives and failure rules. Call a few times per second. */
	public void update() {
		for (Active a : new ArrayList<>(active.values())) {
			for (Map<String, String> f : a.def.failIf) {
				String t = f.getOrDefault("type", "");
				String npc = f.getOrDefault("npc", "");
				if (t.equals("npc_dead") && !conditions.npcAlive(npc)) {
					fail(a.def.id, "mission.fail.npc_dead");
					break;
				}
			}
			if (!active.containsKey(a.def.id)) continue;
			for (MissionDef.Objective o : a.currentStage().objectives()) {
				if (a.done(o)) continue;
				int value = switch (o.type()) {
					case "collect" -> conditions.itemCount(o.param("item", ""));
					case "flag" -> conditions.flag(o.param("flag", "")) ? o.count() : 0;
					case "be_in" -> conditions.playerInArea(o.param("area", "")) ? o.count() : 0;
					case "community_size" -> conditions.communitySize(o.param("community", ""));
					case "wait_hours" -> (int) Math.floor(conditions.hours() - a.stageStartedAt);
					case "escort" -> conditions.npcAt(o.param("npc", ""), o.param("area", "")) ? o.count() : 0;
					case "npc_healthy" -> !conditions.npcInfected(o.param("npc", "")) ? o.count() : 0;
					default -> -1;
				};
				if (value >= 0) {
					int before = a.progress(o);
					a.progress.put(a.stage + ":" + o.id(), Math.min(o.count(), Math.max(before, value)));
					if (before < o.count() && a.done(o)) events.post(new GameEvents.ObjectiveCompleted(a.def.id, o.id()));
				}
			}
			checkStage(a);
		}
		startAvailable();
	}

	private void checkStage(Active a) {
		if (!active.containsKey(a.def.id)) return;
		MissionDef.Stage s = a.currentStage();
		boolean complete;
		if (s.any()) {
			complete = false;
			for (MissionDef.Objective o : s.objectives()) if (!o.optional() && a.done(o)) complete = true;
		} else {
			complete = true;
			for (MissionDef.Objective o : s.objectives()) if (!o.optional() && !a.done(o)) complete = false;
		}
		if (!complete) return;
		for (MissionDef.Action act : s.onComplete()) runner.run(act, a.def);
		a.stage++;
		a.stageStartedAt = conditions.hours();
		if (a.stage >= a.def.stages.size()) complete(a.def.id);
	}

	public void complete(String id) {
		Active a = active.remove(id);
		if (a == null) return;
		completed.add(id);
		events.post(new GameEvents.MissionCompleted(id));
		for (MissionDef.Action act : a.def.onComplete) runner.run(act, a.def);
		startAvailable();
	}

	public void fail(String id, String reason) {
		Active a = active.remove(id);
		if (a == null) return;
		failed.add(id);
		events.post(new GameEvents.MissionFailed(id, reason));
	}

	/** Restarts a failed mission from its beginning (retry after failure). */
	public boolean retry(String id) {
		if (!failed.remove(id)) return false;
		return start(id);
	}

	// ---------------------------------------------------------------- persistence

	public record SavedMission(String id, int stage, Map<String, Integer> progress, double startedAt, double stageStartedAt) {
	}

	public List<SavedMission> saveActive() {
		List<SavedMission> out = new ArrayList<>();
		for (Active a : active.values()) out.add(new SavedMission(a.def.id, a.stage, new HashMap<>(a.progress), a.startedAt, a.stageStartedAt));
		return out;
	}

	/** Restores state without re-running onStart actions (the world state was saved separately). */
	public void load(List<SavedMission> act, Set<String> done, Set<String> fail, String trackedId) {
		active.clear();
		completed.clear();
		failed.clear();
		if (done != null) for (String d : done) if (defs.containsKey(d)) completed.add(d);
		if (fail != null) for (String d : fail) if (defs.containsKey(d)) failed.add(d);
		if (act != null) {
			for (SavedMission s : act) {
				MissionDef d = defs.get(s.id());
				if (d == null) continue;
				Active a = new Active(d);
				a.stage = Math.max(0, Math.min(d.stages.size() - 1, s.stage()));
				if (s.progress() != null) a.progress.putAll(s.progress());
				a.startedAt = s.startedAt();
				a.stageStartedAt = s.stageStartedAt();
				active.put(d.id, a);
			}
		}
		tracked = trackedId;
	}
}
