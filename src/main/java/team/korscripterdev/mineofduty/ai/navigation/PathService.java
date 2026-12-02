package team.korscripterdev.mineofduty.ai.navigation;

import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Queues path requests and solves them under a per-frame time budget so many agents can re-path without
 * frame spikes. Recent results are cached by (start cell, goal cell, level).
 */
public final class PathService {
	private record Request(Vec3 from, Vec3 to, int level, Consumer<List<Vec3>> callback) {
	}

	private final PathFinder finder;
	private final ArrayDeque<Request> queue = new ArrayDeque<>();
	private final Map<String, List<Vec3>> cache = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, List<Vec3>> e) {
			return size() > 256;
		}
	};
	private int solvedLastFrame;
	private long totalSolved;
	private int cacheHits;

	public PathService(PathFinder finder) {
		this.finder = finder;
	}

	public void request(Vec3 from, Vec3 to, int level, Consumer<List<Vec3>> callback) {
		String k = NavGrid.cell(from.x) / 2 + "," + NavGrid.cell(from.z) / 2 + ">" + NavGrid.cell(to.x) + "," + NavGrid.cell(to.z) + "@" + level;
		List<Vec3> cached = cache.get(k);
		if (cached != null) {
			cacheHits++;
			callback.accept(cached);
			return;
		}
		queue.add(new Request(from.copy(), to.copy(), level, path -> {
			cache.put(k, path);
			callback.accept(path);
		}));
	}

	public void update(long budgetNanos) {
		long start = System.nanoTime();
		solvedLastFrame = 0;
		while (!queue.isEmpty() && System.nanoTime() - start < budgetNanos) {
			Request r = queue.poll();
			PathFinder.Result res = finder.find(r.from(), r.to(), r.level());
			r.callback().accept(res.points());
			solvedLastFrame++;
			totalSolved++;
		}
	}

	public int pending() {
		return queue.size();
	}

	public int solvedLastFrame() {
		return solvedLastFrame;
	}

	public long totalSolved() {
		return totalSolved;
	}

	public int cacheHits() {
		return cacheHits;
	}

	public void clear() {
		queue.clear();
		cache.clear();
	}
}
