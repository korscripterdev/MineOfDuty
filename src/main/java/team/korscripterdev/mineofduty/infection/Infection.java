package team.korscripterdev.mineofduty.infection;

/**
 * Reversible infection of one person. Exposure (bites, spores) starts the infection; untreated, it
 * progresses through suspected → early → progressing → full (the person turns infected). A cure dose can
 * be given at any stage; fully infected people must be incapacitated first. Treatment takes a few seconds,
 * after which the person recovers and finally returns to normal.
 */
public final class Infection {
	public enum State { NORMAL, SUSPECTED, EARLY, PROGRESSING, FULL, TREATING, RECOVERING }

	private State state = State.NORMAL;
	/** 0..1 progress towards turning. */
	private float progress;
	/** Natural resistance (0..1) slows progression. */
	public float resistance = 0.2f;
	private float treatmentLeft;
	private float recoveryHoursLeft;
	public static final float TREATMENT_SECONDS = 4.5f;
	public static final float RECOVERY_HOURS = 3f;
	/** Progress per in-game hour while infected at normal difficulty. */
	public float ratePerHour = 0.09f;

	public State state() {
		return state;
	}

	public float progress() {
		return progress;
	}

	public boolean isInfected() {
		return state == State.SUSPECTED || state == State.EARLY || state == State.PROGRESSING || state == State.FULL;
	}

	public boolean isTurned() {
		return state == State.FULL;
	}

	/** Adds exposure. Returns true when this pushed the person over the edge into FULL. */
	public boolean expose(float amount) {
		if (state == State.TREATING || state == State.FULL) return false;
		if (state == State.RECOVERING) amount *= 0.5f;
		progress = Math.min(1f, progress + amount * (1f - resistance * 0.5f));
		updateState();
		return state == State.FULL;
	}

	/**
	 * Advances progression. {@code hours} is in-game time; {@code seconds} real simulation time (treatment).
	 * Returns true when the person turned during this update.
	 */
	public boolean update(float hours, float seconds) {
		switch (state) {
			case SUSPECTED, EARLY, PROGRESSING -> {
				progress = Math.min(1f, progress + hours * ratePerHour * (1f - resistance));
				State before = state;
				updateState();
				return before != State.FULL && state == State.FULL;
			}
			case TREATING -> {
				treatmentLeft -= seconds;
				if (treatmentLeft <= 0) {
					state = State.RECOVERING;
					progress = 0;
					recoveryHoursLeft = RECOVERY_HOURS;
				}
			}
			case RECOVERING -> {
				recoveryHoursLeft -= hours;
				if (recoveryHoursLeft <= 0) state = State.NORMAL;
			}
			default -> {
			}
		}
		return false;
	}

	private void updateState() {
		if (progress >= 1f) state = State.FULL;
		else if (progress >= 0.45f) state = State.PROGRESSING;
		else if (progress >= 0.15f) state = State.EARLY;
		else if (progress > 0f) state = State.SUSPECTED;
		else if (state != State.RECOVERING) state = State.NORMAL;
	}

	/** Whether a cure dose can be given now ({@code incapacitated}: the infected person is downed). */
	public boolean canTreat(boolean incapacitated) {
		return switch (state) {
			case SUSPECTED, EARLY, PROGRESSING -> true;
			case FULL -> incapacitated;
			default -> false;
		};
	}

	public boolean startTreatment(boolean incapacitated) {
		if (!canTreat(incapacitated)) return false;
		state = State.TREATING;
		treatmentLeft = TREATMENT_SECONDS;
		return true;
	}

	/** Completes an ongoing treatment immediately (used when the cure is applied instantly in cutscenes). */
	public void completeTreatment() {
		if (state != State.TREATING) startTreatment(true);
		treatmentLeft = 0;
		update(0, 0.001f);
	}

	/** Forces a state (story events, save loading). */
	public void set(State s, float progress, float timer) {
		this.state = s;
		this.progress = progress;
		if (s == State.TREATING) treatmentLeft = timer;
		if (s == State.RECOVERING) recoveryHoursLeft = timer;
	}

	public float timer() {
		return state == State.TREATING ? treatmentLeft : (state == State.RECOVERING ? recoveryHoursLeft : 0f);
	}

	/** Stage label key for UI. */
	public String labelKey() {
		return "infection." + state.name().toLowerCase(java.util.Locale.ROOT);
	}
}
