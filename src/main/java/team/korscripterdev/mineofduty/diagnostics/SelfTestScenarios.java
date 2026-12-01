package team.korscripterdev.mineofduty.diagnostics;

import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.menu.MainMenuScreen;

/** The scripted integration scenarios run by {@link SelfTestDriver}. */
public final class SelfTestScenarios {
	private SelfTestScenarios() {
	}

	public static SelfTestDriver build(GameEngine engine) {
		SelfTestDriver t = new SelfTestDriver(engine);
		t.waitUntil("main menu", () -> engine.screens().top() instanceof MainMenuScreen)
				.frames(90)
				.expect("custom main menu replaces vanilla title screen", () -> engine.screens().top() instanceof MainMenuScreen)
				.screenshot("01-main-menu");
		return t;
	}
}
