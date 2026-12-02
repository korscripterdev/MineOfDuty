package team.korscripterdev.mineofduty.editor;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.engine.camera.Camera;
import team.korscripterdev.mineofduty.engine.collision.CollisionWorld;
import team.korscripterdev.mineofduty.engine.renderer.DebugLines;
import team.korscripterdev.mineofduty.engine.scene.RenderObject;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.input.InputSystem;
import team.korscripterdev.mineofduty.math.Aabb;
import team.korscripterdev.mineofduty.math.MathUtil;
import team.korscripterdev.mineofduty.math.Vec3;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Dropdown;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.Modal;
import team.korscripterdev.mineofduty.ui.widget.Panel;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.Slider;
import team.korscripterdev.mineofduty.ui.widget.TextField;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * The map editor: fly over the world, place props from the library and gameplay markers, select, move,
 * rotate, scale, duplicate and delete them, undo/redo, set the starting time and weather, save, and
 * test-play the map (Play-in-Editor) without leaving the editor session.
 */
public final class EditorScreen extends Screen implements GameEngine.CameraDriver {
	private static final int HISTORY = 100;
	private static final String SELECT = "";

	private record Snapshot(List<MapDocument.Placement> objects, List<MapDocument.Marker> markers) {
	}

	private final String mapId;
	private final MapDocument doc;
	private MapRuntime runtime;
	private final Deque<Snapshot> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
	private String brush = SELECT;
	private MapRuntime.Instance selected;
	private int selectedMarker = -1;
	private boolean dirty;
	private String status = "";
	private float statusTime;
	private final Vec3 camPos = new Vec3();
	private float camYaw, camPitch = -0.35f;
	private boolean looking;
	private Vec3 hover;
	private final List<String> propNames = new ArrayList<>();

	public EditorScreen(String mapId, MapDocument doc) {
		this.mapId = mapId;
		this.doc = doc;
	}

	public String mapId() {
		return mapId;
	}

	public MapDocument document() {
		syncDocument();
		return doc;
	}

	public MapRuntime runtime() {
		return runtime;
	}

	// ---------------------------------------------------------------- lifecycle

	@Override
	public void onOpen() {
		runtime = engine.mapRuntime();
		if (runtime.instances().isEmpty() && !doc.objects.isEmpty()) runtime.load(doc);
		MapDocument.Marker sp = doc.spawn();
		float[] ps = engine.world().layout.playerStart;
		float sx = sp != null ? sp.x() : ps[0], sz = sp != null ? sp.z() : ps[2];
		camPos.set(sx, engine.world().terrain.height(sx, sz) + 18f, sz + 22f);
		camYaw = 0;
		engine.setCameraDriver(this);
		applyEnvironment();
		propNames.addAll(engine.props().names());
		propNames.sort(String::compareTo);
	}

	@Override
	public void onResume() {
		engine.setCameraDriver(this);
	}

	@Override
	public boolean showsWorld() {
		return true;
	}

	@Override
	public boolean capturesMouse() {
		return looking;
	}

	private void applyEnvironment() {
		engine.world().setTimeOfDay(doc.timeOfDay);
		engine.world().weather.set(WeatherSystem.Type.valueOf(doc.weather), true);
		engine.world().weather.setLocked(true);
		engine.setWorldTimeScale(0f);
	}

	// ---------------------------------------------------------------- UI

