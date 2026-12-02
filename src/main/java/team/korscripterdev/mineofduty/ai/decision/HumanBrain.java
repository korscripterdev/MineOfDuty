package team.korscripterdev.mineofduty.ai.decision;

import team.korscripterdev.mineofduty.ai.AiContext;
import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.ai.personality.Personality;
import team.korscripterdev.mineofduty.ai.relationship.RelationshipGraph;
import team.korscripterdev.mineofduty.community.Community;
import team.korscripterdev.mineofduty.entity.Actor;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decision making for healthy people. Every goal is scored from the person's personality, needs,
 * memories, relationships and what they currently perceive (utility AI); the best goal wins with a small
 * bonus for the current one to avoid dithering. Multi-step goals (scavenging, rescuing, treating) are
 * planned with GOAP and executed step by step.
 */
public final class HumanBrain {
	public enum Goal { FOLLOW, WAIT, FIGHT, FLEE, TREAT, REST, SOCIALIZE, WANDER, SCAVENGE, EXPLORE, RESCUE, PLAYFUL, RETURN_HOME }

	/** Per-NPC working memory for plan execution. */
	public static final class State {
		public Goal goal = Goal.WANDER;
		public List<String> plan = new ArrayList<>();
		public int step;
		public float stepTimer;
		public Object target;
		public final Vec3 point = new Vec3();
		public float goalTime;
		public final Map<Goal, Float> lastScores = new EnumMap<>(Goal.class);
	}

	private static final List<GoapPlanner.Action> ACTIONS = List.of(
			GoapPlanner.Action.of("goto_loot", 2f, "", "at_loot", "at_home"),
			GoapPlanner.Action.of("search", 1f, "at_loot", "has_supplies", ""),
			GoapPlanner.Action.of("go_home", 2f, "", "at_home", "at_loot,at_survivor,at_patient"),
			GoapPlanner.Action.of("deposit", 0.5f, "at_home,has_supplies", "supplies_delivered", "has_supplies"),
			GoapPlanner.Action.of("goto_survivor", 3f, "knows_survivor", "at_survivor", "at_home"),
			GoapPlanner.Action.of("persuade", 1f, "at_survivor", "survivor_follows", ""),
			GoapPlanner.Action.of("escort_home", 2f, "survivor_follows", "at_home,survivor_home", "at_survivor"),
			GoapPlanner.Action.of("fetch_syringe", 3f, "", "has_syringe", ""),
			GoapPlanner.Action.of("goto_patient", 1f, "knows_patient", "at_patient", "at_home"),
			GoapPlanner.Action.of("inject", 0.5f, "at_patient,has_syringe", "patient_cured", "has_syringe"));

	private HumanBrain() {
	}

	public static State state(Npc n) {
		if (!(n.brainState instanceof State)) n.brainState = new State();
		return (State) n.brainState;
	}

	/** Re-evaluates the goal. Called a few times per second depending on AI level of detail. */
	public static void decide(Npc self, AiContext ctx) {
		State st = state(self);
		Personality p = self.identity.personality;
		Actor threat = self.perception.target;
		float threatDist = threat == null ? 999f : threat.position().distance(self.position());
		boolean night = ctx.isNight();
		Community home = ctx.communities().get(self.community);
		float best = -1;
		Goal choice = Goal.WANDER;
		for (Goal g : Goal.values()) {
			float s = score(g, self, ctx, p, threat, threatDist, night, home);
			if (g == st.goal) s += 0.08f;
			st.lastScores.put(g, s);
			if (s > best) {
				best = s;
				choice = g;
			}
		}
		if (choice != st.goal) {
			st.goal = choice;
			st.plan = new ArrayList<>();
			st.step = 0;
			st.stepTimer = 0;
			st.target = null;
			st.goalTime = 0;
			planFor(self, ctx, st);
			if (choice == Goal.FLEE) ctx.bark(self, "flee");
			if (choice == Goal.FIGHT) ctx.bark(self, "combat");
		}
		self.goal = choice.name().toLowerCase(java.util.Locale.ROOT);
	}

