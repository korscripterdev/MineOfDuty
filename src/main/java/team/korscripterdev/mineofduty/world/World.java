package team.korscripterdev.mineofduty.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.engine.atmosphere.Environment;
import team.korscripterdev.mineofduty.engine.atmosphere.SkyModel;
import team.korscripterdev.mineofduty.engine.collision.BoxCollider;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.material.MaterialLibrary;
import team.korscripterdev.mineofduty.engine.physics.PhysicsWorld;
import team.korscripterdev.mineofduty.engine.scene.PointLight;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.world.generation.CityGenerator;
import team.korscripterdev.mineofduty.world.generation.StaticFootprints;
import team.korscripterdev.mineofduty.world.generation.Terrain;
import team.korscripterdev.mineofduty.world.generation.VegetationScatter;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.region.WorldLayout;
import team.korscripterdev.mineofduty.world.streaming.WorldStreamer;
import team.korscripterdev.mineofduty.world.structure.ContentSink;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;
import team.korscripterdev.mineofduty.world.structure.PropLibrary;
import team.korscripterdev.mineofduty.world.structure.StructureBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The game world: layout, terrain, static structures, streamed chunks, collision, loose-prop physics,
 * points of interest, and the global state of the planet (time of day, weather, infection, restoration).
 */
public final class World {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/World");
	public static final long DEFAULT_SEED = 0x5EED_2026L;

	public final long seed;
	public final WorldLayout layout = new WorldLayout();
	public final Terrain terrain;
	public final Scene scene = new Scene();
	public final CollisionWorld collision;
	public final PhysicsWorld physics;
	public final MaterialLibrary materials;
	public final PropLibrary props;
	public final WeatherSystem weather;
	public final Environment environment = new Environment();
	private final Map<String, PointOfInterest> pois = new HashMap<>();
	private final List<RenderObject> infectionGrowths = new ArrayList<>();
	private ContentSink staticContent;
	private ContentSink cityContent;
	private CompletableFuture<ContentSink> cityFuture;
	private WorldStreamer streamer;
	private boolean ready;

	/** Hours 0..24. */
	private float timeOfDay = 18.2f;
	private double totalHours;
	/** Real seconds per in-game hour (a full day is ~36 minutes). */
	public float secondsPerHour = 90f;
	/** 1 = infected planet, 0 = restored. */
	private float infection = 1f;
	private float restorationRadius = -1f;
	private RenderObject orb;
	private PointLight orbLight;
	private final List<PointLight> lampLights = new ArrayList<>();

	public World(long seed, MaterialLibrary materials, PropLibrary props) {
		this.seed = seed;
		this.materials = materials;
		this.props = props;
		this.terrain = new Terrain(layout, seed);
		this.collision = new CollisionWorld(terrain::height);
		this.physics = new PhysicsWorld(collision);
		this.weather = new WeatherSystem(seed);
		scene.addWater(new Scene.WaterBody(-WorldLayout.HALF_SIZE, -WorldLayout.HALF_SIZE, WorldLayout.HALF_SIZE, WorldLayout.HALF_SIZE, Terrain.WATER_LEVEL, 0.3f, 0.6f, 0.35f, 1f));
	}

	// ---------------------------------------------------------------- loading (staged for the loader)

	/** Builds landmark structures (needs the render thread: landmark meshes are created directly). */
	public void buildStructures() {
		staticContent = new ContentSink(materials, props);
		StructureBuilder sb = new StructureBuilder(terrain, staticContent, seed);
		sb.buildAll();
		List<float[]> reserved = sb.reserved;
		cityFuture = CompletableFuture.supplyAsync(() -> {
			ContentSink city = new ContentSink(materials, props);
			new CityGenerator(terrain, seed).generate(city, reserved);
			return city;
		});
		staticContent.uploadPending();
		register(staticContent);
	}

	public boolean cityGenerated() {
		return cityFuture != null && cityFuture.isDone();
	}

	/** Uploads the city and starts streaming. Render thread. */
	public void finishCity(float viewDistance, float vegetationDensity) {
		ContentSink city = cityFuture.join();
		cityContent = city;
		city.uploadPending();
		register(city);
		List<BoxCollider> all = new ArrayList<>(staticContent.colliders);
		all.addAll(city.colliders);
		StaticFootprints fp = new StaticFootprints(all, List.of());
		streamer = new WorldStreamer(terrain, new VegetationScatter(terrain, fp, seed), scene, collision, materials, props);
		streamer.setViewDistance(viewDistance, vegetationDensity);
		ready = true;
		LOG.info("World ready: {} static objects, {} colliders, {} points of interest", scene.objectCount(), collision.boxCount(), pois.size());
	}

