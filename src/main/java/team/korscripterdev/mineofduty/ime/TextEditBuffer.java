package team.korscripterdev.mineofduty.ime;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Editable text with a cursor, selection, undo/redo and an IME composition overlay. Indices are UTF-16
 * offsets but cursor movement always steps over whole code points (surrogate pairs stay intact).
 */
public final class TextEditBuffer {
	public interface Clipboard {
		String get();

		void set(String text);
	}

	private record Snapshot(String text, int cursor, int anchor) {
	}

	private final StringBuilder text = new StringBuilder();
	private int cursor;
	private int anchor;
	private final int maxLength;
	private final boolean multiline;
	private final Deque<Snapshot> undo = new ArrayDeque<>();
	private final Deque<Snapshot> redo = new ArrayDeque<>();
	private String composition = "";
	private boolean lastWasTyping;

	public TextEditBuffer(int maxLength, boolean multiline) {
		this.maxLength = maxLength;
		this.multiline = multiline;
	}

	public String text() {
		return text.toString();
	}

	/** Text with the in-progress IME composition inserted at the cursor (what the user sees). */
	public String displayText() {
		if (composition.isEmpty()) return text.toString();
		return new StringBuilder(text).insert(cursor, composition).toString();
	}

	public String composition() {
		return composition;
	}

	public void setComposition(String c) {
		composition = c == null ? "" : c;
	}

	public int cursor() {
		return cursor;
	}

	public int selectionStart() {
		return Math.min(cursor, anchor);
	}

	public int selectionEnd() {
		return Math.max(cursor, anchor);
	}

	public boolean hasSelection() {
		return cursor != anchor;
	}

	public boolean isMultiline() {
		return multiline;
	}

	public void setText(String s) {
		snapshot(false);
		text.setLength(0);
		text.append(filter(s));
		cursor = anchor = text.length();
	}

	public void clear() {
		setText("");
		undo.clear();
		redo.clear();
	}

