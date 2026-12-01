package team.korscripterdev.mineofduty.world.streaming;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.material.MaterialLibrary;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.world.generation.Terrain;
import team.korscripterdev.mineofduty.world.generation.TerrainMesher;
import team.korscripterdev.mineofduty.world.generation.VegetationScatter;
import team.korscripterdev.mineofduty.world.structure.ContentSink;
import team.korscripterdev.mineofduty.world.structure.PropLibrary;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Streams the world around the camera in 64 m chunks: terrain meshes at three levels of detail,
 * large vegetation within the view distance and grass detail close to the player. Generation runs on
 * worker threads; GPU uploads and scene/collision insertion happen on the render thread under a
 * per-frame budget so streaming never causes long frames.
 */
public final class WorldStreamer {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/Streaming");
	private static final float DETAIL_IN = 150f, DETAIL_OUT = 200f;

	private static final class Chunk {
		final int cx, cz;
		int lod = -1;
		int requestedLod = -1;
		Mesh terrainMesh;
		RenderObject terrainObj;
		ContentSink large;
		ContentSink detail;
		boolean largeRequested, detailRequested;

		Chunk(int cx, int cz) {
			this.cx = cx;
			this.cz = cz;
		}
	}

	private sealed interface Result permits TerrainResult, ContentResult {
	}

	private record TerrainResult(long key, int lod, MeshData data) implements Result {
	}

	private record ContentResult(long key, boolean detail, ContentSink sink) implements Result {
	}

	private final Terrain terrain;
	private final VegetationScatter vegetation;
	private final Scene scene;
	private final CollisionWorld collision;
	private final MaterialLibrary materials;
	private final PropLibrary props;
	private final Map<Long, Chunk> chunks = new HashMap<>();
	private final ConcurrentLinkedQueue<Result> done = new ConcurrentLinkedQueue<>();
	private final AtomicInteger inFlight = new AtomicInteger();
	private final ExecutorService workers;
	private float viewDistance = 700f;
	private float vegetationDensity = 1f;
	private int terrainMaterial;
	private long generatedChunks;

