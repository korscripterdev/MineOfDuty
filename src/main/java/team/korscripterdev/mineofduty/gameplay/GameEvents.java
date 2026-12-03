package team.korscripterdev.mineofduty.gameplay;

/** Gameplay events delivered through the {@link team.korscripterdev.mineofduty.core.EventBus}. */
public final class GameEvents {
	private GameEvents() {
	}

	public record AreaEntered(String area, String who) {
	}

	public record ItemCollected(String item, int count, String source) {
	}

	public record ItemUsed(String item, String target) {
	}

	public record RecordRead(String record) {
	}

	public record Interacted(String poi) {
	}

	public record NpcTalked(String npc, String topic) {
	}

	public record NpcInfected(String npc, String state) {
	}

	public record NpcTurned(String npc) {
	}

	/** {@code formerlyInfectedUnknown}: the person was an anonymous infected and got a new identity. */
	public record NpcCured(String npc, String by, boolean formerlyInfectedUnknown) {
	}

	public record NpcDecision(String npc, String decision) {
	}

	public record NpcJoinedCommunity(String npc, String community) {
	}

	public record NpcLeftCommunity(String npc, String community, String reason) {
	}

	public record SurvivorRescued(String survivor, String rescuer) {
	}

	public record InfectedDowned(String npc, String by) {
	}

	public record BossDefeated(String boss) {
	}

	public record BossPhase(String boss, int phase) {
	}

	public record FlagSet(String flag, boolean value) {
	}

	public record MissionStarted(String mission) {
	}

	public record MissionCompleted(String mission) {
	}

	public record MissionFailed(String mission, String reason) {
	}

	public record ObjectiveCompleted(String mission, String objective) {
	}

	public record PlayerDowned(String cause) {
	}

	public record Noise(float x, float y, float z, float radius, String source) {
	}

	public record WeatherChanged(String from, String to) {
	}

	public record Lightning(float strength) {
	}

	public record DialogueChoice(String conversation, String choice) {
	}

	public record PlaceDiscovered(String region) {
	}

	/** A one-shot sound for the audio director; {@code positional} false plays it at the listener. */
	public record Sound(String name, float x, float y, float z, float volume, float pitch, boolean positional) {
		public static Sound at(String name, team.korscripterdev.mineofduty.math.Vec3 p, float volume) {
			return new Sound(name, p.x, p.y, p.z, volume, 1f, true);
		}

		public static Sound local(String name, float volume) {
			return new Sound(name, 0, 0, 0, volume, 1f, false);
		}
	}

	public record EndingStarted() {
	}

	public record OrbRestored() {
	}
}
