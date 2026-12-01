package team.korscripterdev.mineofduty.engine.particle;

import org.lwjgl.opengl.GL11;
import team.korscripterdev.mineofduty.engine.gl.GL;
import team.korscripterdev.mineofduty.engine.gl.InstanceBuffer;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.mesh.MeshData;
import team.korscripterdev.mineofduty.engine.shader.ShaderLibrary;
import team.korscripterdev.mineofduty.engine.shader.ShaderProgram;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.math.Vec3;

/**
 * CPU-simulated billboard particles (infection spores, sparks, muzzle smoke, splashes, orb energy,
 * restoration motes). Stored in flat arrays to avoid per-particle allocation; drawn as one instanced batch
 * per blend mode.
 */
public final class ParticleSystem {
	public static final int MAX = 6000;
	private final float[] px = new float[MAX], py = new float[MAX], pz = new float[MAX];
	private final float[] vx = new float[MAX], vy = new float[MAX], vz = new float[MAX];
	private final float[] life = new float[MAX], maxLife = new float[MAX], size = new float[MAX], growth = new float[MAX];
	private final float[] r = new float[MAX], g = new float[MAX], b = new float[MAX], a = new float[MAX];
	private final float[] gravity = new float[MAX], drag = new float[MAX], rot = new float[MAX], spin = new float[MAX], emissive = new float[MAX];
	private final boolean[] additive = new boolean[MAX];
	private int count;
	private int budget = MAX;
	private final Rng rng = new Rng(0x9a71c3L);
	private Mesh quad;
	private InstanceBuffer instances;
	private ShaderLibrary.Handle shader;

	public record Spec(float r, float g, float b, float a, float size, float growth, float life, float gravity, float drag, float emissive, boolean additive) {
	}

	public static final Spec SPORE = new Spec(0.7f, 0.45f, 0.9f, 0.6f, 0.06f, 0.02f, 4f, -0.05f, 0.4f, 0.8f, true);
	public static final Spec SPARK = new Spec(1f, 0.7f, 0.35f, 1f, 0.04f, -0.01f, 0.5f, 9f, 0.5f, 1f, true);
	public static final Spec SMOKE = new Spec(0.55f, 0.55f, 0.55f, 0.35f, 0.25f, 0.8f, 1.6f, -0.3f, 1.2f, 0f, false);
	public static final Spec SPLASH = new Spec(0.7f, 0.75f, 0.8f, 0.5f, 0.05f, 0.05f, 0.4f, 9f, 0.2f, 0f, false);
	public static final Spec ENERGY = new Spec(0.4f, 0.85f, 1f, 0.9f, 0.12f, -0.03f, 1.2f, -0.5f, 0.8f, 1f, true);
	public static final Spec INFECTED_ENERGY = new Spec(0.75f, 0.3f, 1f, 0.9f, 0.14f, -0.03f, 1.4f, -0.4f, 0.6f, 1f, true);
	public static final Spec RESTORE = new Spec(0.45f, 0.95f, 1f, 0.8f, 0.09f, 0.0f, 3f, -0.4f, 0.3f, 1f, true);
	public static final Spec CURE = new Spec(0.5f, 1f, 0.95f, 0.9f, 0.05f, 0.04f, 1.5f, -0.8f, 0.6f, 1f, true);
	public static final Spec DUST = new Spec(0.8f, 0.78f, 0.7f, 0.25f, 0.03f, 0.0f, 6f, -0.02f, 0.2f, 0.2f, false);

	public void init(ShaderLibrary shaders) {
		MeshData m = new MeshData();
		int i0 = m.vertex(-1, -1, 0, 0, 0, 1, 0, 0, -1);
		int i1 = m.vertex(1, -1, 0, 0, 0, 1, 1, 0, -1);
		int i2 = m.vertex(1, 1, 0, 0, 0, 1, 1, 1, -1);
		int i3 = m.vertex(-1, 1, 0, 0, 0, 1, 0, 1, -1);
		m.quad(i0, i1, i2, i3);
		quad = new Mesh("particle-quad", m);
		instances = new InstanceBuffer(2048);
		shader = shaders.get("world/particle.vert", "world/particle.frag");
	}

	public void setBudget(int budget) {
		this.budget = Math.max(100, Math.min(MAX, budget));
	}

	public int count() {
		return count;
	}

	public void clear() {
		count = 0;
	}

