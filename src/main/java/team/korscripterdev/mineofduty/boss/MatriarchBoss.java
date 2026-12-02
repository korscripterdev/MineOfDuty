package team.korscripterdev.mineofduty.boss;

import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.zombie.InfectedType;

/**
 * The Matriarch — a vast infected form drifting beneath the flooded tracks. While submerged she cannot
 * be hurt. Ringing one of the platform bells draws her to the surface beside it for a few seconds; each
 * bell must cool down before ringing again, and every surfacing brings lurkers out of the water.
 */
public final class MatriarchBoss extends BossEncounter {
	private float surfaced;
	private final float waterY;
	private final Vec3 lurePoint = new Vec3();

	public MatriarchBoss(PointOfInterest poi) {
		super("matriarch", "모체", "The Matriarch", poi, 3);
		waterY = poi.position.y;
		int i = 0;
		for (String pair : poi.get("bells", "").split(";")) {
			if (pair.isBlank()) continue;
			String[] xz = pair.split(",");
			devices.add(new Device("bell_" + i++, new Vec3(Float.parseFloat(xz[0]), poi.position.y + 1.6f, Float.parseFloat(xz[1]))));
		}
		hintKey = "boss.matriarch.hint";
	}

	@Override
	public team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance appearance() {
		return new team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance(0x5E6E74, 0x0E1A1E, 0x23343A, 0x1A262A, 0x0E1A1E, 4.0f, true, false);
	}

	@Override
	protected void onStart(BossHost host) {
		host.announce("모체", "The Matriarch", "…아이들아… 물 밑은 따뜻해…", "...my children... it is warm beneath the water...");
		position.set(arena.x, waterY - 3f, arena.z);
	}

	@Override
	protected float deviceRadius() {
		return 0.0001f; // bells are rung, not shot
	}

	@Override
	public boolean interact(BossHost host, String deviceId) {
		if (state != State.ACTIVE) return false;
		for (Device d : devices) {
			if (!d.id.equals(deviceId) || d.charge > 0) continue;
			d.charge = 1f;
			lurePoint.set(d.position.x, waterY, d.position.z - 6f);
			surfaced = 9f;
			vulnerable = true;
			host.noise(d.position, 60f);
			for (int k = 0; k < 1 + phase; k++) host.spawnInfected(lurePoint.x + host.rng().range(-8, 8), waterY - 0.5f, lurePoint.z + host.rng().range(-1, 1), InfectedType.LURKER);
			return true;
		}
		return false;
	}

	public float bellCooldown(int i) {
		return i < devices.size() ? devices.get(i).charge : 0f;
	}

	@Override
	protected void tick(BossHost host, float dt) {
		for (Device d : devices) d.charge = Math.max(0f, d.charge - dt / 25f);
		animator.infectedGait = true;
		if (surfaced > 0) {
			surfaced -= dt;
			position.lerp(new Vec3(lurePoint.x, waterY - 0.6f, lurePoint.z), Math.min(1f, dt * 2.5f));
			if (attackTimer <= 0) {
				attackTimer = 2.2f;
				Vec3 p = host.player().position();
				if (p.distance(position) < 9f) strikes.add(new Strike(new Vec3(p.x, p.y, p.z), 2.6f, 1.1f, 20f, 0.08f));
			}
			if (surfaced <= 0) vulnerable = false;
		} else {
			position.lerp(new Vec3(arena.x + (float) Math.sin(timer * 0.3f) * 15f, waterY - 4f, arena.z), Math.min(1f, dt));
		}
		if (host.particles() != null && host.rng().chance(0.25f)) host.particles().emit(ParticleSystem.SPLASH, new Vec3(position.x, waterY, position.z), new Vec3(0, 3, 0), 2f, 3);
		updateStrikes(host, dt, 0xFF7FB8E8);
	}

	@Override
	protected void onPhase(BossHost host) {
		surfaced = 0;
		host.announce("모체", "The Matriarch", "왜 아이들을 깨우니…", "Why do you wake my children...");
	}

	@Override
	protected void onReset(BossHost host) {
		surfaced = 0;
		strikes.clear();
	}

	@Override
	protected void onDefeated(BossHost host) {
		strikes.clear();
		host.giveItem("tide_pearl", 1);
		host.setFlag("matriarch_defeated", true);
		host.announce("", "", "물이 잔잔해졌다. 모체가 품고 있던 진주가 플랫폼 위로 굴러온다.", "The water calms. The pearl the Matriarch held rolls onto the platform.");
	}
}
