package team.korscripterdev.mineofduty.boss;

import team.korscripterdev.mineofduty.engine.animation.CharacterAnimator;
import team.korscripterdev.mineofduty.engine.animation.CharacterModel;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;

import java.util.ArrayList;
import java.util.List;

/**
 * A regional boss event. Bosses are not damage sponges: each has a mechanic (overloading pylons,
 * luring with bells, aligning mirrors, destroying roots) that must be played to make it vulnerable.
 * Progress is kept per phase so a failed attempt can resume from the last completed phase.
 */
public abstract class BossEncounter {
	public enum State { DORMANT, ACTIVE, DEFEATED }

	/** Something in the arena the player can shoot or use. */
	public static final class Device {
		public final String id;
		public final Vec3 position;
		public float charge;
		public float health;
		public boolean active = true;
		public int orientation;

		public Device(String id, Vec3 position) {
			this.id = id;
			this.position = position;
		}
	}

	public final String id;
	public final String nameKo, nameEn;
	public final Vec3 arena;
	public final float radius;
	public State state = State.DORMANT;
	public int phase;
	public final int phases;
	public float health = 1f;
	public boolean vulnerable;
	public final Vec3 position = new Vec3();
	public float facing;
	public final List<Device> devices = new ArrayList<>();
	public CharacterModel model;
	public final CharacterAnimator animator = new CharacterAnimator(0.37f);
	protected float timer;
	protected float attackTimer;
	public String hintKey = "";

	protected BossEncounter(String id, String ko, String en, PointOfInterest poi, int phases) {
		this.id = id;
		this.nameKo = ko;
		this.nameEn = en;
		this.arena = poi.position.copy();
		this.radius = poi.getFloat("radius", 40f);
		this.phases = phases;
		position.set(arena);
	}

	public String name(boolean korean) {
		return korean ? nameKo : nameEn;
	}

	public CharacterModel.Appearance appearance() {
		return new CharacterModel.Appearance(0x6E6378, 0x1A1418, 0x2A2230, 0x221C26, 0x1A1418, 3.4f, true, false);
	}

	public boolean playerInArena(BossHost host) {
		return host.player().position().horizontalDistance(arena) < radius && Math.abs(host.player().position().y - arena.y) < 25f;
	}

	/** Starts the fight when the player enters the arena. */
	public void update(BossHost host, float dt) {
		if (state == State.DEFEATED) return;
		if (state == State.DORMANT) {
			if (playerInArena(host) && canStart(host)) {
				state = State.ACTIVE;
				onStart(host);
			}
			return;
		}
		if (host.player().position().horizontalDistance(arena) > radius * 2.2f) {
			// the player left: the boss resets its current phase but keeps finished phases
			state = State.DORMANT;
			vulnerable = false;
			health = 1f;
			position.set(arena);
			onReset(host);
			return;
		}
		timer += dt;
		attackTimer -= dt;
		tick(host, dt);
		float dx = host.player().position().x - position.x, dz = host.player().position().z - position.z;
		facing = MathUtil.lerpAngle(facing, (float) Math.atan2(-dx, -dz), MathUtil.damp(3f, dt));
	}

	protected boolean canStart(BossHost host) {
		return true;
	}

	protected abstract void onStart(BossHost host);

	protected abstract void tick(BossHost host, float dt);

	protected void onReset(BossHost host) {
	}

	/** A pulse shot from {@code from} along {@code dir}. Returns the hit distance when it hit something of this encounter, else -1. */
	public float shot(BossHost host, Vec3 from, Vec3 dir, float maxDist) {
		if (state != State.ACTIVE) return -1;
		for (Device d : devices) {
			if (!d.active) continue;
			float t = sphereHit(from, dir, d.position, deviceRadius(), maxDist);
			if (t >= 0) {
				onDeviceShot(host, d);
				return t;
			}
		}
		float t = sphereHit(from, dir, new Vec3(position.x, position.y + 1.7f, position.z), 1.3f, maxDist);
		if (t >= 0) {
			if (vulnerable) {
				health -= damagePerShot();
				animator.triggerHit();
				if (health <= 0) phaseCleared(host);
			} else {
				onShieldedHit(host);
			}
			return t;
		}
		return -1;
	}

	protected float deviceRadius() {
		return 1.2f;
	}

	protected float damagePerShot() {
		return 0.06f;
	}

	protected void onDeviceShot(BossHost host, Device d) {
	}

	protected void onShieldedHit(BossHost host) {
		if (host.particles() != null) host.particles().emit(team.korscripterdev.mineofduty.engine.particle.ParticleSystem.SPARK, new Vec3(position.x, position.y + 1.7f, position.z), new Vec3(0, 2, 0), 3f, 6);
	}

	/** Interacting with a device (bells, mirrors). */
	public boolean interact(BossHost host, String deviceId) {
		return false;
	}

	protected void phaseCleared(BossHost host) {
		phase++;
		vulnerable = false;
		health = 1f;
		if (phase >= phases) {
			state = State.DEFEATED;
			onDefeated(host);
			host.defeated(id);
		} else {
			onPhase(host);
		}
	}

	protected abstract void onPhase(BossHost host);

	protected abstract void onDefeated(BossHost host);

	protected static float sphereHit(Vec3 o, Vec3 d, Vec3 c, float r, float maxDist) {
		float ox = o.x - c.x, oy = o.y - c.y, oz = o.z - c.z;
		float b = ox * d.x + oy * d.y + oz * d.z;
		float cc = ox * ox + oy * oy + oz * oz - r * r;
		float disc = b * b - cc;
		if (disc < 0) return -1;
		float t = -b - (float) Math.sqrt(disc);
		return t >= 0 && t <= maxDist ? t : -1;
	}

	/** Telegraphed ground attack: damages the player if still inside when it detonates. */
	protected static final class Strike {
		final Vec3 at;
		final float radius;
		float delay;
		final float damage;
		final float infection;

		Strike(Vec3 at, float radius, float delay, float damage, float infection) {
			this.at = at;
			this.radius = radius;
			this.delay = delay;
			this.damage = damage;
			this.infection = infection;
		}
	}

	protected final List<Strike> strikes = new ArrayList<>();

	protected void updateStrikes(BossHost host, float dt, int color) {
		for (int i = strikes.size() - 1; i >= 0; i--) {
			Strike s = strikes.get(i);
			s.delay -= dt;
			if (host.lines() != null) {
				host.lines().circle(s.at.x, s.at.y + 0.15f, s.at.z, s.radius, color);
				host.lines().circle(s.at.x, s.at.y + 0.15f, s.at.z, s.radius * Math.max(0.05f, 1f - s.delay / 1.4f), color);
			}
			if (s.delay <= 0) {
				if (host.player().position().horizontalDistance(s.at) < s.radius) host.hurtPlayer(s.damage, s.infection);
				if (host.particles() != null) host.particles().emit(team.korscripterdev.mineofduty.engine.particle.ParticleSystem.SPARK, s.at, new Vec3(0, 5, 0), 6f, 30);
				host.noise(s.at, 30f);
				strikes.remove(i);
			}
		}
	}

	/** Save string: state, phase and device states. */
	public String save() {
		return state.name() + ";" + phase;
	}

	public void load(String s) {
		try {
			String[] p = s.split(";");
			state = State.valueOf(p[0]);
			phase = Integer.parseInt(p[1]);
			if (state == State.ACTIVE) state = State.DORMANT;
		} catch (RuntimeException e) {
			state = State.DORMANT;
			phase = 0;
		}
	}
}
