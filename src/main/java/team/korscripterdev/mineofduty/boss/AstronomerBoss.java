package team.korscripterdev.mineofduty.boss;

import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;

/**
 * The Astronomer — once the observatory's keeper, now armored in spore plates that shrug off pulses.
 * Three mirrors around the arena must be turned until each points at the next; the aligned beam
 * (sunlight by day, the dome lamp by night) burns the armor away for a while. Each shockwave scrambles
 * the mirrors again.
 */
public final class AstronomerBoss extends BossEncounter {
	private float burnTimer;
	/** Required orientation (0..3) per mirror; generated per phase. */
	private final int[] solution = new int[3];

	public AstronomerBoss(PointOfInterest poi) {
		super("astronomer", "천문학자", "The Astronomer", poi, 3);
		int i = 0;
		for (String pair : poi.get("mirrors", "").split(";")) {
			if (pair.isBlank()) continue;
			String[] xz = pair.split(",");
			devices.add(new Device("mirror_" + i++, new Vec3(Float.parseFloat(xz[0]), poi.position.y + 2.2f, Float.parseFloat(xz[1]))));
		}
		hintKey = "boss.astronomer.hint";
	}

	@Override
	public team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance appearance() {
		return new team.korscripterdev.mineofduty.engine.animation.CharacterModel.Appearance(0x8A8296, 0xD8D2C8, 0x3B3046, 0x2A2232, 0x1A1418, 3.0f, true, false);
	}

	@Override
	protected float deviceRadius() {
		return 0.0001f;
	}

	@Override
	protected void onStart(BossHost host) {
		host.announce("천문학자", "The Astronomer", "별이 기울었다. 하늘은 더 이상 우리를 보지 않아.", "The stars have tilted. The sky no longer watches us.");
		scramble(host);
	}

	private void scramble(BossHost host) {
		for (int i = 0; i < devices.size(); i++) {
			solution[i] = host.rng().nextInt(4);
			int o;
			do {
				o = host.rng().nextInt(4);
			} while (o == solution[i]);
			devices.get(i).orientation = o;
		}
	}

	@Override
	public boolean interact(BossHost host, String deviceId) {
		if (state != State.ACTIVE || burnTimer > 0) return false;
		for (int i = 0; i < devices.size(); i++) {
			Device d = devices.get(i);
			if (!d.id.equals(deviceId)) continue;
			d.orientation = (d.orientation + 1) % 4;
			if (aligned()) {
				burnTimer = 12f;
				vulnerable = true;
				host.announce("", "", "빛이 모였다! 갑옷이 타들어 간다!", "The light converges! The armor is burning!");
			}
			return true;
		}
		return false;
	}

	public boolean aligned() {
		for (int i = 0; i < devices.size(); i++) if (devices.get(i).orientation != solution[i]) return false;
		return true;
	}

	public boolean mirrorCorrect(int i) {
		return i < devices.size() && devices.get(i).orientation == solution[i];
	}

	@Override
	protected void tick(BossHost host, float dt) {
		animator.speed = 0.8f;
		animator.infectedGait = true;
		float a = timer * 0.18f;
		position.set(arena.x + (float) Math.cos(a) * 6f, arena.y, arena.z + (float) Math.sin(a) * 6f);
		if (burnTimer > 0) {
			burnTimer -= dt;
			if (host.lines() != null) {
				for (int i = 0; i < devices.size(); i++) {
					Vec3 m = devices.get(i).position, n = devices.get((i + 1) % devices.size()).position;
					host.lines().line(m, n, 0xFFFFE9A0);
				}
				host.lines().line(devices.get(0).position, new Vec3(position.x, position.y + 1.8f, position.z), 0xFFFFF4C0);
			}
			if (host.particles() != null) host.particles().emit(ParticleSystem.SPARK, new Vec3(position.x, position.y + 1.8f, position.z), new Vec3(0, 2, 0), 2f, 2);
			if (burnTimer <= 0) {
				vulnerable = false;
				scramble(host);
				host.announce("천문학자", "The Astronomer", "눈부시다… 거울을 거둬라!", "Blinding... turn the mirrors away!");
			}
		}
		if (attackTimer <= 0) {
			attackTimer = 5f - phase;
			// spore shockwave rings outward from the Astronomer
			strikes.add(new Strike(position.copy(), 7f + phase * 2f, 1.6f, 16f, 0.1f));
			if (host.player().position().distance(position) > 10f) {
				Vec3 p = host.player().position();
				strikes.add(new Strike(new Vec3(p.x, p.y, p.z), 2.5f, 1.3f, 14f, 0.06f));
			}
		}
		updateStrikes(host, dt, 0xFFC27BFF);
		if (host.particles() != null && host.rng().chance(0.4f)) host.particles().emit(ParticleSystem.SPORE, new Vec3(position.x, position.y + 2f, position.z), new Vec3(0, 0.5f, 0), 3f, 1);
	}

	@Override
	protected void onShieldedHit(BossHost host) {
		super.onShieldedHit(host);
		if (host.rng().chance(0.15f)) host.announce("", "", "포자 갑옷이 펄스를 튕겨 낸다. 거울을 맞춰야 해.", "The spore armor deflects the pulse. Align the mirrors.");
	}

	@Override
	protected void onPhase(BossHost host) {
		burnTimer = 0;
		scramble(host);
	}

	@Override
	protected void onReset(BossHost host) {
		burnTimer = 0;
		strikes.clear();
	}

	@Override
	protected void onDefeated(BossHost host) {
		strikes.clear();
		host.giveItem("star_lens", 1);
		host.setFlag("astronomer_defeated", true);
		host.announce("천문학자", "The Astronomer", "아… 별이… 다시 제자리에…", "Ah... the stars... back where they belong...");
	}
}
