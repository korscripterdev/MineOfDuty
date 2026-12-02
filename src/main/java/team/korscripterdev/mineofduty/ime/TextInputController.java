package team.korscripterdev.mineofduty.ime;

import org.lwjgl.glfw.GLFW;

/**
 * Drives a {@link TextEditBuffer} from raw key and character events, including Korean composition.
 *
 * <p>In Korean mode letter keys go through {@link HangulComposer} and their character events are
 * swallowed. Hangul delivered by an operating-system IME (macOS, Linux, or Windows when its IME could not
 * be detached) is inserted as committed text; when that happens while the internal composer is also
 * active, the controller switches to "OS IME" mode to avoid entering the same syllable twice.
 */
public final class TextInputController {
	private final ImeState ime;
	private final HangulComposer composer = new HangulComposer();
	private TextEditBuffer buffer;
	private final TextEditBuffer.Clipboard clipboard;

	public TextInputController(ImeState ime, TextEditBuffer.Clipboard clipboard) {
		this.ime = ime;
		this.clipboard = clipboard;
	}

	public void attach(TextEditBuffer b) {
		if (buffer != null && buffer != b) finishComposition();
		buffer = b;
	}

	public void detach() {
		finishComposition();
		buffer = null;
	}

	public TextEditBuffer buffer() {
		return buffer;
	}

	public HangulComposer composer() {
		return composer;
	}

	public void finishComposition() {
		if (buffer != null && composer.isComposing()) buffer.insert(composer.commit());
		composer.reset();
		if (buffer != null) buffer.setComposition("");
	}

	/** Returns true when the key was consumed by text editing. Enter/Escape/Tab are left to the caller. */
	public boolean onKey(int key, int scancode, int action, int mods) {
		if (buffer == null || action == GLFW.GLFW_RELEASE) return false;
		boolean ctrl = (mods & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
		boolean shift = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
		boolean alt = (mods & GLFW.GLFW_MOD_ALT) != 0;
		if (ImeState.isToggleKey(key, scancode, mods)) {
			finishComposition();
			ime.toggle();
			return true;
		}
		if (ctrl && !alt) {
			finishComposition();
			switch (key) {
				case GLFW.GLFW_KEY_A -> buffer.selectAll();
				case GLFW.GLFW_KEY_C -> buffer.copy(clipboard);
				case GLFW.GLFW_KEY_X -> buffer.cut(clipboard);
				case GLFW.GLFW_KEY_V -> buffer.paste(clipboard);
				case GLFW.GLFW_KEY_Z -> {
					if (shift) buffer.redo();
					else buffer.undo();
				}
				case GLFW.GLFW_KEY_Y -> buffer.redo();
				case GLFW.GLFW_KEY_LEFT -> buffer.moveLeft(true, shift);
				case GLFW.GLFW_KEY_RIGHT -> buffer.moveRight(true, shift);
				case GLFW.GLFW_KEY_BACKSPACE -> buffer.backspace(true);
				case GLFW.GLFW_KEY_DELETE -> buffer.delete(true);
				default -> {
					return false;
				}
			}
			return true;
		}
		if (ime.isKorean() && !ime.osImeDetected() && !alt) {
			char j = DubeolsikLayout.jamo(key, shift ^ capsLock(mods));
			if (j != 0) {
				String done = composer.input(j);
				if (!done.isEmpty()) buffer.insert(done);
				buffer.setComposition(composer.preedit());
				return true;
			}
		}
		switch (key) {
			case GLFW.GLFW_KEY_BACKSPACE -> {
				if (composer.isComposing()) {
					composer.backspace();
					buffer.setComposition(composer.preedit());
				} else {
					buffer.backspace(false);
				}
			}
			case GLFW.GLFW_KEY_DELETE -> {
				finishComposition();
				buffer.delete(false);
			}
			case GLFW.GLFW_KEY_LEFT -> {
				finishComposition();
				buffer.moveLeft(false, shift);
			}
			case GLFW.GLFW_KEY_RIGHT -> {
				finishComposition();
				buffer.moveRight(false, shift);
			}
			case GLFW.GLFW_KEY_UP -> {
				if (!buffer.isMultiline()) return false;
				finishComposition();
				buffer.lineUpDown(-1, shift);
			}
			case GLFW.GLFW_KEY_DOWN -> {
				if (!buffer.isMultiline()) return false;
				finishComposition();
				buffer.lineUpDown(1, shift);
			}
			case GLFW.GLFW_KEY_HOME -> {
				finishComposition();
				buffer.home(shift);
			}
			case GLFW.GLFW_KEY_END -> {
				finishComposition();
				buffer.end(shift);
			}
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				finishComposition();
				if (buffer.isMultiline() && !ctrl) {
					buffer.insert("\n");
					return true;
				}
				return false;
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private static boolean capsLock(int mods) {
		return (mods & GLFW.GLFW_MOD_CAPS_LOCK) != 0;
	}

	/** Character events (committed text from the OS keyboard layout or IME). */
	public boolean onChar(int codepoint) {
		if (buffer == null) return false;
		if (isHangul(codepoint)) {
			if (composer.isComposing()) {
				// The OS IME is composing too: drop the duplicate internal syllable and trust the OS.
				composer.reset();
				ime.markOsImeDetected();
			}
			buffer.setComposition("");
			buffer.insert(new String(Character.toChars(codepoint)));
			return true;
		}
		if (ime.isKorean() && !ime.osImeDetected() && DubeolsikLayout.jamo((char) codepoint) != 0 && codepoint < 128) {
			return true; // already handled by the key event
		}
		finishComposition();
		buffer.insert(new String(Character.toChars(codepoint)));
		return true;
	}

	static boolean isHangul(int cp) {
		return (cp >= 0xAC00 && cp <= 0xD7A3) || (cp >= 0x3131 && cp <= 0x318E) || (cp >= 0x1100 && cp <= 0x11FF);
	}
}