	private static float score(Goal g, Npc self, AiContext ctx, Personality p, Actor threat, float threatDist, boolean night, Community home) {
		boolean party = self.status == Npc.Status.PARTY;
		float playerDist = self.position().distance(ctx.player().position());
		float hp = self.health / self.maxHealth;
		return switch (g) {
			case FOLLOW -> party && !self.orderedToWait ? 0.55f + Math.min(0.4f, playerDist / 40f) : 0f;
			case WAIT -> party && self.orderedToWait ? 0.7f : 0f;
			case FIGHT -> threat != null && self.armed && threatDist < 28f ? 0.55f + p.bravery * 0.35f + (party ? 0.1f : 0) - (1f - hp) * 0.5f + p.valueProtect * 0.1f : 0f;
			case FLEE -> threat != null && threatDist < 18f ? 0.3f + p.anxiety * 0.4f + (1f - hp) * 0.6f - (self.armed ? 0.25f : 0f) - p.bravery * 0.2f : 0f;
			case TREAT -> treatScore(self, ctx, p);
			case REST -> !party ? self.fatigue * 0.7f + (night ? 0.35f : 0f) : (self.fatigue > 0.95f ? 0.6f : 0f);
			case SOCIALIZE -> !party && !night && friendNearby(self, ctx) != null ? 0.2f + p.sociability * 0.35f + Math.max(0, -self.mood) * 0.2f : 0f;
			case WANDER -> 0.15f;
			case SCAVENGE -> !party && !night && home != null && !ctx.unsearchedLoot().isEmpty()
					? (home.food < home.size() * 2f ? 0.45f : 0.15f) + p.bravery * 0.15f + (self.identity.scout) * 0.2f - self.fatigue * 0.3f : 0f;
			case EXPLORE -> !party && !night ? p.curiosity * 0.4f - self.fatigue * 0.2f - p.caution * 0.1f : 0f;
			case RESCUE -> !party && knownStranded(self, ctx) != null ? 0.3f + p.valueProtect * 0.35f + p.bravery * 0.2f - (night ? 0.2f : 0f) : 0f;
			case PLAYFUL -> !night && friendNearby(self, ctx) != null && p.humor > 0.6f ? 0.1f + p.humor * 0.25f * (0.5f + 0.5f * self.mood) : 0f;
			case RETURN_HOME -> !party && self.position().distance(self.home) > 60f ? 0.35f + self.fatigue * 0.3f + (night ? 0.3f : 0f) : 0f;
		};
	}

	private static float treatScore(Npc self, AiContext ctx, Personality p) {
		Npc patient = findPatient(self, ctx);
		if (patient == null) return 0f;
		float s = 0.6f + p.kindness * 0.25f + p.valueProtect * 0.2f + self.identity.medic * 0.2f;
		if (patient.isTurned()) s -= 0.2f; // downed infected stranger
		if (self.syringes <= 0) s -= 0.25f;
		return s;
	}

	/** Infected allies (any stage) or downed infected strangers this person would treat. */
	static Npc findPatient(Npc self, AiContext ctx) {
		Npc best = null;
		float bestD = 60f;
		for (Npc n : ctx.npcs()) {
			if (n == self || !n.alive()) continue;
			float d = n.position().distance(self.position());
			if (d > bestD) continue;
			boolean ally = n.isHuman() && n.infection.isInfected() && n.infection.canTreat(false);
			boolean downedStranger = n.isTurned() && n.downed && self.identity.personality.kindness > 0.55f;
			if (ally || downedStranger) {
				best = n;
				bestD = d;
			}
		}
		return best;
	}

	static Npc friendNearby(Npc self, AiContext ctx) {
		RelationshipGraph rel = ctx.relations();
		for (Npc n : ctx.npcs()) {
			if (n == self || !n.isHuman() || n.position().distance(self.position()) > 25f) continue;
			RelationshipGraph.Type t = rel.type(self.id, n.id);
			if (t == RelationshipGraph.Type.FRIEND || t == RelationshipGraph.Type.TRUSTED || t == RelationshipGraph.Type.COMPANION || t == RelationshipGraph.Type.ACQUAINTANCE) return n;
		}
		return null;
	}

