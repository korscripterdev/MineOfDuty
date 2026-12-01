package team.korscripterdev.mineofduty.font;

import java.util.ArrayList;
import java.util.List;

/**
 * Line breaking for UI text. Latin text breaks at spaces; Hangul and CJK may break between any two
 * syllables, matching Korean typesetting conventions. Explicit newlines always break.
 */
public final class TextLayout {
	public record Line(int start, int end, float width) {
	}

	public interface Measurer {
		float width(CharSequence s, int start, int end);
	}

	private TextLayout() {
	}

	public static List<Line> wrap(String text, float maxWidth, Measurer m) {
		List<Line> lines = new ArrayList<>();
		int lineStart = 0;
		int n = text.length();
		while (lineStart <= n) {
			int nl = text.indexOf('\n', lineStart);
			int paraEnd = nl < 0 ? n : nl;
			wrapParagraph(text, lineStart, paraEnd, maxWidth, m, lines);
			if (nl < 0) break;
			lineStart = nl + 1;
		}
		return lines;
	}

	private static void wrapParagraph(String t, int start, int end, float maxWidth, Measurer m, List<Line> out) {
		if (start >= end) {
			out.add(new Line(start, start, 0));
			return;
		}
		int lineStart = start;
		while (lineStart < end) {
			if (maxWidth <= 0 || m.width(t, lineStart, end) <= maxWidth) {
				out.add(new Line(lineStart, end, m.width(t, lineStart, end)));
				return;
			}
			int lastBreak = -1;
			int i = lineStart;
			int fit = lineStart;
			while (i < end) {
				int cp = t.codePointAt(i);
				int next = i + Character.charCount(cp);
				if (m.width(t, lineStart, next) > maxWidth) break;
				fit = next;
				if (cp == ' ') lastBreak = next;
				else if (isBreakableScript(cp) && next < end) lastBreak = next;
				i = next;
			}
			int breakAt;
			if (lastBreak > lineStart) breakAt = lastBreak;
			else if (fit > lineStart) breakAt = fit;
			else breakAt = lineStart + Character.charCount(t.codePointAt(lineStart));
			int visibleEnd = breakAt;
			while (visibleEnd > lineStart && t.charAt(visibleEnd - 1) == ' ') visibleEnd--;
			out.add(new Line(lineStart, visibleEnd, m.width(t, lineStart, visibleEnd)));
			lineStart = breakAt;
			while (lineStart < end && t.charAt(lineStart) == ' ') lineStart++;
		}
	}

	/** Hangul syllables/jamo and CJK ideographs allow a break after them. */
	static boolean isBreakableScript(int cp) {
		return (cp >= 0xAC00 && cp <= 0xD7A3) || (cp >= 0x1100 && cp <= 0x11FF) || (cp >= 0x3130 && cp <= 0x318F) || (cp >= 0x4E00 && cp <= 0x9FFF) || (cp >= 0x3040 && cp <= 0x30FF);
	}
}
