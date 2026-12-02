package team.korscripterdev.mineofduty.story;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Named story switches and counters (e.g. "met_meadowlight", "cures"). */
public final class StoryFlags {
	private final Map<String, Integer> values = new HashMap<>();
	private BiConsumer<String, Boolean> listener;

	public void setListener(BiConsumer<String, Boolean> l) {
		listener = l;
	}

	public boolean is(String flag) {
		return values.getOrDefault(flag, 0) != 0;
	}

	public void set(String flag, boolean v) {
		boolean old = is(flag);
		values.put(flag, v ? Math.max(1, values.getOrDefault(flag, 0)) : 0);
		if (old != v && listener != null) listener.accept(flag, v);
	}

	public int count(String counter) {
		return values.getOrDefault(counter, 0);
	}

	public void increment(String counter, int by) {
		values.merge(counter, by, Integer::sum);
	}

	public Map<String, Integer> raw() {
		return values;
	}

	public void load(Map<String, Integer> m) {
		values.clear();
		if (m != null) values.putAll(m);
	}
}