	static Npc knownStranded(Npc self, AiContext ctx) {
		for (Npc n : ctx.npcs()) {
			if (n.status != Npc.Status.STRANDED || !n.isHuman()) continue;
			if (self.memories.has(Memory.Type.DISCOVERED_PLACE, "stranded:" + n.id) || n.position().distance(self.position()) < 300f) return n;
		}
		return null;
	}

	private static void planFor(Npc self, AiContext ctx, State st) {
		Set<String> facts = new HashSet<>();
		if (self.position().distance(self.home) < 12f) facts.add("at_home");
		if (self.syringes > 0) facts.add("has_syringe");
		Set<String> goal = new HashSet<>();
		switch (st.goal) {
			case SCAVENGE -> {
				List<PointOfInterest> loot = ctx.unsearchedLoot();
				PointOfInterest nearest = null;
				float bd = Float.MAX_VALUE;
				for (PointOfInterest poi : loot) {
					float d = poi.position.distance(self.position());
					if (d < bd && d < 500f) {
						bd = d;
						nearest = poi;
					}
				}
				if (nearest == null) return;
				st.target = nearest;
				goal.add("supplies_delivered");
			}
			case RESCUE -> {
				Npc s = knownStranded(self, ctx);
				if (s == null) return;
				st.target = s;
				facts.add("knows_survivor");
				goal.add("survivor_home");
			}
			case TREAT -> {
				Npc pt = findPatient(self, ctx);
				if (pt == null) return;
				st.target = pt;
				facts.add("knows_patient");
				goal.add("patient_cured");
			}
			default -> {
				return;
			}
		}
		st.plan = GoapPlanner.plan(facts, goal, ACTIONS, 400);
		st.step = 0;
	}

	/** Executes the current goal for this frame. */
	public static void act(Npc self, AiContext ctx, float dt) {
		State st = state(self);
		st.goalTime += dt;
		self.aiming = false;
		self.crouching = false;
		self.hasLookTarget = false;
		self.animator.kneeling = false;
		self.animator.sitting = false;
		Actor threat = self.perception.target;
		switch (st.goal) {
			case FOLLOW -> follow(self, ctx);
			case WAIT -> {
				self.stop();
				self.hasLookTarget = true;
				self.lookTarget.set(ctx.player().position());
			}
			case FIGHT -> fight(self, ctx, threat);
			case FLEE -> {
				if (threat == null) return;
				Vec3 away = self.position().copy().sub(threat.position()).normalize().mul(14f).add(self.position());
				away.y = ctx.world().terrain.height(away.x, away.z);
				self.moveTo(away, 4.5f, ctx);
			}
			case REST -> rest(self, ctx, dt);
			case SOCIALIZE -> socialize(self, ctx, dt, false);
			case PLAYFUL -> socialize(self, ctx, dt, true);
			case WANDER -> wander(self, ctx);
			case RETURN_HOME -> self.moveTo(self.home, 3.2f, ctx);
			case EXPLORE -> explore(self, ctx);
			case SCAVENGE, RESCUE, TREAT -> runPlan(self, ctx, st, dt);
		}
	}

	private static void follow(Npc self, AiContext ctx) {
		Vec3 pp = ctx.player().position();
		int slot = self.identity.companionIndex >= 0 ? self.identity.companionIndex : (Math.abs(self.id.hashCode()) % 5);
		// formation behind the player: "behind" is the opposite of the view direction, slots spread sideways
		float yaw = ctx.player().yaw;
		float lateral = (slot - 2) * 1.4f;
		Vec3 spot = new Vec3(pp.x + (float) Math.sin(yaw) * 2.8f + (float) Math.cos(yaw) * lateral, pp.y,
				pp.z + (float) Math.cos(yaw) * 2.8f - (float) Math.sin(yaw) * lateral);
		float d = self.position().distance(pp);
		if (d < 3.2f) {
			self.stop();
			self.hasLookTarget = true;
			self.lookTarget.set(pp);
		} else {
			self.moveTo(spot, d > 10f ? 5.2f : (d > 5f ? 3.4f : 1.6f), ctx);
		}
		self.crouching = ctx.player().controller.crouching;
	}

