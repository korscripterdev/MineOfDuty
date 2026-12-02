package team.korscripterdev.mineofduty.boss;

import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.zombie.InfectedType;

/**
 * The Warden — the guardian grown from the orb's infection at the foot of the Spire. Six root nodes
 * feed it; while any node lives it regenerates and cannot be harmed. The barrier around the arena only
 * opens for someone carrying the three relics. Phase two brings waves of infected; phase three an
 * infection storm of falling spores. Defeat yields the Earth Restoration Core.
 */
public final class WardenBoss extends BossEncounter {
	private static final float NODE_HP = 14f;

	public WardenBoss(PointOfInterest poi, float groundY) {
		super("warden", "워든", "The Warden", poi, 3);
		int i = 0;
		for (String pair : poi.get("nodes", "").split(";")) {
			if (pair.isBlank()) continue;
			String[] xz = pair.split(",");
			Device d = new Device("node_" + i++, new Vec3(Float.parseFloat(xz[0]), groundY + 3f, Float.parseFloat(xz[1])));
			d.health = NODE_HP;
			devices.add(d);
		}
		hintKey = "boss.warden.hint";
	}

	@Override
	public team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance appearance() {
		return new team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance(0x5A4466, 0x2A1030, 0x3A2048, 0x241430, 0x1A0E20, 4.6f, true, false);
	}

	@Override
	protected boolean canStart(BossHost host) {
		return host.flag("conductor_defeated") && host.flag("matriarch_defeated") && host.flag("astronomer_defeated");
	}

	@Override
	protected float deviceRadius() {
		return 2.4f;
	}

	@Override
	protected void onStart(BossHost host) {
		host.announce("워든", "The Warden", "이 구슬은 이미 꿈을 꾸고 있다. 깨우지 마라.", "The orb is already dreaming. Do not wake it.");
		restoreNodes(2 * phase);
	}

	/** Restores nodes, keeping {@code keepDead} of them destroyed (progress from earlier phases). */
	private void restoreNodes(int keepDead) {
		for (int i = 0; i < devices.size(); i++) {
			Device d = devices.get(i);
			d.active = i >= keepDead;
			d.health = NODE_HP;
		}
	}

	@Override
	protected void tick(BossHost host, float dt) {
		animator.infectedGait = true;
		animator.speed = 1.2f;
		Vec3 p = host.player().position();
		Vec3 toward = p.copy().sub(position);
		toward.y = 0;
		if (toward.length() > 12f && !vulnerable) position.addScaled(toward.normalize(), dt * 1.6f);
		position.y = arena.y;
		if (position.horizontalDistance(arena) > radius * 0.8f) position.lerp(arena, dt);
		if (!vulnerable && devices.stream().noneMatch(d -> d.active)) {
			vulnerable = true;
			host.announce("", "", "뿌리가 모두 끊어졌다! 워든이 약해졌다!", "Every root is severed! The Warden is weakened!");
		}
		if (attackTimer <= 0) {
			attackTimer = 3.6f - phase * 0.8f;
			strikes.add(new Strike(new Vec3(p.x, p.y, p.z), 3.5f, 1.3f, 24f, 0.12f));
			if (phase >= 2) {
				for (int k = 0; k < 3; k++) strikes.add(new Strike(new Vec3(p.x + host.rng().range(-10, 10), p.y, p.z + host.rng().range(-10, 10)), 2.6f, 1.6f, 14f, 0.1f));
			}
		}
		if (phase >= 1 && host.rng().chance(dt * (0.25f + phase * 0.15f))) {
			float a = host.rng().nextFloat() * 6.28f;
			host.spawnInfected(arena.x + (float) Math.cos(a) * 40f, arena.y, arena.z + (float) Math.sin(a) * 40f, host.rng().chance(0.3f) ? InfectedType.RUNNER : InfectedType.WALKER);
		}
		updateStrikes(host, dt, 0xFFB04CFF);
		if (host.particles() != null) {
			for (Device d : devices) if (d.active && host.rng().chance(0.3f)) host.particles().emit(ParticleSystem.INFECTED_ENERGY, d.position, new Vec3(0, 1.5f, 0), 1f, 1);
			if (phase >= 2 && host.rng().chance(0.6f)) host.particles().emit(ParticleSystem.SPORE, new Vec3(p.x + host.rng().range(-12, 12), p.y + 12, p.z + host.rng().range(-12, 12)), new Vec3(0, -2, 0), 1f, 2);
		}
	}

	@Override
	protected void onDeviceShot(BossHost host, Device d) {
		d.health -= 1f;
		if (host.particles() != null) host.particles().emit(ParticleSystem.INFECTED_ENERGY, d.position, new Vec3(0, 2, 0), 3f, 6);
		if (d.health <= 0) {
			d.active = false;
			host.noise(d.position, 50f);
		}
	}

	@Override
	protected float damagePerShot() {
		return 0.05f;
	}

	@Override
	protected void onPhase(BossHost host) {
		restoreNodes(2 * phase);
		host.announce("워든", "The Warden", phase == 1 ? "잠든 자들이여, 일어나라." : "폭풍이 온다. 모든 것을 덮어라.",
				phase == 1 ? "Sleepers, rise." : "The storm comes. Cover everything.");
	}

	@Override
	protected void onReset(BossHost host) {
		strikes.clear();
		restoreNodes(2 * phase);
	}

	@Override
	protected void onDefeated(BossHost host) {
		strikes.clear();
		host.giveItem("restoration_core", 1);
		host.setFlag("warden_defeated", true);
		host.announce("", "", "워든이 무너졌다. 그 자리에 푸르게 맥동하는 핵이 남았다. 이제 탑의 승강기가 움직인다.",
				"The Warden collapses. A core pulsing with blue light remains. The Spire's lift stirs.");
	}
}
