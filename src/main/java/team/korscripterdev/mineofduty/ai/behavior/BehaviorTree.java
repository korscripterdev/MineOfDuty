package team.korscripterdev.mineofduty.ai.behavior;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Minimal behavior tree: selectors pick the first child that does not fail, sequences run children in
 * order until one fails, conditions test the blackboard and actions do work. Running state is kept per
 * call (memoryless trees re-evaluate from the root each tick, which makes reactions immediate).
 */
public final class BehaviorTree<B> {
	public enum Status { SUCCESS, FAILURE, RUNNING }

	public interface Node<B> {
		Status tick(B board);
	}

	private final Node<B> root;

	public BehaviorTree(Node<B> root) {
		this.root = root;
	}

	public Status tick(B board) {
		return root.tick(board);
	}

	@SafeVarargs
	public static <B> Node<B> selector(Node<B>... children) {
		List<Node<B>> list = List.of(children);
		return b -> {
			for (Node<B> c : list) {
				Status s = c.tick(b);
				if (s != Status.FAILURE) return s;
			}
			return Status.FAILURE;
		};
	}

	@SafeVarargs
	public static <B> Node<B> sequence(Node<B>... children) {
		List<Node<B>> list = List.of(children);
		return b -> {
			for (Node<B> c : list) {
				Status s = c.tick(b);
				if (s != Status.SUCCESS) return s;
			}
			return Status.SUCCESS;
		};
	}

	public static <B> Node<B> condition(Predicate<B> p) {
		return b -> p.test(b) ? Status.SUCCESS : Status.FAILURE;
	}

	/** Action returning 0 success, 1 failure, 2 running. */
	public static <B> Node<B> action(ToIntFunction<B> f) {
		return b -> switch (f.applyAsInt(b)) {
			case 0 -> Status.SUCCESS;
			case 1 -> Status.FAILURE;
			default -> Status.RUNNING;
		};
	}

	/** Labels a subtree; when it succeeds or runs, {@code onActive} records its name (debug and AI inspector). */
	public static <B> Node<B> named(String name, java.util.function.BiConsumer<B, String> onActive, Node<B> child) {
		return b -> {
			Status s = child.tick(b);
			if (s != Status.FAILURE) onActive.accept(b, name);
			return s;
		};
	}
}
