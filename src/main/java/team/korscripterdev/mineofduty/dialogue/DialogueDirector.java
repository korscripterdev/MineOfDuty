package team.korscripterdev.mineofduty.dialogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.util.Json;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Chooses spoken lines (barks) for a situation and manages subtitles and the dialogue log. Lines are
 * data-driven ({@code dialogue/barks.json}): a trigger, an allowed speaker (a specific person, any original
 * companion, any survivor or a personality trait), optional conditions, a priority and a cooldown. The
 * same line never repeats within its cooldown and every speaker has a minimum gap between lines.
 */
public final class DialogueDirector {
	public record Line(String id, String trigger, String speaker, Map<String, String> conditions, String ko, String en, float priority, float cooldown) {
		public String text(boolean korean) {
			return korean ? ko : en;
		}
	}

	public record Subtitle(String speakerKo, String speakerEn, String ko, String en, float duration, float voicePitch) {
	}

	public record LogEntry(double hour, String speakerKo, String speakerEn, String ko, String en) {
	}

	/** Information about the speaker used to match lines. */
	public interface Speaker {
		String id();

		boolean originalCompanion();

		String nameKo();

		String nameEn();

		boolean hasTrait(String trait);

		float voicePitch();
	}

	private final Map<String, List<Line>> byTrigger = new HashMap<>();
	private final Map<String, Double> lastUsed = new HashMap<>();
	private final Map<String, Double> lastSpoke = new HashMap<>();
	private final List<Subtitle> queue = new ArrayList<>();
	private Subtitle current;
	private float currentTime;
	private final List<LogEntry> log = new ArrayList<>();
	private final Rng rng = new Rng(4711);
	private int lineCount;

	public DialogueDirector(JsonObject barks) {
		for (JsonElement e : Json.arr(barks, "lines")) {
			JsonObject o = e.getAsJsonObject();
			Map<String, String> cond = new HashMap<>();
			for (Map.Entry<String, JsonElement> c : Json.obj(o, "if").entrySet()) cond.put(c.getKey(), c.getValue().getAsString());
			Line l = new Line(Json.str(o, "id", "line" + lineCount), Json.str(o, "trigger", "idle"), Json.str(o, "speaker", "any"), cond,
					Json.str(o, "ko", ""), Json.str(o, "en", ""), Json.num(o, "priority", 1f), Json.num(o, "cooldown", 600f));
			byTrigger.computeIfAbsent(l.trigger(), k -> new ArrayList<>()).add(l);
			lineCount++;
		}
	}

	public int lineCount() {
		return lineCount;
	}

	public boolean hasTrigger(String trigger) {
		return byTrigger.containsKey(trigger);
	}

	/**
	 * Picks and queues a line. {@code conditionCheck} evaluates a condition key/value against game state.
	 * Returns the chosen line or null when nothing fits (or the speaker spoke too recently).
	 */
	public Line say(Speaker who, String trigger, double nowSeconds, Predicate<Map.Entry<String, String>> conditionCheck, boolean force) {
		List<Line> lines = byTrigger.get(trigger);
		if (lines == null) return null;
		Double spoke = lastSpoke.get(who.id());
		if (!force && spoke != null && nowSeconds - spoke < 9.0) return null;
		List<Line> ok = new ArrayList<>();
		float total = 0;
		for (Line l : lines) {
			if (!matchesSpeaker(l.speaker(), who)) continue;
			Double used = lastUsed.get(l.id() + "@" + who.id());
			if (used != null && nowSeconds - used < l.cooldown()) continue;
			boolean condOk = true;
			for (Map.Entry<String, String> c : l.conditions().entrySet()) {
				if (!conditionCheck.test(c)) {
					condOk = false;
					break;
				}
			}
			if (!condOk) continue;
			ok.add(l);
			total += l.priority() * (l.speaker().equals(who.id()) ? 3f : 1f);
		}
		if (ok.isEmpty()) return null;
		float pick = rng.nextFloat() * total;
		Line chosen = ok.get(ok.size() - 1);
		for (Line l : ok) {
			pick -= l.priority() * (l.speaker().equals(who.id()) ? 3f : 1f);
			if (pick <= 0) {
				chosen = l;
				break;
			}
		}
		lastUsed.put(chosen.id() + "@" + who.id(), nowSeconds);
		lastSpoke.put(who.id(), nowSeconds);
		subtitle(who.nameKo(), who.nameEn(), chosen.ko(), chosen.en(), who.voicePitch());
		return chosen;
	}

	static boolean matchesSpeaker(String spec, Speaker who) {
		if (spec.equals("any")) return true;
		if (spec.equals(who.id())) return true;
		if (spec.equals("companion")) return who.originalCompanion();
		if (spec.equals("survivor")) return !who.originalCompanion();
		if (spec.startsWith("trait:")) return who.hasTrait(spec.substring(6));
		return false;
	}

	/** Queues a subtitle directly (cinematics, conversations, records played as audio logs). */
	public void subtitle(String speakerKo, String speakerEn, String ko, String en, float voicePitch) {
		float duration = Math.max(2.2f, Math.min(8f, Math.max(ko.length() * 0.11f, en.length() * 0.055f)));
		queue.add(new Subtitle(speakerKo, speakerEn, ko, en, duration, voicePitch));
		if (queue.size() > 6) queue.remove(0);
	}

	public void update(float dt, double hour) {
		if (current != null) {
			currentTime += dt;
			if (currentTime >= current.duration()) current = null;
		}
		if (current == null && !queue.isEmpty()) {
			current = queue.remove(0);
			currentTime = 0;
			log.add(new LogEntry(hour, current.speakerKo(), current.speakerEn(), current.ko(), current.en()));
			if (log.size() > 400) log.remove(0);
		}
	}

	public Subtitle current() {
		return current;
	}

	/** Fade factor for the active subtitle (0..1). */
	public float currentAlpha() {
		if (current == null) return 0;
		return Math.min(1f, Math.min(currentTime * 5f, (current.duration() - currentTime) * 3f));
	}

	/** True when a subtitle just started this frame (audio uses it to play the voice). */
	public boolean justStarted() {
		return current != null && currentTime == 0f;
	}

	public List<LogEntry> log() {
		return log;
	}

	public void skipCurrent() {
		current = null;
	}

	public void clearQueue() {
		queue.clear();
		current = null;
	}
}
