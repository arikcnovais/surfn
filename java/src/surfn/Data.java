package surfn;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Locates and loads the content exported from the web build (java/data/*.json). */
public final class Data {
  public static Path home;      // repo root
  public static Path dataDir;   // java/data

  public static Map<String, Object> story = new LinkedHashMap<>();
  public static Map<String, Object> mapsJson = new LinkedHashMap<>();
  public static Map<String, Object> lex = new LinkedHashMap<>();
  public static Map<String, Object> dialogue = new LinkedHashMap<>();
  public static Map<String, Object> text = new LinkedHashMap<>();
  public static Map<String, Object> audio = new LinkedHashMap<>();
  public static List<Object> minigames = new ArrayList<>();
  public static List<Object> mods = new ArrayList<>();

  public static final Map<String, MapData> maps = new LinkedHashMap<>();
  public static List<String> mapOrder = new ArrayList<>();
  public static Map<String, Object> themes = new LinkedHashMap<>();
  public static Map<String, Object> mapMeta = new LinkedHashMap<>();

  private Data() {}

  public static void init() {
    Path start = Paths.get(System.getProperty("surfn.home", ".")).toAbsolutePath().normalize();
    home = findRoot(start);
    dataDir = home.resolve("java").resolve("data");
    story = load("story.json");
    mapsJson = load("maps.json");
    lex = load("lexicon.json");
    dialogue = load("dialogues.json");
    text = load("locale_text.json");
    audio = load("audio.json");
    minigames = loadRows("minigames.json");
    mods = loadRows("mods.json");

    themes = Json.obj(mapsJson, "themes");
    mapMeta = Json.obj(mapsJson, "meta");
    mapOrder.clear();
    for (Object o : Json.list(mapsJson, "order")) mapOrder.add(String.valueOf(o));
    for (String id : mapOrder) {
      Map<String, Object> raw = Json.obj(Json.obj(mapsJson, "maps"), id);
      maps.put(id, new MapData(raw));
    }
    // the sandbox island exists but is not in the competitive rotation
    Map<String, Object> vila = Json.obj(Json.obj(mapsJson, "maps"), "vila2000");
    if (!vila.isEmpty()) maps.put("vila2000", new MapData(vila));

    I18n.init(lex, dialogue, text);
  }

  private static Path findRoot(Path p) {
    Path at = p;
    for (int i = 0; i < 6 && at != null; i++) {
      if (Files.isDirectory(at.resolve("assets")) && Files.isDirectory(at.resolve("audio"))) return at;
      at = at.getParent();
    }
    return p;
  }

  private static List<Object> loadRows(String name) {
    try {
      String s = Files.readString(dataDir.resolve(name), StandardCharsets.UTF_8);
      return Json.list(Json.parse(s));
    } catch (IOException | RuntimeException e) {
      System.err.println("[surfn] could not load " + name + ": " + e.getMessage());
      return new ArrayList<>();
    }
  }

  private static Map<String, Object> load(String name) {
    try {
      String s = Files.readString(dataDir.resolve(name), StandardCharsets.UTF_8);
      return Json.obj(Json.parse(s));
    } catch (IOException | RuntimeException e) {
      System.err.println("[surfn] could not load " + name + ": " + e.getMessage());
      return new LinkedHashMap<>();
    }
  }

  /* ------------------------------------------------------------ accessors */
  public static List<Map<String, Object>> rows(Object raw) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object o : Json.list(raw)) out.add(Json.obj(o));
    return out;
  }

  public static List<Map<String, Object>> chapters() { return rows(story.get("CHAPTERS")); }
  public static List<Map<String, Object>> legend() { return rows(story.get("LEGEND_CHAPTERS")); }
  public static List<Map<String, Object>> postgameHeats() { return rows(story.get("POSTGAME_HEATS")); }
  public static List<Map<String, Object>> bonusStages() { return rows(story.get("BONUS_STAGES")); }
  public static List<Map<String, Object>> islands() { return rows(story.get("ISLANDS")); }
  public static List<Map<String, Object>> worldQuests() { return rows(story.get("WORLD_QUESTS")); }
  public static List<Map<String, Object>> hangouts() { return rows(story.get("HANGOUTS")); }
  public static List<Map<String, Object>> crewTalks() { return rows(story.get("CREW_TALKS")); }
  public static List<Map<String, Object>> events() { return rows(story.get("EVENTS")); }
  public static List<Map<String, Object>> holidays() { return rows(story.get("HOLIDAYS")); }
  public static List<Map<String, Object>> tapes() { return rows(story.get("TAPES")); }
  public static List<Map<String, Object>> achievements() { return rows(story.get("ACHIEVEMENTS")); }
  public static List<Map<String, Object>> secretCodes() { return rows(story.get("SECRET_CODES")); }
  public static List<Map<String, Object>> ranks() { return rows(story.get("RANKS")); }
  public static List<Map<String, Object>> news() { return rows(story.get("NEWS")); }
  public static List<Map<String, Object>> credits() { return rows(story.get("CREDITS")); }
  public static List<Map<String, Object>> seasons() { return rows(story.get("SEASONS")); }
  public static List<Map<String, Object>> sandboxNpcs() { return rows(story.get("SANDBOX_NPCS")); }
  public static List<Map<String, Object>> sandboxJobs() { return rows(story.get("SANDBOX_JOBS")); }
  public static List<Map<String, Object>> minigameDefs() { return rows(minigames); }

  public static List<String> crewOrder() {
    List<String> out = new ArrayList<>();
    for (Object o : Json.list(story, "CREW_ORDER")) out.add(String.valueOf(o));
    return out;
  }

  public static int[] tideSteps() {
    List<Object> l = Json.list(story, "TIDE_STEPS");
    int[] out = new int[l.size()];
    for (int i = 0; i < out.length; i++) out[i] = (int) Math.round(((Number) l.get(i)).doubleValue());
    return out;
  }

  public static Map<String, Object> cast(String who) {
    return Json.obj(Json.obj(story, "CAST"), who);
  }

  public static Map<String, Object> relic(String id) {
    return Json.obj(Json.obj(story, "RELICS"), id);
  }

  public static List<String> relicOrder() {
    List<String> out = new ArrayList<>();
    for (Object o : Json.list(story, "RELIC_ORDER")) out.add(String.valueOf(o));
    return out;
  }

  public static Map<String, Object> theme(String name) {
    Map<String, Object> t = Json.obj(themes, name);
    return t.isEmpty() ? Json.obj(themes, "pool") : t;
  }

  public static MapData map(String id) {
    MapData m = maps.get(id);
    if (m == null) m = maps.get("fy_pool_day");
    return m;
  }

  public static List<Object> pickLines(String key) {
    return Json.list(story, key);
  }

  public static String line(String key, int index) {
    List<Object> l = Json.list(story, key);
    if (l.isEmpty()) return "";
    return String.valueOf(l.get(Math.floorMod(index, l.size())));
  }

  public static String tip(int index) {
    return line("TICKER_TIPS", index);
  }

  public static Map<String, Object> cutscene(String id) {
    return Json.obj(Json.obj(story, "CUTSCENES"), id);
  }
}
