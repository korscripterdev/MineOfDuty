package team.korscripterdev.mineofduty.ending;

import team.korscripterdev.mineofduty.cinematic.CinematicPlayer;
import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.npc.Npc;

import java.util.ArrayList;
import java.util.List;

/**
 * The restoration ending, played in real time on the live world:
 * the orb stills, its violet fades to blue, a wave of blue light rolls out from the Spire across the
 * whole map — clearing the sky and the haze, curing every infected person it touches, restoring
 * collapsed buildings and burning away infection growths — then each companion speaks their last
 * words before a flyover of the restored world and the credits.
 */
public final class EndingSequence {
	public static final float WAVE_START = 16f, WAVE_END = 46f, WAVE_RADIUS = 4200f;
	private final GameSession session;
	private final CinematicPlayer cinematic = new CinematicPlayer();
	private float time;
	private boolean done;
	private final List<String> curedByWave = new ArrayList<>();

	public EndingSequence(GameSession session) {
		this.session = session;
		var world = session.world();
		var poi = world.poi("earth_orb");
		Vec3 orb = poi != null ? poi.position.copy() : new Vec3(world.layout.towerTop[0], world.layout.towerTop[1], world.layout.towerTop[2]);
		Vec3 camp = new Vec3(0, world.terrain.height(0, 0) + 30f, 30f);
		cinematic.key(0, orb.copy().add(9, 1, 9), orb, 50)
				.key(8, orb.copy().add(-7, 2, 8), orb, 42)
				.key(16, orb.copy().add(0, 25, 40), orb.copy().add(0, -20, 0), 55)
				.key(30, orb.copy().add(160, -150, 400), new Vec3(150, 20, -500), 62)
				.key(46, new Vec3(300, 90, -200), new Vec3(150, 10, -400), 60)
				.key(62, new Vec3(40, 40, 60), camp, 55)
				.key(76, new Vec3(10, world.terrain.height(10, 10) + 3f, 14), new Vec3(0, world.terrain.height(0, 0) + 1.5f, 0), 50);
		cinematic.at(0.5f, () -> session.dialogue().subtitle("", "", "구슬의 떨림이 멈췄다.", "The orb's trembling stops.", 1f))
				.at(6f, () -> session.dialogue().subtitle("", "", "보랏빛이 빠져나간다.", "The violet drains away.", 1f))
				.at(WAVE_START, () -> {
					session.world().weather.set(WeatherSystem.Type.CLEAR, false);
					session.world().weather.setLocked(true);
				})
				.at(48f, () -> session.companionFarewells())
				.at(76f, () -> done = true);
	}

	/** Seconds since the ending began. */
	public float time() {
		return time;
	}

	public CinematicPlayer cinematic() {
		return cinematic;
	}

	public boolean done() {
		return done || cinematic.finished();
	}

	public void skip() {
		cinematic.skip();
		applyProgress(Float.MAX_VALUE);
		done = true;
	}

	public void update(float dt) {
		time += dt;
		applyProgress(time);
	}

	private void applyProgress(float t) {
		var world = session.world();
		// orb: corruption fades over the first 16 seconds
		float orbFade = MathUtil.saturate(t / WAVE_START);
		world.setInfection(Math.min(world.infection(), 1f - orbFade * 0.45f));
		if (t >= WAVE_START) {
			float u = MathUtil.saturate((t - WAVE_START) / (WAVE_END - WAVE_START));
			float radius = WAVE_RADIUS * u * u;
			world.setRestorationRadius(radius);
			world.setInfection(Math.min(world.infection(), 0.55f * (1f - u)));
			float tx = world.layout.towerTop[0], tz = world.layout.towerTop[2];
			for (Npc n : new ArrayList<>(session.npcs())) {
				if (!n.isTurned() && !n.infection.isInfected()) continue;
				if (n.position().horizontalDistance(tx, tz) <= radius) {
					session.cureByRestoration(n);
					curedByWave.add(n.id);
				}
			}
			if (session.player().infection.isInfected()) session.player().infection.set(team.korscripterdev.mineofduty.infection.Infection.State.NORMAL, 0, 0);
			ParticleSystem ps = session.particles();
			if (ps != null && t < WAVE_END && session.engineHasRenderer()) {
				Vec3 c = session.camera().position;
				for (int k = 0; k < 6; k++) ps.emit(ParticleSystem.RESTORE, new Vec3(c.x + session.rng().range(-30, 30), c.y + session.rng().range(-5, 15), c.z + session.rng().range(-30, 30)), new Vec3(0, 0.6f, 0), 1f, 1);
			}
			if (u >= 1f) {
				world.setInfection(0f);
				world.setRestorationRadius(WAVE_RADIUS);
			}
		}
	}

	public List<String> curedByWave() {
		return curedByWave;
	}
}
