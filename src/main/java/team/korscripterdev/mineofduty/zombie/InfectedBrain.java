package team.korscripterdev.mineofduty.zombie;

import team.korscripterdev.mineofduty.ai.AiContext;
import team.korscripterdev.mineofduty.ai.behavior.BehaviorTree;
import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.entity.Actor;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.npc.Npc;

import java.util.ArrayList;
import java.util.List;

/**
 * Behavior tree for infected people: stay down while incapacitated, attack in reach, chase what they
 * see, investigate noises, lurk in ambush (lurkers) and otherwise wander. Bites infect; bloaters breathe
 * spores at close range.
 */
public final class InfectedBrain {
	public record Board(Npc self, AiContext ctx, float dt) {
	}

	private static final BehaviorTree<Board> TREE = new BehaviorTree<>(BehaviorTree.selector(
			BehaviorTree.named("downed", InfectedBrain::label, BehaviorTree.sequence(BehaviorTree.condition(b -> b.self().downed), BehaviorTree.action(InfectedBrain::stayDown))),
			BehaviorTree.named("treating", InfectedBrain::label, BehaviorTree.sequence(BehaviorTree.condition(b -> b.self().infection.state() == Infection.State.TREATING), BehaviorTree.action(InfectedBrain::hold))),
			BehaviorTree.named("attack", InfectedBrain::label, BehaviorTree.sequence(BehaviorTree.condition(InfectedBrain::targetInReach), BehaviorTree.action(InfectedBrain::attack))),
			BehaviorTree.named("chase", InfectedBrain::label, BehaviorTree.sequence(BehaviorTree.condition(b -> b.self().perception.target != null), BehaviorTree.action(InfectedBrain::chase))),
			BehaviorTree.named("investigate", InfectedBrain::label, BehaviorTree.sequence(BehaviorTree.condition(b -> b.self().perception.heardAge < 10f), BehaviorTree.action(InfectedBrain::investigate))),
			BehaviorTree.named("lurk", InfectedBrain::label, BehaviorTree.sequence(BehaviorTree.condition(b -> b.self().infectedType == InfectedType.LURKER), BehaviorTree.action(InfectedBrain::lurk))),
			BehaviorTree.named("wander", InfectedBrain::label, BehaviorTree.action(InfectedBrain::wander))));

	private InfectedBrain() {
	}

	private static void label(Board b, String name) {
		b.self().goal = name;
	}

	public static void think(Npc self, AiContext ctx, float dt) {
		InfectedType t = self.infectedType;
		boolean night = ctx.isNight();
		float range = t.sightRange * (night ? 0.6f : 1f) * (1f - ctx.world().environment.fogDensity * 6f);
		List<Actor> candidates = new ArrayList<>();
		Player p = ctx.player();
		if (!p.downed) candidates.add(p);
		for (Npc n : ctx.npcs()) if (n.isHuman() && n.alive() && n.position().distance(self.position()) < range + 2) candidates.add(n);
		self.perception.update(dt, self, self.facing, candidates, ctx.world().collision, 0.35f, range, t.hearing, ctx.recentNoises(),
				a -> !(a instanceof Npc n) || n.isHuman());
		self.attackCooldown = Math.max(0, self.attackCooldown - dt);
		self.crouching = false;
		self.aiming = false;
		TREE.tick(new Board(self, ctx, dt));
		if (t == InfectedType.BLOATER && self.perception.target != null && !self.downed) {
			float d = self.perception.target.position().distance(self.position());
			if (d < 4.5f) spores(self, ctx, dt);
		}
	}

	private static int stayDown(Board b) {
		Npc s = b.self();
		s.stop();
		s.downedTimer -= b.dt();
		if (s.downedTimer <= 0 && s.infection.state() != Infection.State.TREATING) {
			s.downed = false;
			s.health = s.maxHealth * 0.4f;
		}
		return 2;
	}

	private static int hold(Board b) {
		b.self().stop();
		return 2;
	}

	private static boolean targetInReach(Board b) {
		Actor t = b.self().perception.target;
		return t != null && t.alive() && t.position().distance(b.self().position()) < 1.5f && b.self().perception.sees(t);
	}

	private static int attack(Board b) {
		Npc s = b.self();
		Actor t = s.perception.target;
		s.stop();
		s.hasLookTarget = true;
		s.lookTarget.set(t.position());
		if (s.attackCooldown <= 0) {
			s.attackCooldown = 1.4f;
			s.animator.triggerAttack();
			float damage = 12f * s.infectedType.scale;
			if (t instanceof Player) {
				b.ctx().hurtPlayer(damage, s.infectedType.biteInfection, s);
			} else if (t instanceof Npc victim) {
				b.ctx().events().post(GameEvents.Sound.at("bite", victim.position().copy().add(0, 1.4f, 0), 0.9f));
				victim.health = Math.max(0, victim.health - damage);
				victim.animator.triggerHit();
				victim.stress = Math.min(1f, victim.stress + 0.3f);
				boolean turned = victim.infection.expose(s.infectedType.biteInfection);
				victim.memories.remember(Memory.Type.BITTEN, s.id, "memory.bitten", 0.8f, -0.9f, b.ctx().hours(), true);
				b.ctx().events().post(new GameEvents.NpcInfected(victim.id, victim.infection.state().name()));
				if (!turned) b.ctx().bark(victim, "bitten");
			}
		}
		return 2;
	}

	private static int chase(Board b) {
		Npc s = b.self();
		Vec3 target = s.perception.target.position();
		s.hasLookTarget = true;
		s.lookTarget.set(target);
		s.moveTo(target, s.infectedType.chaseSpeed, b.ctx());
		return 2;
	}

	private static int investigate(Board b) {
		Npc s = b.self();
		s.moveTo(s.perception.heardAt, s.infectedType.walkSpeed * 1.3f, b.ctx());
		if (s.arrived(1.5f)) s.perception.heardAge = 999f;
		return 2;
	}

	private static int lurk(Board b) {
		Npc s = b.self();
		s.crouching = true;
		if (s.position().distance(s.home) > 6f) s.moveTo(s.home, s.infectedType.walkSpeed, b.ctx());
		else s.stop();
		return 2;
	}

	private static int wander(Board b) {
		Npc s = b.self();
		if (!s.hasMoveTarget || s.arrived(1.2f)) {
			float a = b.ctx().rng().nextFloat() * 6.28f, r = b.ctx().rng().range(3f, 14f);
			Vec3 t = new Vec3(s.home.x + (float) Math.cos(a) * r, s.home.y, s.home.z + (float) Math.sin(a) * r);
			t.y = b.ctx().world().terrain.height(t.x, t.z);
			if (Math.abs(s.home.y - t.y) > 8f) t.y = s.home.y;
			s.moveTo(t, s.infectedType.walkSpeed * 0.6f, b.ctx());
		}
		return 2;
	}

	private static void spores(Npc self, AiContext ctx, float dt) {
		Player p = ctx.player();
		if (p.position().distance(self.position()) < 4.5f && !p.downed) p.infection.expose(0.025f * dt);
		for (Npc n : ctx.npcs()) {
			if (n.isHuman() && n.position().distance(self.position()) < 4.5f) n.infection.expose(0.03f * dt);
		}
	}

	/** Called when pulse damage brings an infected person down. */
	public static void down(Npc self, AiContext ctx, String by) {
		self.downed = true;
		self.downedTimer = 45f + ctx.rng().nextFloat() * 20f;
		self.stop();
		self.perception.forget();
		ctx.events().post(new GameEvents.InfectedDowned(self.id, by));
	}
}
