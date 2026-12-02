package team.korscripterdev.mineofduty.npc;

import team.korscripterdev.mineofduty.ai.AiContext;
import team.korscripterdev.mineofduty.ai.memory.MemoryStore;
import team.korscripterdev.mineofduty.ai.navigation.NavGrid;
import team.korscripterdev.mineofduty.ai.perception.Perception;
import team.korscripterdev.mineofduty.entity.Actor;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.zombie.InfectedType;

import java.util.ArrayList;
import java.util.List;

/**
 * Any person in the world, healthy or infected. The same object persists through infection and cure, so
 * companions keep their name, memories and relationships. Infected people without a known identity get
 * one (deterministically from {@link #seed}) when they are cured.
 */
public final class Npc extends Actor {
	public enum Status { PARTY, HOME, INDEPENDENT, TRAVELING, STRANDED, MISSING }

	public enum Lod { FULL, MEDIUM, LOW }

	public NpcIdentity identity;
	public final long seed;
	public final Infection infection = new Infection();
	public InfectedType infectedType = InfectedType.WALKER;
	public boolean downed;
	public float downedTimer;
	public Status status = Status.HOME;
	public String community = "";
	public final Vec3 home = new Vec3();
	public final MemoryStore memories = new MemoryStore();
	public final Perception perception = new Perception();

	// needs and feelings
	public float fatigue = 0.2f;
	public float mood = 0.2f;
	public float stress = 0.3f;
	public float hunger = 0.2f;

	// carried supplies
	public int syringes;
	public int food;
	public int supplies;
	public boolean armed;

	// goals
	public String goal = "idle";
	public String goalDetail = "";
	public boolean orderedToWait;
	/** Set when the player or story pins this NPC to a script (cinematics, missions). */
	public boolean scripted;

	// locomotion
	public final Vec3 moveTarget = new Vec3();
	public boolean hasMoveTarget;
	public float moveSpeed = 1.4f;
	private List<Vec3> path = new ArrayList<>();
	private int pathIndex;
	private final Vec3 pathGoal = new Vec3(1e9f, 0, 0);
	private boolean pathPending;
	public final Vec3 lookTarget = new Vec3();
	public boolean hasLookTarget;
	public boolean crouching;
	public boolean aiming;
	public float attackCooldown;
	public float stuckTimer;
	private final Vec3 lastProgressPos = new Vec3();

	// level of detail bookkeeping
	public Lod lod = Lod.FULL;
	public float brainTimer;
	public float lowSimTimer;
	public float talkCooldown;
	public Object brainState;

	public Npc(String id, long seed) {
		super(id);
		this.seed = seed;
	}

	public boolean isTurned() {
		return infection.isTurned();
	}

	public boolean isHuman() {
		return !infection.isTurned();
	}

	public String displayName(boolean korean) {
		if (identity == null) return korean ? "감염자" : "Infected";
		return identity.name(korean);
	}

	public boolean isCompanion() {
		return identity != null && identity.isOriginalCompanion();
	}

	public boolean inParty() {
		return status == Status.PARTY && isHuman();
	}

	public int level(float terrainHeight) {
		return NavGrid.levelFor(controller.position.y, terrainHeight);
	}

	// ---------------------------------------------------------------- movement

	/** Sets a destination; a path is requested when the destination moved significantly. */
	public void moveTo(Vec3 target, float speed, AiContext ctx) {
		moveSpeed = speed;
		hasMoveTarget = true;
		moveTarget.set(target);
		if (target.distance(pathGoal) > 2.5f && !pathPending) {
			float near = controller.position.horizontalDistance(target);
			if (near < 6f || lod == Lod.LOW) {
				// short hops and off-screen travel go straight
				path = new ArrayList<>(List.of(target.copy()));
				pathIndex = 0;
				pathGoal.set(target);
				return;
			}
			pathPending = true;
			pathGoal.set(target);
			int level = level(ctx.world().terrain.height(controller.position.x, controller.position.z));
			ctx.paths().request(controller.position, target, level, p -> {
				pathPending = false;
				path = p.isEmpty() ? new ArrayList<>(List.of(target.copy())) : new ArrayList<>(p);
				pathIndex = 0;
			});
		}
	}

