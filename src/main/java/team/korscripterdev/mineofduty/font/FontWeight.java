package team.korscripterdev.mineofduty.font;

/** Pretendard weights bundled with the game, from Thin (100) to Black (900). */
public enum FontWeight {
	THIN(100, "Thin"),
	EXTRA_LIGHT(200, "ExtraLight"),
	LIGHT(300, "Light"),
	REGULAR(400, "Regular"),
	MEDIUM(500, "Medium"),
	SEMI_BOLD(600, "SemiBold"),
	BOLD(700, "Bold"),
	EXTRA_BOLD(800, "ExtraBold"),
	BLACK(900, "Black");

	public final int value;
	public final String fileSuffix;

	FontWeight(int value, String fileSuffix) {
		this.value = value;
		this.fileSuffix = fileSuffix;
	}

	public String resourcePath() {
		return "fonts/Pretendard-" + fileSuffix + ".ttf";
	}

	public static FontWeight nearest(int value) {
		FontWeight best = REGULAR;
		for (FontWeight w : values()) if (Math.abs(w.value - value) < Math.abs(best.value - value)) best = w;
		return best;
	}
}