	@Override
	protected void build() {
		Panel palette = new Panel(Panel.Look.GLASS);
		palette.anchor(0, 0, 0, 1, 16, 76, 0, -44);
		palette.prefW = 250;
		palette.padding(12, 12);
		palette.layout(FlexLayout.column(6));
		palette.add(new Label(ui.tr("editor.palette")).style(FontWeight.BOLD, 16));
		Widget list = new Widget().layout(FlexLayout.column(3));
		list.add(tool(ui.tr("editor.tool.select"), SELECT, Icons.Icon.MOVE));
		list.add(new Label(ui.tr("editor.markers")).style(FontWeight.SEMI_BOLD, 13).color(ui.theme().textMuted));
		for (String m : List.of("spawn", "survivor", "walker", "runner", "bloater", "lurker", "glimmer")) {
			list.add(tool(ui.tr("editor.marker." + m), "marker:" + m, Icons.Icon.FLAG));
		}
		list.add(new Label(ui.tr("editor.props")).style(FontWeight.SEMI_BOLD, 13).color(ui.theme().textMuted));
		for (String p : engine.props().names().stream().sorted().toList()) list.add(tool(p, p, Icons.Icon.CUBE));
		ScrollView sv = new ScrollView(list);
		sv.grow(1);
		palette.add(sv);
		add(palette);

		Panel top = new Panel(Panel.Look.GLASS);
		top.anchor(0, 0, 1, 0, 16, 12, -16, 0);
		top.prefH = 54;
		top.padding(10, 7);
		top.layout(FlexLayout.row(8));
		top.add(new Label(() -> (dirty ? "● " : "") + (doc.name.isEmpty() ? mapId : doc.name)).style(FontWeight.BOLD, 17));
		Widget spacer = new Widget();
		spacer.grow(1);
		top.add(spacer);
		top.add(small(ui.tr("editor.undo"), Icons.Icon.UNDO, this::undo));
		top.add(small(ui.tr("editor.redo"), Icons.Icon.REDO, this::redo));
		top.add(small(ui.tr("editor.properties"), Icons.Icon.GEAR, this::openProperties));
		top.add(small(ui.tr("editor.save"), Icons.Icon.SAVE, this::save));
		top.add(small(ui.tr("editor.test_play"), Icons.Icon.PLAY, this::testPlay));
		top.add(small(ui.tr("editor.exit"), Icons.Icon.BACK, this::onBack));
		add(top);
	}

	private Button tool(String label, String id, Icons.Icon icon) {
		Button b = new Button(label, () -> {
			brush = id;
			selected = null;
			selectedMarker = -1;
		}).style(Button.Style.GHOST).icon(icon);
		b.prefH = 32;
		return b;
	}

	private Button small(String label, Icons.Icon icon, Runnable r) {
		Button b = new Button(label, r).style(Button.Style.SECONDARY).icon(icon);
		b.prefH = 40;
		return b;
	}

