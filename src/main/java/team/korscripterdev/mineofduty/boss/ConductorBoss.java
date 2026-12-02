package team.korscripterdev.mineofduty.boss;

import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.zombie.InfectedType;

/**
 * The Conductor — an infected engineer fused with the station's grid. Four pylons keep its energy shield
 * up. Overloading a pylon takes sustained fire; with all four overloaded the shield collapses for a
 * short window. Each phase the pylons recharge faster and the Conductor calls lightning on the player.
 */
public final class ConductorBoss extends BossEncounter {
	private float shieldDownTimer;
	private static final float PYLON_HP = 12f;

	public ConductorBoss(PointOfInterest poi, float groundY) {
		super("conductor", "컨덕터", "The Conductor", poi, 3);
		int i = 0;
		for (String pair : poi.get("pylons", "").split(";")) {
			if (pair.isBlank()) continue;
			String[] xz = pair.split(",");
			Device d = new Device("pylon_" + i++, new Vec3(Float.parseFloat(xz[0]), groundY + 6.2f, Float.parseFloat(xz[1])));
			d.health = PYLON_HP;
			devices.add(d);
		}
		hintKey = "boss.conductor.hint";
	}

	@Override
	public team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance appearance() {
		return new team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance(0x6F7C8E, 0x101418, 0x2D3A46, 0x1E242A, 0x101418, 3.3f, false, true);
	}

	@Override
	protected void onStart(BossHost host) {
		host.announce("컨덕터", "The Conductor", "…전류가… 노래를 해. 들리지 않아?", "...the current... it sings. Can't you hear it?");
		rechargeAll();
	}

	private void rechargeAll() {
		for (Device d : devices) {
			d.health = PYLON_HP;
			d.active = true;
		}
	}

	@Override
	protected void tick(BossHost host, float dt) {
		// drift around the transformer
		float a = timer * 0.25f;
		position.set(arena.x + (float) Math.cos(a) * 9f, arena.y, arena.z + (float) Math.sin(a) * 9f);
		animator.speed = 1.1f;
		animator.infectedGait = true;
		if (vulnerable) {
			shieldDownTimer -= dt;
			if (shieldDownTimer <= 0) {
				vulnerable = false;
				rechargeAll();
				host.announce("컨덕터", "The Conductor", "다시… 연결된다.", "Re... connected.");
			}
		} else {
			// overloaded pylons slowly recharge
			for (Device d : devices) {
				if (!d.active) {
					d.charge += dt * (0.04f + phase * 0.03f);
					if (d.charge >= 1f) {
						d.active = true;
						d.health = PYLON_HP;
						d.charge = 0;
					}
				}
			}
		}
		// lightning on the player
		if (attackTimer <= 0) {
			attackTimer = 4.5f - phase * 1.2f;
			Vec3 p = host.player().position();
			strikes.add(new Strike(new Vec3(p.x, p.y, p.z), 3.2f, 1.4f, 22f, 0f));
			if (phase >= 1) strikes.add(new Strike(new Vec3(p.x + host.rng().range(-6, 6), p.y, p.z + host.rng().range(-6, 6)), 3f, 1.8f, 18f, 0f));
		}
		updateStrikes(host, dt, 0xFF6AE6FF);
		if (host.particles() != null && host.rng().chance(0.3f)) {
			for (Device d : devices) if (d.active) host.particles().emit(ParticleSystem.ENERGY, d.position, new Vec3(0, 1, 0), 1f, 1);
		}
		if (phase >= 1 && host.rng().chance(dt * 0.12f)) host.spawnInfected(arena.x + host.rng().range(-30, 30), arena.y, arena.z + host.rng().range(-30, 30), InfectedType.RUNNER);
	}

	@Override
	protected void onDeviceShot(BossHost host, Device d) {
		if (vulnerable) return;
		d.health -= 1f;
		if (host.particles() != null) host.particles().emit(ParticleSystem.SPARK, d.position, new Vec3(0, 2, 0), 3f, 8);
		if (d.health <= 0) {
			d.active = false;
			d.charge = 0;
			host.noise(d.position, 40f);
			boolean all = devices.stream().noneMatch(x -> x.active);
			if (all) {
				vulnerable = true;
				shieldDownTimer = 14f;
				host.announce("", "", "실드가 꺼졌다! 지금이야!", "The shield is down! Now!");
			}
		}
	}

	@Override
	protected void onPhase(BossHost host) {
		rechargeAll();
		host.announce("컨덕터", "The Conductor", "더 높은 전압으로…!", "Higher voltage...!");
	}

	@Override
	protected void onReset(BossHost host) {
		rechargeAll();
		strikes.clear();
	}

	@Override
	protected void onDefeated(BossHost host) {
		strikes.clear();
		host.giveItem("resonance_core", 1);
		host.setFlag("conductor_defeated", true);
		host.announce("", "", "컨덕터가 무릎을 꿇었다. 쓰러진 그의 가슴에서 푸른 결정이 빛난다.", "The Conductor falls to its knees. A blue crystal glows in its chest.");
	}
}
