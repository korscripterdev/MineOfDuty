package team.korscripterdev.mineofduty.chat;

import team.korscripterdev.mineofduty.dialogue.DialogueDirector;
import team.korscripterdev.mineofduty.gameplay.GameSession;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Message history of the chat/console window: spoken lines, system events, player input and command output. */
public final class ChatLog {
	public enum Kind { DIALOGUE, SYSTEM, PLAYER, COMMAND, ERROR }

	public record Message(LocalTime time, Kind kind, String sender, String text) {
	}

	private final List<Message> messages = new ArrayList<>();
	private final List<String> history = new ArrayList<>();
	private int syncedDialogue;
	private GameSession syncedSession;
	private int limit = 300;

	public void setLimit(int limit) {
		this.limit = Math.max(50, limit);
	}

	public void add(Kind kind, String sender, String text) {
		messages.add(new Message(LocalTime.now(), kind, sender, text));
		while (messages.size() > limit) messages.remove(0);
	}

	public List<Message> messages() {
		return messages;
	}

	public void remember(String input) {
		if (!input.isBlank() && (history.isEmpty() || !history.get(history.size() - 1).equals(input))) history.add(input);
		if (history.size() > 100) history.remove(0);
	}

	public List<String> history() {
		return history;
	}

	/** Mirrors new dialogue lines from the running session into the chat. */
	public void sync(GameSession s, boolean korean) {
		if (s != syncedSession) {
			syncedSession = s;
			syncedDialogue = s == null ? 0 : s.dialogue().log().size();
		}
		if (s == null) return;
		List<DialogueDirector.LogEntry> log = s.dialogue().log();
		if (syncedDialogue > log.size()) syncedDialogue = log.size();
		for (int i = syncedDialogue; i < log.size(); i++) {
			DialogueDirector.LogEntry e = log.get(i);
			add(Kind.DIALOGUE, korean ? e.speakerKo() : e.speakerEn(), korean ? e.ko() : e.en());
		}
		syncedDialogue = log.size();
	}
}