	public void stop() {
		hasMoveTarget = false;
		path.clear();
		pathIndex = 0;
		pathGoal.set(1e9f, 0, 0);
	}

	public boolean arrived(float radius) {
		return !hasMoveTarget || controller.position.horizontalDistance(moveTarget) <= radius;
	}

	/** Direction (x, z) to walk this step, following the current path. Zero when idle. */
	public float[] steer(List<Npc> neighbours, Actor player) {
		if (!hasMoveTarget || path.isEmpty()) return new float[] {0, 0};
		Vec3 p = controller.position;
		while (pathIndex < path.size() - 1 && p.horizontalDistance(path.get(pathIndex)) < 0.8f) pathIndex++;
		Vec3 wp = path.get(Math.min(pathIndex, path.size() - 1));
		float dx = wp.x - p.x, dz = wp.z - p.z;
		float d = (float) Math.sqrt(dx * dx + dz * dz);
		if (pathIndex >= path.size() - 1 && p.horizontalDistance(moveTarget) < 0.6f) return new float[] {0, 0};
		if (d < 1e-4f) return new float[] {0, 0};
		dx /= d;
		dz /= d;
		// separation from nearby characters so groups do not stack
		float sx = 0, sz = 0;
		for (Npc o : neighbours) {
			if (o == this || !o.alive()) continue;
			float ox = p.x - o.controller.position.x, oz = p.z - o.controller.position.z;
			float od = ox * ox + oz * oz;
			if (od < 1.4f && od > 1e-6f) {
				float inv = (1.4f - od) / (float) Math.sqrt(od);
				sx += ox * inv;
				sz += oz * inv;
			}
		}
		if (player != null) {
			float ox = p.x - player.controller.position.x, oz = p.z - player.controller.position.z;
			float od = ox * ox + oz * oz;
			if (od < 1.2f && od > 1e-6f) {
				sx += ox * 1.2f;
				sz += oz * 1.2f;
			}
		}
		dx += sx * 0.6f;
		dz += sz * 0.6f;
		float l = (float) Math.sqrt(dx * dx + dz * dz);
		return l < 1e-4f ? new float[] {0, 0} : new float[] {dx / l, dz / l};
	}

	/** Detects lack of progress and asks for a new path (doors, crowds, moved obstacles). */
	public void checkStuck(float dt) {
		if (!hasMoveTarget) {
			stuckTimer = 0;
			return;
		}
		if (controller.position.horizontalDistance(lastProgressPos) > 0.5f) {
			lastProgressPos.set(controller.position);
			stuckTimer = 0;
		} else {
			stuckTimer += dt;
			if (stuckTimer > 2.5f) {
				pathGoal.set(1e9f, 0, 0);
				stuckTimer = 0;
				lastProgressPos.set(controller.position);
			}
		}
	}

	/** Facing towards the movement direction or look target. */
	public void updateFacing(float dirX, float dirZ, float dt) {
		float target;
		if (hasLookTarget && (dirX == 0 && dirZ == 0 || aiming)) {
			target = (float) Math.atan2(-(lookTarget.x - controller.position.x), -(lookTarget.z - controller.position.z));
		} else if (dirX != 0 || dirZ != 0) {
			target = (float) Math.atan2(-dirX, -dirZ);
		} else {
			return;
		}
		facing = MathUtil.lerpAngle(facing, target, MathUtil.damp(8f, dt));
	}

	public List<Vec3> path() {
		return path;
	}

	public int pathIndex() {
		return pathIndex;
	}

	public boolean pathPending() {
		return pathPending;
	}
}
