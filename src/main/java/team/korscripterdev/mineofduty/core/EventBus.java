package team.korscripterdev.mineofduty.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Typed publish/subscribe for gameplay events (an NPC was cured, an area was entered, a record was read).
 * Events posted while dispatching are queued and delivered afterwards, so handlers can post freely.
 */
public final class EventBus {
	private final Map<Class<?>, List<Consumer<Object>>> handlers = new HashMap<>();
	private final ArrayDeque<Object> queue = new ArrayDeque<>();
	private boolean dispatching;
	private final List<Object> history = new ArrayList<>();
	private boolean recordHistory;

	@SuppressWarnings("unchecked")
	public <T> void subscribe(Class<T> type, Consumer<T> handler) {
		handlers.computeIfAbsent(type, k -> new ArrayList<>()).add(o -> handler.accept((T) o));
	}

	public void post(Object event) {
		queue.add(event);
		if (dispatching) return;
		dispatching = true;
		try {
			while (!queue.isEmpty()) {
				Object e = queue.poll();
				if (recordHistory) history.add(e);
				List<Consumer<Object>> hs = handlers.get(e.getClass());
				if (hs == null) continue;
				for (Consumer<Object> h : new ArrayList<>(hs)) h.accept(e);
			}
		} finally {
			dispatching = false;
		}
	}

	/** Keeps every event for inspection (tests, the developer console). */
	public void setRecordHistory(boolean r) {
		recordHistory = r;
	}

	public List<Object> history() {
		return history;
	}

	public void clear() {
		handlers.clear();
		queue.clear();
		history.clear();
	}
}
