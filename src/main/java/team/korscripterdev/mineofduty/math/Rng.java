package team.korscripterdev.mineofduty.math;

/** Small, fast deterministic PRNG (SplitMix64). Not thread-safe; use one per system. */
public final class Rng {
	private long state;

	public Rng(long seed) {
		this.state = seed;
	}

	public long nextLong() {
		long z = (state += 0x9E3779B97F4A7C15L);
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	public int nextInt(int bound) {
		if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
		return (int) Math.floorMod(nextLong(), (long) bound);
	}

	public int range(int minInclusive, int maxInclusive) {
		return minInclusive + nextInt(maxInclusive - minInclusive + 1);
	}

	public float nextFloat() {
		return (nextLong() >>> 40) / (float) (1L << 24);
	}

	public float range(float min, float max) {
		return min + (max - min) * nextFloat();
	}

	public boolean chance(float p) {
		return nextFloat() < p;
	}

	public <T> T pick(java.util.List<T> list) {
		return list.get(nextInt(list.size()));
	}

	public <T> T pick(T[] arr) {
		return arr[nextInt(arr.length)];
	}

	public long state() {
		return state;
	}

	public void setState(long s) {
		this.state = s;
	}

	/** Stable hash of coordinates, used for per-cell deterministic decisions. */
	public static long hash(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
		h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
		h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
		return h ^ (h >>> 33);
	}
}
