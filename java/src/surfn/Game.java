package surfn;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.*;

/** SURFN 2000 — screens, career, competitive heats, post-game and the run loop. */
public final class Game {
  public final Screen screen;
  public final Input input;
  public final Fx.Camera camera = new Fx.Camera();
  public final Fx.Particles particles = new Fx.Particles();
  public final Audio audio = new Audio();
  public final Art art = new Art();
  public final Sea sea = new Sea();
  public final Save save = new Save();
  public final Settings settings = new Settings();
  public final Mods mods = new Mods();
  public UI ui;

  public String screenName = "boot";
  public double time, screenT, loadP;
  public Run run;
  public Result result;

  public int menuIndex, careerIndex, crewIndex, talkIndex, mapIndex, worldIndex,
      postIndex, galleryTab, tapeIndex, remixIndex, optIndex, pauseIndex, minigameIndex;
  public double resetConfirm;
  public boolean tapePlaying;
  public String tapeTrack;
  public double musicVol = 0.4, sfxVol = 0.5;
  public boolean muted;
  public int perfLevel = 2;
  public String typeBuf = "";
  public Map<String, Object> menuRun;
  public double fade;

  public static final class Settings {
    public boolean shake = true, scanlines = true, minimap = true, banter = true;
    public String quality = "auto", locale = "auto";

    public boolean flag(String k) {
      return switch (k) {
        case "shake" -> shake;
        case "scanlines" -> scanlines;
        case "minimap" -> minimap;
        case "banter" -> banter;
        default -> false;
      };
    }

    public void flag(String k, boolean v) {
      switch (k) {
        case "shake" -> shake = v;
        case "scanlines" -> scanlines = v;
        case "minimap" -> minimap = v;
        case "banter" -> banter = v;
        default -> { }
      }
    }
  }

  /** Toggleable remix mods, with the same ids and settings the web build uses. */
  public final class Mods {
    public final Set<String> on = new LinkedHashSet<>();
    private final Map<String, Map<String, Object>> defs = new LinkedHashMap<>();

    Mods() {
      for (Map<String, Object> m : Data.rows(Data.mods)) {
        defs.put(Json.str(m, "id"), m);
      }
    }

    public List<Map<String, Object>> all() { return new ArrayList<>(defs.values()); }
    public boolean isOn(String id) { return on.contains(id); }

    public void toggle(String id) {
      if (!defs.containsKey(id)) return;
      if (!on.remove(id)) on.add(id);
    }

    public double num(String key, double def) {
      double v = def;
      for (String id : on) {
        Map<String, Object> s = Json.obj(defs.get(id), "settings");
        if (s.containsKey(key)) v *= Json.num(s, key, 1);
        if (key.equals("aiBonus") || key.equals("periods")) v = Math.max(v, Json.num(s, key, v));
      }
      return v;
    }

    public boolean has(String key) {
      for (String id : on) {
        Map<String, Object> s = Json.obj(defs.get(id), "settings");
        if (Json.bool(s, key, false)) return true;
      }
      return false;
    }
  }

  public Game(Screen screen) {
    this.screen = screen;
    input = new Input(screen);
    ui = new UI(art);
    settings.locale = "auto";
  }

  /* ---------------------------------------------------------------- lifecycle */
  public void boot() {
    try {
      Data.init();
      art.load();
    } catch (Exception e) {
      throw new RuntimeException("assets: " + e.getMessage(), e);
    }
    save.load();
    loadSettings();
    I18n.setLocale(settings.locale);
    audio.init(Data.audio);
    audio.setMusicVolume(musicVol);
    audio.setSfxVolume(sfxVol);
    audio.setMuted(muted);
    // start the mixer now, not on the first keypress, so title/menu SFX play
    audio.ensure();
    input.onFirstInput(() -> audio.ensure());
    // seed maré for pre-maré saves
    if (!save.root.containsKey("mare") || Json.num(save.root, "mare", -1) < 0) {
      save.set("mare", save.seedMare());
    }
    syncTapes();
    checkAchievements(0, 0, true);
    careerIndex = Fx.clamp(save.i("chapters"), 0, Data.chapters().size() - 1);
    syncTapes();
    setScreen("title", true);
    ui.toasts.clear();
    sea.reset("sun");
    persist();
  }

  private void loadSettings() {
    Map<String, Object> s = save.map("settings");
    musicVol = Json.num(s, "musicVol", 0.4);
    sfxVol = Json.num(s, "sfxVol", 0.5);
    muted = Json.bool(s, "muted", false);
    windowMode = (int) Json.num(s, "window", 0);
    settings.shake = Json.bool(s, "shake", true);
    settings.scanlines = Json.bool(s, "scanlines", true);
    settings.minimap = Json.bool(s, "minimap", true);
    settings.banter = Json.bool(s, "banter", true);
    settings.quality = Json.str(s, "quality", "auto");
    settings.locale = Json.str(s, "locale", "auto");
    applyPerf(settings.quality, true);
  }

  public void persist() {
    Map<String, Object> s = Json.map(
        "musicVol", musicVol, "sfxVol", sfxVol, "muted", muted, "rev", 2, "window", windowMode,
        "shake", settings.shake, "scanlines", settings.scanlines,
        "minimap", settings.minimap, "banter", settings.banter,
        "quality", settings.quality, "locale", settings.locale);
    save.set("settings", s);
    save.set("mods", new ArrayList<>(mods.on));
    save.persist();
  }

  /* ------------------------------------------------------------ window mode */
  public int windowMode;

  public String windowLabel() {
    return switch (windowMode) {
      case 1 -> "1600 x 900";
      case 2 -> "1920 x 1080";
      case 3 -> "TELA CHEIA";
      default -> "1280 x 720";
    };
  }

  public void cycleWindow(int dir) {
    windowMode = Math.floorMod(windowMode + dir, 4);
    applyWindowMode();
    audio.sfx("ui");
    ui.toast("Janela: " + windowLabel(), UI.BLUE, 1.8);
    persist();
  }

  public void applyWindowMode() {
    if (screen == null) return;
    if (windowMode == 3) screen.setFullscreen(true);
    else {
      screen.setFullscreen(false);
      screen.setWindowSize(windowMode == 2 ? 1920 : windowMode == 1 ? 1600 : 1280,
          windowMode == 2 ? 1080 : windowMode == 1 ? 900 : 720);
    }
  }

  public void applyPerf(String mode, boolean silent) {
    int level = switch (mode) {
      case "low" -> 0; case "med" -> 1; case "high" -> 2; default -> 2;
    };
    perfLevel = level;
    particles.cap = level == 0 ? 120 : level == 1 ? 280 : 520;
    sea.setDensity(level == 0 ? 0.25 : level == 1 ? 0.6 : 1);
  }

  public String qualityLabel() {
    String[] names = {"BAIXO", "MÉDIO", "ALTO"};
    if ("auto".equals(settings.quality)) return "AUTO (" + names[perfLevel] + ")";
    int l = switch (settings.quality) { case "low" -> 0; case "med" -> 1; default -> 2; };
    return names[l];
  }

  public void setScreen(String name, boolean silent) {
    if ("tape".equals(screenName) && !"tape".equals(name)) {
      tapePlaying = false;
      audio.musicOn = true;
    }
    screenName = name;
    screenT = 0;
    if ("tape".equals(name)) openTape();
    if (!silent) audio.sfx("ui");
    if ("options".equals(name)) resetConfirm = 0;
    if ("crew".equals(name)) talkIndex = 0;
  }

  public void setScreen(String name) { setScreen(name, false); }

  /* ---------------------------------------------------------------- mod ticks */
  public void tick(double dt) {
    time += dt;
    screenT += dt;
    if (resetConfirm > 0) resetConfirm -= dt;
    sea.update(dt, weatherForScreen());
    ui.update(dt);
    particles.update(dt);
    audio.update(dt);
    if (ui.active() && !"play".equals(screenName)) {
      ui.updateDialog(dt, input);
      input.endFrame();
      return;
    }
    if (!"play".equals(screenName)) checkSecretCodes();
    switch (screenName) {
      case "title" -> updateTitle();
      case "main" -> updateMain();
      case "career" -> updateCareer();
      case "crew" -> updateCrew();
      case "maps" -> updateMaps();
      case "world" -> updateWorld();
      case "post" -> updatePost();
      case "gallery" -> updateGallery();
      case "tape" -> updateTape();
      case "remix" -> updateRemix();
      case "options" -> updateOptions();
      case "play" -> updatePlay(dt);
      case "paused" -> updatePaused();
      case "results" -> updateResults();
      case "minigames" -> minigames.update(dt);
      default -> { }
    }
    updateMusic();
    input.endFrame();
  }

  public String weatherForScreen() {
    if (("play".equals(screenName) || "paused".equals(screenName)
        || ("results".equals(screenName) && run != null)) && run != null) {
      return run.weather;
    }
    if ("post".equals(screenName) || "world".equals(screenName)) return "glitch";
    if ("results".equals(screenName)) return "night";
    return "sun";
  }

  public void updateMusic() {
    if ("tape".equals(screenName)) {
      audio.musicOn = tapePlaying;
      if (tapeTrack != null) audio.setTrack(tapeTrack);
      return;
    }
    // leaving the tape deck must not leave the soundtrack permanently muted
    audio.musicOn = true;
    String track = switch (screenName) {
      case "title", "main", "career", "maps" -> "menu2000";
      case "crew", "tape" -> "sunset";
      case "world", "gallery", "options", "remix" -> "sunset";
      case "post" -> "boss";
      case "minigames" -> "surfrock";
      case "results" -> "victory";
      default -> null;
    };
    if (run != null && ("play".equals(screenName) || "paused".equals(screenName))) {
      track = run.track != null ? run.track : Json.str(run.map.themeDef, "music", "surfrock");
    }
    if (track != null) audio.setTrack(track);
  }

  /* ------------------------------------------------------------ main screens */
  public List<Map<String, Object>> mainItems() {
    return List.of(
        Json.map("id", "career", "label", "HISTÓRIA / CARREIRA", "sub", "a jornada do Zel"),
        Json.map("id", "crew", "label", "LAN HOUSE · CREW", "sub", "a galera que joga com você"),
        Json.map("id", "world", "label", "ARQUIPÉLAGO 2000", "sub", "modo livre entre as ilhas"),
        Json.map("id", "comp", "label", "COMPETITIVO", "sub", "bate e volta no pool day"),
        Json.map("id", "minigames", "label", "MINIGAMES", "sub", "o fliperama da lan house"),
        Json.map("id", "post", "label", "PÓS-GAME: A LENDA ZEL", "sub", "lenda + rolês + liga"),
        Json.map("id", "life", "label", "VILA 2000 · MODO VIDA", "sub", "rotina, NPCs, comida e sono"),
        Json.map("id", "bonus", "label", "BÔNUS & ARQUIVO", "sub", "fases bônus, modems e segredos"),
        Json.map("id", "remix", "label", "REMIX", "sub", "liga, desliga e joga do seu jeito"),
        Json.map("id", "options", "label", "OPÇÕES", "sub", "som, CRT, tela"),
        Json.map("id", "quit", "label", "SAIR DO JOGO", "sub", "fecha o SURFN 2000"));
  }

  private void updateTitle() {
    if (input.hit("KeyE", "Enter", "Space") || input.clicked) {
      audio.ensure();
      audio.sfx("quest");
      menuIndex = 0;
      setScreen("main", true);
    }
  }

  public void quitGame() {
    persist();
    if (audio != null) audio.shutdown();
    System.exit(0);
  }

