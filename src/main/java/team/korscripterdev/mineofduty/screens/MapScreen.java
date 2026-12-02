package team.korscripterdev.mineofduty.screens;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.map.WorldMapImage;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.world.region.Region;
import team.korscripterdev.mineofduty.world.structure.PointOfInterest;

/** World map with pan (drag) and zoom (wheel): discovered regions, landmarks, party, objective and the Spire. */
public final class MapScreen extends OverlayScreen {
	private float zoom = 1f, panU = 0f, panV = 0f;

	public MapScreen() {
		panelWidth = 1240;
		panelHeight = 780;
	}

	@Override
	protected String titleKey() {
		return "map.title";
	}

	@Override
	public boolean onUnhandledEvent(team.korscripterdev.mineofduty.input.InputSystem.Event e) {
		if (engine.input().matches(e, Keybinds.Action.MAP)) {
			engine.screens().pop();
			return true;
		}
		return false;
	}

	@Override
	public void onOpen() {
		engine.mapImage().begin(engine.world().terrain);
		GameSession s = engine.session();
		if (s != null) {
			panU = WorldMapImage.u(s.player().position().x) - 0.5f;
			panV = WorldMapImage.v(s.player().position().z) - 0.5f;
		}
	}

	@Override
	protected void buildBody(Widget body) {
		MapView view = new MapView();
		view.fill(0);
		body.add(view);
	}

	private final class MapView extends Widget {
		private float dragX, dragY;
		private boolean dragging;

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
			dragging = true;
			dragX = mx;
			dragY = my;
			return true;
		}

		@Override
		public void onMouseDrag(UiContext ctx, float mx, float my) {
			if (!dragging) return;
			float side = Math.min(w, h) * zoom;
			panU -= (mx - dragX) / side;
			panV -= (my - dragY) / side;
			dragX = mx;
			dragY = my;
		}

		@Override
		public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
			dragging = false;
			return true;
		}

		@Override
		public boolean onScroll(UiContext ctx, float amount) {
			zoom = Math.max(1f, Math.min(6f, zoom * (amount > 0 ? 1.2f : 1 / 1.2f)));
			return true;
		}

		private float sx(float u) {
			float side = Math.min(w, h) * zoom;
			return x + w / 2 + (u - 0.5f - panU) * side;
		}

		private float sy(float v) {
			float side = Math.min(w, h) * zoom;
			return y + h / 2 + (v - 0.5f - panV) * side;
		}

		@Override
		protected void renderSelf(UiContext ctx, UiRenderer r) {
			Theme t = ctx.theme();
			boolean ko = engine.lang().isKorean();
			GameSession s = engine.session();
			r.roundRect(x, y, w, h, 12, 0xFF0E1412);
			r.pushClip(x, y, w, h);
			var tex = engine.mapImage().texture();
			float x0 = sx(0), y0 = sy(0), x1 = sx(1), y1 = sy(1);
			if (tex != null) r.image(tex.id(), x0, y0, x1 - x0, y1 - y0, 0, 0, 1, 1, 0xFFFFFFFF);
			else r.text(ui.tr("map.drawing"), x + w / 2, y + h / 2, FontWeight.MEDIUM, 16, t.textMuted, UiRenderer.Align.CENTER);
			// fog over undiscovered regions
			for (Region reg : engine.world().layout.regions) {
				boolean known = s == null || s.discovered.contains(reg.id());
				float cx = sx(WorldMapImage.u(reg.x())), cy = sy(WorldMapImage.v(reg.z()));
				float rad = (sx(WorldMapImage.u(reg.x() + reg.radius())) - cx);
				if (!known && reg.kind() != Region.Kind.TOWER) {
					r.circle(cx, cy, rad, 0x88060908);
					continue;
				}
				r.text(ui.tr("region." + reg.id()), cx, cy - 8, FontWeight.SEMI_BOLD, 13, 0xEEF4F0E8, UiRenderer.Align.CENTER);
			}
			if (s != null) {
				for (PointOfInterest p : engine.world().allPois().values()) {
					if (p.type != PointOfInterest.Type.BOSS_ARENA && p.type != PointOfInterest.Type.ORB && p.type != PointOfInterest.Type.STASH) continue;
					if (!s.discovered.contains(engine.world().layout.regionAt(p.position.x, p.position.z).id())) continue;
					Icons.draw(r, p.type == PointOfInterest.Type.BOSS_ARENA ? Icons.Icon.WARNING : (p.type == PointOfInterest.Type.ORB ? Icons.Icon.SPARKLE : Icons.Icon.BOX),
							sx(WorldMapImage.u(p.position.x)), sy(WorldMapImage.v(p.position.z)), 16, p.type == PointOfInterest.Type.BOSS_ARENA ? t.danger : t.accent);
				}
				for (Npc n : s.npcs()) {
					if (!n.isHuman() || n.identity == null) continue;
					if (!(n.inParty() || "haven".equals(n.community))) continue;
					r.circle(sx(WorldMapImage.u(n.position().x)), sy(WorldMapImage.v(n.position().z)), 4, n.inParty() ? t.success : t.textSecondary);
				}
				Vec3 pp = s.player().position();
				float px = sx(WorldMapImage.u(pp.x)), py = sy(WorldMapImage.v(pp.z));
				float yaw = s.player().yaw;
				float fx = -(float) Math.sin(yaw), fz = -(float) Math.cos(yaw);
				r.line(px, py, px + fx * 16, py + fz * 16, 3, t.accent);
				r.circle(px, py, 7, t.accent);
				r.ring(px, py, 11, 2, 0xAAFFFFFF);
			}
			float tx = sx(WorldMapImage.u(engine.world().layout.towerTop[0])), ty = sy(WorldMapImage.v(engine.world().layout.towerTop[2]));
			Icons.draw(r, Icons.Icon.SPARKLE, tx, ty, 22, engine.world().infection() > 0.5f ? t.infection : t.restore);
			r.text(ui.tr("region.the_spire"), tx, ty + 14, FontWeight.BOLD, 13, t.textPrimary, UiRenderer.Align.CENTER);
			r.popClip();
			r.text(ui.tr("map.help"), x + 14, y + h - 28, FontWeight.MEDIUM, 12, t.textMuted);
			r.text(ko ? "축척 ×" + String.format("%.1f", zoom) : "Zoom ×" + String.format("%.1f", zoom), x + w - 14, y + h - 28, FontWeight.MEDIUM, 12, t.textMuted, UiRenderer.Align.RIGHT);
		}
	}
}
