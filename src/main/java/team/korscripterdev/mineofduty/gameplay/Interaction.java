package team.korscripterdev.mineofduty.gameplay;

import team.korscripterdev.mineofduty.math.Vec3;

/** Something the player can use right now: shown as a prompt, executed with the interact key. */
public record Interaction(Kind kind, String targetId, Vec3 position, String labelKey, String labelArg, boolean enabled, String disabledReasonKey) {
	public enum Kind { TALK, CURE, SEARCH, TAKE_SYRINGES, READ, REST, STASH, ELEVATOR, ORB, BELL, MIRROR, REVIVE }
}
