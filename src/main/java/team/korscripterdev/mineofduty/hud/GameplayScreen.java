package team.korscripterdev.mineofduty.hud;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.gameplay.Interaction;
import team.korscripterdev.mineofduty.gameplay.PlayerInput;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.screens.ChatScreen;
import team.korscripterdev.mineofduty.screens.CommunityScreen;
import team.korscripterdev.mineofduty.screens.GameOverScreen;
import team.korscripterdev.mineofduty.screens.InventoryScreen;
import team.korscripterdev.mineofduty.screens.JournalScreen;
import team.korscripterdev.mineofduty.screens.MapScreen;
import team.korscripterdev.mineofduty.screens.PauseScreen;
import team.korscripterdev.mineofduty.screens.RecordScreen;
import team.korscripterdev.mineofduty.screens.RestScreen;
import team.korscripterdev.mineofduty.screens.TalkScreen;
import team.korscripterdev.mineofduty.settings.GameSettings;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

/**
 * First-person play: reads bindings into player intent, handles action keys, opens the other in-game
 * screens and draws the HUD.
 */
public final class GameplayScreen extends Screen {
	private PlayerCamera camera;
	private Hud hud;
	private Interaction interaction;
	private boolean gameOverShown;

	@Override
	protected void build() {
	}

	@Override
	public void onOpen() {
		camera = new PlayerCamera(engine);
		hud = new Hud(engine);
		engine.setCameraDriver(camera);
		engine.input().resetMouseDelta();
		GameSession s = engine.session();
		if (s != null) {
			s.input().lookYaw = s.player().yaw;
			s.input().lookPitch = s.player().pitch;
		}
	}

	@Override
	public void onResume() {
		if (engine.session() != null && engine.session().ending() == null) engine.setCameraDriver(camera);
		engine.input().resetMouseDelta();
	}

	@Override
	public boolean capturesMouse() {
		GameSession s = engine.session();
		return s != null && !s.endingActive() && !s.gameOver;
	}

	@Override
	public boolean pausesGame() {
		return false;
	}

	@Override
	public void tick(float dt) {
		GameSession s = engine.session();
		if (s == null) return;
		if (s.gameOver && !gameOverShown) {
			gameOverShown = true;
			engine.screens().push(new GameOverScreen());
			return;
		}
		PlayerInput in = s.input();
		var input = engine.input();
		GameSettings.Controls c = engine.settings().controls;
		boolean ending = s.endingActive();
		if (!ending && engine.host().isFocused()) {
			float sens = 0.0022f * c.mouseSensitivity * (1f - s.player().aimBlend * 0.4f);
			in.lookYaw -= (float) input.deltaX() * sens;
			in.lookPitch += (float) input.deltaY() * sens * (c.invertY ? 1 : -1);
			in.lookPitch = Math.max(-1.45f, Math.min(1.45f, in.lookPitch));
		}
		in.forward = ending ? 0 : (input.isDown(Keybinds.Action.MOVE_FORWARD) ? 1 : 0) - (input.isDown(Keybinds.Action.MOVE_BACK) ? 1 : 0);
		in.strafe = ending ? 0 : (input.isDown(Keybinds.Action.MOVE_RIGHT) ? 1 : 0) - (input.isDown(Keybinds.Action.MOVE_LEFT) ? 1 : 0);
		in.sprint = input.isDown(Keybinds.Action.SPRINT);
		in.crouch = input.isDown(Keybinds.Action.CROUCH);
		in.fire = !ending && input.isDown(Keybinds.Action.FIRE);
		in.aim = !ending && input.isDown(Keybinds.Action.AIM);
		if (input.wasPressed(Keybinds.Action.JUMP)) in.jump = true;
		interaction = ending ? null : s.findInteraction();
		// screen effects: damage flash, infection vignette
		var pp = engine.renderer().postParams;
		pp.reset();
		pp.extraVignette = Math.max(s.hurtFlash() * 0.8f, s.player().infection.isInfected() ? s.player().infection.progress() * 0.7f : 0f);
		if (engine.settings().accessibility.reduceScreenEffects) pp.extraVignette *= 0.4f;
		if (s.player().health < 30) pp.saturation = 0.6f + s.player().health / 75f;
		if (s.player().downed) {
			pp.saturation = 0.2f;
			pp.fadeToBlack = 0.4f;
		}
		pp.flash = s.world().environment.lightning * 0.3f * (engine.settings().accessibility.reduceScreenEffects ? 0.2f : 1f);
		if (ending) {
			pp.dof = true;
			pp.focusDistance = 12f;
			pp.focusRange = 30f;
			pp.maxBlur = 6f;
			pp.saturation = 1.08f;
		}
	}

