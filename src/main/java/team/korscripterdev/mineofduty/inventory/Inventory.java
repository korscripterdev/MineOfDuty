package team.korscripterdev.mineofduty.inventory;

import team.korscripterdev.mineofduty.item.ItemRegistry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Slot-based inventory with stacking, sorting, searching, favorites, four quick slots and protection for
 * story items (they cannot be dropped, traded or lost, so the campaign can never become unwinnable).
 */
public final class Inventory {
	public static final class Stack {
		public final String item;
		public int count;

		public Stack(String item, int count) {
			this.item = item;
			this.count = count;
		}
	}

	public enum SortMode { CATEGORY, NAME, COUNT }

	private final ItemRegistry registry;
	private final Stack[] slots;
	private final String[] quick = new String[4];
	private final Set<String> favorites = new HashSet<>();

	public Inventory(ItemRegistry registry, int size) {
		this.registry = registry;
		this.slots = new Stack[size];
	}

	public int size() {
		return slots.length;
	}

	public Stack slot(int i) {
		return slots[i];
	}

	public ItemRegistry registry() {
		return registry;
	}

	/** Adds items; returns how many did not fit. */
	public int add(String item, int count) {
		ItemRegistry.ItemDef def = registry.get(item);
		int left = count;
		for (int i = 0; i < slots.length && left > 0; i++) {
			Stack s = slots[i];
			if (s != null && s.item.equals(item) && s.count < def.maxStack()) {
				int n = Math.min(left, def.maxStack() - s.count);
				s.count += n;
				left -= n;
			}
		}
		for (int i = 0; i < slots.length && left > 0; i++) {
			if (slots[i] == null) {
				int n = Math.min(left, def.maxStack());
				slots[i] = new Stack(item, n);
				left -= n;
			}
		}
		return left;
	}

	public int count(String item) {
		int n = 0;
		for (Stack s : slots) if (s != null && s.item.equals(item)) n += s.count;
		return n;
	}

	public boolean has(String item, int count) {
		return count(item) >= count;
	}

	/** Removes items. Story-protected items are only removed when {@code allowProtected} (consumed by the story). */
	public boolean remove(String item, int count, boolean allowProtected) {
		if (count(item) < count) return false;
		if (registry.get(item).storyProtected() && !allowProtected) return false;
		int left = count;
		for (int i = slots.length - 1; i >= 0 && left > 0; i--) {
			Stack s = slots[i];
			if (s == null || !s.item.equals(item)) continue;
			int n = Math.min(left, s.count);
			s.count -= n;
			left -= n;
			if (s.count == 0) slots[i] = null;
		}
		return true;
	}

	/** Moves or swaps two slots (drag and drop); merges stacks of the same item. */
	public void move(int from, int to) {
		if (from == to || from < 0 || to < 0 || from >= slots.length || to >= slots.length) return;
		Stack a = slots[from], b = slots[to];
		if (a != null && b != null && a.item.equals(b.item)) {
			int max = registry.get(a.item).maxStack();
			int n = Math.min(a.count, max - b.count);
			b.count += n;
			a.count -= n;
			if (a.count == 0) slots[from] = null;
			return;
		}
		slots[from] = b;
		slots[to] = a;
	}

	public boolean canDrop(int slot) {
		Stack s = slots[slot];
		return s != null && !registry.get(s.item).storyProtected();
	}

	public Stack drop(int slot) {
		if (!canDrop(slot)) return null;
		Stack s = slots[slot];
		slots[slot] = null;
		return s;
	}

	public void sort(SortMode mode) {
		List<Stack> list = new ArrayList<>();
		for (Stack s : slots) if (s != null) list.add(s);
		Comparator<Stack> c = switch (mode) {
			case NAME -> Comparator.comparing(s -> registry.get(s.item).nameEn());
			case COUNT -> Comparator.comparingInt((Stack s) -> -s.count);
			default -> Comparator.comparing((Stack s) -> registry.get(s.item).category()).thenComparing(s -> s.item);
		};
		list.sort(Comparator.comparing((Stack s) -> !favorites.contains(s.item)).thenComparing(c));
		Arrays.fill(slots, null);
		for (int i = 0; i < list.size(); i++) slots[i] = list.get(i);
	}

	/** Slot indices whose item matches the query (localized name or id, case-insensitive) and category. */
	public List<Integer> search(String query, ItemRegistry.Category category, boolean korean) {
		String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < slots.length; i++) {
			Stack s = slots[i];
			if (s == null) continue;
			ItemRegistry.ItemDef d = registry.get(s.item);
			if (category != null && d.category() != category) continue;
			if (!q.isEmpty() && !d.name(korean).toLowerCase(java.util.Locale.ROOT).contains(q) && !d.id().contains(q)) continue;
			out.add(i);
		}
		return out;
	}

	public void toggleFavorite(String item) {
		if (!favorites.remove(item)) favorites.add(item);
	}

	public boolean isFavorite(String item) {
		return favorites.contains(item);
	}

	public Set<String> favorites() {
		return favorites;
	}

	public void setQuick(int index, String item) {
		if (index >= 0 && index < quick.length) quick[index] = item;
	}

	public String quick(int index) {
		return index >= 0 && index < quick.length ? quick[index] : null;
	}

	public float totalWeight() {
		float w = 0;
		for (Stack s : slots) if (s != null) w += registry.get(s.item).weight() * s.count;
		return w;
	}

	public int usedSlots() {
		int n = 0;
		for (Stack s : slots) if (s != null) n++;
		return n;
	}

	public void clear() {
		Arrays.fill(slots, null);
		Arrays.fill(quick, null);
		favorites.clear();
	}

	public void set(int slot, String item, int count) {
		slots[slot] = item == null ? null : new Stack(item, count);
	}
}
