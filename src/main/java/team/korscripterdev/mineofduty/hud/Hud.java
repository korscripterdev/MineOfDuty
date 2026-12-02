package team.korscripterdev.mineofduty.hud;

import team.korscripterdev.mineofduty.boss.AstronomerBoss;
import team.korscripterdev.mineofduty.boss.BossEncounter;
import team.korscripterdev.mineofduty.boss.MatriarchBoss;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.dialogue.DialogueDirector;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.gameplay.Interaction;
import team.korscripterdev.mineofduty.gameplay.Player;
import team.korscripterdev.mineofduty.infection.Infection;
import team.korscripterdev.mineofduty.inventory.Inventory;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.mission.MissionDef;
import team.korscripterdev.mineofduty.mission.MissionEngine;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.settings.GameSettings;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;

import java.util.List;

/**
 * Situational heads-up display. Elements fade in when relevant (companion alerts when someone is infected,
 * the boss bar only during encounters, prompts only near something usable) and respect the HUD scale,
 * opacity and visibility settings.
 */
public final class Hud {
	private final GameEngine engine;
	private float objectivePulse;

	public Hud(GameEngine engine) {
		this.engine = engine;
	}

	private boolean ko() {
		return engine.lang().isKorean();
	}

	private String tr(String k) {
		return engine.lang().get(k);
	}

	private String tr(String k, Object... args) {
		return engine.lang().get(k, args);
	}

	public void render(UiRenderer r, GameSession s, Interaction interaction, float dt) {
		GameSettings.Interface ui = engine.settings().ui;
		Theme t = engine.ui().theme();
		float w = r.width(), h = r.height();
		if (s.endingActive()) {
			float lb = h * 0.1f;
			r.rect(0, 0, w, lb, 0xFF000000);
			r.rect(0, h - lb, w, lb, 0xFF000000);
			subtitles(r, s, w, h - lb - 10, ui);
			if (ui.skipCinematicsAllowed) r.text(tr("hud.skip_cinematic"), w - 24, h - lb + 18, FontWeight.MEDIUM, 13, 0x99FFFFFF, UiRenderer.Align.RIGHT);
			return;
		}
		r.pushAlpha(ui.hudOpacity);
		crosshair(r, s.player(), w, h, interaction != null);
		subtitles(r, s, w, h - 150, ui);
		if (!ui.hudVisible) {
			r.popAlpha();
			return;
		}
		float k = ui.hudScale;
		vitals(r, s.player(), 28, h - 28, k, t);
		weapon(r, s.player(), w - 28, h - 28, k, t);
		if (ui.hudCompanions) companions(r, s, 28, 120, k, t);
		if (ui.hudObjective) objectives(r, s, w - 28, 28, k, t, dt);
		if (ui.hudMinimap) compass(r, s, w / 2f, 22, t);
		if (ui.hudClock) clock(r, s, 28, 28, t);
		prompt(r, interaction, s, w / 2f, h * 0.62f, t);
		notices(r, s, w - 28, h * 0.42f, t);
		banner(r, s, w / 2f, h * 0.2f);
		boss(r, s, w / 2f, 70, t);
		treating(r, s, w / 2f, h * 0.55f, t);
		r.popAlpha();
	}

	private void crosshair(UiRenderer r, Player p, float w, float h, boolean target) {
		float cx = w / 2f, cy = h / 2f;
		if (p.downed) return;
		float spread = 6 + (1f - p.aimBlend) * 6 + p.recoil * 10 + Math.min(8, p.controller.velocity.horizontalLength() * 1.4f);
		int c = target ? 0xFFF5C77E : 0xD8FFFFFF;
		r.rect(cx - 0.75f, cy - spread - 7, 1.5f, 7, c);
		r.rect(cx - 0.75f, cy + spread, 1.5f, 7, c);
		r.rect(cx - spread - 7, cy - 0.75f, 7, 1.5f, c);
		r.rect(cx + spread, cy - 0.75f, 7, 1.5f, c);
		r.circle(cx, cy, 1.4f, c);
	}

	private void bar(UiRenderer r, float x, float y, float w, float h, float v, int color, int back) {
		r.roundRect(x, y, w, h, h / 2, back);
		if (v > 0.001f) r.roundRect(x, y, Math.max(h, w * MathUtil.saturate(v)), h, h / 2, color);
	}

