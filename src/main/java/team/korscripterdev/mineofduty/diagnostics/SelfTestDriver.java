package team.korscripterdev.mineofduty.diagnostics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.korscripterdev.mineofduty.core.GameEngine;
import team.korscripterdev.mineofduty.util.AtomicFiles;
import team.korscripterdev.mineofduty.util.Json;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * In-game integration test runner (enabled with {@code -Dmineofduty.selftest=true}). It drives the real
 * game through scripted scenarios on the real GPU, records pass/fail checks, captures screenshots and
 * writes a JSON report before quitting. Scenarios are registered by {@link SelfTestScenarios}.
 */
public final class SelfTestDriver {
	private static final Logger LOG = LoggerFactory.getLogger("MineOfDuty/SelfTest");

	public record Check(String name, boolean passed, String detail) {
	}

	private interface Step {
		/** Returns true when the step is finished. */
		boolean run(GameEngine e);
	}

	private final GameEngine engine;
	private final List<Step> steps = new ArrayList<>();
	private final List<Check> checks = new ArrayList<>();
	private final List<String> screenshots = new ArrayList<>();
	private int index;
	private int waitFrames;
	private boolean finished;
	private String pendingShot;
	private final long startNanos = System.nanoTime();
	private int stepFrames;
	private static final int STEP_TIMEOUT_FRAMES = 60 * 120;

	private final List<Consumer<GameEngine>> everyFrame = new ArrayList<>();

	public SelfTestDriver(GameEngine engine) {
		this.engine = engine;
	}

	public static boolean enabled() {
		return Boolean.getBoolean("mineofduty.selftest");
	}

	// ---------------------------------------------------------------- script building

	public SelfTestDriver waitUntil(String what, BooleanSupplier cond) {
		steps.add(e -> {
			if (cond.getAsBoolean()) return true;
			if (stepFrames > STEP_TIMEOUT_FRAMES) {
				check("timeout: " + what, false, "condition not reached in time");
				return true;
			}
			return false;
		});
		return this;
	}

	public SelfTestDriver frames(int n) {
		steps.add(e -> {
			if (waitFrames == 0) waitFrames = n;
			return --waitFrames <= 0;
		});
		return this;
	}

	/** Waits for wall-clock seconds (the game keeps running). */
	public SelfTestDriver seconds(float secs) {
		long[] until = {0};
		steps.add(e -> {
			if (until[0] == 0) until[0] = System.nanoTime() + (long) (secs * 1e9);
			if (System.nanoTime() < until[0]) return false;
			until[0] = 0;
			return true;
		});
		return this;
	}

	/**
	 * Runs {@code action} every frame until {@code done} holds (records a failed check on timeout).
	 */
	public SelfTestDriver repeatUntil(String what, Consumer<GameEngine> action, BooleanSupplier done, float timeoutSeconds) {
		long[] until = {0};
		steps.add(e -> {
			if (until[0] == 0) until[0] = System.nanoTime() + (long) (timeoutSeconds * 1e9);
			try {
				if (done.getAsBoolean()) {
					until[0] = 0;
					return true;
				}
				action.accept(e);
			} catch (Throwable t) {
				LOG.error("Self-test loop failed: {}", what, t);
				check("loop: " + what, false, CrashHandler.summary(t));
				until[0] = 0;
				return true;
			}
			if (System.nanoTime() > until[0]) {
				check("timeout: " + what, false, "not reached within " + timeoutSeconds + " s");
				until[0] = 0;
				return true;
			}
			return false;
		});
		return this;
	}

	/** Waits until the condition holds, failing the named check on timeout instead of hanging. */
	public SelfTestDriver waitFor(String what, BooleanSupplier cond, float timeoutSeconds) {
		return repeatUntil(what, e -> {
		}, cond, timeoutSeconds);
	}

	public SelfTestDriver run(String what, Consumer<GameEngine> action) {
		steps.add(e -> {
			try {
				action.accept(e);
			} catch (Throwable t) {
				LOG.error("Self-test action failed: {}", what, t);
				check("action: " + what, false, CrashHandler.summary(t));
			}
			return true;
		});
		return this;
	}

