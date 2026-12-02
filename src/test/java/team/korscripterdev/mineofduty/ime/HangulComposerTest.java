package team.korscripterdev.mineofduty.ime;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HangulComposerTest {
	private static String type(String keys) {
		HangulComposer c = new HangulComposer();
		StringBuilder out = new StringBuilder();
		for (char k : keys.toCharArray()) {
			char j = DubeolsikLayout.jamo(k);
			out.append(j == 0 ? c.commit() + k : c.input(j));
		}
		return out.append(c.commit()).toString();
	}

	@Test
	void composesSimpleSyllables() {
		assertEquals("한글", type("gksrmf"));
		assertEquals("안녕하세요", type("dkssudgktpdy"));
	}

	@Test
	void finalConsonantMovesToNextSyllable() {
		assertEquals("가나", type("rksk"));
		assertEquals("읽어", type("dlfrdj"));
	}

	@Test
	void compoundVowelsAndTenseConsonants() {
		assertEquals("왜", type("dho"));
		assertEquals("까", type("Rk"));
		assertEquals("의사", type("dmltk"));
	}

	@Test
	void spaceCommitsComposition() {
		assertEquals("한 글", type("gks rmf"));
	}

	@Test
	void backspaceRemovesOneJamoAtATime() {
		HangulComposer c = new HangulComposer();
		for (char k : "gks".toCharArray()) c.input(DubeolsikLayout.jamo(k));
		assertEquals("한", c.preedit());
		assertTrue(c.backspace());
		assertEquals("하", c.preedit());
		assertTrue(c.backspace());
		assertEquals("ㅎ", c.preedit());
		assertTrue(c.backspace());
		assertFalse(c.isComposing());
	}
}