	private static void fight(Npc self, AiContext ctx, Actor threat) {
		if (!(threat instanceof Npc target)) return;
		float d = target.position().distance(self.position());
		self.hasLookTarget = true;
		self.lookTarget.set(target.position());
		self.aiming = true;
		if (d > 14f) self.moveTo(target.position(), 3.5f, ctx);
		else if (d < 5f) {
			Vec3 back = self.position().copy().sub(target.position()).normalize().mul(4f).add(self.position());
			back.y = ctx.world().terrain.height(back.x, back.z);
			self.moveTo(back, 2.6f, ctx);
		} else self.stop();
		if (self.attackCooldown <= 0 && self.perception.sees(target) && !target.downed) {
			self.attackCooldown = 0.55f + (1f - self.identity.fighter) * 0.5f;
			ctx.npcShoot(self, target);
		}
	}

	private static void rest(Npc self, AiContext ctx, float dt) {
		if (self.position().distance(self.home) > 6f) {
			self.moveTo(self.home, 2.2f, ctx);
		} else {
			self.stop();
			self.animator.sitting = true;
			self.fatigue = Math.max(0f, self.fatigue - dt * 0.004f);
			self.stress = Math.max(0f, self.stress - dt * 0.002f);
		}
	}

	private static void socialize(Npc self, AiContext ctx, float dt, boolean playful) {
		State st = state(self);
		Npc friend = st.target instanceof Npc f && f.alive() ? f : friendNearby(self, ctx);
		if (friend == null) return;
		st.target = friend;
		float d = friend.position().distance(self.position());
		if (d > 2.2f) {
			self.moveTo(friend.position(), playful ? 3.4f : 1.5f, ctx);
			return;
		}
		self.stop();
		self.hasLookTarget = true;
		self.lookTarget.set(friend.position());
		st.stepTimer += dt;
		if (st.stepTimer > 6f) {
			st.stepTimer = 0;
			if (playful) {
				self.animator.triggerWave();
				ctx.bark(self, "playful");
			} else {
				ctx.bark(self, "chat");
			}
			ctx.relations().adjustMutual(self.id, friend.id, playful ? 0.04f : 0.03f, 0.01f, 0.03f);
			self.memories.remember(Memory.Type.CONVERSATION, friend.id, playful ? "memory.joked" : "memory.talked", 0.25f, 0.4f, ctx.hours(), false);
			self.mood = Math.min(1f, self.mood + 0.05f);
			self.stress = Math.max(0f, self.stress - 0.05f);
		}
	}

	private static void wander(Npc self, AiContext ctx) {
		if (!self.hasMoveTarget || self.arrived(1.2f)) {
			Vec3 base = self.status == Npc.Status.PARTY ? ctx.player().position() : self.home;
			float a = ctx.rng().nextFloat() * 6.28f, r = ctx.rng().range(2f, 12f);
			Vec3 t = new Vec3(base.x + (float) Math.cos(a) * r, 0, base.z + (float) Math.sin(a) * r);
			t.y = ctx.world().terrain.height(t.x, t.z);
			if (Math.abs(t.y - base.y) > 6f) t.y = base.y;
			self.moveTo(t, 1.2f, ctx);
		}
	}

	private static void explore(Npc self, AiContext ctx) {
		State st = state(self);
		if (st.target == null) {
			Region bestR = null;
			float bd = Float.MAX_VALUE;
			for (Region r : ctx.world().layout.regions) {
				if (self.memories.has(Memory.Type.DISCOVERED_PLACE, r.id())) continue;
				float d = self.position().horizontalDistance(r.x(), r.z());
				if (d < bd && d < 700f && r.kind() != Region.Kind.TOWER) {
					bd = d;
					bestR = r;
				}
			}
			if (bestR == null) return;
			st.target = bestR;
		}
		Region r = (Region) st.target;
		Vec3 dest = new Vec3(r.x(), ctx.world().terrain.height(r.x(), r.z()), r.z());
		self.moveTo(dest, 2.4f, ctx);
		if (self.position().horizontalDistance(r.x(), r.z()) < Math.min(40f, r.radius() * 0.5f)) {
			self.memories.remember(Memory.Type.DISCOVERED_PLACE, r.id(), "memory.discovered", 0.5f, 0.3f, ctx.hours(), false);
			st.target = null;
			ctx.bark(self, "discover");
		}
	}