	@Override
	public boolean onBack() {
		GameSession s = engine.session();
		if (s != null && s.endingActive()) {
			if (engine.settings().ui.skipCinematicsAllowed) s.skipEnding();
			return true;
		}
		engine.screens().push(new PauseScreen());
		return true;
	}

	@Override
	public boolean onUnhandledEvent(InputSystem.Event e) {
		GameSession s = engine.session();
		if (s == null || s.endingActive() || s.player().downed) return false;
		var input = engine.input();
		if (input.matches(e, Keybinds.Action.INTERACT)) {
			handleInteraction(s);
			return true;
		}
		if (input.matches(e, Keybinds.Action.RELOAD)) {
			s.reload();
			return true;
		}
		if (input.matches(e, Keybinds.Action.FLASHLIGHT)) {
			s.player().flashlightOn = !s.player().flashlightOn;
			return true;
		}
		if (input.matches(e, Keybinds.Action.INVENTORY)) {
			engine.screens().push(new InventoryScreen());
			return true;
		}
		if (input.matches(e, Keybinds.Action.MAP)) {
			engine.screens().push(new MapScreen());
			return true;
		}
		if (input.matches(e, Keybinds.Action.JOURNAL)) {
			engine.screens().push(new JournalScreen());
			return true;
		}
		if (input.matches(e, Keybinds.Action.CHAT)) {
			engine.screens().push(new ChatScreen());
			return true;
		}
		if (input.matches(e, Keybinds.Action.TOGGLE_HUD)) {
			engine.settings().ui.hudVisible = !engine.settings().ui.hudVisible;
			return true;
		}
		if (input.matches(e, Keybinds.Action.USE_SYRINGE)) {
			s.useItem("cure_syringe");
			return true;
		}
		if (input.matches(e, Keybinds.Action.COMMAND_COMPANIONS)) {
			boolean anyFollowing = s.party().stream().anyMatch(n -> !n.orderedToWait);
			for (Npc n : s.party()) n.orderedToWait = anyFollowing;
			s.notice(anyFollowing ? "동료들에게 대기를 지시했다" : "동료들이 다시 따라온다", anyFollowing ? "Companions told to wait" : "Companions are following again", "USERS");
			return true;
		}
		Keybinds.Action[] quick = {Keybinds.Action.QUICK_1, Keybinds.Action.QUICK_2, Keybinds.Action.QUICK_3, Keybinds.Action.QUICK_4};
		for (int i = 0; i < quick.length; i++) {
			if (input.matches(e, quick[i])) {
				String item = s.player().inventory.quick(i);
				if (item != null) s.useItem(item);
				return true;
			}
		}
		if (e.type() == InputSystem.Type.KEY && e.action() == GLFW.GLFW_PRESS && e.key() == GLFW.GLFW_KEY_F5) {
			boolean ok = engine.saveGame("quicksave");
			s.notice(ok ? "빠른 저장 완료" : "지금은 저장할 수 없다", ok ? "Quicksaved" : "Cannot save right now", "SAVE");
			return true;
		}
		return false;
	}

	private void handleInteraction(GameSession s) {
		if (interaction == null) return;
		String result = s.interact(interaction);
		if (result.startsWith("talk:")) {
			Npc n = s.npc(result.substring(5));
			if (n != null) engine.screens().push(new TalkScreen(n));
		} else if (result.startsWith("read:")) {
			engine.screens().push(new RecordScreen(result.substring(5)));
		} else if (result.startsWith("rest:")) {
			engine.screens().push(new RestScreen(result.substring(5)));
		} else if (result.startsWith("stash:")) {
			engine.screens().push(new CommunityScreen(result.substring(6)));
		}
	}

	@Override
	public void renderExtra(UiRenderer r) {
		GameSession s = engine.session();
		if (s == null) return;
		hud.render(r, s, interaction, engine.frameDt());
	}
}
