package team.korscripterdev.mineofduty.editor;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.screens.OverlayScreen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.Modal;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.TextField;

import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** Lists the user's maps: create, edit, play and delete them. */
public final class UserMapsScreen extends OverlayScreen {
	private String error = "";

	@Override
	protected String titleKey() {
		return "maps.title";
	}

	@Override
	public boolean showsWorld() {
		return true;
	}

	@Override
	public void onOpen() {
		engine.setCameraDriver(new team.korscripterdev.mineofduty.menu.MenuScene(engine.world(), engine.world().infection() < 0.5f));
	}

	@Override
	protected void buildBody(Widget body) {
		body.layout(FlexLayout.column(12));
		Widget bar = row(10);
		Button create = new Button(ui.tr("maps.new"), this::newMap).style(Button.Style.PRIMARY).icon(Icons.Icon.PLUS);
		bar.add(create);
		Label folder = new Label(ui.tr("maps.folder", engine.paths().maps().toString())).color(ui.theme().textMuted);
		folder.grow(1);
		bar.add(folder);
		body.add(bar);
		if (!error.isEmpty()) body.add(new Label(error).color(ui.theme().danger).wrapping());
		Widget list = column(8);
		List<MapStore.Entry> entries = engine.maps().list();
		if (entries.isEmpty()) list.add(new Label(ui.tr("maps.none")).color(ui.theme().textMuted).wrapping());
		DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
		for (MapStore.Entry e : entries) {
			Widget r = row(8);
			r.padding(12, 8);
			Widget info = column(2);
			info.grow(1);
			info.add(new Label(e.name()).style(FontWeight.SEMI_BOLD, 16));
			info.add(new Label(e.valid() ? ui.tr("maps.info", e.objects(), df.format(new Date(e.modified()))) : ui.tr("maps.invalid", e.problem()))
					.color(e.valid() ? ui.theme().textMuted : ui.theme().danger).wrapping());
			r.add(info);
			Button play = new Button(ui.tr("maps.play"), () -> play(e.id())).style(Button.Style.PRIMARY).icon(Icons.Icon.PLAY);
			play.enabled = e.valid();
			Button edit = new Button(ui.tr("maps.edit"), () -> edit(e.id())).style(Button.Style.SECONDARY).icon(Icons.Icon.EDIT);
			edit.enabled = e.valid();
			r.add(play);
			r.add(edit);
			r.add(new Button(ui.tr("saves.delete"), () -> delete(e)).style(Button.Style.GHOST).icon(Icons.Icon.TRASH));
			list.add(r);
		}
		ScrollView sv = new ScrollView(list);
		sv.grow(1);
		body.add(sv);
	}

	private void newMap() {
		Modal m = new Modal(ui.tr("maps.new"));
		TextField name = new TextField(64, false).placeholder(ui.tr("editor.map_name"));
		m.content(name);
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("maps.create"), Button.Style.PRIMARY, () -> {
			String display = name.text().strip();
			if (display.isEmpty()) display = ui.tr("maps.untitled");
			MapDocument d = new MapDocument();
			d.name = display;
			d.author = team.korscripterdev.mineofduty.MineOfDuty.AUTHOR;
			String id = engine.maps().freeId(display);
			m.close(ui);
			engine.openEditor(id, d);
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
		ui.setFocus(name);
	}

	private MapDocument load(String id) {
		try {
			return engine.maps().load(id);
		} catch (IOException | RuntimeException ex) {
			error = ui.tr("maps.load_failed", ex.getMessage());
			invalidate();
			return null;
		}
	}

	private void edit(String id) {
		MapDocument d = load(id);
		if (d != null) engine.openEditor(id, d);
	}

	private void play(String id) {
		MapDocument d = load(id);
		if (d == null) return;
		if (d.spawn() == null) {
			error = ui.tr("editor.need_spawn");
			invalidate();
			return;
		}
		engine.playMap(id, d, false);
	}

	private void delete(MapStore.Entry e) {
		Modal m = new Modal(ui.tr("maps.delete_title"));
		m.text(ui, ui.tr("maps.delete_body", e.name()));
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("saves.delete"), Button.Style.DANGER, () -> {
			m.close(ui);
			try {
				engine.maps().delete(e.id());
				error = "";
			} catch (IOException ex) {
				error = ex.getMessage();
			}
			invalidate();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	@Override
	public boolean onBack() {
		engine.screens().replaceAll(new team.korscripterdev.mineofduty.menu.MainMenuScreen(), true);
		return true;
	}
}