  private void updateMain() {
    int n = mainItems().size();
    if (input.hit("Escape")) { quitGame(); return; }
    if (input.hit("ArrowUp", "KeyW")) { menuIndex = (menuIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { menuIndex = (menuIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("KeyD")) { startDaily(); return; }
    if (input.hit("KeyF")) { startHoliday(null); return; }
    if (input.hit("KeyC", "KeyT")) { setScreen("tape"); return; }
    if (input.hit("KeyM")) { setScreen("minigames", true); minigames.showMenu("main"); return; }
    if (input.hit("Enter", "KeyE", "Space")) {
      activate("main:" + Json.str(mainItems().get(menuIndex), "id"));
      return;
    }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id != null) activate(id);
    }
  }

  private void updateCareer() {
    int n = Data.chapters().size();
    if (input.hit("ArrowLeft", "KeyA")) { careerIndex = (careerIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowRight", "KeyD")) { careerIndex = (careerIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowUp", "KeyW")) { careerIndex = (careerIndex + n - 5) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { careerIndex = (careerIndex + 5) % n; audio.sfx("select"); }
    if (input.hit("Enter", "KeyE", "Space")) { activate("career:start"); return; }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("career:") && id.length() > 7) {
        try { careerIndex = Integer.parseInt(id.substring(7)); audio.sfx("select"); return; }
        catch (NumberFormatException ignored) { }
      }
      activate(id);
    }
  }