	private static void runPlan(Npc self, AiContext ctx, State st, float dt) {
		if (st.plan.isEmpty() || st.step >= st.plan.size()) {
			self.stop();
			return;
		}
		String step = st.plan.get(st.step);
		boolean done = switch (step) {
			case "goto_loot" -> {
				PointOfInterest poi = (PointOfInterest) st.target;
				self.moveTo(poi.position, 2.6f, ctx);
				yield self.position().distance(poi.position) < 2.2f;
			}
			case "search" -> {
				self.stop();
				self.animator.kneeling = true;
				st.stepTimer += dt;
				if (st.stepTimer > 4f) {
					self.supplies += ctx.searchLoot((PointOfInterest) st.target, self);
					st.stepTimer = 0;
					yield true;
				}
				yield false;
			}
			case "go_home" -> {
				self.moveTo(self.home, 2.6f, ctx);
				yield self.position().distance(self.home) < 8f;
			}
			case "deposit" -> {
				Community c = ctx.communities().get(self.community);
				if (c != null) {
					c.food += self.supplies * 1.5f;
					c.scrap += self.supplies;
					c.addLog("community.delivered:" + self.identity.nameKo + "|" + self.identity.nameEn);
				}
				self.supplies = 0;
				ctx.bark(self, "delivered");
				yield true;
			}
			case "goto_survivor" -> {
				Npc s = (Npc) st.target;
				self.moveTo(s.position(), 3f, ctx);
				yield self.position().distance(s.position()) < 2.5f;
			}
			case "persuade" -> {
				Npc s = (Npc) st.target;
				self.stop();
				self.hasLookTarget = true;
				self.lookTarget.set(s.position());
				st.stepTimer += dt;
				if (st.stepTimer > 3f) {
					st.stepTimer = 0;
					s.status = Npc.Status.TRAVELING;
					s.goalDetail = self.id;
					ctx.bark(self, "rescue_found");
					ctx.relations().adjustMutual(self.id, s.id, 0.3f, 0.3f, 0.4f);
					s.memories.remember(Memory.Type.RESCUED, self.id, "memory.rescued_by", 0.95f, 1f, ctx.hours(), true);
					yield true;
				}
				yield false;
			}
			case "escort_home" -> {
				Npc s = (Npc) st.target;
				self.moveTo(self.home, 2.0f, ctx);
				if (self.position().distance(self.home) < 10f) {
					Community c = ctx.communities().get(self.community);
					if (c != null) ctx.communities().join(c, s);
					s.status = Npc.Status.HOME;
					s.goalDetail = "";
					ctx.events().post(new GameEvents.SurvivorRescued(s.id, self.id));
					ctx.bark(self, "rescue_home");
					yield true;
				}
				yield false;
			}
			case "fetch_syringe" -> {
				Community c = ctx.communities().get(self.community);
				if (c != null && c.medicine >= 1f) {
					self.moveTo(self.home, 3f, ctx);
					if (self.position().distance(self.home) < 8f) {
						c.medicine -= 1f;
						self.syringes++;
						yield true;
					}
					yield false;
				}
				st.plan = List.of();
				yield false;
			}
			case "goto_patient" -> {
				Npc pt = (Npc) st.target;
				self.moveTo(pt.position(), 4f, ctx);
				yield self.position().distance(pt.position()) < 1.6f;
			}
			case "inject" -> {
				Npc pt = (Npc) st.target;
				self.stop();
				self.animator.kneeling = true;
				self.hasLookTarget = true;
				self.lookTarget.set(pt.position());
				if (pt.infection.state() == Infection.State.TREATING || pt.infection.state() == Infection.State.RECOVERING) yield true;
				if (!ctx.npcCures(self, pt)) st.plan = List.of();
				yield pt.infection.state() == Infection.State.TREATING;
			}
			default -> true;
		};
		if (done) {
			st.step++;
			st.stepTimer = 0;
		}
	}
}
