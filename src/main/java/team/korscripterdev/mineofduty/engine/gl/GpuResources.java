package team.korscripterdev.mineofduty.engine.gl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Tracks every live GPU object so the debug screen can show counts and estimated memory, and so all of
 * them can be released deterministically at shutdown.
 */
public final class GpuResources {
	public interface Resource {
		void dispose();

		long gpuBytes();

		String kind();
	}

	private static final Set<Resource> LIVE = Collections.newSetFromMap(new IdentityHashMap<>());

	private GpuResources() {
	}

	public static synchronized void register(Resource r) {
		LIVE.add(r);
	}

	public static synchronized void unregister(Resource r) {
		LIVE.remove(r);
	}

	public static synchronized long estimatedBytes() {
		long total = 0;
		for (Resource r : LIVE) total += r.gpuBytes();
		return total;
	}

	public static synchronized int count(String kind) {
		int n = 0;
		for (Resource r : LIVE) if (r.kind().equals(kind)) n++;
		return n;
	}

	public static synchronized int count() {
		return LIVE.size();
	}

	public static void disposeAll() {
		List<Resource> copy;
		synchronized (GpuResources.class) {
			copy = new ArrayList<>(LIVE);
		}
		for (Resource r : copy) r.dispose();
	}
}
