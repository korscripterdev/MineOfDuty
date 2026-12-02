package team.korscripterdev.mineofduty.infection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InfectionTest {
	@Test
	void progressesThroughStagesAndTurns() {
		Infection inf = new Infection();
		inf.resistance = 0f;
		inf.expose(0.1f);
		assertEquals(Infection.State.SUSPECTED, inf.state());
		inf.expose(0.1f);
		assertEquals(Infection.State.EARLY, inf.state());
		boolean turned = false;
		for (int i = 0; i < 2000 && !turned; i++) turned = inf.update(0.1f, 1f);
		assertTrue(turned);
		assertTrue(inf.isTurned());
	}

	@Test
	void fullyTurnedNeedsToBeDownedBeforeTreatment() {
		Infection inf = new Infection();
		inf.set(Infection.State.FULL, 1f, 0);
		assertFalse(inf.canTreat(false));
		assertTrue(inf.canTreat(true));
	}

	@Test
	void treatmentLeadsToRecoveryThenHealth() {
		Infection inf = new Infection();
		inf.set(Infection.State.PROGRESSING, 0.6f, 0);
		assertTrue(inf.startTreatment(false));
		assertEquals(Infection.State.TREATING, inf.state());
		assertFalse(inf.expose(1f), "no exposure during treatment");
		inf.update(0f, Infection.TREATMENT_SECONDS + 0.1f);
		assertEquals(Infection.State.RECOVERING, inf.state());
		inf.update(Infection.RECOVERY_HOURS + 0.1f, 0f);
		assertEquals(Infection.State.NORMAL, inf.state());
		assertFalse(inf.isInfected());
	}
}
