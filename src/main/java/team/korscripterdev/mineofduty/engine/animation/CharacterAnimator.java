package team.korscripterdev.mineofduty.engine.animation;

import team.korscripterdev.mineofduty.engine.animation.CharacterRig.Bone;
import team.korscripterdev.mineofduty.math.MathUtil;

/**
 * Procedural animation with blending. Locomotion blends idle, walk and run cycles by speed; layers for
 * crouching, aiming, attacking, interacting, being downed and the infected shamble are blended on top
 * with weights that ease in and out, so transitions stay smooth without authored clips.
 */
public final class CharacterAnimator {
	/** Inputs set by the owner each frame. */
	public float speed;
	public boolean crouch;
	public boolean aiming;
	public boolean infectedGait;
	public boolean downed;
	public boolean kneeling;
	public boolean sitting;
	/** Head look direction relative to the body (yaw positive = left, pitch positive = up). Forward is -Z;
	 * positive pitch swings hanging limbs forward and tilts upright bones backward. */
	public float headYaw, headPitch;
	/** One-shot triggers. */
	private float attackT = -1f, interactT = -1f, hitT = -1f, waveT = -1f;

	private float phase;
	private float time;
	private float wWalk, wRun, wCrouch, wAim, wDown, wKneel, wInfected, wSit;
	private final float seed;

	public CharacterAnimator(float seed) {
		this.seed = seed;
		this.time = seed * 10f;
	}

	public void triggerAttack() {
		attackT = 0f;
	}

	public void triggerInteract() {
		interactT = 0f;
	}

	public void triggerHit() {
		hitT = 0f;
	}

	public void triggerWave() {
		waveT = 0f;
	}

	public boolean attacking() {
		return attackT >= 0f;
	}

