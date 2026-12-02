package team.korscripterdev.mineofduty.screens;

import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.save.SaveManager;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.Modal;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.TextField;
import team.korscripterdev.mineofduty.util.SafePaths;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Save management: load, save (new or overwrite), rename, copy and delete slots. Corrupt slots are flagged. */
public final class SavesScreen extends OverlayScreen {
	public enum Mode { LOAD, SAVE, MANAGE }

	private final Mode mode;
	private String selected;
	private Label status;

	public SavesScreen(Mode mode) {
		this.mode = mode;
		panelWidth = 1000;
		panelHeight = 700;
	}

	@Override
	protected String titleKey() {
		return switch (mode) {
			case LOAD -> "saves.load_title";
			case SAVE -> "saves.save_title";
			default -> "saves.title";
		};
	}

	@Override
	protected void buildBody(Widget body) {
		Widget col = new Widget().layout(FlexLayout.column(10));
		col.fill(0);
		if (mode == Mode.SAVE) {
			Widget row = new Widget().layout(FlexLayout.row(10));
			row.prefH = 44;
			TextField name = new TextField(40, false).placeholder(ui.tr("saves.new_name"));
			name.grow = 1;
			row.add(name);
			row.add(new Button(ui.tr("saves.save_new"), () -> {
				String slot = SafePaths.sanitize(name.text().isBlank() ? "save_" + System.currentTimeMillis() / 1000 : name.text());
				save(slot);
			}).style(Button.Style.PRIMARY).icon(Icons.Icon.SAVE));
			col.add(row);
		}
		Widget list = new Widget().layout(FlexLayout.column(6));
		for (SaveManager.SlotInfo s : engine.saves().list()) list.add(new SlotRow(s));
		if (list.children().isEmpty()) list.add(new Label(ui.tr("saves.none")).color(ui.theme().textMuted));
		ScrollView sv = new ScrollView(list);
		sv.grow = 1;
		col.add(sv);
		Widget actions = new Widget().layout(FlexLayout.row(10));
		actions.prefH = 44;
		boolean has = selected != null;
		if (mode != Mode.SAVE) actions.add(enable(new Button(ui.tr("saves.load"), () -> {
			if (!engine.loadGame(selected)) status.setText(ui.tr("saves.load_failed"));
		}).style(Button.Style.PRIMARY), has));
		if (mode == Mode.SAVE) actions.add(enable(new Button(ui.tr("saves.overwrite"), () -> confirm(ui.tr("saves.overwrite_confirm"), () -> save(selected))).style(Button.Style.PRIMARY), has));
		actions.add(enable(new Button(ui.tr("saves.rename"), this::rename), has));
		actions.add(enable(new Button(ui.tr("saves.copy"), () -> {
			try {
				engine.saves().copy(selected, SafePaths.sanitize(selected + "_copy"));
			} catch (SaveManager.SaveException e) {
				status.setText(e.getMessage());
			}
			invalidate();
		}), has));
		actions.add(enable(new Button(ui.tr("saves.delete"), () -> confirm(ui.tr("saves.delete_confirm"), () -> {
			try {
				engine.saves().delete(selected);
			} catch (SaveManager.SaveException e) {
				status.setText(e.getMessage());
			}
			selected = null;
			invalidate();
		})).style(Button.Style.DANGER), has));
		col.add(actions);
		status = new Label("");
		status.color = ui.theme().warning;
		col.add(status);
		body.add(col);
	}

	private Button enable(Button b, boolean on) {
		b.enabled = on;
		return b;
	}

	private void save(String slot) {
		boolean ok = engine.saveGame(slot);
		status.setText(ui.tr(ok ? "saves.saved" : "saves.save_failed"));
		selected = slot;
		invalidate();
	}

	private void rename() {
		Modal m = new Modal(ui.tr("saves.rename"));
		TextField f = new TextField(40, false);
		f.setText(selected);
		m.content(f);
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("common.ok"), Button.Style.PRIMARY, () -> {
			try {
				engine.saves().rename(selected, SafePaths.sanitize(f.text()));
				selected = SafePaths.sanitize(f.text());
			} catch (SaveManager.SaveException e) {
				status.setText(e.getMessage());
			}
			m.close(ui);
			invalidate();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	private void confirm(String text, Runnable r) {
		Modal m = new Modal(ui.tr("common.confirm"));
		m.text(ui, text);
		m.button(ui.tr("common.cancel"), Button.Style.SECONDARY, () -> m.close(ui));
		m.button(ui.tr("common.ok"), Button.Style.DANGER, () -> {
			m.close(ui);
			r.run();
		});
		m.onCancel(() -> m.close(ui));
		m.open(ui);
	}

	private final class SlotRow extends Widget {
		private final SaveManager.SlotInfo info;

		SlotRow(SaveManager.SlotInfo info) {
			this.info = info;
			prefH = 64;
			focusable = true;
		}

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			return true;
		}

		@Override
		public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
			activate(ctx);
			return true;
		}

		@Override
		public void activate(UiContext ctx) {
			selected = info.slot();
			invalidate();
		}

		@Override
		protected void renderSelf(UiContext ctx, UiRenderer r) {
			Theme t = ctx.theme();
			boolean sel = info.slot().equals(selected);
			r.roundRect(x, y, w, h, 10, sel ? 0x33F5C77E : Theme.lerpColor(0x1AFFFFFF, 0x2AFFFFFF, hoverAnim.get()));
			if (sel) r.border(x, y, w, h, 10, 1.5f, t.accent);
			Icons.draw(r, info.corrupt() ? Icons.Icon.WARNING : Icons.Icon.SAVE, x + 30, y + h / 2, 20, info.corrupt() ? t.danger : t.textSecondary);
			r.text(info.slot(), x + 56, y + 8, FontWeight.SEMI_BOLD, 17, t.textPrimary);
			String when = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.ofEpochMilli(info.savedAt()).atZone(ZoneId.systemDefault()));
			long sec = (long) info.playSeconds();
			String meta = info.corrupt() ? ui.tr("saves.corrupt") : when + " · " + ui.tr("saves.playtime", sec / 3600, (sec / 60) % 60) + (info.location().isEmpty() ? "" : " · " + ui.tr(info.location()));
			r.text(meta, x + 56, y + 34, FontWeight.MEDIUM, 13, info.corrupt() ? t.danger : t.textMuted);
		}
	}
}
