package surfn;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** The same save schema as the web build, stored as JSON in the user's home. */
public final class Save {
  public Map<String, Object> root = fresh();

  public static Path file() {
    String override = System.getProperty("surfn.save");
    if (override != null && !override.isEmpty()) return Paths.get(override);
    String home = System.getProperty("user.home", ".");
    return Paths.get(home, ".surfn-2000", "save.json");
  }

  public static Map<String, Object> fresh() {
    Map<String, Object> s = new LinkedHashMap<>();
    s.put("v", 1);
    s.put("chapters", 0);
    s.put("best", new LinkedHashMap<>());
    s.put("relics", new ArrayList<>());
    s.put("xp", 0);
    s.put("runs", 0);
    s.put("bestCombo", 0);
    s.put("milestones", 0);
    s.put("bestMilestone", 0);
    s.put("postgame", false);
    s.put("leagueBest", 0);
    s.put("leagueStreak", 0);
    s.put("leagueWins", 0);
    s.put("quests", new LinkedHashMap<>());
    s.put("hangouts", new LinkedHashMap<>());
    s.put("events", new LinkedHashMap<>());
    s.put("eventsDone", 0);
    s.put("bonus", new LinkedHashMap<>());
    s.put("bonusDaily", "");
    s.put("modems", new ArrayList<>());
    s.put("legend", 0);
    s.put("legendDone", false);
    s.put("choices", new LinkedHashMap<>());
    s.put("visited", new ArrayList<>());
    s.put("relationships", new LinkedHashMap<>(Map.of("naldo", 0, "bruxa", 0, "kaka", 0, "ze", 0)));
    s.put("world", new LinkedHashMap<>(Map.of(
        "day", 1, "min", 18 * 60, "season", 0, "energy", 100, "food", 100,
        "water", 100, "money", 25, "weather", "dusk", "hours", 0)));
    s.put("sandbox", new LinkedHashMap<>());
    s.put("community", new LinkedHashMap<>(Map.of("board", new ArrayList<>(), "best", new LinkedHashMap<>(), "challenge", "")));
    s.put("mods", new ArrayList<>());
    s.put("holidays", new LinkedHashMap<>());
    s.put("achievements", new ArrayList<>());
    s.put("tapes", new ArrayList<>());
    s.put("eggs", new ArrayList<>());
    s.put("mare", 0);
    s.put("talks", new ArrayList<>());
    s.put("minigames", new LinkedHashMap<>());
    s.put("minigameClears", new LinkedHashMap<>());
    s.put("lifetime", new LinkedHashMap<>(Map.of("gates", 0, "relics", 0, "bails", 0, "score", 0)));
    s.put("daily", new LinkedHashMap<>(Map.of("key", "", "done", false, "last", "", "streak", 0, "best", 0)));
    s.put("settings", new LinkedHashMap<>());
    return s;
  }

  @SuppressWarnings("unchecked")
  public void load() {
    Path p = file();
    if (!Files.exists(p)) return;
    try {
      Map<String, Object> loaded = Json.obj(Json.parse(Files.readString(p, StandardCharsets.UTF_8)));
      Map<String, Object> base = fresh();
      // shallow merge, with the typed sub-objects kept from the file
      for (Map.Entry<String, Object> e : loaded.entrySet()) base.put(e.getKey(), e.getValue());
      root = base;
      for (String k : new String[]{"best", "quests", "hangouts", "events", "bonus", "choices",
          "holidays", "minigames", "minigameClears", "quests"}) {
        if (!(root.get(k) instanceof Map)) root.put(k, new LinkedHashMap<>());
      }
      for (String k : new String[]{"relics", "tapes", "eggs", "achievements", "talks", "modems",
          "visited", "mods"}) {
        if (!(root.get(k) instanceof List)) root.put(k, new ArrayList<>());
      }
      Map<String, Object> lt = Json.obj(root.get("lifetime"));
      Map<String, Object> ltDef = Json.obj(fresh().get("lifetime"));
      ltDef.putAll(lt);
      root.put("lifetime", ltDef);
      Map<String, Object> daily = Json.obj(root.get("daily"));
      Map<String, Object> dailyDef = Json.obj(fresh().get("daily"));
      dailyDef.putAll(daily);
      root.put("daily", dailyDef);
      Map<String, Object> rel = Json.obj(root.get("relationships"));
      Map<String, Object> relDef = Json.obj(fresh().get("relationships"));
      relDef.putAll(rel);
      root.put("relationships", relDef);
      Map<String, Object> world = Json.obj(root.get("world"));
      Map<String, Object> worldDef = Json.obj(fresh().get("world"));
      worldDef.putAll(world);
      root.put("world", worldDef);
    } catch (Exception e) {
      System.err.println("[surfn] corrupt save, starting fresh: " + e.getMessage());
    }
  }

  public void persist() {
    try {
      Path p = file();
      Files.createDirectories(p.getParent());
      Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
      Files.writeString(tmp, Json.write(root), StandardCharsets.UTF_8);
      try {
        Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
      } catch (java.nio.file.AtomicMoveNotSupportedException e) {
        Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
    } catch (Exception e) {
      System.err.println("[surfn] could not save: " + e.getMessage());
    }
  }

  /* --------------------------------------------------------------- helpers */
  public int i(String key) { return Json.i(root, key, 0); }
  public void set(String key, Object v) { root.put(key, v); }
  public boolean flag(String key) { return Json.bool(root, key, false); }
  public void flag(String key, boolean v) { root.put(key, v); }
  public Map<String, Object> map(String key) { return Json.obj(root, key); }
  public List<Object> list(String key) { return Json.list(root, key); }

  public boolean has(String key, String id) { return list(key).contains(id); }

  public void add(String key, String id) {
    List<Object> l = list(key);
    if (!l.contains(id)) l.add(id);
  }

  public int count(String key) { return list(key).size(); }

  public void addMare(int n) {
    root.put("mare", Math.max(0, i("mare") + n));
  }

  /** seed maré for a save that predates it, from everything already achieved */
  public int seedMare() {
    int questsDone = 0;
    Map<String, Object> q = map("quests");
    for (Map<String, Object> quest : Data.worldQuests()) {
      if (Json.num(q, Json.str(quest, "id"), 0) >= Json.num(quest, "target", 1)) questsDone++;
    }
    return (int) Math.round(i("chapters") * 130 + i("legend") * 120
        + count("relics") * 25 + count("modems") * 40 + questsDone * 12
        + count("eggs") * 30 + count("tapes") * 8 + count("achievements") * 10
        + map("hangouts").size() * 40 + (flag("legendDone") ? 120 : 0));
  }
}