	private void vitals(UiRenderer r, Player p, float x, float bottom, float k, Theme t) {
		float pw = 300 * k, ph = 92 * k;
		float y = bottom - ph;
		r.blurPanel(x, y, pw, ph, 12, 0x99101614);
		Icons.draw(r, Icons.Icon.HEART, x + 22 * k, y + 22 * k, 16 * k, t.danger);
		bar(r, x + 40 * k, y + 16 * k, pw - 56 * k, 10 * k, p.health / p.maxHealth, p.health < 30 ? t.danger : 0xFFE9E4D8, 0x40FFFFFF);
		r.text(Math.round(Math.max(0, p.health)) + "", x + pw - 14 * k, y + 2 * k, FontWeight.BOLD, 13 * k, t.textSecondary, UiRenderer.Align.RIGHT);
		bar(r, x + 40 * k, y + 36 * k, pw - 56 * k, 5 * k, p.stamina, 0xFF9DC7A5, 0x30FFFFFF);
		Infection inf = p.infection;
		boolean infected = inf.isInfected();
		int ic = infected ? (inf.progress() > 0.45f ? t.danger : t.infection) : (inf.state() == Infection.State.RECOVERING ? t.restore : 0xFF7E8A84);
		Icons.draw(r, Icons.Icon.BIOHAZARD, x + 22 * k, y + 66 * k, 16 * k, ic);
		bar(r, x + 40 * k, y + 62 * k, pw - 150 * k, 8 * k, inf.progress(), ic, 0x30FFFFFF);
		r.text(tr(inf.labelKey()), x + pw - 14 * k, y + 54 * k, FontWeight.SEMI_BOLD, 13 * k, ic, UiRenderer.Align.RIGHT);
	}

	private void weapon(UiRenderer r, Player p, float right, float bottom, float k, Theme t) {
		float pw = 260 * k, ph = 92 * k;
		float x = right - pw, y = bottom - ph;
		r.blurPanel(x, y, pw, ph, 12, 0x99101614);
		if (p.hasWeapon()) {
			Icons.draw(r, Icons.Icon.WEAPON, x + 26 * k, y + 26 * k, 22 * k, t.textSecondary);
			r.text(tr("item.pulse_carbine_short"), x + 46 * k, y + 14 * k, FontWeight.SEMI_BOLD, 13 * k, t.textSecondary);
			String ammo = p.reloadTimer > 0 ? tr("hud.reloading") : String.valueOf(p.magazine);
			r.text(ammo, x + pw - 74 * k, y + 6 * k, FontWeight.BOLD, 30 * k, p.magazine <= 5 && p.reloadTimer <= 0 ? t.warning : t.textPrimary, UiRenderer.Align.RIGHT);
			r.text("/ " + p.inventory.count("pulse_cell"), x + pw - 16 * k, y + 18 * k, FontWeight.MEDIUM, 14 * k, t.textMuted, UiRenderer.Align.RIGHT);
		}
		Inventory inv = p.inventory;
		float sx = x + 14 * k, sy = y + 52 * k, sw = (pw - 28 * k - 18 * k) / 4f;
		for (int i = 0; i < 4; i++) {
			String it = inv.quick(i);
			float bx = sx + i * (sw + 6 * k);
			r.roundRect(bx, sy, sw, 30 * k, 6, 0x33FFFFFF);
			r.text(String.valueOf(i + 1), bx + 5 * k, sy + 1, FontWeight.BOLD, 10 * k, t.textMuted);
			if (it == null || !engine.gameData().items.has(it)) continue;
			var def = engine.gameData().items.get(it);
			int n = inv.count(it);
			Icons.draw(r, Icons.Icon.valueOf(def.icon()), bx + sw / 2 - 6 * k, sy + 15 * k, 15 * k, n > 0 ? (0xFF000000 | def.color()) : t.textMuted);
			r.text(String.valueOf(n), bx + sw - 5 * k, sy + 8 * k, FontWeight.BOLD, 11 * k, n > 0 ? t.textPrimary : t.textMuted, UiRenderer.Align.RIGHT);
		}
	}

