package team.korscripterdev.mineofduty.gameplay;

import team.korscripterdev.mineofduty.entity.Actor;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.inventory.Inventory;
import team.korscripterdev.mineofduty.item.ItemRegistry;

/** The player character: view angles, stamina, weapon state, inventory and personal infection. */
public final class Player extends Actor {
	public float yaw, pitch;
	public float stamina = 1f;
	public final Inventory inventory;
	public final Infection infection = new Infection();
	public int magazine = 24;
	public static final int MAGAZINE_SIZE = 24;
	public float fireCooldown;
	public float reloadTimer;
	public boolean flashlightOn;
	public boolean downed;
	public float downedTimer;
	public float aimBlend;
	public float recoil;
	/** Seconds remaining while applying a cure to someone (the player is busy). */
	public float treatingTimer;
	public String treatingTarget;

	public Player(ItemRegistry items) {
		super("player");
		inventory = new Inventory(items, 32);
		infection.resistance = 0.45f;
		infection.ratePerHour = 0.05f;
	}

	public boolean hasWeapon() {
		return inventory.has("pulse_carbine", 1);
	}

	public boolean busy() {
		return treatingTimer > 0 || downed;
	}
}
