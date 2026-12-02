package team.korscripterdev.mineofduty.boss;

import team.korscripterdev.mineofduty.engine.particle.ParticleSystem;
import team.korscripterdev.mineofduty.engine.renderer.DebugLines;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.world.World;
import team.korscripterdev.mineofduty.zombie.InfectedType;

/** Services a boss encounter may use. Implemented by the game session. */
public interface BossHost {
	World world();

	Player player();

	Rng rng();

	/** Particle system, or null while no renderer is attached (headless tests). */
	ParticleSystem particles();

	/** Line renderer for telegraphs, or null when headless. */
	DebugLines lines();

	void hurtPlayer(float damage, float infection);

	Npc spawnInfected(float x, float y, float z, InfectedType type);

	void giveItem(String item, int count);

	void setFlag(String flag, boolean value);

	boolean flag(String flag);

	void announce(String speakerKo, String speakerEn, String ko, String en);

	void noise(Vec3 at, float radius);

	void defeated(String boss);

	boolean isNight();

	double seconds();
}
