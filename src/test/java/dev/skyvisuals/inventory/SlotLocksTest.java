package dev.skyvisuals.inventory;

import net.minecraft.world.inventory.ContainerInput;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class SlotLocksTest {
	@Test
	void lockedSlotsRefuseEveryClickButClone() {
		Set<Integer> locked = Set.of(0, 20);
		for (ContainerInput in : ContainerInput.values()) {
			assertEquals(in != ContainerInput.CLONE, SlotLocks.blocks(locked, 20, in, 0), in.name());
		}
		assertFalse(SlotLocks.blocks(locked, 21, ContainerInput.PICKUP, 0));
		assertFalse(SlotLocks.blocks(locked, -1, ContainerInput.THROW, 0), "outside the inventory");
		assertTrue(SlotLocks.blocks(locked, 21, ContainerInput.SWAP, 0), "number key 1 would swap the locked hotbar slot");
		assertFalse(SlotLocks.blocks(locked, 21, ContainerInput.SWAP, 3));
		assertFalse(SlotLocks.blocks(locked, 21, ContainerInput.SWAP, 40), "offhand");
	}

	@Test
	void bindingPairsInventoryWithHotbar() {
		Map<Integer, Integer> b = new TreeMap<>();
		SlotLocks.bind(b, 1, 9);
		assertEquals(Map.of(9, 1), b);
		assertEquals(1, SlotLocks.partner(b, 9));
		assertEquals(9, SlotLocks.partner(b, 1));
		assertNull(SlotLocks.partner(b, 2));
		SlotLocks.bind(b, 20, 1);
		assertEquals(Map.of(20, 1), b, "a hotbar slot keeps one binding");
		SlotLocks.bind(b, 20, 4);
		assertEquals(Map.of(20, 4), b, "so does an inventory slot");
		SlotLocks.bind(b, 4, 20);
		assertTrue(b.isEmpty(), "binding the same pair again unbinds");
		SlotLocks.bind(b, 2, 3);
		SlotLocks.bind(b, 10, 11);
		SlotLocks.bind(b, 36, 1);
		assertTrue(b.isEmpty(), "hotbar-hotbar, inventory-inventory and out of range are ignored");
	}

	@Test
	void cleanDropsBadEntries() {
		Set<Integer> locked = new TreeSet<>(Set.of(-1, 0, 35, 36));
		Map<Integer, Integer> b = new TreeMap<>(Map.of(9, 1, 10, 1, 3, 4, 40, 2, 11, 9));
		SlotLocks.clean(locked, b);
		assertEquals(Set.of(0, 35), locked);
		assertEquals(Map.of(9, 1), b);
	}
}