	private String filter(String s) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '\r') continue;
			if (c == '\n' && !multiline) {
				sb.append(' ');
				continue;
			}
			if (c == '\t') {
				sb.append("    ");
				continue;
			}
			if (Character.isISOControl(c) && c != '\n') continue;
			sb.append(c);
		}
		return sb.toString();
	}

	/** Inserts committed text, replacing the selection. Consecutive typing is grouped into one undo step. */
	public void insert(String s) {
		String f = filter(s);
		if (f.isEmpty()) return;
		snapshot(true);
		deleteSelectionRaw();
		int room = maxLength - text.length();
		if (room <= 0) return;
		if (f.length() > room) {
			f = f.substring(0, room);
			if (!f.isEmpty() && Character.isHighSurrogate(f.charAt(f.length() - 1))) f = f.substring(0, f.length() - 1);
		}
		text.insert(cursor, f);
		cursor += f.length();
		anchor = cursor;
	}

	public void backspace(boolean word) {
		snapshot(false);
		if (hasSelection()) {
			deleteSelectionRaw();
			return;
		}
		if (cursor == 0) return;
		int to = word ? wordLeft(cursor) : prevCodePoint(cursor);
		text.delete(to, cursor);
		cursor = anchor = to;
	}

	public void delete(boolean word) {
		snapshot(false);
		if (hasSelection()) {
			deleteSelectionRaw();
			return;
		}
		if (cursor >= text.length()) return;
		int to = word ? wordRight(cursor) : nextCodePoint(cursor);
		text.delete(cursor, to);
	}

	private void deleteSelectionRaw() {
		if (!hasSelection()) return;
		int a = selectionStart(), b = selectionEnd();
		text.delete(a, b);
		cursor = anchor = a;
	}

	public void moveLeft(boolean word, boolean select) {
		lastWasTyping = false;
		if (!select && hasSelection()) {
			cursor = anchor = selectionStart();
			return;
		}
		cursor = word ? wordLeft(cursor) : prevCodePoint(cursor);
		if (!select) anchor = cursor;
	}

	public void moveRight(boolean word, boolean select) {
		lastWasTyping = false;
		if (!select && hasSelection()) {
			cursor = anchor = selectionEnd();
			return;
		}
		cursor = word ? wordRight(cursor) : nextCodePoint(cursor);
		if (!select) anchor = cursor;
	}

	public void home(boolean select) {
		lastWasTyping = false;
		int ls = multiline ? text.lastIndexOf("\n", cursor - 1) + 1 : 0;
		cursor = ls;
		if (!select) anchor = cursor;
	}

	public void end(boolean select) {
		lastWasTyping = false;
		int le = multiline ? text.indexOf("\n", cursor) : -1;
		cursor = le < 0 ? text.length() : le;
		if (!select) anchor = cursor;
	}

	/** Vertical movement for multi-line buffers; keeps the column where possible. */
	public void lineUpDown(int dir, boolean select) {
		if (!multiline) return;
		int lineStart = text.lastIndexOf("\n", cursor - 1) + 1;
		int col = cursor - lineStart;
		int target;
		if (dir < 0) {
			if (lineStart == 0) target = 0;
			else {
				int prevStart = text.lastIndexOf("\n", lineStart - 2) + 1;
				target = Math.min(prevStart + col, lineStart - 1);
			}
		} else {
			int lineEnd = text.indexOf("\n", cursor);
			if (lineEnd < 0) target = text.length();
			else {
				int nextEnd = text.indexOf("\n", lineEnd + 1);
				if (nextEnd < 0) nextEnd = text.length();
				target = Math.min(lineEnd + 1 + col, nextEnd);
			}
		}
		cursor = target;
		if (!select) anchor = cursor;
	}

	public void setCursor(int pos, boolean select) {
		cursor = Math.max(0, Math.min(text.length(), pos));
		if (cursor > 0 && cursor < text.length() && Character.isLowSurrogate(text.charAt(cursor))) cursor--;
		if (!select) anchor = cursor;
	}

	public void selectAll() {
		anchor = 0;
		cursor = text.length();
	}

	public String selectedText() {
		return text.substring(selectionStart(), selectionEnd());
	}

	public void copy(Clipboard cb) {
		if (hasSelection()) cb.set(selectedText());
	}

	public void cut(Clipboard cb) {
		if (!hasSelection()) return;
		cb.set(selectedText());
		snapshot(false);
		deleteSelectionRaw();
	}

	public void paste(Clipboard cb) {
		String s = cb.get();
		if (s == null || s.isEmpty()) return;
		lastWasTyping = false;
		insert(s);
		lastWasTyping = false;
	}

	public boolean undo() {
		if (undo.isEmpty()) return false;
		redo.push(new Snapshot(text.toString(), cursor, anchor));
		restore(undo.pop());
		lastWasTyping = false;
		return true;
	}

	public boolean redo() {
		if (redo.isEmpty()) return false;
		undo.push(new Snapshot(text.toString(), cursor, anchor));
		restore(redo.pop());
		lastWasTyping = false;
		return true;
	}

	private void restore(Snapshot s) {
		text.setLength(0);
		text.append(s.text);
		cursor = Math.min(s.cursor, text.length());
		anchor = Math.min(s.anchor, text.length());
	}

	private void snapshot(boolean typing) {
		if (typing && lastWasTyping) return;
		undo.push(new Snapshot(text.toString(), cursor, anchor));
		if (undo.size() > 200) undo.removeLast();
		redo.clear();
		lastWasTyping = typing;
	}

	private int prevCodePoint(int i) {
		return i <= 0 ? 0 : text.offsetByCodePoints(i, -1);
	}

	private int nextCodePoint(int i) {
		return i >= text.length() ? text.length() : text.offsetByCodePoints(i, 1);
	}

	private int wordLeft(int i) {
		int p = i;
		while (p > 0 && Character.isWhitespace(text.charAt(p - 1))) p--;
		while (p > 0 && !Character.isWhitespace(text.charAt(p - 1))) p--;
		return p;
	}

	private int wordRight(int i) {
		int p = i, n = text.length();
		while (p < n && !Character.isWhitespace(text.charAt(p))) p++;
		while (p < n && Character.isWhitespace(text.charAt(p))) p++;
		return p;
	}
}
