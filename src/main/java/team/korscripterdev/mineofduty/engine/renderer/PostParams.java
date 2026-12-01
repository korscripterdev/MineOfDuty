package team.korscripterdev.mineofduty.engine.renderer;

/**
 * Per-frame post-processing parameters controlled by gameplay, cinematics and the ending
 * (depth of field focus, grading, fades and screen flashes).
 */
public final class PostParams {
	public boolean dof;
	public float focusDistance = 10f;
	public float focusRange = 8f;
	public float maxBlur = 10f;
	public float saturation = 1f;
	public float contrast = 1.04f;
	public float warmth = 0.05f;
	public float fadeToBlack;
	public float flash;
	public float liftR, liftG, liftB;
	public float gainR = 1f, gainG = 1f, gainB = 1f;
	/** Extra vignette from damage or infection (0..1). */
	public float extraVignette;

	public void reset() {
		dof = false;
		focusDistance = 10f;
		focusRange = 8f;
		maxBlur = 10f;
		saturation = 1f;
		contrast = 1.04f;
		warmth = 0.05f;
		fadeToBlack = 0f;
		flash = 0f;
		liftR = liftG = liftB = 0f;
		gainR = gainG = gainB = 1f;
		extraVignette = 0f;
	}
}