  private void updateCrew() {
    List<String> order = Data.crewOrder();
    int n = order.size();
    if (input.hit("ArrowLeft", "KeyA")) {
      crewIndex = (Fx.clamp(crewIndex, 0, n - 1) + n - 1) % n; talkIndex = 0; audio.sfx("select");
    }
    if (input.hit("ArrowRight", "KeyD")) {
      crewIndex = (Fx.clamp(crewIndex, 0, n - 1) + 1) % n; talkIndex = 0; audio.sfx("select");
    }
    List<Map<String, Object>> talks = crewTalks(order.get(Fx.clamp(crewIndex, 0, n - 1)));
    talkIndex = Fx.clamp(talkIndex, 0, Math.max(0, talks.size() - 1));
    if (input.hit("ArrowUp", "KeyW")) {
      talkIndex = (talkIndex + talks.size() - 1) % Math.max(1, talks.size()); audio.sfx("select");
    }
    if (input.hit("ArrowDown", "KeyS")) {
      talkIndex = (talkIndex + 1) % Math.max(1, talks.size()); audio.sfx("select");
    }
    if (input.hit("Enter", "KeyE", "Space")) {
      if (talkIndex < talks.size()) startCrewTalk(Json.str(talks.get(talkIndex), "id"));
      return;
    }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("crew:who:")) {
        crewIndex = Fx.clamp(Integer.parseInt(id.substring(9)), 0, n - 1);
        talkIndex = 0;
        audio.sfx("select");
      } else if (id.startsWith("crew:talk:")) {
        int at = Integer.parseInt(id.substring(10));
        talkIndex = at;
        if (at < talks.size()) startCrewTalk(Json.str(talks.get(at), "id"));
      } else if (id.equals("crew:back")) setScreen("main");
    }
  }

  public List<Map<String, Object>> crewTalks(String who) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Map<String, Object> t : Data.crewTalks()) if (who.equals(Json.str(t, "who"))) out.add(t);
    return out;
  }

  public String crewTalkState(Map<String, Object> talk) {
    if (save.has("talks", Json.str(talk, "id"))) return "done";
    if (save.i("chapters") < Json.i(talk, "req", 0)) return "locked";
    return "open";
  }

  public void startCrewTalk(String id) {
    Map<String, Object> talk = null;
    for (Map<String, Object> t : Data.crewTalks()) if (Json.str(t, "id").equals(id)) talk = t;
    if (talk == null) return;
    if ("locked".equals(crewTalkState(talk))) {
      ui.toast("Assunto bloqueado. Volta no capítulo " + (Json.i(talk, "req", 0) + 1) + ".", UI.RED, 3.4);
      audio.sfx("deny");
      return;
    }
    audio.sfx("ui");
    Map<String, Object> t = talk;
    ui.say(Data.rows(t.get("pages")), () -> {
      if (!save.has("talks", Json.str(t, "id"))) {
        save.add("talks", Json.str(t, "id"));
        String who = Json.str(t, "who");
        Map<String, Object> rel = save.map("relationships");
        rel.put(who, Fx.clamp(Json.num(rel, who, 0) + 1, -5, 10));
        addMare(15, true);
        ui.toast("CONVERSA NOVA · " + Json.str(t, "title") + " · +1 ♥ · +15 maré", UI.VIOLET, 4);
        audio.sfx("quest");
        persist();
      }
    });
  }

  public void addMare(int n, boolean quiet) {
    if (n == 0) return;
    save.set("mare", Math.max(0, tide() + n));
    if (!quiet) ui.toast("MARÉ +" + n + " · " + tide(), UI.BLUE, 3);
  }

  public int tide() { return Math.max(0, (int) Math.round(Json.num(save.root, "mare", 0))); }
  public int tideNeed(int i) {
    int[] steps = Data.tideSteps();
    return steps[Fx.clamp(i, 0, steps.length - 1)];
  }
  public boolean tideMet(int i) { return tide() >= tideNeed(i); }
  public String tideHint() { return Json.str(Data.story, "TIDE_HINT", "ganhe maré em vitórias, relíquias e segredos"); }

  public boolean chapterUnlocked(int i) {
    if (i < 0 || i > save.i("chapters")) return false;
    if (save.flag("postgame")) return true;
    return tideMet(i);
  }

  public boolean minigameCleared(String chapterId) {
    return Json.bool(save.map("minigameClears"), chapterId, false);
  }

  public int starsFor(String id) {
    return Json.i(Json.obj(save.map("best"), "ch:" + id), "stars", 0);
  }

  public int starsTotal() {
    int n = 0;
    for (Map<String, Object> c : Data.chapters()) n += starsFor(Json.str(c, "id"));
    return n;
  }

  public int bestOf(String id) { return Json.i(Json.obj(save.map("best"), "ch:" + id), "score", 0); }
  public int mapBest(String id) { return Json.i(Json.obj(save.map("best"), "map:" + id), "score", 0); }

  public String rankName() {
    List<Map<String, Object>> ranks = Data.ranks();
    String name = ranks.isEmpty() ? "Prancha de Isopor" : Json.str(ranks.get(0), "name");
    for (Map<String, Object> r : ranks) if (save.i("xp") >= Json.i(r, "xp", 0)) name = Json.str(r, "name");
    return name;
  }

  public double rankProgress() {
    List<Map<String, Object>> ranks = Data.ranks();
    int idx = 0;
    for (int i = 0; i < ranks.size(); i++) if (save.i("xp") >= Json.i(ranks.get(i), "xp", 0)) idx = i;
    if (idx >= ranks.size() - 1) return 1;
    double a = Json.num(ranks.get(idx), "xp", 0), b = Json.num(ranks.get(idx + 1), "xp", 1);
    return Fx.clamp((save.i("xp") - a) / Math.max(1, b - a), 0, 1);
  }

  public String nextRankText() {
    List<Map<String, Object>> ranks = Data.ranks();
    int idx = 0;
    for (int i = 0; i < ranks.size(); i++) if (save.i("xp") >= Json.i(ranks.get(i), "xp", 0)) idx = i;
    if (idx >= ranks.size() - 1) return "ranking máximo";
    return (int) (Json.num(ranks.get(idx + 1), "xp", 0) - save.i("xp")) + " XP pro próximo";
  }

  public String goalText(Map<String, Object> c) {
    Map<String, Object> g = Json.obj(c, "goal");
    String type = Json.str(g, "type");
    int v = Json.i(g, "value", 0);
    return switch (type) {
      case "score" -> "Faça " + v + " pontos";
      case "gates" -> "Passe " + v + " gates";
      case "relics" -> "Colete " + v + " relíquias";
      case "pipa" -> "Corte " + v + " pipas rivais";
      case "surf" -> "Surfe " + v + " ondas clássicas";
      case "flags" -> "Capture " + v + " bandeiras";
      case "team" -> "Faça " + v + " pontos com o time";
      case "place" -> "Termine em 1º lugar";
      default -> "Sobreviva";
    };
  }

  public String ticker() {
    List<Map<String, Object>> news = Data.news();
    if (news.isEmpty()) return "";
    int seed = (int) (time / 24);
    return Json.str(news.get(Math.floorMod(seed * 7, news.size())), "text", "");
  }

  public String nextHolidayText() {
    List<Map<String, Object>> hs = Data.holidays();
    if (hs.isEmpty()) return "—";
    Map<String, Object> h = hs.get(Math.floorMod((int) (time / 60), hs.size()));
    return Json.str(h, "name", "—");
  }

  public boolean mapUnlocked(String id) {
    int at = Data.mapOrder.indexOf(id);
    return at >= 0 && at <= save.i("chapters");
  }

  public String clockText(Run r) {
    if (r == null) return "";
    return String.format(Locale.ROOT, "%02d:%02d", (int) (r.time / 60), (int) (r.time % 60));
  }

  public String periodLabel(Run r) {
    if (r == null) return "";
    if (r.periods <= 1) return "TEMPO ÚNICO";
    return (r.period + 1) + "º TEMPO · " + r.periodWins.size() + "/" + r.periods;
  }

  /* -------------------------------------------------------------------- maps */
  private void updateMaps() {
    int n = Data.mapOrder.size();
    if (input.hit("ArrowLeft", "KeyA")) { mapIndex = (mapIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowRight", "KeyD")) { mapIndex = (mapIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowUp", "KeyW")) { mapIndex = (mapIndex + n - 4 + n) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { mapIndex = (mapIndex + 4) % n; audio.sfx("select"); }
    if (input.hit("Enter", "KeyE", "Space")) { activate("maps:start"); return; }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("map:")) {
        mapIndex = Math.max(0, Data.mapOrder.indexOf(id.substring(4)));
        audio.sfx("select");
      } else activate(id);
    }
  }

  private void updateWorld() {
    int n = Data.islands().size();
    if (input.hit("ArrowUp", "KeyW")) { worldIndex = (worldIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { worldIndex = (worldIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("Enter", "KeyE", "Space")) { activate("world:start"); return; }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id != null) activate(id);
    }
  }

  private void updatePost() {
    List<Map<String, Object>> acts = postActions();
    int n = Math.max(1, acts.size());
    if (input.hit("ArrowUp", "KeyW")) { postIndex = (postIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { postIndex = (postIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("Enter", "KeyE", "Space")) { activate("post:start"); return; }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("post:act:")) {
        postIndex = Integer.parseInt(id.substring(9));
        audio.sfx("select");
      } else activate(id);
    }
  }

  public List<Map<String, Object>> postActions() {
    List<Map<String, Object>> out = new ArrayList<>();
    List<Map<String, Object>> legend = Data.legend();
    for (int i = 0; i < legend.size(); i++) {
      Map<String, Object> c = legend.get(i);
      boolean open = i <= save.i("legend");
      boolean done = save.i("legend") > i;
      out.add(Json.map("kind", "legend", "index", i, "title", Json.str(c, "title"),
          "sub", Json.str(c, "tag") + " · " + Json.str(c, "map"),
          "desc", Json.str(c, "tips"), "open", open, "done", done,
          "badge", done ? "VENCIDA" : open ? "ABERTA" : "TRANCADA"));
    }
    List<Map<String, Object>> heats = Data.postgameHeats();
    for (int i = 0; i < heats.size(); i++) {
      Map<String, Object> h = heats.get(i);
      out.add(Json.map("kind", "heat", "index", i, "title", Json.str(h, "title"),
          "sub", "LIGA 2010 ETERNA · " + Json.str(h, "map"),
          "desc", "Heat rápido contra três rivais. Sem tempo para respirar.",
          "open", save.flag("postgame"), "done", false,
          "badge", "HEAT " + (i + 1)));
    }
    List<Map<String, Object>> hangs = Data.hangouts();
    for (int i = 0; i < hangs.size(); i++) {
      Map<String, Object> h = hangs.get(i);
      boolean open = save.i("chapters") >= Json.i(h, "req", 0);
      boolean done = Json.bool(save.map("hangouts"), Json.str(h, "id"), false);
      out.add(Json.map("kind", "hangout", "index", i, "title", Json.str(h, "title"),
          "sub", "ROLÊ COM " + Json.str(h, "friend"),
          "desc", Json.str(h, "tips"), "open", open, "done", done,
          "badge", done ? "FEITO" : open ? "ABERTO" : "CAP. " + (Json.i(h, "req", 0) + 1)));
    }
    return out;
  }

  private void updateGallery() {
    if (input.hit("ArrowLeft", "KeyA")) { galleryTab = (galleryTab + 4) % 5; audio.sfx("select"); }
    if (input.hit("ArrowRight", "KeyD")) { galleryTab = (galleryTab + 1) % 5; audio.sfx("select"); }
    if (input.hit("Escape")) { setScreen("bonus".equals(screenName) ? "main" : "main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("gallery:tab:")) galleryTab = Integer.parseInt(id.substring(12));
      else if (id.equals("gallery:tape")) setScreen("tape");
      else activate(id);
    }
  }

  /* -------------------------------------------------------------------- tape */
  public void openTape() {
    tapeIndex = Fx.clamp(tapeIndex, 0, Math.max(0, Data.tapes().size() - 1));
    syncTapes();
    Map<String, Object> t = Data.tapes().get(tapeIndex);
    tapePlaying = false;
    tapeTrack = Json.str(t, "track", "menu2000");
  }

  private void updateTape() {
    int n = Data.tapes().size();
    if (input.hit("ArrowUp", "KeyW")) { tapeIndex = (tapeIndex + n - 3) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { tapeIndex = (tapeIndex + 3) % n; audio.sfx("select"); }
    if (input.hit("ArrowLeft", "KeyA")) { tapeIndex = (tapeIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowRight", "KeyD")) { tapeIndex = (tapeIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("Escape")) { tapePlaying = false; setScreen("main"); return; }
    if (input.hit("Enter", "KeyE", "Space")) { toggleTape(); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.equals("tape:toggle")) toggleTape();
      else if (id.startsWith("tape:")) {
        tapeIndex = Integer.parseInt(id.substring(5));
        audio.sfx("select");
      }
    }
  }

  public void toggleTape() {
    Map<String, Object> t = Data.tapes().get(tapeIndex);
    if (!save.has("tapes", Json.str(t, "id"))) {
      ui.toast("FITA TRANCADA: " + tapeUnlockText(t), UI.RED, 3);
      audio.sfx("deny");
      return;
    }
    tapePlaying = !tapePlaying;
    tapeTrack = Json.str(t, "track", "menu2000");
    audio.musicOn = tapePlaying;
    audio.setTrack(tapeTrack);
    audio.sfx("tape");
  }

  public String tapeUnlockText(Map<String, Object> t) {
    Map<String, Object> u = Json.obj(t, "unlock");
    if (Json.bool(u, "free", false)) return "fita livre";
    if (u.containsKey("chapters")) return "termine o capítulo " + Json.i(u, "chapters", 0);
    if (u.containsKey("relics")) return "ache " + Json.i(u, "relics", 0) + " relíquias";
    if (u.containsKey("eggs")) return Json.i(u, "eggs", 0) + " segredos";
    if (u.containsKey("achievements")) return Json.i(u, "achievements", 0) + " conquistas";
    if (u.containsKey("bonus")) return "fases bônus";
    return "condição secreta";
  }

  public boolean tapeUnlockMet(Map<String, Object> t) {
    Map<String, Object> u = Json.obj(t, "unlock");
    if (Json.bool(u, "free", false)) return true;
    if (u.containsKey("chapters")) return save.i("chapters") >= Json.i(u, "chapters", 0);
    if (u.containsKey("relics")) return save.count("relics") >= Json.i(u, "relics", 0);
    if (u.containsKey("eggs")) return save.count("eggs") >= Json.i(u, "eggs", 0);
    if (u.containsKey("achievements")) return save.count("achievements") >= Json.i(u, "achievements", 0);
    return false;
  }

  public void syncTapes() {
    for (Map<String, Object> t : Data.tapes()) {
      String id = Json.str(t, "id");
      if (!save.has("tapes", id) && tapeUnlockMet(t)) {
        save.add("tapes", id);
        ui.toast("FITA DESBLOQUEADA: " + Json.str(t, "title"), UI.GOLD, 3.4);
      }
    }
  }

  /* ------------------------------------------------------------------- remix */
  public List<Map<String, Object>> remixMods() { return mods.all(); }

  private void updateRemix() {
    int n = Math.max(1, remixMods().size());
    if (input.hit("ArrowUp", "KeyW")) { remixIndex = (remixIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { remixIndex = (remixIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("Enter", "KeyE", "Space")) {
      if (remixIndex < remixMods().size()) toggleRemix(Json.str(remixMods().get(remixIndex), "id"));
      return;
    }
    if (input.hit("KeyR")) { toggleZoeira(); return; }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("remix:toggle:")) toggleRemix(id.substring(13));
      else if (id.equals("remix:preset")) toggleZoeira();
      else if (id.equals("remix:back")) setScreen("main");
    }
  }

  private void toggleRemix(String id) {
    if (id == null) return;
    mods.toggle(id);
    boolean on = mods.isOn(id);
    audio.sfx(on ? "quest" : "deny");
    String title = id;
    for (Map<String, Object> m : remixMods()) if (Json.str(m, "id").equals(id)) title = Json.str(m, "title");
    ui.toast((on ? "LIGADO: " : "DESLIGADO: ") + title, on ? UI.GREEN : UI.DIM, 2.4);
    persist();
  }

  private void toggleZoeira() {
    boolean turnOn = !(mods.on.size() == remixMods().size());
    mods.on.clear();
    if (turnOn) for (Map<String, Object> m : remixMods()) mods.on.add(Json.str(m, "id"));
    audio.sfx(turnOn ? "quest" : "ui");
    ui.toast(turnOn ? "ZOEIRA TOTAL: tudo ligado. Reza pro modem."
        : "Zoeira desligada. O modem agradece.", turnOn ? UI.GOLD : UI.DIM, 3);
    persist();
  }

  /* ----------------------------------------------------------------- options */
  private void updateOptions() {
    int n = 10;
    if (input.hit("ArrowUp", "KeyW")) { optIndex = (optIndex + n - 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { optIndex = (optIndex + 1) % n; audio.sfx("select"); }
    if (input.hit("ArrowLeft", "KeyA")) { adjustOption(optIndex, -1); return; }
    if (input.hit("ArrowRight", "KeyD")) { adjustOption(optIndex, 1); return; }
    if (input.hit("Enter", "KeyE", "Space")) {
      if (optIndex == 9) { confirmReset(); return; }
      adjustOption(optIndex, 1);
      return;
    }
    if (input.hit("Escape")) { setScreen("main"); return; }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id == null) return;
      if (id.startsWith("opt:left:")) adjustOption(Integer.parseInt(id.substring(9)), -1);
      else if (id.startsWith("opt:right:")) adjustOption(Integer.parseInt(id.substring(10)), 1);
      else if (id.startsWith("opt:")) {
        optIndex = Integer.parseInt(id.substring(4));
        if (optIndex == 9) confirmReset(); else adjustOption(optIndex, 1);
      } else if (id.equals("options:back")) setScreen("main");
    }
  }

  private void confirmReset() {
    if (resetConfirm <= 0) { resetConfirm = 4; audio.sfx("deny"); return; }
    save.root = Save.fresh();
    mods.on.clear();
    persist();
    ui.toast("Progresso zerado. A internet agradece.", UI.ROSE, 3);
    setScreen("main");
  }

  private void adjustOption(int idx, int dir) {
    switch (idx) {
      case 0 -> { musicVol = Fx.clamp(Math.round((musicVol + dir * 0.1) * 10) / 10.0, 0, 1); audio.setMusicVolume(musicVol); }
      case 1 -> { sfxVol = Fx.clamp(Math.round((sfxVol + dir * 0.1) * 10) / 10.0, 0, 1); audio.setSfxVolume(sfxVol); }
      case 2 -> cycleWindow(dir);
      case 3 -> {
        String[] q = {"auto", "low", "med", "high"};
        int at = Math.max(0, Arrays.asList(q).indexOf(settings.quality));
        settings.quality = q[Math.floorMod(at + dir, q.length)];
        applyPerf(settings.quality, false);
      }
      case 4 -> settings.shake = !settings.shake;
      case 5 -> settings.scanlines = !settings.scanlines;
      case 6 -> settings.minimap = !settings.minimap;
      case 7 -> settings.banter = !settings.banter;
      case 8 -> {
        I18n.cycle(dir);
        settings.locale = I18n.locale;
        ui.toast("Idioma: " + I18n.label(), UI.BLUE, 2);
      }
      default -> { }
    }
    audio.sfx("ui");
    persist();
  }

  /* --------------------------------------------------------------- activation */
  public void activate(String id) {
    if (id == null) return;
    if (id.startsWith("opt:")) return;
    switch (id) {
      case "main:career" -> setScreen("career");
      case "main:crew" -> setScreen("crew");
      case "main:world" -> setScreen("world");
      case "main:minigames" -> { setScreen("minigames", true); minigames.showMenu("main"); }
      case "main:post" -> setScreen("post");
      case "main:bonus" -> setScreen("gallery");
      case "main:remix" -> setScreen("remix");
      case "main:options" -> setScreen("options");
      case "main:quit" -> quitGame();
      case "main:comp" -> startHeat(Data.mapOrder.get(0));
      case "main:life" -> startExplore("vila2000");
      case "career:start" -> startChapter(careerIndex);
      case "career:back" -> setScreen("main");
      case "maps:start" -> startExplore(Data.mapOrder.get(Fx.clamp(mapIndex, 0, Data.mapOrder.size() - 1)));
      case "maps:back" -> setScreen("main");
      case "world:start" -> {
        Map<String, Object> isl = Data.islands().get(Fx.clamp(worldIndex, 0, Data.islands().size() - 1));
        startExplore(Json.str(isl, "map", "fy_pool_day"));
      }
      case "world:back" -> setScreen("main");
      case "post:start" -> {
        List<Map<String, Object>> acts = postActions();
        if (acts.isEmpty()) return;
        Map<String, Object> a = acts.get(Fx.clamp(postIndex, 0, acts.size() - 1));
        if (!Json.bool(a, "open", true)) { audio.sfx("deny"); return; }
        int i = Json.i(a, "index", 0);
        switch (Json.str(a, "kind")) {
          case "legend" -> startLegend(i);
          case "heat" -> startLeague(i);
          case "hangout" -> startHangout(i);
          default -> { }
        }
      }
      case "minigames:back" -> setScreen("main");
      case "pause:0" -> setScreen("play", true);
      case "pause:1" -> { if (run != null) startConfig(run.cfg); }
      case "pause:2" -> { run = null; setScreen("main"); }
      case "pause:3" -> quitGame();
      case "pause:resume" -> setScreen("play", true);
      case "pause:restart" -> { if (run != null) startConfig(run.cfg); }
      case "pause:quit" -> { run = null; setScreen("main"); }
      default -> { }
    }
  }

  /* ------------------------------------------------------------- run builders */
  public void startChapter(int i) {
    List<Map<String, Object>> chapters = Data.chapters();
    if (i < 0 || i >= chapters.size()) return;
    Map<String, Object> c = chapters.get(i);
    if (!chapterUnlocked(i)) {
      ui.toast("CAPÍTULO TRANCADO · " + tideHint(), UI.RED, 3.4);
      audio.sfx("deny");
      return;
    }
    Map<String, Object> mg = Json.obj(c, "minigame");
    if (!mg.isEmpty() && !minigameCleared(Json.str(c, "id"))) {
      openMinigame(Json.str(mg, "id"), Json.map("chapterIndex", i, "returnTo", "career"));
      return;
    }
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "career");
    cfg.put("id", "ch:" + Json.str(c, "id"));
    cfg.put("chapterIndex", i);
    cfg.put("title", Json.str(c, "title"));
    cfg.put("mapId", Json.str(c, "map", "fy_pool_day"));
    cfg.put("duration", Json.num(c, "duration", 540));
    cfg.put("goal", new LinkedHashMap<>(Json.obj(c, "goal")));
    cfg.put("rivals", Json.list(c, "rivals"));
    cfg.put("allies", Json.list(c, "allies"));
    cfg.put("weather", Json.str(c, "weather", ""));
    cfg.put("music", Json.str(c, "music", ""));
    cfg.put("intro", Json.list(c, "intro"));
    cfg.put("mods", Json.list(c, "mods"));
    startConfig(cfg);
  }

  public void startExplore(String mapId) {
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "explore");
    cfg.put("id", "explore:" + mapId);
    cfg.put("title", "MODO LIVRE · " + mapId);
    cfg.put("mapId", mapId);
    cfg.put("duration", 420);
    Map<String, Object> goal = new LinkedHashMap<>();
    goal.put("type", "score");
    goal.put("value", 6000);
    cfg.put("goal", goal);
    List<Object> rivals = new ArrayList<>();
    rivals.add(Json.map("name", "Kaká Pentelho", "variant", "roxo", "ai", 3));
    rivals.add(Json.map("name", "Bruxinha do Fotolog", "variant", "verde", "ai", 2));
    cfg.put("rivals", rivals);
    startConfig(cfg);
  }

  public void startHeat(String mapId) {
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "heat");
    cfg.put("id", "heat:" + mapId);
    cfg.put("title", "PARTIDA RÁPIDA · " + mapId);
    cfg.put("mapId", mapId);
    cfg.put("duration", 180);
    Map<String, Object> goal = new LinkedHashMap<>();
    goal.put("type", "score");
    goal.put("value", 6000);
    cfg.put("goal", goal);
    List<Object> rivals = new ArrayList<>();
    for (Object o : Json.list(Data.story, "HEAT").isEmpty() ? new ArrayList<>()
        : Json.list(Json.obj(Data.story, "HEAT"), "rivals")) rivals.add(o);
    cfg.put("rivals", rivals);
    startConfig(cfg);
  }

  public void startLeague(int heatIndex) {
    List<Map<String, Object>> heats = Data.postgameHeats();
    Map<String, Object> h = heats.get(Fx.clamp(heatIndex, 0, heats.size() - 1));
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "league");
    cfg.put("id", "league:" + heatIndex);
    cfg.put("leagueHeat", heatIndex);
    cfg.put("title", Json.str(h, "title"));
    cfg.put("mapId", Json.str(h, "map", "fy_pool_day"));
    cfg.put("duration", Json.num(h, "duration", 165));
    Map<String, Object> goal = new LinkedHashMap<>();
    goal.put("type", "score");
    goal.put("value", 7000);
    cfg.put("goal", goal);
    cfg.put("rivals", Json.list(h, "rivals"));
    cfg.put("intro", Json.list(h, "intro"));
    cfg.put("mods", Json.list(h, "mods"));
    startConfig(cfg);
  }

  public void startLegend(int i) {
    List<Map<String, Object>> ls = Data.legend();
    Map<String, Object> c = ls.get(Fx.clamp(i, 0, ls.size() - 1));
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "legend");
    cfg.put("id", "legend:" + i);
    cfg.put("legendIndex", i);
    cfg.put("title", Json.str(c, "title"));
    cfg.put("mapId", Json.str(c, "map", "pool_temple"));
    cfg.put("duration", Json.num(c, "duration", 150));
    cfg.put("goal", new LinkedHashMap<>(Json.obj(c, "goal")));
    cfg.put("rivals", Json.list(c, "rivals"));
    cfg.put("weather", Json.str(c, "weather", ""));
    cfg.put("music", Json.str(c, "music", ""));
    cfg.put("intro", Json.list(c, "intro"));
    startConfig(cfg);
  }

  public void startHangout(int i) {
    List<Map<String, Object>> hs = Data.hangouts();
    Map<String, Object> h = hs.get(Fx.clamp(i, 0, hs.size() - 1));
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "hangout");
    cfg.put("id", "hangout:" + i);
    cfg.put("hangoutIndex", i);
    cfg.put("title", Json.str(h, "title"));
    cfg.put("mapId", Json.str(h, "map", "fy_pool_day"));
    cfg.put("duration", Json.num(h, "duration", 180));
    cfg.put("goal", new LinkedHashMap<>(Json.obj(h, "goal")));
    cfg.put("allies", List.of(Json.map("name", Json.str(h, "friend", "Naldo"),
        "variant", Json.str(h, "variant", "gelo"), "ai", 4)));
    cfg.put("intro", Json.list(h, "intro"));
    startConfig(cfg);
  }

  public void startBonus(int i) {
    List<Map<String, Object>> bs = Data.bonusStages();
    if (bs.isEmpty()) return;
    Map<String, Object> st = bs.get(Fx.clamp(i, 0, bs.size() - 1));
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "bonus");
    cfg.put("id", "bonus:" + Json.str(st, "id"));
    cfg.put("bonusIndex", i);
    cfg.put("title", Json.str(st, "title"));
    cfg.put("mapId", Json.str(st, "map", "surf_lagoon"));
    cfg.put("duration", Json.num(st, "duration", 270));
    cfg.put("goal", new LinkedHashMap<>(Json.obj(st, "goal")));
    cfg.put("rivals", Json.list(st, "rivals"));
    cfg.put("allies", Json.list(st, "allies"));
    cfg.put("weather", Json.str(st, "weather", ""));
    startConfig(cfg);
  }

  public void startDaily() {
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "daily");
    cfg.put("id", "daily:" + todayKey());
    cfg.put("title", "DESAFIO DO DIA · " + todayKey());
    cfg.put("mapId", "fy_pool_day");
    cfg.put("duration", 150);
    Map<String, Object> goal = new LinkedHashMap<>();
    goal.put("type", "score");
    goal.put("value", 5000);
    cfg.put("goal", goal);
    cfg.put("rivals", List.of(Json.map("name", "Kaká Pentelho", "variant", "roxo", "ai", 3)));
    startConfig(cfg);
  }

  public void startHoliday(String id) {
    List<Map<String, Object>> hs = Data.holidays();
    if (hs.isEmpty()) return;
    Map<String, Object> h = hs.get(0);
    if (id != null) for (Map<String, Object> x : hs) if (Json.str(x, "id").equals(id)) h = x;
    Map<String, Object> cfg = new LinkedHashMap<>();
    cfg.put("flow", "holiday");
    cfg.put("id", "holiday:" + Json.str(h, "id"));
    cfg.put("title", Json.str(h, "name"));
    cfg.put("mapId", Json.str(h, "map", "fy_pool_day"));
    cfg.put("duration", Json.num(h, "duration", 170));
    cfg.put("goal", new LinkedHashMap<>(Json.obj(h, "goal")));
    cfg.put("weather", Json.str(h, "weather", ""));
    cfg.put("music", Json.str(h, "track", ""));
    cfg.put("intro", Json.list(h, "intro"));
    startConfig(cfg);
  }

  public String todayKey() {
    LocalDate d = LocalDate.now();
    return d.getYear() + "-" + String.format("%02d", d.getMonthValue()) + "-" + String.format("%02d", d.getDayOfMonth());
  }

  /* ------------------------------------------------------------ run creation */
  public void startConfig(Map<String, Object> cfg) {
    double goalFactor = mods.num("goalFactor", 1);
    double durationFactor = mods.num("durationFactor", 1);
    int aiBonus = (int) mods.num("aiBonus", 0);
    double scoreFactor = mods.num("scoreFactor", 1);
    boolean solo = mods.has("soloRun");

    String flow = Json.str(cfg, "flow", "heat");
    Map<String, Object> goal = new LinkedHashMap<>(Json.obj(cfg, "goal"));
    int periods = "career".equals(flow) && !"place".equals(Json.str(goal, "type"))
        ? (int) Fx.clamp(mods.num("periods", 3), 1, 5) : 1;
    double duration = Math.max(20, Math.round(Json.num(cfg, "duration", 180) * durationFactor));
    if (!"place".equals(Json.str(goal, "type"))) {
      goal.put("value", Math.round(Json.num(goal, "value", 1000) * goalFactor));
    }
    if (periods > 1) {
      double base = Json.num(goal, "value", 1000) * (periods > 3 ? 3.0 / periods : 1);
      List<Object> per = new ArrayList<>();
      double total = 0;
      for (int k = 0; k < periods; k++) {
        double mul = k == periods - 1 ? 1.25 : 1;
        long v = Math.max(1, Math.round(base * mul));
        per.add(v);
        total += v;
      }
      goal.put("per", per);
      goal.put("value", Math.round(total));
    }

    MapData map = Data.map(Json.str(cfg, "mapId", "fy_pool_day"));
    List<double[]> taken = new ArrayList<>();
    double[] spawn = findSpawn(map, map.spawnX, map.spawnY, taken);
    taken.add(spawn);
    Rider player = new Rider(map, Json.map("isPlayer", true, "name", "Zel",
        "variant", "zel", "scoreMul", scoreFactor, "x", spawn[0], "y", spawn[1]));

    List<Object> rivalDefs = Json.list(cfg, "rivals");
    if (solo) rivalDefs = new ArrayList<>();
    List<Rider> riders = new ArrayList<>();
    for (int i = 0; i < rivalDefs.size(); i++) {
      Map<String, Object> r = Json.obj(rivalDefs.get(i));
      double ang = (i / (double) Math.max(1, rivalDefs.size())) * Math.PI * 2;
      double rx = Fx.clamp(Math.round(spawn[0] + Math.cos(ang) * (4 + i)), 2, map.w - 3);
      double ry = Fx.clamp(Math.round(spawn[1] + Math.sin(ang) * (3 + i)), 2, map.h - 3);
      double[] s = findSpawn(map, rx, ry, taken);
      taken.add(s);
      Rider rider = new Rider(map, Json.map("name", Json.str(r, "name", "Rival"),
          "variant", Json.str(r, "variant", "roxo"),
          "ai", Math.min(7, Json.i(r, "ai", 1) + aiBonus), "x", s[0], "y", s[1]));
      rider.legend = Json.bool(r, "legend", false);
      if (rider.variant.equals("zel") || rider.legend) rider.variant = "lenda";
      riders.add(rider);
    }
    List<Object> allyDefs = Json.list(cfg, "allies");
    for (int i = 0; i < allyDefs.size(); i++) {
      Map<String, Object> a = Json.obj(allyDefs.get(i));
      double ang = ((i + rivalDefs.size()) / (double) Math.max(1, rivalDefs.size() + allyDefs.size())) * Math.PI * 2;
      double ax = Fx.clamp(Math.round(spawn[0] + Math.cos(ang) * 3), 2, map.w - 3);
      double ay = Fx.clamp(Math.round(spawn[1] + Math.sin(ang) * 3), 2, map.h - 3);
      double[] s = findSpawn(map, ax, ay, taken);
      taken.add(s);
      Rider rider = new Rider(map, Json.map("name", Json.str(a, "name", "Aliado"),
          "variant", Json.str(a, "variant", "azul"), "ai", Json.i(a, "ai", 2),
          "x", s[0], "y", s[1]));
      rider.teamPlayer = true;
      rider.ally = true;
      riders.add(rider);
    }

    Run r = new Run();
    r.cfg = cfg;
    r.def = cfg;
    r.map = map;
    r.player = player;
    r.rivals = riders;
    r.periods = periods;
    r.period = 0;
    r.periodLen = duration / periods;
    r.time = r.periodLen;
    r.weather = Json.str(cfg, "weather", "").isEmpty()
        ? Json.str(map.themeDef, "weather", "sun") : Json.str(cfg, "weather");
    if (Json.str(cfg, "weather", "").isEmpty()) r.weather = "sun";
    r.track = Json.str(cfg, "music", "").isEmpty() ? null : Json.str(cfg, "music");
    r.goalType = Json.str(goal, "type", "score");
    r.goal = goal;
    r.modeLabel = switch (flow) {
      case "career" -> "HISTÓRIA";
      case "league" -> "LIGA";
      case "legend" -> "A LENDA";
      case "hangout" -> "ROLÊ";
      case "holiday" -> "FESTA DO ANO";
      case "daily" -> "DESAFIO DO DIA";
      case "explore" -> "MODO LIVRE";
      case "bonus" -> "BÔNUS";
      default -> "COMPETITIVO";
    };
    r.goalLabel = switch (r.goalType) {
      case "place" -> "LUGAR";
      case "flags" -> "CAPTURAS";
      case "team" -> "TIME";
      case "pipa" -> "PIPAS";
      case "surf" -> "ONDAS";
      default -> "META";
    };
    r.phase = "countdown";
    r.countdown = 3.4;
    r.relics = new ArrayList<>();
    for (int i = 0; i < map.relics.size(); i++) {
      Map<String, Object> rel = new LinkedHashMap<>();
      rel.put("id", map.relicIds.get(i));
      rel.put("x", map.relics.get(i)[0]);
      rel.put("y", map.relics.get(i)[1]);
      rel.put("taken", false);
      rel.put("respawn", 0.0);
      r.relics.add(rel);
    }
    r.gatePos = map.gate(0);
    r.camBounds = cameraBounds(map);
    if ("pipa".equals(r.goalType)) spawnKites(r);
    if ("surf".equals(r.goalType)) spawnWaves(r);
    if ("flags".equals(r.goalType)) setupFlags(r);
    if (mods.has("sharks")) {
      for (int i = 0; i < 4; i++) {
        r.fins.add(new double[]{Fx.rand(4, map.w - 4), Fx.rand(4, map.h - 4), Fx.rand(0, 6)});
      }
    }
    if (mods.has("turboEternal")) player.turbo = 100;

    run = r;
    result = null;
    screenName = "play";
    screenT = 0;
    audio.ensure();
    audio.sfx("quest");
    camera.snapTo(Iso.x(player.x, player.y), Iso.y(player.x, player.y) - 18);
    camera.bounds = r.camBounds;
    ui.toasts.clear();
    ui.showBanner(Json.str(cfg, "title", "SURFN"), "", UI.GOLD, 2.4);
    List<Object> intro = Json.list(cfg, "intro");
    if (!intro.isEmpty()) {
      ui.say(Data.rows(intro), () -> {
        if (run != null) run.phase = "countdown";
      });
    }
    persist();
  }

  public void startMinigameResult(Map<String, Object> res) {
    String id = Json.str(res, "id");
    boolean won = Json.bool(res, "won", false);
    int score = Json.i(res, "score", 0);
    Integer chapterIndex = res.containsKey("chapterIndex") ? Json.i(res, "chapterIndex", 0) : null;
    // skipping a chapter prova keeps the story moving, but awards nothing
    if (Json.bool(res, "skip", false)) {
      if (chapterIndex != null) {
        Map<String, Object> c = Data.chapters().get(Fx.clamp(chapterIndex, 0, Data.chapters().size() - 1));
        save.map("minigameClears").put(Json.str(c, "id"), true);
        careerIndex = chapterIndex;
        persist();
        ui.toast("PROVA PULADA · sem XP, sem recorde. O mar continua.", UI.BLUE, 4.5);
        startChapter(chapterIndex);
        return;
      }
      minigames.showMenu("main");
      setScreen("minigames", true);
      return;
    }
    Map<String, Object> rec = Json.obj(save.map("minigames"), id);
    rec.put("plays", Json.i(rec, "plays", 0) + 1);
    rec.put("best", Math.max(Json.i(rec, "best", 0), score));
    int xp = 0;
    if (won) {
      rec.put("wins", Json.i(rec, "wins", 0) + 1);
      xp = Json.i(rec, "wins", 1) == 1 ? 120 : 45;
      save.set("xp", save.i("xp") + xp);
      addMare(10, true);
    }
    save.map("minigames").put(id, rec);
    persist();
    if (chapterIndex != null) {
      Map<String, Object> c = Data.chapters().get(Fx.clamp(chapterIndex, 0, Data.chapters().size() - 1));
      Map<String, Object> mg = Json.obj(c, "minigame");
      if (won && !mg.isEmpty()) {
        save.map("minigameClears").put(Json.str(c, "id"), true);
        careerIndex = chapterIndex;
        persist();
        audio.sfx("quest");
        ui.toast("PROVA VENCIDA: " + Json.str(mg, "name") + " · +" + xp + " XP. Agora o mar.", UI.GREEN, 4.5);
        startChapter(chapterIndex);
        return;
      }
      careerIndex = chapterIndex;
      setScreen("career", true);
      ui.toast("A prova (" + Json.str(mg, "name") + ") não caiu. Tenta de novo.", UI.RED, 4);
      return;
    }
    minigames.showMenu("main");
    setScreen("minigames", true);
    ui.toast(won ? id.toUpperCase() + " VENCIDO · +" + xp + " XP" : id + ": " + score + " pts. Tenta de novo.",
        won ? UI.GREEN : UI.DIM, 4);
  }

  public void openMinigame(String id, Map<String, Object> opts) {
    setScreen("minigames", true);
    minigames.open(id, opts);
  }

  public double[] findSpawn(MapData map, double cx, double cy, List<double[]> taken) {
    for (int r = 0; r < Math.max(map.w, map.h); r++) {
      for (int dy = -r; dy <= r; dy++) {
        for (int dx = -r; dx <= r; dx++) {
          if (Math.abs(dx) != r && Math.abs(dy) != r) continue;
          double x = Fx.clamp(cx + dx, 1, map.w - 2), y = Fx.clamp(cy + dy, 1, map.h - 2);
          if (map.isSolid(x, y)) continue;
          boolean near = false;
          for (double[] s : taken) if (Math.hypot(s[0] - x, s[1] - y) < 2) near = true;
          if (near) continue;
          return new double[]{x, y};
        }
      }
    }
    return new double[]{Fx.clamp(cx, 1, map.w - 2), Fx.clamp(cy, 1, map.h - 2)};
  }

  public double[] cameraBounds(MapData map) {
    double minX = Iso.x(map.w - 1, 0) - 40, maxX = Iso.x(0, map.h - 1) + 40;
    double minY = -Screen.VH / 2.0, maxY = Iso.y(map.w - 1, map.h - 1) + Screen.VH / 2.0;
    return new double[]{Math.min(minX, maxX) - 200, Math.max(minX, maxX) + 200, minY - 100, maxY + 100};
  }

  /* --------------------------------------------------------------- play loop */
  private void updatePlay(double dt) {
    Run r = run;
    if (r == null) { setScreen("main"); return; }
    terrain.update(dt, r);
    if (ui.active()) { ui.updateDialog(dt, input); return; }
    if (input.hit("Escape")) { pauseIndex = 0; setScreen("paused", true); return; }

    if (r.countdown > 0) r.countdown -= dt;
    if ("countdown".equals(r.phase) && r.countdown <= 0) r.phase = "race";
    if (!"race".equals(r.phase)) {
      updateCamera(dt);
      return;
    }

    double ix = 0, iy = 0;
    if (input.down("KeyA", "ArrowLeft")) ix -= 1;
    if (input.down("KeyD", "ArrowRight")) ix += 1;
    if (input.down("KeyW", "ArrowUp")) iy -= 1;
    if (input.down("KeyS", "ArrowDown")) iy += 1;
    if (mods.has("invertControls")) { ix = -ix; iy = -iy; }
    double fx = ix, fy = iy;
    Rider player = r.player;

    if (input.hit("Space")) { if (player.ollie()) audio.sfx("jump"); }
    if (input.hit("ShiftLeft", "ShiftRight")) {
      if (player.startBoost()) {
        audio.sfx("boost");
        camera.kick(1.8);
        ui.showPopup("BOOST!", UI.GOLD, 0.8);
      }
    }
    if (input.hit("KeyJ")) player.doTrick("grab");
    if (input.hit("KeyK")) player.doTrick("spin");
    if (input.hit("KeyL")) player.doTrick("flip");

    final double pfx = fx, pfy = fy;
    player.update(dt, new Rider.Env() {
      public MapData map() { return r.map; }
      public Sea sea() { return sea; }
      public double inX() { return pfx; }
      public double inY() { return pfy; }
      public void onBail(String why) {
        audio.sfx("bail");
        if (mods.has("chaos2000")) { }
        ui.showPopup("WIPEOUT!", UI.ROSE, 0.9);
      }
      public void onTrick(Map<String, Object> tr, double pts, int combo) {
        audio.sfx("trick");
        ui.showPopup(Json.str(tr, "name") + " +" + (int) pts, Json.str(tr, "color", UI.GOLD), 1);
        if (combo > 2) ui.toast(randomLine("COMBO_LINES", UI.GOLD));
        particles.burst(Iso.x(player.x, player.y), Iso.y(player.x, player.y) - 20, "spark", 8);
      }
      public void onLand(Rider rider) {
        if (rider.justLaunched) {
          rider.justLaunched = false;
          audio.sfx("splash");
          sea.splash(Iso.x(rider.x, rider.y), Iso.y(rider.x, rider.y), 6);
        }
      }
    });

    // rivals
    for (Rider rv : r.rivals) {
      Map<String, Object> world = new LinkedHashMap<>();
      world.put("player", player);
      world.put("gatePos", rv.isPlayer ? r.gatePos : r.gatePos);
      world.put("relics", r.relics);
      world.put("def", r.def);
      double[] target = rv.isPlayer ? r.gatePos : rv.raceTarget(world);
      double[] dir = rv.think(dt, r.map, target, world);
      final double vx = dir[0], vy = dir[1];
      rv.update(dt, new Rider.Env() {
        public MapData map() { return r.map; }
        public Sea sea() { return sea; }
        public double inX() { return vx; }
        public double inY() { return vy; }
        public void onBail(String why) { }
      });
      rv.gateCd = Math.max(0, rv.gateCd - dt);
    }

    // gates for the player
    player.gateCd = Math.max(0, player.gateCd - dt);
    if (r.gatePos != null) {
      double dx = player.x - r.gatePos[0], dy = player.y - r.gatePos[1];
      if (dx * dx + dy * dy < 1.21 && player.gateCd <= 0) {
        passGate();
        player.gateCd = 2.4;
      }
      for (Rider rv : r.rivals) {
        double rdx = rv.x - r.gatePos[0], rdy = rv.y - r.gatePos[1];
        if (rdx * rdx + rdy * rdy < 1.21 && rv.gateCd <= 0) {
          rv.bankGate(null, r.gatePos);
        }
      }
    }
    // rival gates pass their own buoys
    for (Rider rv : r.rivals) {
      double[] g = rv.gatePos;
      if (g == null) continue;
      double ddx = rv.x - g[0], ddy = rv.y - g[1];
      if (ddx * ddx + ddy * ddy < 1.21 && rv.gateCd <= 0) rv.bankGate(null, g);
    }

    // relics
    for (Map<String, Object> rel : r.relics) {
      if (Json.bool(rel, "taken", false)) {
        rel.put("respawn", Json.num(rel, "respawn", 0) - dt);
        if (Json.num(rel, "respawn", 0) <= 0) rel.put("taken", false);
        continue;
      }
      double rx = Json.num(rel, "x", 0), ry = Json.num(rel, "y", 0);
      for (Rider rv : allRiders()) {
        if (Math.hypot(rv.x - rx, rv.y - ry) > 1.05) continue;
        rel.put("taken", true);
        rel.put("respawn", 14.0);
        rv.relics++;
        rv.comboUp();
        rv.addScore(260 * Math.max(2, rv.combo));
        if (rv.isPlayer) {
          save.add("relics", Json.str(rel, "id"));
          addMare(25, true);
          audio.sfx("pickup");
          ui.showPopup("+" + Json.str(rel, "id").toUpperCase(), UI.GOLD, 1);
          if (settings.banter) ui.toast(randomLine("RELIC_LINES", UI.GOLD));
          particles.burst(Iso.x(rx, ry), Iso.y(rx, ry) - 8, "star", 12);
        }
        break;
      }
    }

    // kites, waves and flags
    updateKites(dt, r);
    updateWaves(dt, r);
    updateFlags(dt, r);

    // team score
    if (r.team) {
      double t = player.score;
      for (Rider rv : r.rivals) if (rv.teamPlayer) t += rv.score;
      r.teamScore = t;
    }

    // banter
    r.banterT -= dt;
    if (r.banterT <= 0 && settings.banter) {
      r.banterT = Fx.rand(12, 20);
      ui.toast(randomLine("COMP_BANTER", UI.CREAM));
    }

    // clock
    r.time -= dt;
    updateCamera(dt);
    particles.update(dt);
    if (r.time <= 0) endPeriod();
    checkAchievements((int) player.score, player.bestCombo, false);
    if (input.hit("KeyP")) { /* pause alias */ }
  }

  private List<Rider> allRiders() {
    List<Rider> out = new ArrayList<>();
    if (run == null) return out;
    out.add(run.player);
    out.addAll(run.rivals);
    return out;
  }

  public String randomLine(String key, String color) {
    List<Object> l = Data.pickLines(key);
    if (l.isEmpty()) return "";
    return String.valueOf(l.get((int) Math.floor(Math.random() * l.size())));
  }

  private void passGate() {
    Run r = run;
    Rider p = r.player;
    p.gates++; p.comboUp();
    p.turbo = Fx.clamp(p.turbo + 16, 0, 100);
    int pts = 140 * p.combo;
    p.addScore(pts);
    ui.showPopup("GATE +" + pts, UI.BLUE, 0.9);
    if (settings.banter && Math.random() < 0.5) ui.toast(randomLine("GATE_LINES", UI.BLUE));
    audio.sfx("gate");
    particles.burst(Iso.x(r.gatePos[0], r.gatePos[1]), Iso.y(r.gatePos[0], r.gatePos[1]), "star", 14);
    if (!r.map.gates.isEmpty()) {
      for (int k = 0; k < 8; k++) {
        r.gateIdx = (r.gateIdx + 1) % r.map.gates.size();
        double[] g = r.map.gate(r.gateIdx);
        if (Math.hypot(g[0] - p.x, g[1] - p.y) > 3) { r.gatePos = g; break; }
      }
    }
  }

  /* --------------------------------------------------------------- objectives */
  private void spawnKites(Run r) {
    r.kites = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      Map<String, Object> k = new LinkedHashMap<>();
      k.put("x", Fx.rand(3, r.map.w - 4));
      k.put("y", Fx.rand(3, r.map.h - 4));
      k.put("ph", Fx.rand(0, 6.28));
      k.put("cut", false);
      r.kites.add(k);
    }
  }

  private void updateKites(double dt, Run r) {
    if (r.kites == null || r.kites.isEmpty()) return;
    for (Map<String, Object> k : r.kites) {
      if (Json.bool(k, "cut", false)) continue;
      k.put("ph", Json.num(k, "ph", 0) + dt);
      double kx = Json.num(k, "x", 0), ky = Json.num(k, "y", 0);
      double d = Math.hypot(r.player.x - kx, r.player.y - ky);
      if (d < 1.1 && r.player.speed() > 5) {
        k.put("cut", true);
        r.player.pipas++;
        r.player.addScore(200);
        r.player.comboUp();
        audio.sfx("chopped");
        ui.showPopup("PIPA CORTADA " + r.player.pipas + "/" + r.goalValue(), UI.GREEN, 1.2);
        particles.burst(Iso.x(kx, ky), Iso.y(kx, ky), "leaf", 10);
      }
    }
  }

  private void spawnWaves(Run r) {
    r.wavesSpawned = new ArrayList<>();
    for (int i = 0; i < 10; i++) {
      Map<String, Object> w = new LinkedHashMap<>();
      w.put("x", Fx.rand(3, r.map.w - 4));
      w.put("y", Fx.rand(3, r.map.h - 4));
      w.put("taken", false);
      r.wavesSpawned.add(w);
    }
  }

  private void updateWaves(double dt, Run r) {
    if (r.wavesSpawned == null) return;
    for (Map<String, Object> w : r.wavesSpawned) {
      if (Json.bool(w, "taken", false)) continue;
      double wx = Json.num(w, "x", 0), wy = Json.num(w, "y", 0);
      if (Math.hypot(r.player.x - wx, r.player.y - wy) < 1.2 && !r.player.air) {
        w.put("taken", true);
        r.player.waves++;
        r.player.addScore(300);
        audio.sfx("wave");
        ui.showPopup("ONDA CLÁSSICA " + r.player.waves + "/" + r.goalValue(), UI.BLUE, 1.2);
      }
    }
  }

  private void setupFlags(Run r) {
    r.flags = new ArrayList<>();
    double bx = r.map.w / 2.0, by = r.map.h - 4;
    r.baseX = bx; r.baseY = by;
    for (int i = 0; i < 3; i++) {
      Map<String, Object> f = new LinkedHashMap<>();
      f.put("x", Fx.rand(4, r.map.w - 5));
      f.put("y", Fx.rand(4, r.map.h - 5));
      f.put("carried", false);
      r.flags.add(f);
    }
  }

  private void updateFlags(double dt, Run r) {
    if (r.flags == null) return;
    for (Map<String, Object> f : r.flags) {
      double fx = Json.num(f, "x", 0), fy = Json.num(f, "y", 0);
      if (!Json.bool(f, "carried", false)) {
        if (Math.hypot(r.player.x - fx, r.player.y - fy) < 1.1) {
          f.put("carried", true);
          audio.sfx("pickup");
          ui.toast("BANDEIRA NA MÃO · leva pra base", UI.GOLD, 2);
        }
      } else {
        f.put("x", r.player.x);
        f.put("y", r.player.y);
        if (Math.hypot(r.player.x - r.baseX, r.player.y - r.baseY) < 1.6) {
          f.put("carried", false);
          f.put("taken", true);
          f.put("x", Fx.rand(4, r.map.w - 5));
          f.put("y", Fx.rand(4, r.map.h - 5));
          r.flagsPlayer++;
          r.player.addScore(500);
          audio.sfx("quest");
          ui.showPopup("CAPTURA " + r.flagsPlayer + "/" + r.goalValue(), UI.GREEN, 1.4);
        }
      }
    }
  }

  private void updateCamera(double dt) {
    Run r = run;
    if (r == null) return;
    Rider p = r.player;
    camera.bounds = r.camBounds != null ? r.camBounds : (r.camBounds = cameraBounds(r.map));
    if (r.camLead == null) r.camLead = new double[]{0, 0};
    double k = 1 - Math.pow(0.02, dt);
    r.camLead[0] += (p.vx - r.camLead[0]) * k;
    r.camLead[1] += (p.vy - r.camLead[1]) * k;
    // radical cam: lead the board, pull back with speed and lift with airtime
    double lx = p.x + Fx.clamp(r.camLead[0] * 0.2, -2.0, 2.0);
    double ly = p.y + Fx.clamp(r.camLead[1] * 0.2, -2.0, 2.0);
    camera.zoomT = 1.03 - Math.min(0.17, p.speed() * 0.012)
        - (p.air ? 0.03 : 0) - (p.boostT > 0 ? 0.04 : 0);
    camera.follow(Iso.x(lx, ly), Iso.y(lx, ly) - 18 - p.z * 0.35, dt);
  }

  private void endPeriod() {
    Run r = run;
    if (r == null) return;
    if (r.periods <= 1) { finishRun(false); return; }
    double now = r.goalProgress();
    double gain = Math.max(0, now - r.periodBase);
    double target = Math.max(1, r.goalValue() / (double) r.periods);
    List<Object> per = Json.list(r.goal, "per");
    if (r.period < per.size()) target = ((Number) per.get(r.period)).doubleValue();
    boolean won = gain >= target;
    r.periodWins.add(won);
    r.periodBase = now;
    r.lastGain = Math.round(gain);
    r.lastTarget = target;
    r.lastWon = won;
    audio.sfx(won ? "quest" : "deny");
    ui.showBanner((r.period + 1) + "º TEMPO FECHADO",
        r.lastGain + " / " + (int) target + " " + r.goalLabel, won ? UI.GREEN : UI.RED, 3);
    if (r.period + 1 < r.periods) {
      r.period++;
      r.phase = "countdown";
      r.countdown = 3.2;
      r.time = r.periodLen;
    } else {
      int wins = 0;
      for (Boolean b : r.periodWins) if (b) wins++;
      finishRun(wins >= Math.ceil(r.periods / 2.0));
    }
  }

  /* ---------------------------------------------------------------- results */
  public void finishRun(boolean winOverride) {
    Run r = run;
    if (r == null || "done".equals(r.phase)) return;
    r.phase = "done";
    Rider p = r.player;
    List<Rider> board = r.board();
    int pos = board.indexOf(p) + 1;
    int total = board.size();
    Map<String, Object> goal = r.goal;
    String type = r.goalType;
    int wonPeriods = 0;
    for (Boolean b : r.periodWins) if (b) wonPeriods++;
    boolean win = winOverride;
    if ("place".equals(type)) win = pos <= Json.num(goal, "value", 1);
    else if (r.periods > 1) win = wonPeriods >= Math.ceil(r.periods / 2.0);
    else win = r.goalDone();

    int stars = 0;
    double ratio = switch (type) {
      case "score" -> p.score / Json.num(goal, "value", 1);
      case "gates" -> p.gates / Json.num(goal, "value", 1);
      case "relics" -> p.relics / Json.num(goal, "value", 1);
      case "pipa" -> p.pipas / Json.num(goal, "value", 1);
      case "surf" -> p.waves / Json.num(goal, "value", 1);
      case "flags" -> r.flagsPlayer / Json.num(goal, "value", 1);
      case "team" -> r.teamScore / Json.num(goal, "value", 1);
      default -> win ? 2 : 1;
    };
    if ("place".equals(type)) stars = win ? (p.score > 4500 ? 3 : 2) : pos == 2 ? 1 : 0;
    else stars = ratio >= 2.2 ? 3 : ratio >= 1.5 ? 2 : ratio >= 1 ? 1 : 0;
    if (r.periods > 1) stars = Math.min(3, wonPeriods);
    if (!win) stars = Math.min(stars, 1);

    String flow = Json.str(r.cfg, "flow", "heat");
    int mare = switch (flow) {
      case "career" -> win ? 60 + stars * 20 : 12;
      case "legend" -> win ? 70 : 12;
      case "hangout" -> win ? 40 : 8;
      case "daily" -> win ? 45 : 8;
      case "holiday" -> win ? 45 : 8;
      case "bonus" -> win ? 35 : 8;
      case "event" -> win ? 30 : 6;
      case "heat" -> win ? 15 : 4;
      case "league" -> win ? 25 : 5;
      default -> 0;
    };
    if (mare > 0) addMare(mare, true);

    String reward = "";
    int xp = 0;
    switch (flow) {
      case "career" -> {
        int i = Json.i(r.cfg, "chapterIndex", 0);
        Map<String, Object> c = Data.chapters().get(Fx.clamp(i, 0, Data.chapters().size() - 1));
        String key = "ch:" + Json.str(c, "id");
        Map<String, Object> prev = Json.obj(save.map("best"), key);
        save.map("best").put(key, Json.map("score", Math.max(Json.i(prev, "score", 0), Math.round(p.score)),
            "stars", Math.max(Json.i(prev, "stars", 0), stars),
            "combo", Math.max(Json.i(prev, "combo", 0), p.bestCombo)));
        if (win) {
          xp = 140 + stars * 40;
          if (i == save.i("chapters")) {
            save.set("chapters", Math.min(Data.chapters().size(), i + 1));
            if (save.i("chapters") >= Data.chapters().size() && !save.flag("postgame")) {
              save.flag("postgame", true);
              reward = "PÓS-GAME LIBERADO: A LENDA ZEL";
            } else if (i + 1 < Data.chapters().size()) {
              int next = i + 1;
              reward = tideMet(next) ? "CAPÍTULO " + (next + 1) + " DESBLOQUEADO"
                  : "CAPÍTULO " + (next + 1) + " ABERTO · PEDE MARÉ " + tide() + "/" + tideNeed(next);
            }
          } else reward = "CAPÍTULO REJOGADO. AINDA CONTA.";
          if (i == Data.chapters().size() - 1) {
            save.flag("postgame", true);
            reward = "PÓS-GAME LIBERADO: A LENDA ZEL";
          }
        } else reward = "Tenta de novo. O mar não julga.";
      }
      case "heat" -> {
        String key = "map:" + r.map.id;
        Map<String, Object> prev = Json.obj(save.map("best"), key);
        save.map("best").put(key, Json.map("score", Math.max(Json.i(prev, "score", 0), Math.round(p.score)),
            "stars", Math.max(Json.i(prev, "stars", 0), stars)));
        xp = new int[]{180, 100, 60, 20}[Fx.clamp(pos - 1, 0, 3)];
        reward = pos == 1 ? "PRIMEIRO LUGAR! MANDA PRO ORKUT." : "Terminou em " + pos + "º. Treina mais.";
      }
      case "legend" -> {
        int i = Json.i(r.cfg, "legendIndex", 0);
        if (win) {
          xp = 420 + stars * 60;
          save.set("legend", Math.max(save.i("legend"), i + 1));
          if (i >= Data.legend().size() - 1) save.flag("legendDone", true);
          reward = i >= Data.legend().size() - 1 ? "A LENDA FOI DERRUBADA. O ARQUIPÉLAGO É SEU."
              : "LENDA " + (i + 1) + "/" + Data.legend().size() + " VENCIDA. A PRÓXIMA PROVA ABRIU.";
        } else reward = "A lenda ainda tá no topo. Respira e tenta de novo.";
      }
      case "hangout" -> {
        int i = Json.i(r.cfg, "hangoutIndex", 0);
        if (win) {
          save.map("hangouts").put(Json.str(Data.hangouts().get(i), "id"), true);
          xp = 240;
          reward = "ROLÊ COMPLETO COM " + Json.str(Data.hangouts().get(i), "friend").toUpperCase() + ".";
        } else reward = "O rolê terminou cedo. Chama a galera de novo.";
      }
      case "daily" -> {
        if (win) {
          xp = 300;
          Map<String, Object> d = save.map("daily");
          d.put("key", todayKey());
          d.put("done", true);
          d.put("streak", Json.i(d, "streak", 0) + 1);
          d.put("best", Math.max(Json.i(d, "best", 0), Math.round(p.score)));
          reward = "DESAFIO COMPLETO · STREAK " + Json.i(d, "streak", 1);
        } else reward = "O desafio de hoje continua aberto. Tenta de novo.";
      }
      case "bonus" -> {
        int i = Json.i(r.cfg, "bonusIndex", 0);
        Map<String, Object> st = Data.bonusStages().get(Fx.clamp(i, 0, Data.bonusStages().size() - 1));
        if (win) {
          boolean first = !save.map("bonus").containsKey(Json.str(st, "id"));
          save.map("bonus").put(Json.str(st, "id"), Math.max(1, stars));
          xp = first ? Json.i(st, "xp", 400) : (int) Math.round(Json.i(st, "xp", 400) * 0.3);
          reward = (first ? "FASE BÔNUS COMPLETA" : "BÔNUS REJOGADO") + " · +" + xp + " XP";
        } else reward = "Bônus não fechou. O arquivo continua aberto.";
      }
      case "league" -> {
        if (win) {
          xp = 260;
          save.set("leagueWins", save.i("leagueWins") + 1);
          save.set("leagueBest", Math.max(save.i("leagueBest"), Math.round(p.score)));
          reward = "HEAT VENCIDO! TOTAL " + save.i("leagueBest") + " PONTOS";
        } else reward = "A LIGA ACABOU NO HEAT " + (Json.i(r.cfg, "leagueHeat", 0) + 1) + ".";
      }
      case "holiday" -> {
        if (win) {
          xp = 500;
          save.map("holidays").put(Json.str(r.cfg, "id", "holiday"), "2026");
          reward = Json.str(r.cfg, "title") + " COMPLETO · +500 XP";
        } else reward = "A festa continua. Tenta de novo.";
      }
      default -> { }
    }

    save.set("xp", save.i("xp") + xp);
    save.set("runs", save.i("runs") + 1);
    save.set("bestCombo", Math.max(save.i("bestCombo"), p.bestCombo));
    Map<String, Object> lt = save.map("lifetime");
    lt.put("gates", Json.i(lt, "gates", 0) + p.gates);
    lt.put("relics", Json.i(lt, "relics", 0) + p.relics);
    lt.put("bails", Json.i(lt, "bails", 0) + p.bails);
    lt.put("score", Json.i(lt, "score", 0) + Math.round(p.score));
    persist();
    syncTapes();
    int newAch = checkAchievements((int) p.score, p.bestCombo, false);
    if (newAch > 0) reward += " · " + newAch + " CONQUISTA" + (newAch > 1 ? "S" : "");

    Result res = new Result();
    res.win = win;
    res.title = Json.str(r.cfg, "title", "SURFN");
    res.score = (int) p.score;
    res.pos = pos;
    res.total = total;
    res.bestCombo = p.bestCombo;
    res.gates = p.gates;
    res.relics = p.relics;
    res.bails = p.bails;
    res.pipas = p.pipas;
    res.waves = p.waves;
    res.milestones = 0;
    res.mare = mare;
    res.mareTotal = tide();
    res.stars = stars;
    res.reward = reward;
    res.goalLine = win ? "Objetivo cumprido." : "Objetivo: " + goalText(Map.of("goal", goal));
    res.best = Json.i(Json.obj(save.map("best"), Json.str(r.cfg, "id", "")), "score", 0);
    res.flow = flow;
    result = res;
    screenName = "results";
    screenT = 0;
    ui.banner = null;
    ui.popup = null;
    ui.closeDialogSilently();
    audio.sfx(win ? "quest" : "deny");
    if (win) camera.kick(2);
  }

  private void updateResults() {
    if (input.hit("KeyE", "Enter", "Space", "Escape") || input.clicked) continueAfterResult();
  }

  public void continueAfterResult() {
    Result res = result;
    run = null;
    if (res == null) { setScreen("main"); return; }
    switch (res.flow) {
      case "career" -> {
        careerIndex = Fx.clamp(save.i("chapters"), 0, Data.chapters().size() - 1);
        setScreen("career", true);
      }
      case "legend", "league", "hangout" -> setScreen("post", true);
      case "bonus" -> setScreen("gallery", true);
      default -> setScreen("main", true);
    }
    result = null;
  }

  private void updatePaused() {
    if (input.hit("Escape")) { setScreen("play", true); return; }
    if (input.hit("ArrowUp", "KeyW")) { pauseIndex = (pauseIndex + 3) % 4; audio.sfx("select"); }
    if (input.hit("ArrowDown", "KeyS")) { pauseIndex = (pauseIndex + 1) % 4; audio.sfx("select"); }
    if (input.hit("Enter", "KeyE", "Space")) {
      activate("pause:" + pauseIndex);
      return;
    }
    if (input.clicked) {
      String id = ui.hit(input.mx, input.my);
      if (id != null) activate(id);
    }
  }

  /* ------------------------------------------------------- achievements etc. */
  public int checkAchievements(int score, int combo, boolean quiet) {
    int gained = 0;
    for (Map<String, Object> a : Data.achievements()) {
      String id = Json.str(a, "id");
      if (save.has("achievements", id)) continue;
      if (!achievementMet(a, score, combo)) continue;
      save.add("achievements", id);
      save.set("xp", save.i("xp") + Json.i(a, "xp", 0));
      gained++;
      if (!quiet) {
        ui.toast("CONQUISTA: " + Json.str(a, "title"), UI.GOLD, 4);
        audio.sfx("achievement");
      }
    }
    if (gained > 0) { persist(); syncTapes(); }
    return gained;
  }

  public boolean achievementMet(Map<String, Object> a, int score, int combo) {
    int v = Json.i(a, "value", 1);
    Map<String, Object> lt = save.map("lifetime");
    return switch (Json.str(a, "kind")) {
      case "runs" -> save.i("runs") >= v;
      case "combo" -> Math.max(save.i("bestCombo"), combo) >= v;
      case "milestone" -> save.i("bestMilestone") >= v;
      case "gates" -> Json.i(lt, "gates", 0) >= v;
      case "relics" -> save.count("relics") >= v;
      case "chapters" -> save.i("chapters") >= v;
      case "legend" -> save.i("legend") >= v;
      case "holidays" -> save.map("holidays").size() >= v;
      case "tapes" -> save.count("tapes") >= v;
      case "eggs" -> save.count("eggs") >= v;
      case "bonus" -> save.map("bonus").size() >= v;
      case "modems" -> save.count("modems") >= v;
      case "events" -> save.map("events").size() >= v;
      case "score" -> score >= v;
      case "dailyStreak" -> Json.i(save.map("daily"), "streak", 0) >= v;
      default -> false;
    };
  }

  public String secretHint() {
    List<Map<String, Object>> codes = Data.secretCodes();
    if (codes.isEmpty()) return "";
    int at = Math.floorMod((int) (time / 18), codes.size());
    return Json.str(codes.get(at), "hint", "");
  }

  private void checkSecretCodes() {
    if (typeBuf.isEmpty()) return;
    String typed = typeBuf.toUpperCase(Locale.ROOT);
    for (Map<String, Object> code : Data.secretCodes()) {
      String c = Json.str(code, "code");
      if (typed.endsWith(c)) {
        typeBuf = "";
        if (save.has("eggs", Json.str(code, "id"))) return;
        save.add("eggs", Json.str(code, "id"));
        addMare(30, true);
        audio.sfx("unlock");
        ui.toast("ACHOU: " + c + " · +30 maré", UI.GOLD, 4);
        persist();
        syncTapes();
        return;
      }
    }
    if (typeBuf.length() > 24) typeBuf = typeBuf.substring(typeBuf.length() - 24);
  }

  /* ------------------------------------------------------------------ render */
  public void drawFrame(Painter p) {
    ui.begin();
    if ("play".equals(screenName) || "paused".equals(screenName) || "results".equals(screenName)) {
      if (run != null) drawWorldScaled(p);
      else sea.drawBackdrop(p, Json.obj(Data.themes, "pool"), true);
    }
    switch (screenName) {
      case "title" -> ui.drawTitle(p, this);
      case "main" -> ui.drawMain(p, this);
      case "career" -> ui.drawCareer(p, this);
      case "crew" -> ui.drawCrew(p, this);
      case "maps" -> ui.drawMaps(p, this);
      case "world" -> ui.drawWorld(p, this);
      case "post" -> ui.drawPostgame(p, this);
      case "gallery" -> ui.drawGallery(p, this);
      case "tape" -> ui.drawTape(p, this);
      case "remix" -> ui.drawRemix(p, this);
      case "options" -> ui.drawOptions(p, this);
      case "minigames" -> minigames.draw(p);
      case "results" -> ui.drawResults(p, this);
      case "paused" -> ui.drawPause(p, this);
      default -> { }
    }
    if ("play".equals(screenName)) {
      ui.drawHUD(p, this);
      ui.drawCountdown(p, this);
    }
    if (ui.active() && !"paused".equals(screenName)) ui.drawDialog(p, this);
    ui.drawToasts(p);
    ui.drawBanner(p);
    ui.drawPopup(p);
    ui.drawCRT(p, this);
  }

  /**
   * World-only downscaling: terrain, props and riders are rasterised at half
   * logical resolution and upscaled with nearest-neighbour, so the beach reads
   * as chunky pixel art while HUD text keeps full resolution.
   */
  private BufferedImage worldBuf;
  private Graphics2D worldG;
  private Painter worldP;
  public static final double WORLD_SCALE = 0.78;

  private void drawWorldScaled(Painter p) {
    int bw = Math.max(1, (int) Math.round(Screen.VW * WORLD_SCALE));
    int bh = Math.max(1, (int) Math.round(Screen.VH * WORLD_SCALE));
    if (worldBuf == null || worldBuf.getWidth() != bw || worldBuf.getHeight() != bh) {
      worldBuf = Painter.newImage(bw, bh);
      worldG = worldBuf.createGraphics();
      worldP = new Painter();
      worldP.bind(worldG);
      worldP.fontFamily = p.fontFamily;
    }
    worldG.setComposite(java.awt.AlphaComposite.Src);
    worldG.setColor(new java.awt.Color(0, 0, 0, 0));
    worldG.fillRect(0, 0, bw, bh);
    worldG.setComposite(java.awt.AlphaComposite.SrcOver);
    worldP.reset(WORLD_SCALE, WORLD_SCALE);
    drawWorld(worldP);
    p.setSmoothing(false);
    p.image(worldBuf, 0, 0, Screen.VW, Screen.VH);
  }

  public void drawWorld(Painter p) {
    Run r = run;
    if (r == null) return;
    Map<String, Object> theme = r.map.themeDef;
    sea.drawBackdrop(p, theme, true);
    p.save();
    double zoom = camera.zoom;
    if (Math.abs(zoom - 1) > 0.0005) {
      p.translate(Screen.VW / 2.0, Screen.VH / 2.0);
      p.scale(zoom, zoom);
      p.translate(-Screen.VW / 2.0, -Screen.VH / 2.0);
    }
    drawMap(p, r);
    terrain.drawSoft(p, r, camera, time);
    sea.drawWeather(p, theme);
    particles.draw(p);
    sea.drawShimmer(p);
    if ("explore".equals(Json.str(r.cfg, "flow"))) {
      Fx.text(p, "MODO LIVRE · " + r.map.name, Screen.VW / 2.0, 40, 8, UI.BLUE, "center", "#0b1026", true);
    }
  }

  public static final boolean SKIP_SEA = Boolean.getBoolean("surfn.nosea");

  private static final Map<String, String> PROP_ALIASES = Map.of(
      "chair", "chair", "barrel", "barrel", "crate", "crate");

  private static final Map<String, Double> PROP_SCALE = Map.of(
      "chair", 0.42, "barrel", 0.38, "crate", 0.33);

  public void drawMap(Painter p, Run r) {
    MapData map = r.map;
    terrain.drawGround(p, map, camera, time);
    terrain.drawLandmarks(p, map, camera, time);

    // props
    for (Map<String, Object> prop : map.props) {
      String kind = Json.str(prop, "kind");
      String artName = PROP_ALIASES.get(kind);
      double px = camera.sx(Iso.x(Json.num(prop, "gx", 0), Json.num(prop, "gy", 0)));
      double py = camera.sy(Iso.y(Json.num(prop, "gx", 0), Json.num(prop, "gy", 0))) + 10;
      if (px < -80 || px > Screen.VW + 80 || py < -120 || py > Screen.VH + 120) continue;
      Art.O o = new Art.O().flip(Json.bool(prop, "flip", false));
      if (artName != null) {
        o.scale(PROP_SCALE.getOrDefault(artName, 0.4));
        if (art.drawProp(p, artName, px, py, o)) continue;
      }
      art.drawSurf(p, kind, px, py, new Art.O().flip(Json.bool(prop, "flip", false)));
    }

    // gates
    for (int i = 0; i < map.gates.size(); i++) {
      double[] g = map.gates.get(i);
      double gx = camera.sx(Iso.x(g[0], g[1]));
      double gy = camera.sy(Iso.y(g[0], g[1]));
      if (gx < -60 || gx > Screen.VW + 60) continue;
      boolean main = r.gatePos != null && r.gatePos[0] == g[0] && r.gatePos[1] == g[1];
      p.save();
      p.setAlpha(main ? 1 : 0.45);
      art.drawSurf(p, main ? "gate" : "buoy_yel", gx, gy + Math.sin(time * 3 + i) * 3,
          new Art.O().anchor("bottom"));
      p.restore();
    }

    // relics
    for (Map<String, Object> rel : r.relics) {
      if (Json.bool(rel, "taken", false)) continue;
      double rx = camera.sx(Iso.x(Json.num(rel, "x", 0), Json.num(rel, "y", 0)));
      double ry = camera.sy(Iso.y(Json.num(rel, "x", 0), Json.num(rel, "y", 0)));
      if (rx < -40 || rx > Screen.VW + 40) continue;
      art.drawSurf(p, "rel_" + Json.str(rel, "id", "cd"), rx, ry - 6 + Math.sin(time * 3) * 3,
          new Art.O().anchor("bottom").scale(0.8));
    }

    // kites / waves / flags
    if (r.kites != null) {
      for (Map<String, Object> k : r.kites) {
        if (Json.bool(k, "cut", false)) continue;
        double kx = camera.sx(Iso.x(Json.num(k, "x", 0), Json.num(k, "y", 0)));
        double ky = camera.sy(Iso.y(Json.num(k, "x", 0), Json.num(k, "y", 0)));
        double lift = 18 + Math.sin(Json.num(k, "ph", 0) * 2) * 6;
        p.save();
        p.setFill("#ff8f6b");
        p.beginPath();
        p.moveTo(kx, ky - lift - 8);
        p.lineTo(kx + 7, ky - lift);
        p.lineTo(kx, ky - lift + 8);
        p.lineTo(kx - 7, ky - lift);
        p.closePath();
        p.fill();
        p.setStroke("rgba(255,255,255,0.6)");
        p.line(kx, ky - lift, kx + 10, ky);
        p.restore();
      }
    }
    if (r.wavesSpawned != null) {
      for (Map<String, Object> w : r.wavesSpawned) {
        if (Json.bool(w, "taken", false)) continue;
        double wx = camera.sx(Iso.x(Json.num(w, "x", 0), Json.num(w, "y", 0)));
        double wy = camera.sy(Iso.y(Json.num(w, "x", 0), Json.num(w, "y", 0)));
        p.save();
        p.setStroke("rgba(233,250,255,0.85)");
        p.setLineWidth(2);
        p.beginPath();
        p.ellipse(wx, wy, 18 + Math.sin(time * 2) * 3, 7);
        p.strokePath();
        p.restore();
      }
    }
    if (r.flags != null) {
      for (Map<String, Object> f : r.flags) {
        double fx = camera.sx(Iso.x(Json.num(f, "x", 0), Json.num(f, "y", 0)));
        double fy = camera.sy(Iso.y(Json.num(f, "x", 0), Json.num(f, "y", 0)));
        p.save();
        p.setFill(Json.bool(f, "carried", false) ? UI.GOLD : "#ff5a5f");
        p.fillRect(fx - 5, fy - 24, 10, 14);
        p.setStroke("#fbeec8");
        p.line(fx, fy - 10, fx, fy);
        p.restore();
      }
      double bx = camera.sx(Iso.x(r.baseX, r.baseY));
      double by = camera.sy(Iso.y(r.baseX, r.baseY));
      p.save();
      p.setAlpha(0.6);
      p.setStroke(UI.BLUE);
      p.setLineWidth(2);
      p.beginPath();
      p.ellipse(bx, by, 26, 10);
      p.strokePath();
      p.restore();
    }

    // riders, painter-sorted by depth
    List<Rider> riders = allRiders();
    riders.sort(Comparator.comparingDouble(rr -> rr.x + rr.y));
    for (Rider rr : riders) rr.draw(p, art, time, camera, r.map);

    terrain.drawLight(p, r, camera, time);
    p.restore();

    // weather wash
    String w = r.weather;
    if ("night".equals(w) || "glitch".equals(w)) {
      p.setFill("rgba(10,16,44,0.34)");
      p.fillRect(0, 0, Screen.VW, Screen.VH);
    } else if ("storm".equals(w)) {
      p.setFill("rgba(12,20,40,0.30)");
      p.fillRect(0, 0, Screen.VW, Screen.VH);
    } else if ("dusk".equals(w)) {
      p.setFill("rgba(255,140,90,0.10)");
      p.fillRect(0, 0, Screen.VW, Screen.VH);
    }
  }

  public void renderMenuRun(Painter p) {
    sea.drawCinematic(p, Json.obj(Data.themes, "pool"), time);
  }

  public final Minigames minigames = new Minigames(this);
  public final Terrain terrain = new Terrain();

  /* -------------------------------------------------------------------- types */
  public static final class Run {
    public Map<String, Object> cfg = new LinkedHashMap<>();
    public Map<String, Object> def = new LinkedHashMap<>();
    public MapData map;
    public Rider player;
    public List<Rider> rivals = new ArrayList<>();
    public Map<String, Object> goal = new LinkedHashMap<>();
    public String goalType = "score", goalLabel = "META", modeLabel = "COMPETITIVO";
    public int periods = 1, period;
    public double periodLen = 180, time = 180, countdown = 3.4, periodBase,
        lastGain, lastTarget, teamScore, banterT = 12;
    public boolean lastWon, team;
    public List<Boolean> periodWins = new ArrayList<>();
    public List<Map<String, Object>> relics = new ArrayList<>();
    public List<Map<String, Object>> kites, wavesSpawned, flags;
    public List<double[]> fins = new ArrayList<>();
    public double[] gatePos;
    public double[] camLead;
    public double[] camBounds;
    public int gateIdx, flagsPlayer;
    public double baseX, baseY;
    public String phase = "countdown", weather = "sun";
    public String track;

    public String defGoalType() { return goalType; }
    public int goalValue() { return Json.i(goal, "value", 1); }

    public double goalProgress() {
      return switch (goalType) {
        case "gates" -> player.gates / (double) goalValue();
        case "relics" -> player.relics / (double) goalValue();
        case "pipa" -> player.pipas / (double) goalValue();
        case "surf" -> player.waves / (double) goalValue();
        case "flags" -> flagsPlayer / (double) goalValue();
        case "team" -> teamScore / (double) goalValue();
        case "place" -> boardPos() <= goalValue() ? 1 : 0;
        default -> player.score / (double) goalValue();
      };
    }

    public boolean goalDone() {
      return switch (goalType) {
        case "gates" -> player.gates >= goalValue();
        case "relics" -> player.relics >= goalValue();
        case "pipa" -> player.pipas >= goalValue();
        case "surf" -> player.waves >= goalValue();
        case "flags" -> flagsPlayer >= goalValue();
        case "team" -> teamScore >= goalValue();
        case "place" -> boardPos() <= goalValue();
        default -> player.score >= goalValue();
      };
    }

    public List<Rider> board() {
      List<Rider> all = new ArrayList<>();
      all.add(player);
      all.addAll(rivals);
      all.sort((a, b) -> {
        int c = Double.compare(b.score, a.score);
        return c != 0 ? c : Double.compare(b.gates, a.gates);
      });
      return all;
    }

    public int boardPos() { return board().indexOf(player) + 1; }
    public int flagsScorePlayer() { return flagsPlayer; }
  }

  public static final class Result {
    public boolean win;
    public String title = "", reward = "", goalLine = "", flow = "heat";
    public int score, pos, total, bestCombo, gates, relics, bails, pipas, waves,
        milestones, mare, mareTotal, stars, best;
  }
}