	private void companions(UiRenderer r, GameSession s, float x, float y, float k, Theme t) {
		List<Npc> party = s.party();
		float cy = y;
		for (Npc n : party) {
			boolean alert = n.infection.isInfected() || n.isTurned();
			float ph = 44 * k, pw = 230 * k;
			float pulse = alert ? 0.5f + 0.5f * (float) Math.sin(engine.ui().time() * 6) : 0f;
			r.blurPanel(x, cy, pw, ph, 10, alert ? Theme.lerpColor(0x99101614, 0xCC5A1E3A, pulse) : 0x88101614);
			r.text(n.displayName(ko()), x + 12 * k, cy + 4 * k, FontWeight.SEMI_BOLD, 14 * k, t.textPrimary);
			String st = n.isTurned() ? tr("hud.turned") : (n.infection.isInfected() ? tr(n.infection.labelKey()) : (n.orderedToWait ? tr("hud.waiting") : tr("hud.following")));
			int sc = n.isTurned() || n.infection.isInfected() ? t.infection : t.textMuted;
			r.text(st, x + pw - 10 * k, cy + 6 * k, FontWeight.MEDIUM, 12 * k, sc, UiRenderer.Align.RIGHT);
			bar(r, x + 12 * k, cy + 30 * k, pw - 24 * k, 5 * k, n.health / n.maxHealth, n.isTurned() ? t.infection : 0xFFD9D3C6, 0x30FFFFFF);
			if (n.infection.isInfected()) bar(r, x + 12 * k, cy + 37 * k, pw - 24 * k, 3 * k, n.infection.progress(), t.infection, 0x20FFFFFF);
			cy += ph + 6 * k;
		}
	}

	private void objectives(UiRenderer r, GameSession s, float right, float y, float k, Theme t, float dt) {
		MissionEngine me = s.missions();
		String id = me.tracked();
		if (id == null) return;
		MissionEngine.Active a = me.active().get(id);
		if (a == null) return;
		float pw = 340 * k;
		float x = right - pw;
		List<MissionDef.Objective> objs = a.currentStage().objectives();
		float ph = 46 * k + objs.size() * 24 * k;
		objectivePulse = Math.max(0, objectivePulse - dt);
		r.blurPanel(x, y, pw, ph, 12, 0x88101614);
		r.roundRect(x, y + 12 * k, 3, 20 * k, 1.5f, a.def.kind == MissionDef.Kind.MAIN ? t.accent : t.restore);
		r.text(a.def.title(ko()), x + 14 * k, y + 8 * k, FontWeight.BOLD, 16 * k, t.textPrimary);
		float oy = y + 38 * k;
		for (MissionDef.Objective o : objs) {
			boolean done = a.done(o);
			Icons.draw(r, done ? Icons.Icon.CHECK : Icons.Icon.CHEVRON_RIGHT, x + 22 * k, oy + 10 * k, 11 * k, done ? t.success : t.textSecondary);
			String txt = o.text(ko()) + (o.count() > 1 ? "  " + Math.min(o.count(), a.progress(o)) + "/" + o.count() : "") + (o.optional() ? "  " + tr("hud.optional") : "");
			r.text(txt, x + 34 * k, oy, FontWeight.MEDIUM, 13 * k, done ? t.textMuted : t.textSecondary);
			oy += 24 * k;
		}
	}

	private void compass(UiRenderer r, GameSession s, float cx, float y, Theme t) {
		float w = 420, h = 26;
		r.blurPanel(cx - w / 2, y, w, h, 13, 0x66101614);
		float yaw = s.player().yaw;
		r.pushClip(cx - w / 2 + 8, y, w - 16, h);
		String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
		for (int i = 0; i < 8; i++) {
			float heading = i * MathUtil.PI / 4f;
			// yaw grows towards the west, so a clockwise compass heading corresponds to yaw = -heading
			float rel = MathUtil.angleDelta(yaw, -heading);
			float px = cx - rel / MathUtil.PI * w * 0.9f;
			r.text(names[i], px, y + 4, i % 2 == 0 ? FontWeight.BOLD : FontWeight.MEDIUM, i % 2 == 0 ? 13 : 10, i == 0 ? t.accent : t.textSecondary, UiRenderer.Align.CENTER);
		}
		marker(r, s, cx, y, w, yaw, s.world().layout.towerTop[0], s.world().layout.towerTop[2], t.infection);
		var poi = objectivePoi(s);
		if (poi != null) marker(r, s, cx, y, w, yaw, poi.x, poi.z, t.accent);
		r.popClip();
		r.rect(cx - 1, y + h - 5, 2, 5, t.textPrimary);
	}

	private void marker(UiRenderer r, GameSession s, float cx, float y, float w, float yaw, float tx, float tz, int color) {
		Vec3 p = s.player().position();
		float bearing = (float) Math.atan2(-(tx - p.x), -(tz - p.z));
		float rel = MathUtil.angleDelta(yaw, bearing);
		float px = cx - rel / MathUtil.PI * w * 0.9f;
		r.circle(px, y + 20, 3.5f, color);
	}

