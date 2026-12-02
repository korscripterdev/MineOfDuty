package team.korscripterdev.mineofduty.ime;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextEditBufferTest {
	private static final class MemClipboard implements TextEditBuffer.Clipboard {
		String value = "";

		@Override
		public String get() {
			return value;
		}

		@Override
		public void set(String s) {
			value = s;
		}
	}

	@Test
	void insertMoveAndDelete() {
		TextEditBuffer b = new TextEditBuffer(100, false);
		b.insert("hello world");
		b.moveLeft(true, false);
		b.insert("big ");
		assertEquals("hello big world", b.text());
		b.end(false);
		b.backspace(true);
		assertEquals("hello big ", b.text());
	}

	@Test
	void respectsMaxLengthAndSingleLine() {
		TextEditBuffer b = new TextEditBuffer(5, false);
		b.insert("abc\ndefgh");
		assertTrue(b.text().length() <= 5);
		assertFalse(b.text().contains("\n"));
	}

	@Test
	void consecutiveTypingIsOneUndoStep() {
		TextEditBuffer b = new TextEditBuffer(100, false);
		b.insert("abc");
		b.insert("def");
		assertTrue(b.undo());
		assertEquals("", b.text());
		assertTrue(b.redo());
		assertEquals("abcdef", b.text());
	}

	@Test
	void deletionIsSeparateUndoStep() {
		TextEditBuffer b = new TextEditBuffer(100, false);
		b.insert("abc");
		b.backspace(false);
		assertEquals("ab", b.text());
		assertTrue(b.undo());
		assertEquals("abc", b.text());
		assertTrue(b.redo());
		assertEquals("ab", b.text());
	}

	@Test
	void clipboardCutPaste() {
		MemClipboard cb = new MemClipboard();
		TextEditBuffer b = new TextEditBuffer(100, false);
		b.insert("한글 입력");
		b.selectAll();
		b.cut(cb);
		assertEquals("", b.text());
		assertEquals("한글 입력", cb.value);
		b.paste(cb);
		b.paste(cb);
		assertEquals("한글 입력한글 입력", b.text());
	}
}