	public WorldStreamer(Terrain terrain, VegetationScatter vegetation, Scene scene, CollisionWorld collision, MaterialLibrary materials, PropLibrary props) {
		this.terrain = terrain;
		this.vegetation = vegetation;
		this.scene = scene;
		this.collision = collision;
		this.materials = materials;
		this.props = props;
		this.terrainMaterial = materials.id("terrain_grass");
		int threads = Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() - 2));
		workers = Executors.newFixedThreadPool(threads, r -> {
			Thread t = new Thread(r, "MineOfDuty-WorldGen");
			t.setDaemon(true);
			t.setPriority(Thread.NORM_PRIORITY - 1);
			return t;
		});
	}

	public void setViewDistance(float d, float vegetationDensity) {
		this.viewDistance = d;
		this.vegetationDensity = vegetationDensity;
	}

	private static long key(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	private static int lodFor(float dist) {
		return dist < 180f ? 0 : (dist < 420f ? 1 : 2);
	}

	/**
	 * Schedules work around (x, z) and applies finished results within {@code uploadBudget} chunk
	 * operations. Returns the number of operations applied.
	 */
	public int update(float x, float z, int uploadBudget) {
		int radius = (int) Math.ceil(viewDistance / TerrainMesher.CHUNK);
		int pcx = (int) Math.floor(x / TerrainMesher.CHUNK), pcz = (int) Math.floor(z / TerrainMesher.CHUNK);
		List<long[]> wanted = new ArrayList<>();
		for (int dz = -radius; dz <= radius; dz++) {
			for (int dx = -radius; dx <= radius; dx++) {
				int cx = pcx + dx, cz = pcz + dz;
				float ccx = (cx + 0.5f) * TerrainMesher.CHUNK, ccz = (cz + 0.5f) * TerrainMesher.CHUNK;
				float dist = (float) Math.hypot(ccx - x, ccz - z);
				if (dist > viewDistance + TerrainMesher.CHUNK) continue;
				wanted.add(new long[] {cx, cz, (long) dist});
			}
		}
		wanted.sort((a, b) -> Long.compare(a[2], b[2]));
		for (long[] w : wanted) {
			if (inFlight.get() >= 12) break;
			int cx = (int) w[0], cz = (int) w[1];
			float dist = w[2];
			long k = key(cx, cz);
			Chunk c = chunks.computeIfAbsent(k, kk -> new Chunk(cx, cz));
			int lod = lodFor(dist);
			if (c.requestedLod != lod) {
				c.requestedLod = lod;
				submitTerrain(k, cx, cz, lod);
			}
			if (!c.largeRequested) {
				c.largeRequested = true;
				submitContent(k, cx, cz, false);
			}
			if (dist < DETAIL_IN && !c.detailRequested) {
				c.detailRequested = true;
				submitContent(k, cx, cz, true);
			}
		}
		int applied = 0;
		while (applied < uploadBudget) {
			Result r = done.poll();
			if (r == null) break;
			apply(r);
			applied++;
		}
		// unload far chunks and far detail
		Iterator<Map.Entry<Long, Chunk>> it = chunks.entrySet().iterator();
		while (it.hasNext()) {
			Chunk c = it.next().getValue();
			float ccx = (c.cx + 0.5f) * TerrainMesher.CHUNK, ccz = (c.cz + 0.5f) * TerrainMesher.CHUNK;
			float dist = (float) Math.hypot(ccx - x, ccz - z);
			if (dist > viewDistance + TerrainMesher.CHUNK * 2.5f) {
				unloadChunk(c);
				it.remove();
			} else if (dist > DETAIL_OUT && c.detail != null) {
				removeContent(c.detail);
				c.detail = null;
				c.detailRequested = false;
			}
		}
		return applied;
	}

	private void submitTerrain(long k, int cx, int cz, int lod) {
		inFlight.incrementAndGet();
		workers.execute(() -> {
			try {
				done.add(new TerrainResult(k, lod, TerrainMesher.build(terrain, cx, cz, lod)));
			} catch (RuntimeException e) {
				LOG.error("Terrain generation failed for chunk {},{}", cx, cz, e);
			} finally {
				inFlight.decrementAndGet();
			}
		});
	}

	private void submitContent(long k, int cx, int cz, boolean detail) {
		inFlight.incrementAndGet();
		workers.execute(() -> {
			try {
				ContentSink sink = new ContentSink(materials, props);
				if (detail) vegetation.scatterDetail(sink, cx, cz, vegetationDensity);
				else vegetation.scatterLarge(sink, cx, cz, vegetationDensity);
				done.add(new ContentResult(k, detail, sink));
			} catch (RuntimeException e) {
				LOG.error("Content generation failed for chunk {},{}", cx, cz, e);
			} finally {
				inFlight.decrementAndGet();
			}
		});
	}

	private void apply(Result r) {
		if (r instanceof TerrainResult tr) {
			Chunk c = chunks.get(tr.key());
			if (c == null || c.requestedLod != tr.lod()) return; // stale
			if (c.terrainObj != null) {
				scene.remove(c.terrainObj);
				c.terrainMesh.dispose();
			}
			c.terrainMesh = new Mesh("terrain", tr.data());
			c.terrainObj = new RenderObject(c.terrainMesh, terrainMaterial).pass(RenderObject.Pass.TERRAIN);
			c.terrainObj.castsShadow = c.requestedLod < 2;
			c.terrainObj.updateTransform();
			scene.add(c.terrainObj);
			c.lod = tr.lod();
			generatedChunks++;
		} else if (r instanceof ContentResult cr) {
			Chunk c = chunks.get(cr.key());
			if (c == null) return;
			if (cr.detail() && !c.detailRequested) return;
			cr.sink().uploadPending();
			for (RenderObject o : cr.sink().objects) scene.add(o);
			for (BoxCollider b : cr.sink().colliders) collision.add(b);
			if (cr.detail()) c.detail = cr.sink();
			else c.large = cr.sink();
		}
	}

	private void removeContent(ContentSink s) {
		for (RenderObject o : s.objects) scene.remove(o);
		for (BoxCollider b : s.colliders) collision.remove(b);
		for (Mesh m : s.ownedMeshes) m.dispose();
	}

	private void unloadChunk(Chunk c) {
		if (c.terrainObj != null) {
			scene.remove(c.terrainObj);
			c.terrainMesh.dispose();
		}
		if (c.large != null) removeContent(c.large);
		if (c.detail != null) removeContent(c.detail);
	}

	/** True when every chunk within {@code radius} of (x, z) has terrain loaded (used by loading screens). */
	public boolean isReady(float x, float z, float radius) {
		int r = (int) Math.ceil(radius / TerrainMesher.CHUNK);
		int pcx = (int) Math.floor(x / TerrainMesher.CHUNK), pcz = (int) Math.floor(z / TerrainMesher.CHUNK);
		for (int dz = -r; dz <= r; dz++) {
			for (int dx = -r; dx <= r; dx++) {
				Chunk c = chunks.get(key(pcx + dx, pcz + dz));
				if (c == null || c.lod < 0 || c.large == null) return false;
			}
		}
		return true;
	}

	public int loadedChunks() {
		return chunks.size();
	}

	public int pendingJobs() {
		return inFlight.get() + done.size();
	}

	public long generatedChunks() {
		return generatedChunks;
	}

	/** Unloads everything (world change). */
	public void clear() {
		for (Chunk c : chunks.values()) unloadChunk(c);
		chunks.clear();
		done.clear();
	}

	public void shutdown() {
		workers.shutdownNow();
		clear();
	}
}