	private void register(ContentSink c) {
		for (RenderObject o : c.objects) {
			scene.add(o);
			if ("infection_growth".equals(o.owner)) infectionGrowths.add(o);
		}
		for (RenderObject o : c.alwaysVisible) {
			scene.addAlwaysVisible(o);
			if ("infection_growth".equals(o.owner)) infectionGrowths.add(o);
			if ("earth_orb".equals(o.owner)) orb = o;
		}
		for (BoxCollider b : c.colliders) collision.add(b);
		for (PointLight l : c.lights) {
			scene.addLight(l);
			if ("street".equals(l.tag)) lampLights.add(l);
			if ("orb".equals(l.tag)) orbLight = l;
		}
		for (PointOfInterest p : c.pois) pois.put(p.id, p);
	}

	public boolean isReady() {
		return ready;
	}

	public WorldStreamer streamer() {
		return streamer;
	}

	// ---------------------------------------------------------------- points of interest

	public PointOfInterest poi(String id) {
		return pois.get(id);
	}

	public List<PointOfInterest> pois(PointOfInterest.Type type) {
		List<PointOfInterest> out = new ArrayList<>();
		for (PointOfInterest p : pois.values()) if (p.type == type) out.add(p);
		out.sort((a, b) -> a.id.compareTo(b.id));
		return out;
	}

	public Map<String, PointOfInterest> allPois() {
		return pois;
	}

	// ---------------------------------------------------------------- time, weather, infection

	public float timeOfDay() {
		return timeOfDay;
	}

	public void setTimeOfDay(float hours) {
		timeOfDay = ((hours % 24f) + 24f) % 24f;
	}

	public double totalHours() {
		return totalHours;
	}

	public void setTotalHours(double h) {
		totalHours = h;
	}

	public int day() {
		return (int) (totalHours / 24.0) + 1;
	}

	public float infection() {
		return infection;
	}

	public void setInfection(float v) {
		infection = MathUtil.saturate(v);
	}

	public float restorationRadius() {
		return restorationRadius;
	}

	public void setRestorationRadius(float r) {
		restorationRadius = r;
	}

	public float coldnessAt(float x, float z) {
		Region r = layout.regionAt(x, z);
		return r.coldness() * r.influence(x, z) + (layout.region("halden_ridge").influence(x, z) > 0.4f ? 0.7f : 0f);
	}

	/** Advances world time and weather. {@code timeScale} 0 pauses the clock (menus). */
	public void tick(float dt, float timeScale, Vec3 focus) {
		float hours = dt * timeScale / secondsPerHour;
		timeOfDay += hours;
		totalHours += hours;
		if (timeOfDay >= 24f) timeOfDay -= 24f;
		weather.update(dt, Math.min(1f, coldnessAt(focus.x, focus.z)));
		updateEnvironment();
		physics.step(Math.min(dt, 1f / 30f));
		// infection growths fade with the restoration
		for (RenderObject o : infectionGrowths) {
			boolean inWave = restorationRadius >= 0 && o.position.horizontalDistance(layout.towerTop[0], layout.towerTop[2]) < restorationRadius;
			o.visible = infection > 0.02f && !inWave;
		}
		if (orb != null) {
			orb.material = materials.id(infection > 0.5f ? "orb_infected" : "orb_restored");
			float pulse = 1f + 0.25f * (float) Math.sin(totalHours * 40.0);
			orb.emissive = pulse;
			orb.rotation.set(team.korscripterdev.mineofduty.math.Quat.fromAxisAngle(0, 1, 0, (float) (totalHours * 3.0)));
			orb.updateTransform();
		}
		if (orbLight != null) {
			orbLight.r = MathUtil.lerp(0.33f, 0.69f, infection);
			orbLight.g = MathUtil.lerp(0.73f, 0.3f, infection);
			orbLight.b = 1f;
		}
		// street lamps that still work switch on at dusk
		boolean night = environment.night > 0.4f;
		for (PointLight l : lampLights) l.enabled = night;
	}

	public void updateEnvironment() {
		float rain = weather.rain(), snow = weather.snowfall();
		SkyModel.evaluate(timeOfDay, weather.clouds(), Math.max(rain, snow * 0.5f), weather.fog(), infection, environment);
		environment.wetness = weather.wetness();
		environment.rain = rain;
		environment.snow = Math.max(snow, weather.snowCover() * 0.8f);
		environment.puddles = weather.puddles();
		environment.lightning = weather.lightning();
		environment.wind.set(weather.windX(), 0, weather.windZ());
		environment.gust = weather.gust();
		environment.restorationRadius = restorationRadius;
		environment.towerTop.set(layout.towerTop[0], layout.towerTop[1], layout.towerTop[2]);
		environment.orbCorruption = infection;
	}

	/** Streams chunks around the focus point. */
	public void stream(Vec3 focus, int budget) {
		if (streamer != null) streamer.update(focus.x, focus.z, budget);
	}

	public void dispose() {
		if (streamer != null) streamer.shutdown();
		if (staticContent != null) for (Mesh m : staticContent.ownedMeshes) m.dispose();
		if (cityContent != null) for (Mesh m : cityContent.ownedMeshes) m.dispose();
		scene.clear();
		collision.clear();
		physics.clear();
	}
}
