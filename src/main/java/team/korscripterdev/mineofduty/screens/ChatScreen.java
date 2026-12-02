package team.korscripterdev.mineofduty.screens;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.chat.ChatLog;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gui.Screen;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.TextField;

import java.util.List;

/**
 * Chat and developer console. Shows dialogue, system and command messages with timestamps; supports
 * Hangul input, search (prefix "?"), command history (Up/Down), Tab completion and click-to-copy.
 */
public final class ChatScreen extends Screen {
	private TextField field;
	private int historyIndex = -1;
	private List<String> completions = List.of();
	private int completionIndex;
	private ScrollView scroll;
	private String filter = "";

	@Override
	public boolean isOverlay() {
		return true;
	}

	@Override
	public boolean pausesGame() {
		return false;
	}

	@Override
	protected void build() {
		Widget box = new Widget().layout(FlexLayout.column(8));
		box.anchor(0, 1, 0, 1, 24, -24, 0, 0);
		box.prefW = Math.min(860, engine.uiRenderer().width() - 48);
		box.prefH = 420;
		Widget messages = new Widget().layout(FlexLayout.column(2));
		ChatLog log = engine.chatLog();
		boolean ts = engine.settings().ui.chatTimestamps;
		for (ChatLog.Message m : log.messages()) {
			if (!filter.isEmpty() && !m.text().toLowerCase().contains(filter) && !m.sender().toLowerCase().contains(filter)) continue;
			messages.add(new MessageLine(m, ts));
		}
		scroll = new ScrollView(messages);
		scroll.grow = 1;
		box.add(scroll);
		field = new TextField(240, false).placeholder(ui.tr("chat.placeholder"));
		field.onSubmit(this::submit);
		field.onChange(t -> completions = List.of());
		box.add(field);
		add(box);
		ui.setFocus(field);
	}

	@Override
	public void onOpen() {
		engine.chatLog().setLimit(engine.settings().ui.chatHistory);
	}

	private void submit(String text) {
		String t = text.trim();
		if (t.isEmpty()) {
			engine.screens().pop();
			return;
		}
		ChatLog log = engine.chatLog();
		log.remember(t);
		historyIndex = -1;
		if (t.startsWith("?")) {
			filter = t.substring(1).trim().toLowerCase();
		} else if (t.startsWith("/")) {
			log.add(ChatLog.Kind.PLAYER, ">", t);
			engine.console().execute(engine, t, log);
			filter = "";
		} else {
			log.add(ChatLog.Kind.PLAYER, ui.tr("chat.you"), t);
			var s = engine.session();
			if (s != null) {
				// companions nearby react to what you say
				var party = s.party();
				if (!party.isEmpty()) s.bark(party.get((int) (Math.abs(t.hashCode()) % party.size())), "player_spoke");
			}
		}
		field.setText("");
		invalidate();
		scroll.scrollToEnd();
	}

	@Override
	public void tick(float dt) {
		if (scroll != null && scroll.maxScroll() > 0 && historyIndex == -1 && ui.focused() == field) scroll.scrollTo(scroll.maxScroll());
	}

	@Override
	public boolean onUnhandledEvent(team.korscripterdev.mineofduty.input.InputSystem.Event e) {
		return false;
	}

	@Override
	public void onResume() {
		ui.setFocus(field);
	}

	/** Up/Down history and Tab completion are handled before the field consumes the keys. */
	@Override
	public boolean onKey(UiContext ctx, int key, int scancode, int action, int mods) {
		if (action == GLFW.GLFW_RELEASE) return false;
		List<String> history = engine.chatLog().history();
		if (key == GLFW.GLFW_KEY_UP && !history.isEmpty()) {
			historyIndex = historyIndex < 0 ? history.size() - 1 : Math.max(0, historyIndex - 1);
			field.setText(history.get(historyIndex));
			return true;
		}
		if (key == GLFW.GLFW_KEY_DOWN && historyIndex >= 0) {
			historyIndex++;
			if (historyIndex >= history.size()) {
				historyIndex = -1;
				field.setText("");
			} else field.setText(history.get(historyIndex));
			return true;
		}
		if (key == GLFW.GLFW_KEY_TAB) {
			if (completions.isEmpty()) {
				completions = engine.console().complete(engine, field.text());
				completionIndex = 0;
			} else {
				completionIndex = (completionIndex + 1) % completions.size();
			}
			if (!completions.isEmpty()) {
				List<String> keep = completions;
				field.setText(keep.get(completionIndex));
				completions = keep;
			}
			return true;
		}
		return false;
	}

	@Override
	public void renderExtra(UiRenderer r) {
		if (completions.size() > 1) {
			float x = 24, y = r.height() - 24 - 420 - 30;
			String line = String.join("   ", completions.subList(0, Math.min(8, completions.size())));
			r.roundRect(x, y, r.measure(line, FontWeight.MEDIUM, 13) + 20, 26, 6, 0xCC101614);
			r.text(line, x + 10, y + 4, FontWeight.MEDIUM, 13, ui.theme().textSecondary);
		}
	}

	@Override
	public void renderBackdrop(UiRenderer r) {
		float w = Math.min(860, r.width() - 48);
		r.blurPanel(16, r.height() - 24 - 420 - 8, w + 16, 436, 12, Theme.withAlpha(0xFF101614, engine.settings().ui.chatOpacity));
	}

	private final class MessageLine extends Label {
		private final ChatLog.Message msg;

		MessageLine(ChatLog.Message m, boolean ts) {
			super((ts ? String.format("[%02d:%02d] ", m.time().getHour(), m.time().getMinute()) : "") + (m.sender().isEmpty() ? "" : m.sender() + ": ") + m.text());
			this.msg = m;
			wrapping();
			size = 14;
			color = switch (m.kind()) {
				case ERROR -> 0xFFFF8A80;
				case COMMAND -> 0xFF9FD8E6;
				case PLAYER -> 0xFFF5C77E;
				case SYSTEM -> 0xFFB8C4BC;
				default -> 0xFFE8E4DA;
			};
			tooltip = ui.tr("chat.click_copy");
		}

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
			engine.host().setClipboard(msg.text());
			return true;
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			return true;
		}
	}
}