	/** Best-effort world position of the tracked objective (areas, points of interest, people). */
	private Vec3 objectivePoi(GameSession s) {
		String id = s.missions().tracked();
		if (id == null) return null;
		MissionEngine.Active a = s.missions().active().get(id);
		if (a == null) return null;
		for (MissionDef.Objective o : a.currentStage().objectives()) {
			if (a.done(o)) continue;
			String poi = o.param("poi", o.param("marker", ""));
			if (!poi.isEmpty() && s.world().poi(poi) != null) return s.world().poi(poi).position;
			String area = o.param("area", "");
			for (var r : s.world().layout.regions) if (r.id().equals(area)) return new Vec3(r.x(), 0, r.z());
			Npc n = s.npc(o.param("npc", ""));
			if (n != null) return n.position();
		}
		return null;
	}

	private void clock(UiRenderer r, GameSession s, float x, float y, Theme t) {
		float tod = s.world().timeOfDay();
		int hh = (int) tod, mm = (int) ((tod - hh) * 60);
		String time = String.format("%02d:%02d", hh, mm);
		Icons.Icon wi = switch (s.world().weather.current()) {
			case RAIN, STORM -> Icons.Icon.RAIN;
			case SNOW -> Icons.Icon.SNOW;
			case FOG -> Icons.Icon.FOG;
			case CLOUDY -> Icons.Icon.CLOUD;
			default -> s.isNight() ? Icons.Icon.MOON : Icons.Icon.SUN;
		};
		r.blurPanel(x, y, 220, 70, 12, 0x77101614);
		Icons.draw(r, wi, x + 24, y + 24, 20, t.textSecondary);
		r.text(time, x + 44, y + 8, FontWeight.BOLD, 20, t.textPrimary);
		r.text(tr("hud.day", s.world().day()) + " · " + tr("weather." + s.world().weather.current().name().toLowerCase(java.util.Locale.ROOT)), x + 44, y + 36, FontWeight.MEDIUM, 12, t.textMuted);
		String region = tr("region." + s.currentRegion());
		r.text(region, x + 14, y + 52, FontWeight.MEDIUM, 11, t.textMuted);
	}

	private void prompt(UiRenderer r, Interaction it, GameSession s, float cx, float y, Theme t) {
		if (it == null) return;
		String key = Keybinds.keyName(engine.input().binding(Keybinds.Action.INTERACT));
		String label = engine.lang().get(it.labelKey(), it.labelArg());
		float lw = r.measure(label, FontWeight.SEMI_BOLD, 15);
		float kw = Math.max(26, r.measure(key, FontWeight.BOLD, 13) + 14);
		float total = kw + 10 + lw + 24;
		r.blurPanel(cx - total / 2, y, total, 38, 10, 0x99101614);
		r.roundRect(cx - total / 2 + 8, y + 7, kw, 24, 6, it.enabled() ? t.accent : 0x55FFFFFF);
		r.text(key, cx - total / 2 + 8 + kw / 2, y + 9, FontWeight.BOLD, 13, it.enabled() ? t.accentText : t.textPrimary, UiRenderer.Align.CENTER);
		r.text(label, cx - total / 2 + 18 + kw, y + 8, FontWeight.SEMI_BOLD, 15, it.enabled() ? t.textPrimary : t.textMuted);
		if (!it.enabled() && !it.disabledReasonKey().isEmpty()) r.text(tr(it.disabledReasonKey()), cx, y + 44, FontWeight.MEDIUM, 13, t.warning, UiRenderer.Align.CENTER);
	}

	private void subtitles(UiRenderer r, GameSession s, float w, float bottom, GameSettings.Interface ui) {
		if (!ui.subtitles) return;
		DialogueDirector.Subtitle sub = s.dialogue().current();
		if (sub == null) return;
		float a = s.dialogue().currentAlpha();
		float size = 18 * ui.subtitleSize;
		String speaker = ko() ? sub.speakerKo() : sub.speakerEn();
		String text = ko() ? sub.ko() : sub.en();
		String line = speaker.isEmpty() ? text : speaker + ": " + text;
		float maxW = Math.min(900, w * 0.7f);
		float bh = r.measureBox(line, maxW, FontWeight.MEDIUM, size, 1.1f);
		float bw = Math.min(maxW, r.measure(line, FontWeight.MEDIUM, size)) + 32;
		r.pushAlpha(a);
		if (ui.subtitleBackground) r.roundRect(w / 2 - bw / 2, bottom - bh - 14, bw, bh + 14, 8, 0xAA000000);
		r.textBox(line, w / 2 - (bw - 32) / 2, bottom - bh - 7, bw - 32, FontWeight.MEDIUM, size, 0xFFF4F0E8, UiRenderer.Align.CENTER, 1.1f);
		r.popAlpha();
	}