	private void openProperties() {
		Modal m = new Modal(ui.tr("editor.properties"));
		Widget c = new Widget().layout(FlexLayout.column(10));
		TextField name = new TextField(64, false).placeholder(ui.tr("editor.map_name"));
		name.setText(doc.name);
		TextField author = new TextField(64, false).placeholder(ui.tr("editor.map_author"));
		author.setText(doc.author);
		TextField desc = new TextField(600, true).placeholder(ui.tr("editor.map_description"));
		desc.setText(doc.description);
		desc.prefH = 90;
		c.add(name);
		c.add(author);
		c.add(desc);
		c.add(new Slider(() -> ui.tr("editor.time_of_day"), 0, 23.5f, 0.5f, () -> doc.timeOfDay, v -> {
			doc.timeOfDay = v;
			dirty = true;
			applyEnvironment();
		}).format(v -> String.format(Locale.ROOT, "%02d:%02d", (int) (float) v, (int) ((v - (int) (float) v) * 60))));
		c.add(new Dropdown<>(() -> ui.tr("editor.weather"), () -> List.of("CLEAR", "CLOUDY", "RAIN", "STORM", "FOG", "SNOW"),
				w -> ui.tr("weather." + w.toLowerCase(Locale.ROOT)), () -> doc.weather, w -> {
					doc.weather = w;
					dirty = true;
					applyEnvironment();
				}));
		m.content(c);
		m.dialogWidth = 560;
		m.button(ui.tr("common.ok"), Button.Style.PRIMARY, () -> {
			doc.name = name.text().strip();
			doc.author = author.text().strip();
			doc.description = desc.text().strip();
			dirty = true;
			m.close(ui);
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	// ---------------------------------------------------------------- camera and input

	@Override
	public void update(Camera camera, float dt) {
		camera.position.set(camPos);
		camera.yaw = camYaw;
		camera.pitch = camPitch;
		camera.roll = 0;
	}

	@Override
	public void tick(float dt) {
		var in = engine.input();
		boolean typing = ui.focused() instanceof TextField || ui.hasOverlay();
		looking = !typing && in.mouseDown(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		if (looking) {
			camYaw -= (float) in.deltaX() * 0.0025f;
			camPitch = MathUtil.clamp(camPitch - (float) in.deltaY() * 0.0025f, -1.5f, 1.5f);
		}
		if (!typing) {
			float speed = (in.shift() ? 60f : 18f) * dt;
			float f = (in.keyDown(GLFW.GLFW_KEY_W) ? 1 : 0) - (in.keyDown(GLFW.GLFW_KEY_S) ? 1 : 0);
			float s = (in.keyDown(GLFW.GLFW_KEY_D) ? 1 : 0) - (in.keyDown(GLFW.GLFW_KEY_A) ? 1 : 0);
			float u = (in.keyDown(GLFW.GLFW_KEY_E) ? 1 : 0) - (in.keyDown(GLFW.GLFW_KEY_Q) ? 1 : 0);
			if (!in.ctrl()) {
				float sy = (float) Math.sin(camYaw), cy = (float) Math.cos(camYaw);
				camPos.x += (-sy * f + cy * s) * speed;
				camPos.z += (-cy * f - sy * s) * speed;
				camPos.y += u * speed;
			}
			float ground = engine.world().terrain.height(camPos.x, camPos.z) + 1.5f;
			if (camPos.y < ground) camPos.y = ground;
		}
		hover = pickPoint(ui.mouseX(), ui.mouseY());
		statusTime -= dt;
		drawGizmos();
	}

	@Override
	public boolean onUnhandledEvent(InputSystem.Event e) {
		if (e.type() == InputSystem.Type.BUTTON && e.action() == GLFW.GLFW_PRESS && e.key() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			click(ui.mouseX(), ui.mouseY());
			return true;
		}
		if (e.type() == InputSystem.Type.SCROLL && (selected != null || selectedMarker >= 0)) {
			rotateSelected((float) Math.signum(e.y()) * (float) Math.toRadians(15));
			return true;
		}
		if (e.type() != InputSystem.Type.KEY || e.action() == GLFW.GLFW_RELEASE) return false;
		boolean ctrl = (e.mods() & GLFW.GLFW_MOD_CONTROL) != 0, shift = (e.mods() & GLFW.GLFW_MOD_SHIFT) != 0;
		float step = shift ? 2f : 0.5f;
		switch (e.key()) {
			case GLFW.GLFW_KEY_Z -> {
				if (ctrl) {
					if (shift) redo();
					else undo();
				}
			}
			case GLFW.GLFW_KEY_Y -> {
				if (ctrl) redo();
			}
			case GLFW.GLFW_KEY_S -> {
				if (ctrl) save();
			}
			case GLFW.GLFW_KEY_D -> {
				if (ctrl) duplicate();
			}
			case GLFW.GLFW_KEY_F5 -> testPlay();
			case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> deleteSelected();
			case GLFW.GLFW_KEY_R -> rotateSelected((float) Math.toRadians(shift ? -15 : 15));
			case GLFW.GLFW_KEY_LEFT -> moveSelected(-step, 0, 0);
			case GLFW.GLFW_KEY_RIGHT -> moveSelected(step, 0, 0);
			case GLFW.GLFW_KEY_UP -> moveSelected(0, 0, -step);
			case GLFW.GLFW_KEY_DOWN -> moveSelected(0, 0, step);
			case GLFW.GLFW_KEY_PAGE_UP -> moveSelected(0, step * 0.5f, 0);
			case GLFW.GLFW_KEY_PAGE_DOWN -> moveSelected(0, -step * 0.5f, 0);
			case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> scaleSelected(1.1f);
			case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> scaleSelected(1f / 1.1f);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** World ray through a point of the viewport (UI coordinates). */
	private Vec3[] ray(float mx, float my) {
		UiRenderer r = engine.uiRenderer();
		float nx = mx / r.width() * 2f - 1f, ny = 1f - my / r.height() * 2f;
		Camera c = engine.camera();
		Vec3 near = c.invViewProj.transformPoint(new Vec3(nx, ny, -1f));
		Vec3 far = c.invViewProj.transformPoint(new Vec3(nx, ny, 1f));
		Vec3 dir = far.sub(near).normalize();
		return new Vec3[] {new Vec3(camPos), dir};
	}

	private Vec3 pickPoint(float mx, float my) {
		Vec3[] r = ray(mx, my);
		CollisionWorld.RayHit hit = engine.world().collision.raycast(r[0], r[1], 800f, false, null);
		return hit == null ? null : hit.point().copy();
	}

	private void click(float mx, float my) {
		if (brush.equals(SELECT)) {
			select(mx, my);
			return;
		}
		Vec3 p = pickPoint(mx, my);
		if (p == null) {
			flash(ui.tr("editor.nothing_under_cursor"));
			return;
		}
		pushUndo();
		if (brush.startsWith("marker:")) {
			String type = brush.substring(7);
			if (type.equals("spawn")) doc.markers.removeIf(m -> m.type().equals("spawn"));
			if (doc.markers.size() >= MapDocument.MAX_MARKERS) {
				flash(ui.tr("editor.limit"));
				return;
			}
			doc.markers.add(new MapDocument.Marker(type, p.x, p.y, p.z, camYaw));
			selectedMarker = doc.markers.size() - 1;
			selected = null;
		} else {
			if (runtime.instances().size() >= MapDocument.MAX_OBJECTS) {
				flash(ui.tr("editor.limit"));
				return;
			}
			selected = runtime.add(new MapDocument.Placement(brush, p.x, p.y, p.z, camYaw, 1f));
			selectedMarker = -1;
		}
		dirty = true;
	}

	private void select(float mx, float my) {
		Vec3[] r = ray(mx, my);
		MapRuntime.Instance best = null;
		float bestT = Float.MAX_VALUE;
		for (MapRuntime.Instance in : runtime.instances()) {
			for (RenderObject o : in.objects()) {
				float t = rayBox(r[0], r[1], o.bounds);
				if (t >= 0 && t < bestT) {
					bestT = t;
					best = in;
				}
			}
		}
		int bestMarker = -1;
		float bestPx = 26f;
		UiRenderer ur = engine.uiRenderer();
		for (int i = 0; i < doc.markers.size(); i++) {
			MapDocument.Marker m = doc.markers.get(i);
			float[] s = engine.camera().project(new Vec3(m.x(), m.y() + 1f, m.z()));
			if (s == null) continue;
			float d = (float) Math.hypot(s[0] * ur.width() - mx, (1f - s[1]) * ur.height() - my);
			if (d < bestPx) {
				bestPx = d;
				bestMarker = i;
			}
		}
		selectedMarker = bestMarker;
		selected = bestMarker >= 0 ? null : best;
	}

	private static float rayBox(Vec3 o, Vec3 d, Aabb b) {
		float tmin = 0, tmax = 1e9f;
		float[] os = {o.x, o.y, o.z}, ds = {d.x, d.y, d.z}, mn = {b.minX, b.minY, b.minZ}, mx = {b.maxX, b.maxY, b.maxZ};
		for (int i = 0; i < 3; i++) {
			if (Math.abs(ds[i]) < 1e-6f) {
				if (os[i] < mn[i] || os[i] > mx[i]) return -1;
				continue;
			}
			float t1 = (mn[i] - os[i]) / ds[i], t2 = (mx[i] - os[i]) / ds[i];
			tmin = Math.max(tmin, Math.min(t1, t2));
			tmax = Math.min(tmax, Math.max(t1, t2));
			if (tmin > tmax) return -1;
		}
		return tmin;
	}

	// ---------------------------------------------------------------- edits

	private void moveSelected(float dx, float dy, float dz) {
		// arrow keys move relative to the camera so "up" always pushes away from the viewer
		float sy = (float) Math.sin(camYaw), cy = (float) Math.cos(camYaw);
		float wx = dx * cy + dz * sy, wz = -dx * sy + dz * cy;
		if (selected != null) {
			pushUndo();
			var p = selected.placement;
			selected = runtime.replace(selected, new MapDocument.Placement(p.prop(), p.x() + wx, p.y() + dy, p.z() + wz, p.yaw(), p.scale()));
			dirty = true;
		} else if (selectedMarker >= 0) {
			pushUndo();
			var m = doc.markers.get(selectedMarker);
			doc.markers.set(selectedMarker, new MapDocument.Marker(m.type(), m.x() + wx, m.y() + dy, m.z() + wz, m.yaw()));
			dirty = true;
		}
	}

	private void rotateSelected(float a) {
		if (selected != null) {
			pushUndo();
			var p = selected.placement;
			selected = runtime.replace(selected, new MapDocument.Placement(p.prop(), p.x(), p.y(), p.z(), p.yaw() + a, p.scale()));
			dirty = true;
		} else if (selectedMarker >= 0) {
			pushUndo();
			var m = doc.markers.get(selectedMarker);
			doc.markers.set(selectedMarker, new MapDocument.Marker(m.type(), m.x(), m.y(), m.z(), m.yaw() + a));
			dirty = true;
		}
	}

	private void scaleSelected(float f) {
		if (selected == null) return;
		var p = selected.placement;
		float s = MathUtil.clamp(p.scale() * f, MapDocument.MIN_SCALE, MapDocument.MAX_SCALE);
		pushUndo();
		selected = runtime.replace(selected, new MapDocument.Placement(p.prop(), p.x(), p.y(), p.z(), p.yaw(), s));
		dirty = true;
	}

	private void duplicate() {
		if (selected == null) return;
		pushUndo();
		var p = selected.placement;
		selected = runtime.add(new MapDocument.Placement(p.prop(), p.x() + 1.5f, p.y(), p.z() + 1.5f, p.yaw(), p.scale()));
		dirty = true;
	}

	private void deleteSelected() {
		if (selected != null) {
			pushUndo();
			runtime.remove(selected);
			selected = null;
			dirty = true;
		} else if (selectedMarker >= 0) {
			pushUndo();
			doc.markers.remove(selectedMarker);
			selectedMarker = -1;
			dirty = true;
		}
	}

	private Snapshot snapshot() {
		return new Snapshot(runtime.placements(), new ArrayList<>(doc.markers));
	}

	private void pushUndo() {
		undo.push(snapshot());
		while (undo.size() > HISTORY) undo.removeLast();
		redo.clear();
	}

	private void restore(Snapshot s) {
		runtime.clear();
		for (MapDocument.Placement p : s.objects()) runtime.add(p);
		doc.markers.clear();
		doc.markers.addAll(s.markers());
		selected = null;
		selectedMarker = -1;
		dirty = true;
	}

	public void undo() {
		if (undo.isEmpty()) return;
		redo.push(snapshot());
		restore(undo.pop());
	}

	public void redo() {
		if (redo.isEmpty()) return;
		undo.push(snapshot());
		restore(redo.pop());
	}

	/** Places a prop or marker at a world position (used by scripted tests and the click handler). */
	public void placeAt(String what, Vec3 p) {
		String prev = brush;
		brush = what;
		pushUndo();
		if (what.startsWith("marker:")) {
			String type = what.substring(7);
			if (type.equals("spawn")) doc.markers.removeIf(m -> m.type().equals("spawn"));
			doc.markers.add(new MapDocument.Marker(type, p.x, p.y, p.z, 0));
		} else {
			runtime.add(new MapDocument.Placement(what, p.x, p.y, p.z, 0, 1f));
		}
		dirty = true;
		brush = prev;
	}

	private void syncDocument() {
		if (runtime == null) return;
		doc.objects.clear();
		doc.objects.addAll(runtime.placements());
	}

	public boolean save() {
		syncDocument();
		try {
			engine.maps().save(mapId, doc);
			dirty = false;
			flash(ui.tr("editor.saved"));
			return true;
		} catch (IOException | RuntimeException ex) {
			flash(ui.tr("editor.save_failed") + ": " + ex.getMessage());
			return false;
		}
	}

	public void testPlay() {
		syncDocument();
		if (doc.spawn() == null) {
			flash(ui.tr("editor.need_spawn"));
			return;
		}
		engine.playMap(mapId, doc, true);
	}

	private void flash(String s) {
		status = s;
		statusTime = 4f;
	}

	@Override
	public boolean onBack() {
		if (ui.hasOverlay()) return false;
		if (!dirty) {
			exit();
			return true;
		}
		Modal m = new Modal(ui.tr("editor.unsaved_title"));
		m.text(ui, ui.tr("editor.unsaved_body"));
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("editor.discard"), Button.Style.DANGER, () -> {
			m.close(ui);
			exit();
		});
		m.button(ui.tr("editor.save"), Button.Style.PRIMARY, () -> {
			m.close(ui);
			if (save()) exit();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
		return true;
	}

	private void exit() {
		engine.setWorldTimeScale(1f);
		engine.world().weather.setLocked(false);
		engine.closeMap();
		engine.screens().replaceAll(new UserMapsScreen(), true);
	}

	// ---------------------------------------------------------------- drawing

	private void drawGizmos() {
		DebugLines l = engine.renderer() == null ? null : engine.renderer().debugLines();
		if (l == null) return;
		for (int i = 0; i < doc.markers.size(); i++) {
			MapDocument.Marker m = doc.markers.get(i);
			int c = markerColor(m.type()) | (i == selectedMarker ? 0xFF000000 : 0xCC000000);
			l.circle(m.x(), m.y() + 0.05f, m.z(), i == selectedMarker ? 1.1f : 0.8f, c);
			l.line(m.x(), m.y(), m.z(), m.x(), m.y() + 2.2f, m.z(), c);
			l.line(m.x(), m.y() + 1.2f, m.z(), m.x() - (float) Math.sin(m.yaw()) * 1.2f, m.y() + 1.2f, m.z() - (float) Math.cos(m.yaw()) * 1.2f, c);
		}
		if (selected != null) for (RenderObject o : selected.objects()) l.box(o.bounds, 0xFFFFC857);
		if (hover != null && !brush.equals(SELECT)) {
			l.circle(hover.x, hover.y + 0.05f, hover.z, 0.6f, 0xFF7FE0FF);
			l.line(hover.x, hover.y, hover.z, hover.x, hover.y + 1.5f, hover.z, 0xFF7FE0FF);
		}
	}

	private static int markerColor(String type) {
		return switch (type) {
			case "spawn" -> 0x57E389;
			case "survivor" -> 0x7FB4FF;
			default -> 0xC17BFF;
		};
	}

	@Override
	public void renderExtra(UiRenderer r) {
		for (MapDocument.Marker m : doc.markers) {
			float[] s = engine.camera().project(new Vec3(m.x(), m.y() + 2.5f, m.z()));
			if (s == null || s[2] > 160f) continue;
			r.text(ui.tr("editor.marker." + m.type()), s[0] * r.width(), (1f - s[1]) * r.height(), FontWeight.SEMI_BOLD, 12, 0xEEFFFFFF, UiRenderer.Align.CENTER);
		}
		float y = r.height() - 34;
		r.blurPanel(282, y - 6, r.width() - 298, 34, 10, 0x88101614);
		String sel = selected != null ? selected.placement.prop() + String.format(Locale.ROOT, "  (%.1f, %.1f, %.1f)  ×%.2f", selected.placement.x(), selected.placement.y(),
				selected.placement.z(), selected.placement.scale())
				: selectedMarker >= 0 ? ui.tr("editor.marker." + doc.markers.get(selectedMarker).type()) : "";
		String text = statusTime > 0 ? status
				: ui.tr("editor.status", runtime == null ? 0 : runtime.instances().size(), doc.markers.size(), brush.isEmpty() ? ui.tr("editor.tool.select") : brush.replace("marker:", ""))
						+ (sel.isEmpty() ? "" : "  ·  " + sel);
		r.text(text, 296, y + 2, FontWeight.MEDIUM, 13, ui.theme().textSecondary);
		r.text(ui.tr("editor.help"), r.width() - 26, y + 2, FontWeight.MEDIUM, 12, ui.theme().textMuted, UiRenderer.Align.RIGHT);
	}
}
