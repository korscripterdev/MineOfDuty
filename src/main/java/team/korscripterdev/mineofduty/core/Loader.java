package team.korscripterdev.mineofduty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Runs startup work across frames so the loading screen stays animated. Each step either runs once
 * ({@link #step}) or is polled until it reports completion ({@link #waitFor}). A time budget per frame
 * keeps the window responsive.
 */
public final class Loader {
	private record Step(String labelKey, float weight, BooleanSupplier work) {
	}

	private final List<Step> steps = new ArrayList<>();
	private int index;
	private float doneWeight;
	private float totalWeight;
	private Throwable failure;
	private String failedStep;

	public Loader step(String labelKey, float weight, Runnable r) {
		return add(labelKey, weight, () -> {
			r.run();
			return true;
		});
	}

	public Loader waitFor(String labelKey, float weight, BooleanSupplier condition) {
		return add(labelKey, weight, condition);
	}

	private Loader add(String labelKey, float weight, BooleanSupplier work) {
		steps.add(new Step(labelKey, weight, work));
		totalWeight += weight;
		return this;
	}

	/** Runs steps until the budget is used. Returns true when everything is finished. */
	public boolean run(long budgetNanos) {
		long start = System.nanoTime();
		while (index < steps.size() && failure == null) {
			Step s = steps.get(index);
			boolean finished;
			try {
				finished = s.work.getAsBoolean();
			} catch (Throwable t) {
				failure = t;
				failedStep = s.labelKey;
				return false;
			}
			if (!finished) return false;
			doneWeight += s.weight;
			index++;
			if (System.nanoTime() - start > budgetNanos) break;
		}
		return isDone();
	}

	public boolean isDone() {
		return index >= steps.size() && failure == null;
	}

	public float progress() {
		return totalWeight <= 0 ? 1f : doneWeight / totalWeight;
	}

	public String currentLabel() {
		return index < steps.size() ? steps.get(index).labelKey : "loading.done";
	}

	public Throwable failure() {
		return failure;
	}

	public String failedStep() {
		return failedStep;
	}
}
