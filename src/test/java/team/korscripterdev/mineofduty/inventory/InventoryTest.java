package team.korscripterdev.mineofduty.inventory;

import org.junit.jupiter.api.Test;
import team.korscripterdev.mineofduty.TestResources;
import team.korscripterdev.mineofduty.item.ItemRegistry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryTest {
	private static Inventory inventory(int size) {
		return new Inventory(new ItemRegistry(TestResources.json("items/items.json")), size);
	}

	@Test
	void stacksUpToMaxStack() {
		Inventory inv = inventory(10);
		int max = inv.registry().get("pulse_cell").maxStack();
		assertEquals(0, inv.add("pulse_cell", max + 5));
		assertEquals(max + 5, inv.count("pulse_cell"));
		assertEquals(2, inv.usedSlots());
	}

	@Test
	void reportsOverflowWhenFull() {
		Inventory inv = inventory(1);
		int max = inv.registry().get("bandage").maxStack();
		assertEquals(3, inv.add("bandage", max + 3));
	}

	@Test
	void storyItemsAreProtected() {
		Inventory inv = inventory(10);
		inv.add("restoration_core", 1);
		assertTrue(inv.registry().get("restoration_core").storyProtected());
		assertFalse(inv.remove("restoration_core", 1, false));
		assertTrue(inv.remove("restoration_core", 1, true));
		assertFalse(inv.has("restoration_core", 1));
	}

	@Test
	void sortAndSearch() {
		Inventory inv = inventory(10);
		inv.add("ration", 1);
		inv.add("pulse_carbine", 1);
		inv.add("bandage", 2);
		inv.sort(Inventory.SortMode.CATEGORY);
		assertEquals("pulse_carbine", inv.slot(0).item);
		assertEquals(1, inv.search("붕대", null, true).size());
	}
}
