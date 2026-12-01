package team.korscripterdev.mineofduty.ime;

/**
 * Dubeolsik (2-set) Hangul composition automaton. Feeds compatibility jamo one at a time and produces
 * committed text plus the syllable currently being composed (preedit), the way a native Korean IME does.
 * This runs on top of plain key events, which makes Korean input independent of the host OS IME.
 */
public final class HangulComposer {
	static final String CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
	static final String JUNG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
	static final String JONG = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";

	private static final String[][] VOWEL_COMBOS = {{"ㅗㅏ", "ㅘ"}, {"ㅗㅐ", "ㅙ"}, {"ㅗㅣ", "ㅚ"}, {"ㅜㅓ", "ㅝ"}, {"ㅜㅔ", "ㅞ"}, {"ㅜㅣ", "ㅟ"}, {"ㅡㅣ", "ㅢ"}};
	private static final String[][] FINAL_COMBOS = {{"ㄱㅅ", "ㄳ"}, {"ㄴㅈ", "ㄵ"}, {"ㄴㅎ", "ㄶ"}, {"ㄹㄱ", "ㄺ"}, {"ㄹㅁ", "ㄻ"}, {"ㄹㅂ", "ㄼ"}, {"ㄹㅅ", "ㄽ"},
			{"ㄹㅌ", "ㄾ"}, {"ㄹㅍ", "ㄿ"}, {"ㄹㅎ", "ㅀ"}, {"ㅂㅅ", "ㅄ"}};

	/** 0 = none; otherwise compatibility jamo characters. */
	private char cho, jung, jong;

	public boolean isComposing() {
		return cho != 0 || jung != 0;
	}

	public static boolean isVowel(char c) {
		return c >= 'ㅏ' && c <= 'ㅣ';
	}

	public static boolean isConsonant(char c) {
		return c >= 'ㄱ' && c <= 'ㅎ';
	}

	/**
	 * Feeds one jamo. Returns text that became final as a result (possibly empty); the in-progress
	 * syllable is available from {@link #preedit()}.
	 */
	public String input(char jamo) {
		if (isVowel(jamo)) return inputVowel(jamo);
		if (isConsonant(jamo)) return inputConsonant(jamo);
		String out = commit();
		return out + jamo;
	}

	private String inputConsonant(char c) {
		if (cho == 0 && jung == 0) {
			cho = c;
			return "";
		}
		if (cho != 0 && jung == 0) {
			String out = commit();
			cho = c;
			return out;
		}
		if (cho == 0) {
			// a lone vowel cannot take a final consonant
			String out = commit();
			cho = c;
			return out;
		}
		if (jong == 0) {
			if (JONG.indexOf(c) > 0) {
				jong = c;
				return "";
			}
			String out = commit();
			cho = c;
			return out;
		}
		char combined = combine(FINAL_COMBOS, jong, c);
		if (combined != 0) {
			jong = combined;
			return "";
		}
		String out = commit();
		cho = c;
		return out;
	}

	private String inputVowel(char v) {
		if (cho == 0 && jung == 0) {
			jung = v;
			return "";
		}
		if (cho != 0 && jung == 0) {
			jung = v;
			return "";
		}
		if (jong == 0) {
			char combined = combine(VOWEL_COMBOS, jung, v);
			if (combined != 0) {
				jung = combined;
				return "";
			}
			String out = commit();
			jung = v;
			return out;
		}
		// final consonant moves to the next syllable: 각 + ㅏ -> 가 + 가, 닭 + ㅏ -> 달 + 가
		char moved;
		char split = splitFinal(jong);
		if (split != 0) {
			moved = lastOfCombo(jong);
			jong = split;
		} else {
			moved = jong;
			jong = 0;
		}
		String out = commit();
		cho = moved;
		jung = v;
		return out;
	}

	/** Undoes the last jamo. Returns false when nothing was being composed (the caller deletes text instead). */
	public boolean backspace() {
		if (jong != 0) {
			char split = splitFinal(jong);
			jong = split;
			return true;
		}
		if (jung != 0) {
			char split = splitVowel(jung);
			jung = split;
			return true;
		}
		if (cho != 0) {
			cho = 0;
			return true;
		}
		return false;
	}

	/** Finalizes and returns the current syllable (or lone jamo). */
	public String commit() {
		String s = preedit();
		cho = jung = jong = 0;
		return s;
	}

	public void reset() {
		cho = jung = jong = 0;
	}

	public String preedit() {
		if (cho != 0 && jung != 0) {
			int c = CHO.indexOf(cho), j = JUNG.indexOf(jung), t = jong == 0 ? 0 : JONG.indexOf(jong);
			if (c >= 0 && j >= 0 && t >= 0) return String.valueOf((char) (0xAC00 + (c * 21 + j) * 28 + t));
		}
		if (cho != 0) return String.valueOf(cho);
		if (jung != 0) return String.valueOf(jung);
		return "";
	}

	private static char combine(String[][] table, char a, char b) {
		String key = "" + a + b;
		for (String[] e : table) if (e[0].equals(key)) return e[1].charAt(0);
		return 0;
	}

	private static char splitFinal(char combo) {
		for (String[] e : FINAL_COMBOS) if (e[1].charAt(0) == combo) return e[0].charAt(0);
		return 0;
	}

	private static char lastOfCombo(char combo) {
		for (String[] e : FINAL_COMBOS) if (e[1].charAt(0) == combo) return e[0].charAt(1);
		for (String[] e : VOWEL_COMBOS) if (e[1].charAt(0) == combo) return e[0].charAt(1);
		return combo;
	}

	private static char splitVowel(char combo) {
		for (String[] e : VOWEL_COMBOS) if (e[1].charAt(0) == combo) return e[0].charAt(0);
		return 0;
	}
}
