package team.korscripterdev.mineofduty.ai;

import team.korscripterdev.mineofduty.ai.navigation.NavGrid;
import team.korscripterdev.mineofduty.ai.navigation.PathService;
import team.korscripterdev.mineofduty.ai.relationship.RelationshipGraph;
import team.korscripterdev.mineofduty.community.CommunityManager;
import team.korscripterdev.mineofduty.core.EventBus;
import team.korscripterdev.mineofduty.gameplay.GameEvents;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.world.World;

import java.util.List;

/** What NPC minds may observe and affect. Implemented by the game session. */
public interface AiContext {
	World world();

	Player player();

	List<Npc> npcs();

	Npc npc(String id);

	/** In-game hours since the start of the playthrough. */
	double hours();

	boolean isNight();

	PathService paths();

	NavGrid nav();

	EventBus events();

	RelationshipGraph relations();

	CommunityManager communities();

	Rng rng();

	/** Noises made during the last second (gunshots, footsteps, alarms). */
	List<GameEvents.Noise> recentNoises();

	/** Asks the dialogue director for a contextual line from this speaker. */
	void bark(Npc speaker, String trigger);

	/** An infected attack lands on the player. */
	void hurtPlayer(float damage, float infection, Npc source);

	/** Creates a new survivor (rescued by an NPC) near a position. */
	Npc spawnSurvivor(String role, float x, float y, float z, long seed);

	/** Applies a cure dose given by an NPC (consumes the NPC's syringe). */
	boolean npcCures(Npc medic, Npc patient);

	/** An armed NPC fires a pulse shot at an infected target. */
	void npcShoot(Npc shooter, Npc target);

	/** Lists loot points of interest that have not been searched recently. */
	List<team.korscripterdev.mineofduty.world.structure.PointOfInterest> unsearchedLoot();

	/** Marks a loot point as searched and returns found supplies count. */
	int searchLoot(team.korscripterdev.mineofduty.world.structure.PointOfInterest poi, Npc who);

	/** Debug/story: whether AI should run at all (paused by cinematics). */
	boolean aiEnabled();
}