	public void update(float dt, CharacterRig rig) {
		time += dt;
		float k = MathUtil.damp(8f, dt);
		wWalk += (MathUtil.smoothstep(0.2f, 1.4f, speed) * (1f - MathUtil.smoothstep(3.2f, 5f, speed)) - wWalk) * k;
		wRun += (MathUtil.smoothstep(3.2f, 5f, speed) - wRun) * k;
		wCrouch += ((crouch ? 1f : 0f) - wCrouch) * k;
		wAim += ((aiming ? 1f : 0f) - wAim) * MathUtil.damp(12f, dt);
		wDown += ((downed ? 1f : 0f) - wDown) * MathUtil.damp(5f, dt);
		wKneel += ((kneeling ? 1f : 0f) - wKneel) * MathUtil.damp(6f, dt);
		wInfected += ((infectedGait ? 1f : 0f) - wInfected) * k;
		wSit += ((sitting ? 1f : 0f) - wSit) * MathUtil.damp(4f, dt);
		float cadence = infectedGait ? 1.3f : 1.9f;
		phase += dt * (cadence + speed * (infectedGait ? 0.35f : 0.55f));
		if (attackT >= 0) attackT += dt;
		if (attackT > 0.7f) attackT = -1f;
		if (interactT >= 0) interactT += dt;
		if (interactT > 0.9f) interactT = -1f;
		if (hitT >= 0) hitT += dt;
		if (hitT > 0.35f) hitT = -1f;
		if (waveT >= 0) waveT += dt;
		if (waveT > 1.6f) waveT = -1f;

		rig.resetPose();
		float s = (float) Math.sin(phase * MathUtil.TAU), c = (float) Math.cos(phase * MathUtil.TAU);
		float gait = wWalk * 0.55f + wRun * 0.95f;
		// idle breathing
		float breath = (float) Math.sin(time * 1.6f) * 0.015f * (1f - gait);
		set(rig, Bone.CHEST, breath * 2f, 0, 0);
		// legs
		float legSwing = s * gait * (0.6f + wRun * 0.2f);
		set(rig, Bone.UPPER_LEG_L, legSwing, 0, 0);
		set(rig, Bone.UPPER_LEG_R, -legSwing, 0, 0);
		set(rig, Bone.LOWER_LEG_L, -Math.max(0f, -c) * gait * 1.1f - 0.05f, 0, 0);
		set(rig, Bone.LOWER_LEG_R, -Math.max(0f, c) * gait * 1.1f - 0.05f, 0, 0);
		// arms counter-swing
		float armSwing = -s * gait * (0.45f + wRun * 0.35f);
		set(rig, Bone.UPPER_ARM_L, armSwing, 0, -0.08f);
		set(rig, Bone.UPPER_ARM_R, -armSwing, 0, 0.08f);
		set(rig, Bone.LOWER_ARM_L, 0.2f + wRun * 0.9f, 0, 0);
		set(rig, Bone.LOWER_ARM_R, 0.2f + wRun * 0.9f, 0, 0);
		// body bob and lean
		rig.ty[Bone.PELVIS.ordinal()] = Math.abs(c) * gait * 0.05f - gait * 0.02f;
		add(rig, Bone.SPINE, -wRun * 0.18f, 0, 0);
		add(rig, Bone.PELVIS, 0, s * gait * 0.08f, 0);

		// crouch layer
		if (wCrouch > 0.001f) {
			rig.ty[Bone.PELVIS.ordinal()] -= 0.38f * wCrouch;
			add(rig, Bone.UPPER_LEG_L, 0.9f * wCrouch, 0, 0);
			add(rig, Bone.UPPER_LEG_R, 0.9f * wCrouch, 0, 0);
			add(rig, Bone.LOWER_LEG_L, -1.5f * wCrouch, 0, 0);
			add(rig, Bone.LOWER_LEG_R, -1.5f * wCrouch, 0, 0);
			add(rig, Bone.SPINE, -0.3f * wCrouch, 0, 0);
		}
		// infected shamble: hunched, arms reaching forward, head lolling
		if (wInfected > 0.001f) {
			float w = wInfected;
			add(rig, Bone.SPINE, -0.35f * w, 0, (float) Math.sin(phase * 3.14f) * 0.12f * w);
			add(rig, Bone.UPPER_ARM_L, 1.1f * w, 0, 0.15f * w);
			add(rig, Bone.UPPER_ARM_R, 1.2f * w, 0, -0.15f * w);
			add(rig, Bone.HEAD, (float) Math.sin(time * 0.9f + seed) * 0.25f * w, 0, (float) Math.sin(time * 0.6f) * 0.3f * w);
		}
		// aiming: both arms forward holding the weapon
		if (wAim > 0.001f) {
			blendTo(rig, Bone.UPPER_ARM_R, 1.45f, 0.2f, 0.25f, wAim);
			blendTo(rig, Bone.LOWER_ARM_R, 0.1f, 0, 0, wAim);
			blendTo(rig, Bone.UPPER_ARM_L, 1.3f, -0.5f, -0.3f, wAim);
			blendTo(rig, Bone.LOWER_ARM_L, 0.5f, 0, 0, wAim);
		}
		// one-shots
		if (attackT >= 0) {
			float t = attackT / 0.7f;
			float swing = (float) Math.sin(Math.min(1f, t) * Math.PI);
			add(rig, Bone.UPPER_ARM_R, 1.6f * swing, 0, 0.3f * swing);
			add(rig, Bone.UPPER_ARM_L, 1.4f * swing, 0, -0.3f * swing);
			add(rig, Bone.SPINE, -0.3f * swing, 0, 0);
		}
		if (interactT >= 0) {
			float t = (float) Math.sin(Math.min(1f, interactT / 0.9f) * Math.PI);
			add(rig, Bone.UPPER_ARM_R, 1.2f * t, 0, 0);
			add(rig, Bone.SPINE, -0.35f * t, 0, 0);
		}
		if (hitT >= 0) {
			float t = (float) Math.sin(hitT / 0.35f * Math.PI);
			add(rig, Bone.SPINE, 0.35f * t, 0, 0);
			add(rig, Bone.HEAD, 0.4f * t, 0, 0);
		}
		if (waveT >= 0) {
			float t = Math.min(1f, waveT * 3f) * Math.min(1f, (1.6f - waveT) * 3f);
			blendTo(rig, Bone.UPPER_ARM_R, 2.6f, 0, 0.3f + (float) Math.sin(waveT * 12f) * 0.3f, t);
			blendTo(rig, Bone.LOWER_ARM_R, 0.6f, 0, 0, t);
		}
		// kneeling (curing someone, searching the ground)
		if (wKneel > 0.001f) {
			rig.ty[Bone.PELVIS.ordinal()] -= 0.45f * wKneel;
			blendTo(rig, Bone.UPPER_LEG_L, 1.4f, 0, 0, wKneel);
			blendTo(rig, Bone.LOWER_LEG_L, -1.4f, 0, 0, wKneel);
			blendTo(rig, Bone.UPPER_LEG_R, 0.2f, 0, 0, wKneel);
			blendTo(rig, Bone.LOWER_LEG_R, -1.9f, 0, 0, wKneel);
			add(rig, Bone.SPINE, -0.35f * wKneel, 0, 0);
			blendTo(rig, Bone.UPPER_ARM_R, 0.9f, 0, 0, wKneel);
		}
		// sitting by the campfire
		if (wSit > 0.001f) {
			rig.ty[Bone.PELVIS.ordinal()] -= 0.5f * wSit;
			blendTo(rig, Bone.UPPER_LEG_L, 1.5f, 0, -0.1f, wSit);
			blendTo(rig, Bone.UPPER_LEG_R, 1.5f, 0, 0.1f, wSit);
			blendTo(rig, Bone.LOWER_LEG_L, -1.5f, 0, 0, wSit);
			blendTo(rig, Bone.LOWER_LEG_R, -1.5f, 0, 0, wSit);
			blendTo(rig, Bone.UPPER_ARM_L, 0.6f, 0, 0, wSit);
			blendTo(rig, Bone.UPPER_ARM_R, 0.6f, 0, 0, wSit);
		}
		// downed: lying on the back, limbs slack
		if (wDown > 0.001f) {
			float w = wDown;
			rig.ty[Bone.PELVIS.ordinal()] = MathUtil.lerp(rig.ty[Bone.PELVIS.ordinal()], -0.78f, w);
			blendTo(rig, Bone.PELVIS, 1.45f, 0, 0, w);
			blendTo(rig, Bone.UPPER_LEG_L, 0.1f, 0, -0.2f, w);
			blendTo(rig, Bone.UPPER_LEG_R, 0.15f, 0, 0.25f, w);
			blendTo(rig, Bone.LOWER_LEG_L, -0.2f, 0, 0, w);
			blendTo(rig, Bone.LOWER_LEG_R, -0.1f, 0, 0, w);
			blendTo(rig, Bone.UPPER_ARM_L, 0.2f, 0, -0.9f, w);
			blendTo(rig, Bone.UPPER_ARM_R, 0.1f, 0, 1.0f, w);
			blendTo(rig, Bone.HEAD, 0.3f, 0.5f, 0, w);
			add(rig, Bone.CHEST, (float) Math.sin(time * 2.4f) * 0.03f * w, 0, 0);
		}
		// look-at on top of everything (limited)
		float lookW = 1f - wDown;
		add(rig, Bone.NECK, MathUtil.clamp(headPitch, -0.6f, 0.5f) * 0.4f * lookW, MathUtil.clamp(headYaw, -1.1f, 1.1f) * 0.4f * lookW, 0);
		add(rig, Bone.HEAD, MathUtil.clamp(headPitch, -0.6f, 0.5f) * 0.6f * lookW, MathUtil.clamp(headYaw, -1.1f, 1.1f) * 0.6f * lookW, 0);
	}

	private static void set(CharacterRig r, Bone b, float p, float y, float ro) {
		r.pitch[b.ordinal()] = p;
		r.yaw[b.ordinal()] = y;
		r.roll[b.ordinal()] = ro;
	}

	private static void add(CharacterRig r, Bone b, float p, float y, float ro) {
		r.pitch[b.ordinal()] += p;
		r.yaw[b.ordinal()] += y;
		r.roll[b.ordinal()] += ro;
	}

	private static void blendTo(CharacterRig r, Bone b, float p, float y, float ro, float w) {
		int i = b.ordinal();
		r.pitch[i] = MathUtil.lerp(r.pitch[i], p, w);
		r.yaw[i] = MathUtil.lerp(r.yaw[i], y, w);
		r.roll[i] = MathUtil.lerp(r.roll[i], ro, w);
	}
}
