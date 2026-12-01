package team.korscripterdev.mineofduty.bootstrap;

import net.fabricmc.api.ClientModInitializer;
import team.korscripterdev.mineofduty.MineOfDuty;

/** Fabric client entry point. GPU work is deferred to the first rendered frame. */
public final class MineOfDutyBootstrap implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MineOfDuty.bootstrap();
	}
}
