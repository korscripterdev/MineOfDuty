package team.korscripterdev.mineofduty.engine.animation;

import team.korscripterdev.mineofduty.engine.animation.CharacterRig.Bone;
import team.korscripterdev.mineofduty.engine.gl.Mesh;
import team.korscripterdev.mineofduty.engine.material.MaterialLibrary;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.scene.Scene;
import team.korscripterdev.mineofduty.math.Mat4;
import team.korscripterdev.mineofduty.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A rendered humanoid: one dynamic render object per body part, attached to rig bones and tinted per
 * character (skin, hair, clothing). Infection progressively greys the skin and grows glowing nodules.
 */
public final class CharacterModel {
	public record Appearance(int skin, int hair, int shirt, int pants, int shoes, float height, boolean longHair, boolean backpack) {
	}

	private record Attached(RenderObject obj, Bone bone, Mat4 offset, String role) {
	}

	private final Scene scene;
	private final List<Attached> parts = new ArrayList<>();
	public final CharacterRig rig = new CharacterRig();
	private final Appearance appearance;
	private RenderObject weapon;
	private RenderObject growth;
	private float infectedLook = -1f;
	private boolean visible = true;
	private boolean inScene;

	public CharacterModel(Scene scene, MaterialLibrary mats, CharacterParts p, Appearance a) {
		this.scene = scene;
		this.appearance = a;
		rig.scale = a.height() / 1.82f;
		int skinMat = mats.id("skin"), cloth = mats.id("cloth"), hair = mats.id("hair");
		attach(p.pelvis, cloth, Bone.PELVIS, a.pants(), "pants");
		attach(p.abdomen, cloth, Bone.SPINE, a.shirt(), "shirt");
		attach(p.chest, cloth, Bone.CHEST, a.shirt(), "shirt");
		attach(p.neck, skinMat, Bone.NECK, a.skin(), "skin");
		attach(p.head, skinMat, Bone.HEAD, a.skin(), "skin");
		attach(a.longHair() ? p.hairLong : p.hairShort, hair, Bone.HEAD, a.hair(), "hair");
		attach(p.upperArm, cloth, Bone.UPPER_ARM_L, a.shirt(), "shirt");
		attach(p.upperArm, cloth, Bone.UPPER_ARM_R, a.shirt(), "shirt");
		attach(p.lowerArm, skinMat, Bone.LOWER_ARM_L, a.skin(), "skin");
		attach(p.lowerArm, skinMat, Bone.LOWER_ARM_R, a.skin(), "skin");
		attach(p.hand, skinMat, Bone.HAND_L, a.skin(), "skin");
		attach(p.hand, skinMat, Bone.HAND_R, a.skin(), "skin");
		attach(p.upperLeg, cloth, Bone.UPPER_LEG_L, a.pants(), "pants");
		attach(p.upperLeg, cloth, Bone.UPPER_LEG_R, a.pants(), "pants");
		attach(p.lowerLeg, cloth, Bone.LOWER_LEG_L, a.pants(), "pants");
		attach(p.lowerLeg, cloth, Bone.LOWER_LEG_R, a.pants(), "pants");
		attach(p.foot, cloth, Bone.FOOT_L, a.shoes(), "shoes");
		attach(p.foot, cloth, Bone.FOOT_R, a.shoes(), "shoes");
		if (a.backpack()) attach(p.backpack, cloth, Bone.CHEST, 0x4A4F3A, "gear");
		growth = attach(p.growth, mats.id("infected_growth"), Bone.CHEST, -1, "growth").obj();
		growth.visible = false;
		weapon = attach(p.rifle, mats.id("tower_metal"), Bone.HAND_R, -1, "weapon").obj();
		weapon.visible = false;
		setInfectedLook(0f);
	}

	private Attached attach(Mesh mesh, int material, Bone bone, int tint, String role) {
		RenderObject o = new RenderObject(mesh, material);
		o.dynamic = true;
		o.castsShadow = true;
		if (tint >= 0) o.tint(tint);
		Mat4 off = new Mat4();
		if ("weapon".equals(role)) off.translation(0, -0.08f, 0);
		Attached at = new Attached(o, bone, off, role);
		parts.add(at);
		return at;
	}

	public void addToScene() {
		if (inScene) return;
		for (Attached a : parts) scene.add(a.obj());
		inScene = true;
	}

	public void removeFromScene() {
		if (!inScene) return;
		for (Attached a : parts) scene.remove(a.obj());
		inScene = false;
	}

	public boolean inScene() {
		return inScene;
	}

	public void setVisible(boolean v) {
		if (v == visible) return;
		visible = v;
		for (Attached a : parts) {
			if (a.obj() == weapon || a.obj() == growth) continue;
			a.obj().visible = v;
		}
		if (!v) {
			weapon.visible = false;
			growth.visible = false;
		}
	}

	public void showWeapon(boolean show) {
		weapon.visible = show && visible;
	}

	/** 0 healthy .. 1 fully infected: grey-violet skin and glowing growths. */
	public void setInfectedLook(float t) {
		if (Math.abs(t - infectedLook) < 0.02f) return;
		infectedLook = t;
		int skin = lerpRgb(appearance.skin(), 0x7C7486, Math.min(1f, t * 1.2f));
		for (Attached a : parts) if ("skin".equals(a.role())) a.obj().tint(skin);
		growth.visible = visible && t > 0.55f;
		growth.emissive = 0.4f + t;
	}

	private static int lerpRgb(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return (r << 16) | (g << 8) | bl;
	}

	/** Places all parts for this frame. */
	public void pose(Vec3 feet, float facing, float exposure) {
		rig.solve(feet, facing);
		Mat4 tmp = new Mat4();
		for (Attached a : parts) {
			Mat4.mul(rig.world[a.bone().ordinal()], a.offset(), tmp);
			a.obj().setWorld(tmp);
			a.obj().weatherExposure = exposure;
		}
	}

	/** Muzzle position for shot effects. */
	public Vec3 muzzle(Vec3 out) {
		float[] m = weapon.world.m;
		// barrel tip is 0.5 m along local -Z
		return out.set(m[12] - m[8] * 0.5f, m[13] - m[9] * 0.5f, m[14] - m[10] * 0.5f);
	}

	public Vec3 headPosition(Vec3 out) {
		return rig.position(Bone.HEAD, out).add(0, 0.12f * rig.scale, 0);
	}

	public Appearance appearance() {
		return appearance;
	}
}
