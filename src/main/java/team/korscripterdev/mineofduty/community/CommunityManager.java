package team.korscripterdev.mineofduty.community;

import team.korscripterdev.mineofduty.math.Rng;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.npc.NpcIdentity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Simulates every community at a coarse rate (every in-game hour): food and medicine are produced by
 * members according to their roles and consumed by everyone, morale follows the supply situation,
 * bases develop with spare scrap, and communities trade surpluses with each other.
 */
public final class CommunityManager {
	private final Map<String, Community> communities = new LinkedHashMap<>();
	private double lastHour = -1;
	private final Rng rng;

	public interface Listener {
		void onCommunityEvent(Community c, String key, String detail);
	}

	private Listener listener;

	public CommunityManager(long seed) {
		this.rng = new Rng(seed ^ 0xC0FFEEL);
	}

	public void setListener(Listener l) {
		listener = l;
	}

	public Community create(String id, String ko, String en, float x, float y, float z) {
		Community c = new Community(id, ko, en, x, y, z);
		communities.put(id, c);
		return c;
	}

	public Community get(String id) {
		return communities.get(id);
	}

	public Collection<Community> all() {
		return communities.values();
	}

	/** Adds a member and gives them a role matching their best skill. */
	public void join(Community c, Npc npc) {
		for (Community o : communities.values()) {
			o.members.remove(npc.id);
			o.roles.remove(npc.id);
		}
		if (!c.members.contains(npc.id)) c.members.add(npc.id);
		c.roles.put(npc.id, npc.identity != null ? npc.identity.bestSkill() : "scout");
		npc.community = c.id;
		npc.home.set(c.center);
		c.morale = Math.min(1f, c.morale + 0.04f);
		event(c, "community.joined", npc.identity != null ? npc.identity.nameKo + "|" + npc.identity.nameEn : npc.id);
	}

	public void leave(Npc npc, String reason) {
		Community c = communities.get(npc.community);
		if (c == null) return;
		c.members.remove(npc.id);
		c.roles.remove(npc.id);
		npc.community = "";
		c.morale = Math.max(0f, c.morale - 0.06f);
		event(c, "community.left", (npc.identity != null ? npc.identity.nameKo + "|" + npc.identity.nameEn : npc.id) + "|" + reason);
	}

	private void event(Community c, String key, String detail) {
		c.addLog(key + ":" + detail);
		if (listener != null) listener.onCommunityEvent(c, key, detail);
	}

	/** Runs hourly simulation steps up to {@code nowHours}. */
	public void update(double nowHours, Function<String, Npc> lookup) {
		if (lastHour < 0) lastHour = nowHours;
		int steps = 0;
		while (nowHours - lastHour >= 1.0 && steps < 48) {
			lastHour += 1.0;
			steps++;
			for (Community c : communities.values()) hour(c, lookup);
			trade();
		}
	}

	private void hour(Community c, Function<String, Npc> lookup) {
		int present = 0;
		for (String id : new ArrayList<>(c.members)) {
			Npc n = lookup.apply(id);
			if (n == null || !n.alive()) continue;
			present++;
			NpcIdentity idn = n.identity;
			String role = c.roles.getOrDefault(id, "scout");
			float skill = idn == null ? 0.3f : switch (role) {
				case "cook" -> idn.cook;
				case "medic" -> idn.medic;
				case "engineer" -> idn.engineer;
				case "researcher" -> idn.researcher;
				case "fighter" -> idn.fighter;
				default -> idn.scout;
			};
			if (n.status == Npc.Status.PARTY) continue; // away with the player
			switch (role) {
				case "cook" -> c.food += 0.18f * skill + 0.05f;
				case "medic" -> c.medicine += 0.02f * skill;
				case "engineer" -> c.scrap += 0.12f * skill;
				case "scout" -> {
					if (rng.chance(0.04f * skill)) {
						c.food += 2f;
						c.scrap += 2f;
						event(c, "community.scavenged", idn == null ? id : idn.nameKo + "|" + idn.nameEn);
					}
				}
				default -> c.food += 0.04f;
			}
		}
		c.food -= present * (1f / 24f);
		if (c.food < 0) {
			c.food = 0;
			c.morale = Math.max(0, c.morale - 0.03f);
		} else if (c.food > present * 2f) {
			c.morale = Math.min(1f, c.morale + 0.006f);
		}
		if (c.medicine < 0.5f) c.morale = Math.max(0, c.morale - 0.003f);
		// develop the base with spare scrap
		if (c.scrap > 8f && c.development < 5) {
			c.scrap -= 0.5f;
			c.developmentProgress += 0.05f + present * 0.01f;
			if (c.developmentProgress >= 1f) {
				c.developmentProgress = 0;
				c.development++;
				c.morale = Math.min(1f, c.morale + 0.1f);
				event(c, "community.developed", String.valueOf(c.development));
			}
		}
		c.goal = c.food < present ? "food" : (c.medicine < 1f ? "medicine" : (c.development < 3 ? "build" : "grow"));
	}

	/** Communities with a surplus share with those in need, which builds trust between them. */
	private void trade() {
		List<Community> list = new ArrayList<>(communities.values());
		for (Community a : list) {
			for (Community b : list) {
				if (a == b) continue;
				if (a.food > a.size() * 4f + 6f && b.food < b.size() * 1f) {
					float amount = Math.min(4f, a.food - a.size() * 4f);
					a.food -= amount;
					b.food += amount;
					b.morale = Math.min(1f, b.morale + 0.05f);
					event(b, "community.received_aid", a.nameKo + "|" + a.nameEn);
				}
			}
		}
	}

	public double lastHour() {
		return lastHour;
	}

	public void setLastHour(double h) {
		lastHour = h;
	}

	public void clear() {
		communities.clear();
		lastHour = -1;
	}
}