	public SelfTestDriver expect(String name, BooleanSupplier cond) {
		steps.add(e -> {
			boolean ok;
			String detail = "";
			try {
				ok = cond.getAsBoolean();
			} catch (Throwable t) {
				ok = false;
				detail = CrashHandler.summary(t);
			}
			check(name, ok, detail);
			return true;
		});
		return this;
	}

	/** Registers an action that runs every frame from this point of the script on. */
	public SelfTestDriver everyFrame(Consumer<GameEngine> action) {
		steps.add(e -> {
			everyFrame.add(action);
			return true;
		});
		return this;
	}

	/** Like {@link #expect} but records {@code detail} (e.g. the actual value) with the result. */
	public SelfTestDriver expect(String name, BooleanSupplier cond, java.util.function.Supplier<String> detail) {
		steps.add(e -> {
			boolean ok;
			String d;
			try {
				ok = cond.getAsBoolean();
				d = detail.get();
			} catch (Throwable t) {
				ok = false;
				d = CrashHandler.summary(t);
			}
			check(name, ok, d);
			return true;
		});
		return this;
	}

	public SelfTestDriver screenshot(String name) {
		steps.add(e -> {
			pendingShot = name;
			return true;
		});
		return this;
	}

	public void check(String name, boolean passed, String detail) {
		checks.add(new Check(name, passed, detail));
		LOG.info("[{}] {} {}", passed ? "PASS" : "FAIL", name, detail);
	}

	// ---------------------------------------------------------------- execution

	/** Advances the script. Call once per frame after the game has updated. */
	public void update() {
		if (finished) return;
		stepFrames++;
		for (Consumer<GameEngine> a : everyFrame) {
			try {
				a.accept(engine);
			} catch (Throwable t) {
				LOG.error("Self-test per-frame action failed", t);
			}
		}
		while (index < steps.size()) {
			boolean done = steps.get(index).run(engine);
			if (!done) return;
			index++;
			stepFrames = 0;
			if (pendingShot != null) return; // capture at the end of this frame before continuing
		}
		finish();
	}

	/** Called at the end of the frame with the final image bound. */
	public void afterRender(int framebuffer, int w, int h) {
		if (pendingShot == null) return;
		Path file = engine.paths().screenshots().resolve("selftest").resolve(pendingShot + ".png");
		try {
			Screenshot.capture(framebuffer, w, h, file);
			screenshots.add(file.toString());
		} catch (Exception ex) {
			check("screenshot " + pendingShot, false, ex.toString());
		}
		pendingShot = null;
	}

	private void finish() {
		finished = true;
		JsonObject report = new JsonObject();
		report.addProperty("version", engine.version());
		report.addProperty("seconds", (System.nanoTime() - startNanos) / 1e9);
		report.addProperty("gpu", engine.caps() == null ? "unknown" : engine.caps().toString());
		long failed = checks.stream().filter(c -> !c.passed()).count();
		report.addProperty("passed", checks.size() - failed);
		report.addProperty("failed", failed);
		JsonArray arr = new JsonArray();
		for (Check c : checks) {
			JsonObject o = new JsonObject();
			o.addProperty("name", c.name());
			o.addProperty("passed", c.passed());
			o.addProperty("detail", c.detail());
			arr.add(o);
		}
		report.add("checks", arr);
		JsonArray shots = new JsonArray();
		screenshots.forEach(shots::add);
		report.add("screenshots", shots);
		try {
			AtomicFiles.writeString(engine.paths().logs().resolve("selftest-report.json"), Json.GSON.toJson(report));
		} catch (Exception ex) {
			LOG.error("Could not write self-test report", ex);
		}
		LOG.info("Self-test finished: {} passed, {} failed", checks.size() - failed, failed);
		engine.host().requestQuit();
	}

	public boolean isFinished() {
		return finished;
	}
}
