package team.korscripterdev.mineofduty.gameplay;

/** Player intent for the next simulation steps, filled by the gameplay screen from bindings. */
public final class PlayerInput {
	public float forward, strafe;
	public boolean sprint, crouch, jump, fire, aim;
	public float lookYaw, lookPitch;

	public void clearEdges() {
		jump = false;
	}
}