	private void notices(UiRenderer r, GameSession s, float right, float y, Theme t) {
		float cy = y;
		for (GameSession.Notice n : s.notices()) {
			float a = Math.min(1f, n.time()[0] * 2f);
			String txt = ko() ? n.ko() : n.en();
			float tw = Math.min(380, r.measure(txt, FontWeight.MEDIUM, 14)) + 52;
			r.pushAlpha(a);
			r.blurPanel(right - tw, cy, tw, 36, 9, 0xAA101614);
			Icons.Icon icon;
			try {
				icon = Icons.Icon.valueOf(n.icon());
			} catch (IllegalArgumentException e) {
				icon = Icons.Icon.INFO;
			}
			Icons.draw(r, icon, right - tw + 20, cy + 18, 15, t.accent);
			r.pushClip(right - tw, cy, tw - 8, 36);
			r.text(txt, right - tw + 38, cy + 8, FontWeight.MEDIUM, 14, t.textPrimary);
			r.popClip();
			r.popAlpha();
			cy += 42;
		}
	}

	private void banner(UiRenderer r, GameSession s, float cx, float y) {
		String reg = s.regionBanner();
		if (reg.isEmpty()) return;
		float t = s.regionBannerTime();
		float a = Math.min(1f, Math.min((4.5f - t) * 2f, t));
		r.pushAlpha(a);
		r.text(tr("region." + reg), cx, y, FontWeight.EXTRA_BOLD, 34, 0xFFF4F0E8, UiRenderer.Align.CENTER);
		r.rect(cx - 40, y + 52, 80, 2, engine.ui().theme().accent);
		r.text(tr("region." + reg + ".sub"), cx, y + 62, FontWeight.MEDIUM, 15, 0xCCE6E2D6, UiRenderer.Align.CENTER);
		r.popAlpha();
	}

	private void boss(UiRenderer r, GameSession s, float cx, float y, Theme t) {
		for (BossEncounter b : s.bosses().values()) {
			if (b.state != BossEncounter.State.ACTIVE) continue;
			float w = 560;
			r.text(b.name(ko()), cx, y, FontWeight.BOLD, 18, t.textPrimary, UiRenderer.Align.CENTER);
			bar(r, cx - w / 2, y + 30, w, 8, b.vulnerable ? b.health : 1f, b.vulnerable ? t.danger : 0xFF6D5A80, 0x40FFFFFF);
			for (int i = 0; i < b.phases; i++) r.circle(cx - (b.phases - 1) * 9 + i * 18, y + 50, 4, i < b.phase ? t.success : 0x55FFFFFF);
			String hint = tr(b.hintKey);
			if (!b.vulnerable) r.text(hint, cx, y + 60, FontWeight.MEDIUM, 13, t.textSecondary, UiRenderer.Align.CENTER);
			if (b instanceof MatriarchBoss m) {
				for (int i = 0; i < m.devices.size(); i++) bar(r, cx - 90 + i * 64, y + 84, 52, 5, 1f - m.bellCooldown(i), t.restore, 0x30FFFFFF);
			}
			if (b instanceof AstronomerBoss a) {
				for (int i = 0; i < a.devices.size(); i++) r.circle(cx - 20 + i * 20, y + 86, 5, a.mirrorCorrect(i) ? t.warning : 0x55FFFFFF);
			}
			if (b.devices.stream().anyMatch(d -> d.health > 0)) {
				int alive = (int) b.devices.stream().filter(d -> d.active).count();
				if (!(b instanceof MatriarchBoss) && !(b instanceof AstronomerBoss)) r.text(alive + " / " + b.devices.size(), cx + w / 2, y + 40, FontWeight.SEMI_BOLD, 12, t.textMuted, UiRenderer.Align.RIGHT);
			}
		}
	}

	private void treating(UiRenderer r, GameSession s, float cx, float y, Theme t) {
		Player p = s.player();
		if (p.treatingTimer <= 0) return;
		float prog = 1f - p.treatingTimer / Infection.TREATMENT_SECONDS;
		r.text(tr("hud.treating"), cx, y - 26, FontWeight.SEMI_BOLD, 15, t.restore, UiRenderer.Align.CENTER);
		bar(r, cx - 140, y, 280, 8, prog, t.restore, 0x40FFFFFF);
	}
}
