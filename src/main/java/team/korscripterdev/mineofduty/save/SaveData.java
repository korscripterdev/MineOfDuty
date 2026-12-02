package team.korscripterdev.mineofduty.save;

import team.korscripterdev.mineofduty.ai.memory.Memory;
import team.korscripterdev.mineofduty.engine.weather.WeatherSystem;
import team.korscripterdev.mineofduty.mission.MissionEngine;
import team.korscripterdev.mineofduty.npc.NpcIdentity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Complete serialized state of a playthrough (JSON through Gson). Bump {@link #CURRENT_VERSION} on format changes. */
public final class SaveData {
	public static final int CURRENT_VERSION = 2;

	public int version = CURRENT_VERSION;
	public String gameVersion = "";
	public String slotName = "";
	public long createdAt;
	public long savedAt;
	public double playSeconds;
	public long worldSeed;
	public String mapId = "main";
	public String locationKey = "";

	// world
	public float timeOfDay;
	public double totalHours;
	public WeatherSystem.State weather;
	public float infection = 1f;
	public boolean endingComplete;
	public List<String> discovered = new ArrayList<>();
	public Map<String, Double> searchedLoot = new HashMap<>();
	public Map<String, Integer> spawnedPois = new HashMap<>();

	// player
	public PlayerData player = new PlayerData();

	// people
	public List<NpcData> npcs = new ArrayList<>();
	public Map<String, Map<String, RelationData>> relations = new HashMap<>();
	public List<CommunityData> communities = new ArrayList<>();
	public double communityClock;

	// story
	public Map<String, Integer> flags = new HashMap<>();
	public List<MissionEngine.SavedMission> missions = new ArrayList<>();
	public List<String> missionsCompleted = new ArrayList<>();
	public List<String> missionsFailed = new ArrayList<>();
	public String trackedMission;
	public List<String> recordsRead = new ArrayList<>();
	public List<String[]> dialogueLog = new ArrayList<>();
	public Map<String, String> bosses = new HashMap<>();

	public static final class PlayerData {
		public float x, y, z, yaw, pitch;
		public float health = 100, stamina = 1;
		public String infectionState = "NORMAL";
		public float infectionProgress;
		public float infectionTimer;
		public int magazine;
		public List<String[]> inventory = new ArrayList<>();
		public String[] quick = new String[4];
		public List<String> favorites = new ArrayList<>();
	}

	public static final class NpcData {
		public String id;
		public long seed;
		public NpcIdentity identity;
		public float x, y, z, facing;
		public float health;
		public String infectionState;
		public float infectionProgress;
		public float infectionTimer;
		public String infectedType;
		public boolean downed;
		public float downedTimer;
		public String status;
		public String statusBeforeTurn;
		public String community;
		public float homeX, homeY, homeZ;
		public float fatigue, mood, stress, hunger;
		public int syringes, food, supplies;
		public boolean armed;
		public boolean orderedToWait;
		public String goal;
		public List<Memory> memories = new ArrayList<>();
		public double decisionDue;
	}

	public static final class RelationData {
		public float affinity, trust, familiarity, rivalry;
		public boolean companions;
	}

	public static final class CommunityData {
		public String id, nameKo, nameEn;
		public float x, y, z;
		public List<String> members = new ArrayList<>();
		public Map<String, String> roles = new HashMap<>();
		public float food, medicine, scrap, morale, trustPlayer, developmentProgress;
		public int development;
		public String goal;
		public List<String> log = new ArrayList<>();
		public boolean playerHome;
	}
}