	public void emit(Spec s, Vec3 pos, Vec3 vel, float spread, int n) {
		for (int k = 0; k < n && count < budget; k++) {
			int i = count++;
			px[i] = pos.x + (rng.nextFloat() - 0.5f) * spread * 0.2f;
			py[i] = pos.y + (rng.nextFloat() - 0.5f) * spread * 0.2f;
			pz[i] = pos.z + (rng.nextFloat() - 0.5f) * spread * 0.2f;
			vx[i] = vel.x + (rng.nextFloat() - 0.5f) * spread;
			vy[i] = vel.y + (rng.nextFloat() - 0.5f) * spread;
			vz[i] = vel.z + (rng.nextFloat() - 0.5f) * spread;
			maxLife[i] = life[i] = s.life() * (0.7f + rng.nextFloat() * 0.6f);
			size[i] = s.size() * (0.7f + rng.nextFloat() * 0.6f);
			growth[i] = s.growth();
			r[i] = s.r();
			g[i] = s.g();
			b[i] = s.b();
			a[i] = s.a();
			gravity[i] = s.gravity();
			drag[i] = s.drag();
			rot[i] = rng.nextFloat() * 6.28f;
			spin[i] = (rng.nextFloat() - 0.5f) * 2f;
			emissive[i] = s.emissive();
			additive[i] = s.additive();
		}
	}

	public void update(float dt, Vec3 wind) {
		for (int i = 0; i < count; i++) {
			life[i] -= dt;
			if (life[i] <= 0) {
				int last = --count;
				copy(last, i);
				i--;
				continue;
			}
			float d = 1f / (1f + drag[i] * dt);
			vx[i] = (vx[i] + wind.x * drag[i] * dt * 0.3f) * d;
			vy[i] = (vy[i] - gravity[i] * dt) * d;
			vz[i] = (vz[i] + wind.z * drag[i] * dt * 0.3f) * d;
			px[i] += vx[i] * dt;
			py[i] += vy[i] * dt;
			pz[i] += vz[i] * dt;
			size[i] = Math.max(0.005f, size[i] + growth[i] * dt);
			rot[i] += spin[i] * dt;
		}
	}

	private void copy(int from, int to) {
		px[to] = px[from];
		py[to] = py[from];
		pz[to] = pz[from];
		vx[to] = vx[from];
		vy[to] = vy[from];
		vz[to] = vz[from];
		life[to] = life[from];
		maxLife[to] = maxLife[from];
		size[to] = size[from];
		growth[to] = growth[from];
		r[to] = r[from];
		g[to] = g[from];
		b[to] = b[from];
		a[to] = a[from];
		gravity[to] = gravity[from];
		drag[to] = drag[from];
		rot[to] = rot[from];
		spin[to] = spin[from];
		emissive[to] = emissive[from];
		additive[to] = additive[from];
	}

	/** Draws all particles. Expects the scene depth texture bound to {@code depthUnit}. */
	public int render(int depthUnit) {
		if (count == 0) return 0;
		ShaderProgram p = shader.get();
		p.use();
		p.set("u_SceneDepth", depthUnit);
		GL.depthTest(true);
		GL.depthMask(false);
		GL.cull(false);
		GL.blend(true);
		int drawn = 0;
		for (int pass = 0; pass < 2; pass++) {
			boolean add = pass == 1;
			instances.clear();
			float[] m = new float[16];
			for (int i = 0; i < count; i++) {
				if (additive[i] != add) continue;
				float t = life[i] / maxLife[i];
				float fade = Math.min(1f, t * 3f) * Math.min(1f, (1f - t) * 8f + 0.2f);
				// row0 = position+size, row1 = color, row2 = rotation/emissive/soft
				m[0] = px[i];
				m[4] = py[i];
				m[8] = pz[i];
				m[12] = size[i];
				m[1] = r[i];
				m[5] = g[i];
				m[9] = b[i];
				m[13] = a[i] * fade;
				m[2] = rot[i];
				m[6] = emissive[i];
				m[10] = 0.3f;
				m[14] = 0;
				instances.add(m, 0, 0, 0, 0);
			}
			if (instances.count() == 0) continue;
			instances.upload();
			if (add) GL.blendAdditive();
			else GL.blendAlpha();
			quad.bindInstanced(instances, 0);
			quad.drawInstanced(instances.count());
			drawn += instances.count();
		}
		Mesh.unbind();
		GL.blend(false);
		GL.depthMask(true);
		GL.cull(true);
		return drawn;
	}

	public void dispose() {
		if (quad != null) quad.dispose();
		if (instances != null) instances.dispose();
	}
}
