package surfn;

import java.util.*;

/**
 * The lan house arcade, ported frame-for-frame from js/surf/minigames.js:
 * kite fighting, the CS 1.6 surf ramp, snake, minesweeper and breakout, drawn
 * with the same atlases (skyblock panels, iso floor tiles, surf decks, the Zel
 * sprite) as the rest of the game.
 */
public final class Minigames {
  static final double PFX = 14, PFY = 56, PFW = 612, PFH = 260;
  static final int SKIP_AFTER = 5;

  static final String CREAM = "#fbeec8", GOLD = "#ffe066", BLUE = "#8fd3e8",
      DIM = "#9aa2b3", GREEN = "#8ecf63", INK = "#1b1728", ROSE = "#ff8f6b",
      VIOLET = "#b07cff", WHITE = "#fffbe8", RED = "#ff5a5f", OLIVE = "#cfc9a8";

  static final String[] KITE_COLORS = {"#ff8f6b", "#b07cff", "#ffe066", "#8fd3e8"};

  public static final class Def {
    public final String id, title, shortName, tag, blurb, controls, goal, color;
    Def(String id, String title, String shortName, String tag, String blurb, String controls,
        String goal, String color) {
      this.id = id; this.title = title; this.shortName = shortName; this.tag = tag;
      this.blurb = blurb; this.controls = controls; this.goal = goal; this.color = color;
    }
  }

  public static final List<Def> DEFS = List.of(
      new Def("pipa", "PIPA NA LAJE", "PIPA", "FLASH · 2002",
          "Cerol, laje e vento. Suba a pipa, cruze a linha na dos rivais e corte as quatro antes que cortem a sua.",
          "A/D · W/S voa  ·  ESPAÇO puxa a linha", "corte 4 pipas", GREEN),
      new Def("surf", "SURF_CLASSIC", "SURF", "CS 1.6 · 2005",
          "A rampa clássica do surf_ski. Segure A ou D para grudar na superfície e não caia no vazio.",
          "A/D gruda na rampa  ·  ESPAÇO pula", "chegue ao fim da rampa", BLUE),
      new Def("cobra", "JOGO DA COBRINHA", "COBRINHA", "NOKIA · 1998",
          "O tijolão voltou, agora no piso do arquipélago. Coma as frutinhas, cresça e não morda o próprio rabo.",
          "SETAS / WASD move", "coma 8 frutas", GOLD),
      new Def("campo", "CAMPO MINADO", "CAMPO", "WIN 95 · 1992",
          "O ZEL.EXE plantou vírus no servidor. Abra os arquivos e marque as minas sem explodir a lan house.",
          "CLIQUE abre  ·  F bandeira  ·  R reinicia", "limpe o servidor", ROSE),
      new Def("brick", "QUEBRA-BLOCO", "QUEBRA-BLOCO", "ARCADE · 1997",
          "Uma prancha, uma bolinha e 40 deck tiles de paciência. Se a bola cair, você perde uma ficha.",
          "MOUSE / A-D move a prancha", "quebre todos os tiles", VIOLET));

  private final Game game;
  String phase = "menu";
  int index;
  String id;
  Object s;
  Map<String, Object> result;
  Integer chapterIndex;
  String menuReturn = "main";
  final Map<String, Integer> fails = new HashMap<>();
  double t;

  /* ---------------------------------------------------------- session types */
  static final class Kite {
    double ax, x, y, ph, sp, resp, atk, dive;
    boolean alive = true;
    String color;
  }

  static final class Part {
    double x, y, life, max;
    String text;
    Part(double x, double y, double life, String text) {
      this.x = x; this.y = y; this.life = life; this.max = life; this.text = text;
    }
  }

  static final class Cloud { double x, y, sp; int k; double scale; }
  static final class Bird { double x, y, ph, sp; }

  static final class PipaS {
    double x, y, vx, vy, pen, tt, hitT, flash, shake, ax, ground;
    int lines = 4, maxLines = 4, cuts, need = 4;
    final List<Kite> rivals = new ArrayList<>();
    final List<Part> parts = new ArrayList<>();
    final List<Cloud> clouds = new ArrayList<>();
    final List<Bird> birds = new ArrayList<>();
  }

  static final class Dust { double x, y, life; Dust(double x, double y, double l) { this.x = x; this.y = y; life = l; } }

  static final class SurfS {
    final List<double[]> ramps = new ArrayList<>();
    double x = 6, y = 64, vy, speed = 190, jumpT, grace = 1.2, cpX = 6, cpY = 64;
    int falls;
    double tt, time, cam, landT;
    final double finishX = 2200;
    final List<Dust> dust = new ArrayList<>();
    boolean onRamp = true;
  }

  static final class CobraS {
    final int cols = 13, rows = 7;
    double ox, oy;
    final List<int[]> snake = new ArrayList<>();
    int dirX = 1, dirY, nextX = 1, nextY;
    int foodX = 9, foodY = 3;
    int score, need = 8;
    double tick = 0.19, tt, ate;
    boolean dead;
  }

  static final class Cell { boolean mine, open, flag; int near; }

  static final class CampoS {
    final int n = 9;
    double cell = 24, ox, oy;
    final int mines = 7;
    final Cell[] cells = new Cell[81];
    boolean seeded, flagMode;
    int flags, opened, boom = -1, hover = -1;
    double tt;
    CampoS() {
      ox = PFX + Math.round((PFW - n * cell) / 2.0);
      oy = PFY + 34;
      for (int i = 0; i < cells.length; i++) cells[i] = new Cell();
    }
  }

  static final class BBrick {
    double x, y, w, h;
    int row;
    boolean alive = true;
    BBrick(double x, double y, double w, double h, int row) {
      this.x = x; this.y = y; this.w = w; this.h = h; this.row = row;
    }
  }

  static final class BrickS {
    final List<BBrick> bricks = new ArrayList<>();
    double paddleX = PFX + PFW / 2, paddleY = PFY + PFH - 30, ballX, ballY, bvx = 120, bvy = -150;
    final double paddleW = 104, paddleH = 18, r = 5;
    int lives = 5, score, left;
    double tt, serve = 0.7;
  }

  public Minigames(Game game) { this.game = game; }

  public void showMenu(String back) {
    phase = "menu";
    id = null;
    s = null;
    result = null;
    chapterIndex = null;
    menuReturn = back == null ? "main" : back;
  }

  public void open(String newId, Map<String, Object> opts) {
    Def d = def(newId);
    if (d == null) return;
    id = d.id;
    index = DEFS.indexOf(d);
    opts = opts == null ? Map.of() : opts;
    chapterIndex = opts.containsKey("chapterIndex") ? Json.i(opts, "chapterIndex", 0) : null;
    if (opts.containsKey("returnTo")) menuReturn = Json.str(opts, "returnTo", menuReturn);
    result = null;
    s = create(id);
    phase = "play";
    game.audio.sfx("quest");
  }

  private Object create(String key) {
    return switch (key) {
      case "pipa" -> createPipa();
      case "surf" -> createSurf();
      case "cobra" -> createCobra();
      case "campo" -> new CampoS();
      default -> createBrick();
    };
  }

  private Def def(String key) {
    for (Def d : DEFS) if (d.id.equals(key)) return d;
    return DEFS.get(0);
  }

  public Def def() { return def(id); }

  /* ------------------------------------------------------------- lifecycle */
  void finish(boolean won, double points) {
    if (!"play".equals(phase)) return;
    phase = "done";
    result = Json.map("won", won, "score", Math.round(points));
    if (won) fails.put(id, 0);
    else fails.merge(id, 1, Integer::sum);
    game.audio.sfx(won ? "quest" : "deny");
  }

  boolean skipReady() {
    return chapterIndex != null && result != null && !Json.bool(result, "won", false)
        && fails.getOrDefault(id, 0) >= SKIP_AFTER;
  }

  void commit(boolean skip) {
    Map<String, Object> res = new LinkedHashMap<>();
    res.put("id", id);
    res.put("won", result != null && Json.bool(result, "won", false));
    res.put("score", result == null ? 0 : Json.i(result, "score", 0));
    if (chapterIndex != null) res.put("chapterIndex", chapterIndex);
    res.put("returnTo", menuReturn);
    if (skip) {
      res.put("skip", true);
      fails.put(id, 0);
    }
    String back = menuReturn;
    showMenu(back);
    game.startMinigameResult(res);
  }

  /* ---------------------------------------------------------------- update */
  public void update(double dt) {
    t += dt;
    if ("menu".equals(phase)) { updateMenu(); return; }
    if ("done".equals(phase)) { updateDone(); return; }
    if (game.input.hit("Escape")) {
      game.audio.sfx("deny");
      if (chapterIndex != null) {
        int back = chapterIndex;
        showMenu(menuReturn);
        game.careerIndex = back;
        game.setScreen("career");
      } else {
        showMenu(menuReturn);
        game.setScreen("play".equals(menuReturn) ? "play" : "minigames", true);
        game.ui.toast("Saiu do fliperama sem terminar.", DIM, 2.4);
      }
      return;
    }
    switch (id == null ? "" : id) {
      case "pipa" -> updatePipa(dt);
      case "surf" -> updateSurf(dt);
      case "cobra" -> updateCobra(dt);
      case "campo" -> updateCampo(dt);
      case "brick" -> updateBrick(dt);
      default -> { }
    }
  }

  private void updateDone() {
    if (skipReady()
        && (game.input.hit("KeyS")
            || (game.input.clicked && "mg:skip".equals(game.ui.hit(game.input.mx, game.input.my))))) {
      game.audio.sfx("ui");
      commit(true);
      return;
    }
    if (game.input.hit("KeyE", "Enter", "Space", "Escape")) {
      game.audio.sfx("ui");
      commit(false);
      return;
    }
    if (game.input.hit("KeyR")) open(id, chapterIndex == null ? null : Json.map("chapterIndex", chapterIndex));
  }

  private void updateMenu() {
    int n = DEFS.size();
    if (game.input.hit("ArrowUp", "KeyW")) { index = (index + n - 1) % n; game.audio.sfx("select"); }
    if (game.input.hit("ArrowDown", "KeyS")) { index = (index + 1) % n; game.audio.sfx("select"); }
    for (int k = 0; k < n; k++) {
      if (game.input.hit("Digit" + (k + 1))) { index = k; open(DEFS.get(k).id, null); return; }
    }
    if (game.input.hit("Enter", "KeyE", "Space")) { open(DEFS.get(index).id, null); return; }
    if (game.input.hit("Escape")) { leave(); return; }
    if (game.input.clicked) {
      String hit = game.ui.hit(game.input.mx, game.input.my);
      if (hit == null) return;
      if ("mg:back".equals(hit)) { leave(); return; }
      if ("mg:start".equals(hit)) { open(DEFS.get(index).id, null); return; }
      if (hit.startsWith("mg:play:")) {
        try {
          index = Math.max(0, Math.min(DEFS.size() - 1, Integer.parseInt(hit.substring(8))));
        } catch (NumberFormatException ignored) { }
        open(DEFS.get(index).id, null);
      }
    }
  }

  private void leave() {
    game.audio.sfx("ui");
    game.setScreen("play".equals(menuReturn) ? "play" : "main", true);
  }

  /* ================================================================ PIPA */
  private PipaS createPipa() {
    PipaS p = new PipaS();
    p.ground = PFY + PFH - 46;
    p.x = PFX + PFW * 0.5;
    p.y = PFY + 90;
    p.ax = PFX + PFW * 0.5;
    double[] anchors = {0.12, 0.38, 0.78};
    for (int i = 0; i < 3; i++) p.rivals.add(newKite(i, PFX + PFW * anchors[i]));
    Random r = new Random();
    for (int i = 0; i < 7; i++) {
      Cloud c = new Cloud();
      c.x = r.nextDouble() * PFW;
      c.y = 20 + r.nextDouble() * 110;
      c.k = i % 3;
      c.scale = 0.5 + (i % 4) * 0.2;
      c.sp = 3 + i;
      p.clouds.add(c);
    }
    for (int i = 0; i < 3; i++) {
      Bird b = new Bird();
      b.x = r.nextDouble() * PFW;
      b.y = 30 + r.nextDouble() * 60;
      b.ph = r.nextDouble() * 6;
      b.sp = 12 + i * 5;
      p.birds.add(b);
    }
    return p;
  }

  private Kite newKite(int i, double ax) {
    Kite k = new Kite();
    k.ax = ax;
    k.x = ax + Fx.rand(-30, 30);
    k.y = PFY + Fx.rand(40, 120);
    k.ph = Fx.rand(0, 6.28);
    k.sp = Fx.rand(0.8, 1.4);
    k.resp = 0.9;
    k.atk = Fx.rand(3, 6);
    k.color = KITE_COLORS[i % KITE_COLORS.length];
    return k;
  }

  private static boolean segCross(double ax, double ay, double bx, double by,
                                  double cx, double cy, double dx, double dy) {
    double d1 = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
    double d2 = (bx - ax) * (dy - ay) - (by - ay) * (dx - ax);
    double d3 = (dx - cx) * (ay - cy) - (dy - cy) * (ax - cx);
    double d4 = (dx - cx) * (by - cy) - (dy - cy) * (bx - cx);
    return ((d1 > 0) != (d2 > 0)) && ((d3 > 0) != (d4 > 0));
  }

  private void updatePipa(double dt) {
    PipaS p = (PipaS) s;
    p.tt += dt;
    double dx = (game.input.down("KeyD", "ArrowRight") ? 1 : 0)
        - (game.input.down("KeyA", "ArrowLeft") ? 1 : 0);
    double dy = (game.input.down("KeyS", "ArrowDown") ? 1 : 0)
        - (game.input.down("KeyW", "ArrowUp") ? 1 : 0);
    boolean pull = game.input.down("Space", "ShiftLeft");
    p.pen = Fx.clamp(p.pen + (pull ? 1.9 : -0.6) * dt, 0, 1);
    p.vx += (dx * 620 + Math.sin(p.tt * 0.8) * 34) * dt;
    p.vy += (dy * 620 + Math.cos(p.tt * 0.6) * 18) * dt;
    p.vx *= 1 - 2.4 * dt;
    p.vy *= 1 - 2.4 * dt;
    p.x = Fx.clamp(p.x + p.vx * dt, PFX + 16, PFX + PFW - 16);
    p.y = Fx.clamp(p.y + p.vy * dt, PFY + 26, p.ground - 34);
    p.hitT = Math.max(0, p.hitT - dt);
    p.flash = Math.max(0, p.flash - dt);
    p.shake = Math.max(0, p.shake - dt * 22);

    for (Cloud c : p.clouds) {
      c.x += c.sp * dt;
      if (c.x > PFW + 80) c.x = -80;
    }
    for (Bird b : p.birds) {
      b.x += b.sp * dt;
      if (b.x > PFW + 20) b.x = -20;
    }

    for (int k = 0; k < p.rivals.size(); k++) {
      Kite r = p.rivals.get(k);
      if (!r.alive) {
        r.resp -= dt;
        if (r.resp <= 0) {
          Kite fresh = newKite(k, r.ax);
          r.x = fresh.x; r.y = fresh.y; r.ph = fresh.ph; r.sp = fresh.sp;
          r.alive = true; r.atk = fresh.atk; r.dive = 0; r.resp = 0;
        }
        continue;
      }
      r.ph += dt * r.sp;
      r.atk -= dt;
      if (r.atk <= 0 && r.dive <= 0) { r.dive = 1.3; r.atk = Fx.rand(6.5, 9.5); }
      if (r.dive > 0) {
        r.dive -= dt;
        r.x += (p.x - r.x) * dt * 1.3;
        r.y += (p.y + 26 - r.y) * dt * 1.2;
        if (r.dive <= 0) r.atk = Fx.rand(7, 10);
      } else {
        r.x = r.ax + Math.sin(r.ph) * 44 + Math.cos(r.ph * 0.63) * 12;
        r.y = PFY + 68 + Math.sin(r.ph * 1.7 + k) * 44;
      }
      boolean crossed = segCross(p.ax, p.ground, p.x, p.y, r.ax, p.ground, r.x, r.y);
      if (!crossed) continue;
      if (r.dive > 0) {
        p.lines--;
        p.flash = 0.5;
        p.shake = 4;
        p.hitT = 0.6;
        r.dive = 0;
        r.atk = 3.5;
        game.audio.sfx("deny");
        p.parts.add(new Part(p.x, p.y, 0.5, "LINHA CORTADA"));
        if (p.lines <= 0) { finish(false, p.cuts * 140); return; }
      } else if (p.pen > 0.1 || Math.hypot(p.vx, p.vy) > 30) {
        r.alive = false;
        r.resp = Fx.rand(1.4, 2.6);
        r.dive = 0;
        p.cuts++;
        p.pen = Math.max(0, p.pen - 0.45);
        p.hitT = 0.4;
        game.audio.sfx("chopped");
        p.parts.add(new Part(r.x, r.y, 0.8, "CORTEI!"));
        if (p.cuts >= p.need) { finish(true, 600 + p.lines * 320 + p.cuts * 140); return; }
      }
    }
    for (int k = p.parts.size() - 1; k >= 0; k--) {
      Part part = p.parts.get(k);
      part.life -= dt;
      if (part.life <= 0) p.parts.remove(k);
    }
  }

  private void drawPipa(Painter g) {
    PipaS p = (PipaS) s;
    Art art = game.art;
    double ox = p.shake > 0 ? Fx.rand(-p.shake, p.shake) : 0;
    g.save();
    g.translate(ox, 0);

    g.gradient(0, PFY, 0, p.ground, "0", "#14213a", "0.45", "#3f6a86",
        "0.8", "#b57f5c", "1", "#d9a473");
    g.fillRect(PFX - 8, PFY - 8, PFW + 16, PFH + 16);

    art.drawAtlas(g, "farisle0", PFX + 120, p.ground + 2, new Art.O().anchor("bottom").alpha(0.35));
    art.drawAtlas(g, "farisle1", PFX + 420, p.ground + 2, new Art.O().anchor("bottom").alpha(0.28));
    for (Cloud c : p.clouds) {
      String name = new String[]{"cloud_big1", "cloud_mid1", "cloud_small1"}[c.k];
      art.drawAtlas(g, name, PFX + c.x, PFY + c.y, new Art.O().anchor("center").alpha(0.32).scale(c.scale));
    }
    for (Bird b : p.birds) {
      art.drawAtlas(g, "bird" + (int) (Math.floor(b.ph) % 2), PFX + b.x,
          PFY + b.y + Math.sin(p.tt * 2 + b.ph) * 4,
          new Art.O().anchor("center").scale(0.8));
    }
    if (p.flash > 0) {
      g.setFill("rgba(255,120,90," + String.format(Locale.ROOT, "%.2f", p.flash * 0.35) + ")");
      g.fillRect(PFX, PFY, PFW, PFH);
    }

    for (Kite r : p.rivals) {
      if (!r.alive) continue;
      g.setStroke(r.dive > 0 ? "rgba(255,140,110,0.9)" : "rgba(251,238,200,0.5)");
      g.setLineWidth(r.dive > 0 ? 1.4 : 1);
      g.beginPath();
      g.moveTo(r.ax, p.ground);
      g.lineTo(r.x, r.y);
      g.strokePath();
    }
    g.setStroke(p.pen > 0.18 ? "rgba(255,235,150,0.95)" : "rgba(251,238,200,0.65)");
    g.setLineWidth(p.pen > 0.18 ? 1.6 : 1);
    g.beginPath();
    g.moveTo(p.ax, p.ground);
    g.lineTo(p.x, p.y);
    g.strokePath();

    for (double x = PFX - 24; x < PFX + PFW + 24; x += 48) {
      art.drawIsoTile(g, "stone", x, p.ground, new Art.O());
    }
    g.setFill("#121a2a");
    g.fillRect(PFX - 8, p.ground + 12, PFW + 16, PFH);
    for (double x = PFX + 6; x < PFX + PFW; x += 48) {
      g.setFill("rgba(143,211,232,0.10)");
      g.fillRect(x, p.ground + 18, 2, 60);
    }
    drawAny(g, "fence_h", PFX + 40, p.ground + 4, new Art.O().scale(0.8));
    drawAny(g, "fence_h", PFX + 92, p.ground + 4, new Art.O().scale(0.8));
    drawAny(g, "lantern", PFX + PFW - 34, p.ground + 6, new Art.O().scale(0.7));
    drawAny(g, "chair", PFX + 26, p.ground + 8, new Art.O().scale(0.8));
    drawAny(g, "umbrella", PFX + PFW - 108, p.ground + 12, new Art.O().scale(0.75));
    art.drawZel(g, p.ax, p.ground + 14, "down", p.tt * 4, "zel", new Art.O().scale(0.12));

    for (Kite r : p.rivals) {
      if (!r.alive) continue;
      drawKite(g, r.x, r.y, 12, r.color, p.tt + r.ph, r.dive > 0 ? 0.4 : 0, false);
    }
    drawKite(g, p.x, p.y, 14, GREEN, p.tt, p.vx * 0.004, true);

    for (Part part : p.parts) {
      double rise = (1 - part.life / part.max) * 22;
      Fx.text(g, part.text, part.x, part.y - rise, 8, WHITE, "center", INK, true);
    }
    g.restore();

    Fx.text(g, "PIPAS " + p.cuts + "/" + p.need, PFX + 14, PFY + 22, 7, WHITE, "left", INK, true);
    Fx.text(g, "LINHAS", PFX + PFW - 14, PFY + 23, 5, DIM, "right", null, false);
    for (int k = 0; k < p.maxLines; k++) {
      g.setFill(k < p.lines ? ROSE : "rgba(90,98,115,0.6)");
      g.fillRect(PFX + PFW - p.maxLines * 16 + k * 16, PFY + 31, 12, 3);
    }
    g.setFill("rgba(6,14,30,0.7)");
    g.fillRect(PFX + 14, PFY + 33, 84, 5);
    g.setFill(p.pen > 0.18 ? GOLD : GREEN);
    g.fillRect(PFX + 14, PFY + 33, 84 * p.pen, 5);
    Fx.text(g, p.pen > 0.18 ? "CEROL NO PONTO" : "PUXE ESPAÇO", PFX + 104, PFY + 32, 4,
        p.pen > 0.18 ? GOLD : DIM, "left", null, false);
  }

  /* ================================================================ SURF */
  private SurfS createSurf() {
    SurfS p = new SurfS();
    double[][] ramps = {
        {0, 64, 300, 178}, {340, 190, 620, 110}, {660, 122, 940, 206},
        {980, 218, 1260, 120}, {1300, 132, 1580, 214}, {1620, 226, 1900, 110},
        {1940, 122, 2200, 220}};
    for (double[] r : ramps) p.ramps.add(r);
    return p;
  }

  private Double surfSurface(double x) {
    SurfS p = (SurfS) s;
    for (double[] r : p.ramps) {
      if (x < r[0] || x > r[2]) continue;
      double k = (x - r[0]) / (r[2] - r[0]);
      return r[1] + (r[3] - r[1]) * k;
    }
    return null;
  }

  private void updateSurf(double dt) {
    SurfS p = (SurfS) s;
    p.tt += dt;
    p.time += dt;
    p.speed = Fx.clamp(p.speed + 22 * dt, 170, 430);
    p.x += p.speed * dt;
    p.jumpT = Math.max(0, p.jumpT - dt);
    p.landT = Math.max(0, p.landT - dt);
    p.grace = Math.max(0, p.grace - dt);

    boolean hold = game.input.down("KeyA", "ArrowLeft", "KeyD", "ArrowRight") || p.grace > 0;
    Double surface = surfSurface(p.x);
    if (game.input.hit("Space") && p.onRamp) {
      p.vy = -300;
      p.jumpT = 0.3;
      p.onRamp = false;
      game.audio.sfx("jump");
    }
    if (hold && p.jumpT <= 0 && surface != null && p.y >= surface - 46 && p.y <= surface + 36) {
      if (!p.onRamp) { p.landT = 0.18; game.audio.sfx("land"); }
      p.y = surface;
      p.vy = 0;
      p.onRamp = true;
      p.speed = Fx.clamp(p.speed + 30 * dt, 170, 440);
      if (p.x > p.cpX + 24) { p.cpX = p.x; p.cpY = p.y; }
    } else {
      p.onRamp = false;
      p.vy += 680 * dt;
      p.y += p.vy * dt;
    }
    for (int k = p.dust.size() - 1; k >= 0; k--) {
      Dust d = p.dust.get(k);
      d.life -= dt;
      d.x -= p.speed * dt * 0.4;
      if (d.life <= 0) p.dust.remove(k);
    }
    if (p.onRamp && Math.random() < 0.4) p.dust.add(new Dust(p.x, p.y, 0.3));
    if (p.y > PFH - 6) {
      p.falls++;
      p.x = p.cpX;
      p.y = p.cpY - 10;
      p.vy = 0;
      p.speed = 180;
      p.onRamp = false;
      p.jumpT = 0.15;
      p.grace = 1.2;
      game.audio.sfx("fall");
    }
    if (p.x >= p.finishX) {
      double bonus = Fx.clamp(2600 - p.time * 38 - p.falls * 90, 300, 2600);
      finish(true, bonus);
      return;
    }
    p.cam = Fx.clamp(p.x - 210, 0, 2300 - PFW);
  }

  private void drawSurf(Painter g) {
    SurfS p = (SurfS) s;
    Art art = game.art;
    game.sea.drawBackdrop(g, Json.obj(Data.themes, "pool"), false);
    g.gradient(0, PFY, 0, PFY + PFH, "0", "rgba(6,14,30,0.45)",
        "0.7", "rgba(6,14,30,0.05)", "1", "rgba(6,14,30,0.55)");
    g.fillRect(PFX, PFY, PFW, PFH);

    for (double[] r : p.ramps) {
      double ax = PFX + r[0] - p.cam, ay = PFY + r[1];
      double bx = PFX + r[2] - p.cam, by = PFY + r[3];
      if (bx < PFX - 60 || ax > PFX + PFW + 60) continue;
      g.setFill("rgba(6,12,24,0.45)");
      g.beginPath();
      g.moveTo(ax, ay + 8);
      g.lineTo(bx, by + 8);
      g.lineTo(bx, by + 30);
      g.lineTo(ax, ay + 30);
      g.closePath();
      g.fill();
      double len = Math.hypot(bx - ax, by - ay);
      int steps = Math.max(1, (int) Math.round(len / 38));
      for (int k = 0; k <= steps; k++) {
        double tt = k / (double) steps;
        art.drawSurf(g, "deck" + (k % 4), ax + (bx - ax) * tt, ay + (by - ay) * tt + 10,
            new Art.O().anchor("center").scale(0.95));
      }
      art.drawSurf(g, "rail", ax, ay + 4, new Art.O().anchor("center").scale(0.8));
      art.drawSurf(g, "rail", bx, by + 4, new Art.O().anchor("center").scale(0.8));
    }

    double fx = PFX + p.finishX - p.cam;
    if (fx > PFX - 40 && fx < PFX + PFW + 40) {
      art.drawSurf(g, "gate", fx, PFY + 168, new Art.O().anchor("center"));
      art.drawSurf(g, "buoy_red", fx - 44, PFY + 210, new Art.O().anchor("center").scale(0.6));
      art.drawSurf(g, "buoy_yel", fx + 44, PFY + 210, new Art.O().anchor("center").scale(0.6));
    }
    for (int i = 1; i < p.ramps.size(); i++) {
      double[] r = p.ramps.get(i);
      double mx = PFX + (r[0] + r[2]) / 2 - p.cam;
      double my = PFY + (r[1] + r[3]) / 2;
      if (mx < PFX - 30 || mx > PFX + PFW + 30) continue;
      art.drawSurf(g, "buoy_blu", mx, my - 26, new Art.O().anchor("center").scale(0.45));
    }

    for (Dust d : p.dust) {
      double px = PFX + d.x - p.cam, py = PFY + d.y;
      g.setFill("rgba(200,220,235," + String.format(Locale.ROOT, "%.2f", d.life * 1.4) + ")");
      g.fillRect(px - 2, py - 2, 3, 3);
    }

    double px = PFX + p.x - p.cam;
    double py = PFY + p.y;
    Double s1 = surfSurface(p.x + 6), s0 = surfSurface(p.x - 6);
    double tilt = s1 != null && s0 != null ? Math.atan((s1 - s0) / 12) * 0.35 : 0;
    art.drawZel(g, px, py + 4, "down", p.tt * 9, "zel",
        new Art.O().scale(0.14).rot(p.onRamp ? tilt : -0.12));

    double bw = PFW - 24;
    g.setFill("rgba(6,14,30,0.75)");
    g.fillRect(PFX + 12, PFY + PFH - 12, bw, 4);
    g.setFill(BLUE);
    g.fillRect(PFX + 12, PFY + PFH - 12, bw * Fx.clamp(p.x / p.finishX, 0, 1), 4);
    Fx.text(g, Math.round(Fx.clamp(p.x / p.finishX, 0, 1) * 100) + "%",
        PFX + 12, PFY + PFH - 24, 5, DIM);
    Fx.text(g, p.falls + " QUEDAS", PFX + PFW - 12, PFY + PFH - 24, 5,
        p.falls > 0 ? ROSE : DIM, "right");
    Fx.text(g, String.format(Locale.ROOT, "%.1fs", p.time), PFX + PFW / 2.0, PFY + PFH - 24, 5,
        CREAM, "center");
    if (!p.onRamp && p.jumpT <= 0) {
      Fx.text(g, "SEGURE A OU D PRA GRUDAR", PFX + PFW / 2.0, PFY + 26, 6,
          GOLD, "center", INK, false);
    }
  }

  /* =============================================================== COBRA */
  private CobraS createCobra() {
    CobraS p = new CobraS();
    p.ox = PFX + Math.round((PFW - (p.cols + p.rows) * 24) / 2.0) + p.rows * 24;
    p.oy = PFY + 18 + Math.round((PFH - 18 - (p.cols + p.rows) * 12) / 2.0);
    p.snake.add(new int[]{6, 3});
    p.snake.add(new int[]{5, 3});
    p.snake.add(new int[]{4, 3});
    p.snake.add(new int[]{3, 3});
    placeFood(p);
    return p;
  }

  private double[] cobraCell(CobraS p, int gx, int gy) {
    return new double[]{p.ox + (gx - gy) * 24, p.oy + (gx + gy) * 12};
  }

  private void placeFood(CobraS p) {
    List<int[]> free = new ArrayList<>();
    for (int y = 0; y < p.rows; y++) {
      for (int x = 0; x < p.cols; x++) {
        boolean used = false;
        for (int[] q : p.snake) if (q[0] == x && q[1] == y) used = true;
        if (!used) free.add(new int[]{x, y});
      }
    }
    if (free.isEmpty()) { p.foodX = 0; p.foodY = 0; return; }
    int[] pick = free.get((int) (Math.random() * free.size()));
    p.foodX = pick[0];
    p.foodY = pick[1];
  }

  private void updateCobra(double dt) {
    CobraS p = (CobraS) s;
    p.tt += dt;
    p.ate = Math.max(0, p.ate - dt);
    if (!p.dead) {
      if (game.input.hit("ArrowUp", "KeyW") && !(p.dirX == 0 && p.dirY == 1)) { p.nextX = 0; p.nextY = -1; }
      if (game.input.hit("ArrowDown", "KeyS") && !(p.dirX == 0 && p.dirY == -1)) { p.nextX = 0; p.nextY = 1; }
      if (game.input.hit("ArrowLeft", "KeyA") && !(p.dirX == 1 && p.dirY == 0)) { p.nextX = -1; p.nextY = 0; }
      if (game.input.hit("ArrowRight", "KeyD") && !(p.dirX == -1 && p.dirY == 0)) { p.nextX = 1; p.nextY = 0; }
    }
    p.tick -= dt;
    if (p.tick > 0 || p.dead) return;
    p.tick = 0.19 - Math.min(0.05, p.score * 0.005);
    p.dirX = p.nextX;
    p.dirY = p.nextY;
    int[] head = p.snake.get(0);
    int hx = Math.floorMod(head[0] + p.dirX, p.cols);
    int hy = Math.floorMod(head[1] + p.dirY, p.rows);
    boolean ate = hx == p.foodX && hy == p.foodY;
    int limit = ate ? p.snake.size() : p.snake.size() - 1;
    for (int k = 0; k < limit; k++) {
      int[] q = p.snake.get(k);
      if (q[0] == hx && q[1] == hy) { finish(false, p.score * 140); return; }
    }
    p.snake.add(0, new int[]{hx, hy});
    if (!ate) p.snake.remove(p.snake.size() - 1);
    else {
      p.score++;
      p.ate = 0.35;
      game.audio.sfx("pickup");
      if (p.score >= p.need) { finish(true, 500 + p.score * 90); return; }
      placeFood(p);
    }
  }

  private void drawCobra(Painter g) {
    CobraS p = (CobraS) s;
    Art art = game.art;
    g.setFill("#08131f");
    g.fillRect(PFX, PFY, PFW, PFH);
    for (int d = 0; d <= (p.cols - 1) + (p.rows - 1); d++) {
      for (int x = 0; x < p.cols; x++) {
        int y = d - x;
        if (y < 0 || y >= p.rows) continue;
        double[] c = cobraCell(p, x, y);
        art.drawIsoTile(g, "grass", c[0], c[1], new Art.O());
      }
    }
    for (int k = p.snake.size() - 1; k >= 0; k--) {
      int[] q = p.snake.get(k);
      double[] c = cobraCell(p, q[0], q[1]);
      art.drawIsoTile(g, k == 0 ? "ice" : "pool", c[0], c[1], new Art.O());
    }
    double[] fp = cobraCell(p, p.foodX, p.foodY);
    double bob = Math.sin(p.tt * 4) * 2;
    art.drawAtlas(g, "ic_berry", fp[0] + 24, fp[1] + 10 + bob,
        new Art.O().anchor("center").scale(1.1 + (p.ate > 0 ? p.ate * 0.3 : 0)));

    drawProp(g, "palm", p.ox - 26, p.oy + 40, 0.3);
    drawProp(g, "palm", p.ox + (p.cols + 1) * 24, p.oy + (p.rows - 1) * 12, 0.24);

    Fx.text(g, p.score + "/" + p.need, PFX + 14, PFY + 24, 8, GOLD, "left", INK, false);
    Fx.text(g, "FRUTAS", PFX + 50, PFY + 26, 4, DIM);
    Fx.text(g, "PISO DO ARQUIPÉLAGO · MODO COBRINHA", PFX + PFW - 12, PFY + 25, 4, DIM, "right");
  }

  /* =============================================================== CAMPO */
  private double campoIndexAt(CampoS p) {
    double c = Math.floor((game.input.mx - p.ox) / p.cell);
    double r = Math.floor((game.input.my - p.oy) / p.cell);
    if (c < 0 || r < 0 || c >= p.n || r >= p.n) return -1;
    return r * p.n + c;
  }

  private void campoSeed(CampoS p, int safeIndex) {
    Set<Integer> safe = new HashSet<>();
    safe.add(safeIndex);
    int sr = safeIndex / p.n, sc = safeIndex % p.n;
    for (int dr = -1; dr <= 1; dr++) {
      for (int dc = -1; dc <= 1; dc++) {
        int r = sr + dr, c = sc + dc;
        if (r >= 0 && c >= 0 && r < p.n && c < p.n) safe.add(r * p.n + c);
      }
    }
    int placed = 0;
    while (placed < p.mines) {
      int at = (int) (Math.random() * p.cells.length);
      if (p.cells[at].mine || safe.contains(at)) continue;
      p.cells[at].mine = true;
      placed++;
    }
    for (int r = 0; r < p.n; r++) {
      for (int c = 0; c < p.n; c++) {
        int near = 0;
        for (int dr = -1; dr <= 1; dr++) {
          for (int dc = -1; dc <= 1; dc++) {
            if (dr == 0 && dc == 0) continue;
            int rr = r + dr, cc = c + dc;
            if (rr < 0 || cc < 0 || rr >= p.n || cc >= p.n) continue;
            if (p.cells[rr * p.n + cc].mine) near++;
          }
        }
        p.cells[r * p.n + c].near = near;
      }
    }
    p.seeded = true;
  }

  private void campoOpen(CampoS p, int at) {
    if (at < 0 || p.cells[at].open || p.cells[at].flag) return;
    Deque<Integer> stack = new ArrayDeque<>();
    stack.push(at);
    while (!stack.isEmpty()) {
      int k = stack.pop();
      Cell cell = p.cells[k];
      if (cell.open || cell.flag) continue;
      if (cell.mine) {
        cell.open = true;
        p.boom = k;
        game.audio.sfx("mine");
        for (Cell c : p.cells) if (c.mine) c.open = true;
        finish(false, p.opened * 70);
        return;
      }
      cell.open = true;
      p.opened++;
      game.audio.sfx("chip");
      if (cell.near > 0) continue;
      int r = k / p.n, c = k % p.n;
      for (int dr = -1; dr <= 1; dr++) {
        for (int dc = -1; dc <= 1; dc++) {
          int rr = r + dr, cc = c + dc;
          if (rr < 0 || cc < 0 || rr >= p.n || cc >= p.n) continue;
          int nk = rr * p.n + cc;
          if (!p.cells[nk].open) stack.push(nk);
        }
      }
    }
    if (p.opened >= p.n * p.n - p.mines) {
      finish(true, 900 + Math.round(Fx.clamp(1200 - p.tt * 14, 0, 1200)));
    }
  }

  private void updateCampo(double dt) {
    CampoS p = (CampoS) s;
    p.tt += dt;
    p.hover = (int) campoIndexAt(p);
    if (game.input.hit("KeyF")) {
      p.flagMode = !p.flagMode;
      game.audio.sfx("ui");
    }
    if (game.input.hit("KeyR")) {
      s = new CampoS();
      game.audio.sfx("ui");
      return;
    }
    if (game.input.clicked && p.hover >= 0) {
      if (!p.seeded) campoSeed(p, p.hover);
      Cell cell = p.cells[p.hover];
      if (cell.open) return;
      if (p.flagMode) {
        cell.flag = !cell.flag;
        p.flags += cell.flag ? 1 : -1;
        game.audio.sfx("select");
      } else {
        campoOpen(p, p.hover);
      }
    }
  }

  private void drawCampo(Painter g) {
    CampoS p = (CampoS) s;
    Art art = game.art;
    g.setFill("#08131f");
    g.fillRect(PFX, PFY, PFW, PFH);
    Fx.text(g, "MINAS " + Math.max(0, p.mines - p.flags), PFX + 14, PFY + 24, 7, CREAM, "left", INK, false);
    Fx.text(g, p.flagMode ? "MODO: BANDEIRA (F)" : "MODO: ABRIR (F)", PFX + PFW / 2.0, PFY + 25, 5,
        p.flagMode ? GOLD : DIM, "center");
    Fx.text(g, (int) p.tt + "s", PFX + PFW - 14, PFY + 24, 7, CREAM, "right");

    double bw = p.n * p.cell;
    game.art.panel(g, p.ox - 8, p.oy - 8, bw + 16, bw + 16);
    String[] nums = {"", BLUE, GREEN, ROSE, VIOLET, GOLD};
    for (int k = 0; k < p.cells.length; k++) {
      Cell cell = p.cells[k];
      int r = k / p.n, c = k % p.n;
      double x = p.ox + c * p.cell, y = p.oy + r * p.cell;
      if (cell.open) {
        g.setFill(cell.mine ? "rgba(255,90,95,0.22)" : "rgba(6,14,30,0.72)");
        g.fillRect(x, y, p.cell, p.cell);
        if (cell.mine) {
          art.drawSurf(g, "ic_shark", x + p.cell / 2, y + p.cell / 2,
              new Art.O().anchor("center").scale(0.8));
          if (k == p.boom) {
            g.setStroke(GOLD);
            g.setLineWidth(1);
            g.strokeRect(x + 1.5, y + 1.5, p.cell - 3, p.cell - 3);
          }
        } else if (cell.near > 0) {
          Fx.text(g, String.valueOf(cell.near), x + p.cell / 2, y + 7, 10,
              nums[Math.min(cell.near, nums.length - 1)], "center", null, true);
        }
        continue;
      }
      art.drawAtlas(g, k == p.hover ? "slot_sel" : "slot", x + 1, y + 1,
          new Art.O().anchor("topleft"));
      if (cell.flag) art.drawSurf(g, "buoy_red", x + p.cell / 2, y + p.cell / 2 + 2,
          new Art.O().anchor("center").scale(0.42));
    }
  }

  /* =============================================================== BRICK */
  private BrickS createBrick() {
    BrickS p = new BrickS();
    int cols = 10, rows = 4;
    double bw = 50, bh = 26;
    double ox = PFX + Math.round((PFW - cols * bw) / 2.0);
    double oy = PFY + 44;
    for (int r = 0; r < rows; r++) {
      for (int c = 0; c < cols; c++) {
        p.bricks.add(new BBrick(ox + c * bw + bw / 2, oy + r * bh + bh / 2,
            bw - 4, bh - 4, r));
      }
    }
    p.left = p.bricks.size();
    p.ballX = p.paddleX;
    p.ballY = p.paddleY - 22;
    return p;
  }

  private void resetBrickBall(BrickS p) {
    p.ballX = p.paddleX;
    p.ballY = p.paddleY - 22;
    p.bvx = Fx.rand(-90, 90);
    p.bvy = -165;
    p.serve = 0.7;
  }

  private void updateBrick(double dt) {
    BrickS p = (BrickS) s;
    p.tt += dt;
    boolean mouseIn = game.input.mx > PFX && game.input.mx < PFX + PFW
        && game.input.my > PFY && game.input.my < PFY + PFH;
    if (mouseIn) p.paddleX += (game.input.mx - p.paddleX) * Fx.clamp(dt * 16, 0, 1);
    double dx = (game.input.down("KeyD", "ArrowRight") ? 1 : 0)
        - (game.input.down("KeyA", "ArrowLeft") ? 1 : 0);
    p.paddleX += dx * 320 * dt;
    p.paddleX = Fx.clamp(p.paddleX, PFX + p.paddleW / 2 + 2, PFX + PFW - p.paddleW / 2 - 2);

    if (p.serve > 0) {
      p.serve -= dt;
      p.ballX = p.paddleX;
      p.ballY = p.paddleY - 22;
      return;
    }

    p.ballX += p.bvx * dt;
    p.ballY += p.bvy * dt;
    if (p.ballX < PFX + p.r) { p.ballX = PFX + p.r; p.bvx = Math.abs(p.bvx); }
    if (p.ballX > PFX + PFW - p.r) { p.ballX = PFX + PFW - p.r; p.bvx = -Math.abs(p.bvx); }
    if (p.ballY < PFY + 18 + p.r) {
      p.ballY = PFY + 18 + p.r;
      p.bvy = Math.abs(p.bvy);
      game.audio.sfx("chip");
    }
    double padTop = p.paddleY;
    if (p.bvy > 0 && p.ballY + p.r > padTop && p.ballY - p.r < padTop + p.paddleH
        && Math.abs(p.ballX - p.paddleX) < p.paddleW / 2 + p.r) {
      double off = (p.ballX - p.paddleX) / (p.paddleW / 2);
      double ang = -Math.PI / 2 + off * 1.0;
      double sp = Fx.clamp(Math.hypot(p.bvx, p.bvy) + 4, 175, 285);
      p.bvx = Math.cos(ang) * sp;
      p.bvy = Math.sin(ang) * sp;
      p.ballY = padTop - p.r - 1;
      game.audio.sfx("mine");
    }
    for (BBrick b : p.bricks) {
      if (!b.alive) continue;
      if (p.ballX + p.r < b.x - b.w / 2 || p.ballX - p.r > b.x + b.w / 2) continue;
      if (p.ballY + p.r < b.y - b.h / 2 || p.ballY - p.r > b.y + b.h / 2) continue;
      b.alive = false;
      p.left--;
      p.score += 60;
      game.audio.sfx("chip");
      double overlapX = Math.min(p.ballX + p.r - (b.x - b.w / 2), (b.x + b.w / 2) - (p.ballX - p.r));
      double overlapY = Math.min(p.ballY + p.r - (b.y - b.h / 2), (b.y + b.h / 2) - (p.ballY - p.r));
      if (overlapX < overlapY) p.bvx = -p.bvx;
      else p.bvy = -p.bvy;
      if (p.left <= 0) { finish(true, p.score + p.lives * 200); return; }
      break;
    }
    if (p.ballY > PFY + PFH - 4) {
      p.lives--;
      game.audio.sfx("fall");
      if (p.lives <= 0) { finish(false, p.score); return; }
      resetBrickBall(p);
    }
  }

  private void drawBrick(Painter g) {
    BrickS p = (BrickS) s;
    Art art = game.art;
    game.sea.drawBackdrop(g, Json.obj(Data.themes, "pool"), false);
    g.setFill("rgba(6,14,30,0.55)");
    g.fillRect(PFX, PFY, PFW, PFH);
    art.drawSurf(g, "floodlight", PFX + 26, PFY + 96, new Art.O().scale(0.9));
    art.drawSurf(g, "floodlight", PFX + PFW - 26, PFY + 96, new Art.O().scale(0.9).flip(true));

    for (BBrick b : p.bricks) {
      if (!b.alive) continue;
      art.drawSurf(g, "deck" + (b.row % 4), b.x, b.y, new Art.O().anchor("center").scale(0.92));
    }
    art.drawSurf(g, "deck1", p.paddleX, p.paddleY + 9, new Art.O().anchor("center").scale(1.45));
    g.setFill("rgba(143,211,232,0.45)");
    g.fillRect(p.paddleX - p.paddleW / 2, p.paddleY + 2, p.paddleW, 2);
    art.drawAtlas(g, "ic_orb", p.ballX, p.ballY, new Art.O().anchor("center").scale(0.9));

    Fx.text(g, String.valueOf(p.score), PFX + 14, PFY + 24, 8, GOLD, "left", INK, false);
    Fx.text(g, "FICHAS", PFX + PFW - 14, PFY + 25, 5, DIM, "right");
    for (int k = 0; k < p.lives; k++) {
      art.drawSurf(g, "deck2", PFX + PFW - 22 - k * 16, PFY + 34,
          new Art.O().anchor("center").scale(0.4));
    }
    if (p.serve > 0) {
      Fx.text(g, "PREPARA", PFX + PFW / 2.0, PFY + PFH / 2.0, 12, CREAM, "center", INK, true);
    }
  }

  /* ================================================================ DRAW */
  public void draw(Painter g) {
    drawBackdrop(g);
    if ("menu".equals(phase)) {
      drawMenu(g);
      drawFooter(g, "SETAS escolhe · E joga · ESC volta");
      return;
    }
    g.save();
    g.beginPath();
    g.rect(PFX, PFY, PFW, PFH);
    g.clip();
    switch (id == null ? "" : id) {
      case "pipa" -> drawPipa(g);
      case "surf" -> drawSurf(g);
      case "cobra" -> drawCobra(g);
      case "campo" -> drawCampo(g);
      default -> drawBrick(g);
    }
    g.restore();
    drawFieldHeader(g);
    if ("done".equals(phase)) drawDone(g);
    else drawFooter(g, def().controls + "  ·  ESC sai");
  }

  private void drawBackdrop(Painter g) {
    g.gradient(0, 0, 0, Screen.VH, "0", "#123252", "0.55", "#0a1a2e", "1", "#061020");
    g.fillRect(0, 0, Screen.VW, Screen.VH);
    String[] names = {"cloud_big0", "cloud_mid0", "cloud_small0", "cloud_big1"};
    for (int k = 0; k < 4; k++) {
      double w = 150 + k * 40;
      double x = ((k * 211 + t * (4 + k * 2)) % (Screen.VW + w)) - w / 2;
      game.art.drawAtlas(g, names[k], x, 40 + k * 54,
          new Art.O().anchor("center").alpha(0.10));
    }
  }

  private void drawMenu(Painter g) {
    Art art = game.art;
    art.panel(g, 14, 8, 612, 40);
    Fx.text(g, "MINIGAMES", 26, 14, 20, CREAM, "left", INK, true);
    Fx.text(g, "COUNTER-STRIKE 1.6 · LAN HOUSE EDITION", 614, 15, 5, BLUE, "right");
    Fx.text(g, "build 4554 · protocolo 48 · 1/32 jogadores", 614, 26, 4, DIM, "right");
    Fx.text(g, "GOLDMINE", 614, 36, 4, ROSE, "right");

    art.panel(g, 14, 54, 250, 160);
    Fx.text(g, "ESCOLHA O SERVIDOR", 24, 59, 5, BLUE);
    for (int i = 0; i < DEFS.size(); i++) {
      Def d = DEFS.get(i);
      button(g, "mg:play:" + i, 20, 68 + i * 27, 238, 24,
          (i + 1) + ". " + d.title, i == index, d.color, 6);
    }

    art.panel(g, 14, 218, 250, 90);
    art.icon(g, "trophy", 32, 234, 0.6);
    Fx.text(g, "RECORDES DA LAN", 44, 223, 5, GOLD);
    Map<String, Object> book = game.save.map("minigames");
    for (int i = 0; i < DEFS.size(); i++) {
      Def d = DEFS.get(i);
      Map<String, Object> rec = Json.obj(book, d.id);
      double y = 236 + i * 13;
      Fx.text(g, d.shortName, 24, y, 5, i == index ? GOLD : DIM);
      int best = Json.i(rec, "best", 0), wins = Json.i(rec, "wins", 0);
      Fx.text(g, best > 0 ? String.valueOf(best) : "---", 206, y, 5,
          best > 0 ? CREAM : "#5a6273", "right");
      Fx.text(g, wins + "x", 254, y, 5, wins > 0 ? GREEN : "#48506a", "right");
    }

    Def m = DEFS.get(index);
    art.panel(g, 274, 54, 352, 254);
    Fx.text(g, m.title, 288, 62, 13, GOLD, "left", INK, true);
    Fx.text(g, m.tag, 614, 65, 5, BLUE, "right");
    g.setFill("rgba(143,211,232,0.18)");
    g.fillRect(288, 80, 324, 1);

    g.setFill("#081424");
    g.fillRect(288, 88, 324, 96);
    g.setStroke("#35519c");
    g.setLineWidth(1);
    g.strokeRect(288.5, 88.5, 323, 95);
    drawPreview(g, m.id, 288, 88, 324, 96);

    List<String> lines = Fx.wrap(g, m.blurb, 318, 6);
    for (int k = 0; k < Math.min(3, lines.size()); k++) {
      Fx.text(g, lines.get(k), 288, 192 + k * 9, 6, CREAM);
    }
    Fx.text(g, "CONTROLES", 288, 222, 5, DIM);
    Fx.text(g, m.controls, 288, 231, 6, CREAM);
    Fx.text(g, "META", 288, 244, 5, DIM);
    Fx.text(g, m.goal, 288, 253, 6, CREAM);
    Map<String, Object> rec = Json.obj(book, m.id);
    Fx.text(g, "RECORDE " + (Json.i(rec, "best", 0) > 0 ? Json.i(rec, "best", 0) : "---")
        + " · VITÓRIAS " + Json.i(rec, "wins", 0), 614, 244, 5, BLUE, "right");
    Fx.text(g, "JOGADAS " + Json.i(rec, "plays", 0), 614, 253, 5, DIM, "right");

    button(g, "mg:start", 288, 268, 200, 26, "JOGAR >", false, m.color, 8);
    button(g, "mg:back", 496, 268, 116, 26, "VOLTAR", false, null, 7);
  }

  private void drawPreview(Painter g, String previewId, double x, double y, double w, double h) {
    Art art = game.art;
    double cx = x + w / 2;
    g.save();
    g.beginPath();
    g.rect(x + 1, y + 1, w - 2, h - 2);
    g.clip();
    g.gradient(0, y, 0, y + h, "0", "#16324f", "1", "pipa".equals(previewId) ? "#b57f5c" : "#0b2038");
    g.fillRect(x + 1, y + 1, w - 2, h - 2);

    switch (previewId) {
      case "pipa" -> {
        art.drawAtlas(g, "cloud_mid1", x + 60, y + 34, new Art.O().anchor("center").alpha(0.8));
        art.drawAtlas(g, "cloud_small0", x + 210, y + 24, new Art.O().anchor("center").alpha(0.6));
        art.drawAtlas(g, "farisle0", x + 268, y + 78, new Art.O().anchor("bottom").alpha(0.5));
        for (int k = 0; k < 7; k++) {
          art.drawIsoTile(g, k % 2 == 0 ? "cork" : "stone", x + 12 + k * 46, y + 76, new Art.O());
        }
        art.drawZel(g, x + 54, y + 92, "down", t * 5, "zel", new Art.O().scale(0.11));
        drawAny(g, "lantern", x + 22, y + 88, new Art.O().scale(0.6));
        drawAny(g, "chair", x + 250, y + 92, new Art.O().scale(0.7));
        g.setStroke("rgba(251,238,200,0.6)");
        g.setLineWidth(1);
        g.beginPath();
        g.moveTo(x + 54, y + 74);
        g.lineTo(cx - 12, y + 24);
        g.strokePath();
        drawKite(g, cx - 12, y + 24, 12, GREEN, t, 0, true);
        g.setStroke("rgba(251,238,200,0.35)");
        g.beginPath();
        g.moveTo(x + 268, y + 74);
        g.lineTo(cx + 66, y + 34);
        g.strokePath();
        drawKite(g, cx + 66, y + 34, 10, ROSE, t + 1, 0, false);
      }
      case "surf" -> {
        for (int k = 0; k < 8; k++) {
          art.drawSurf(g, "deck" + (k % 4), x + 30 + k * 34, y + 30 + k * 8,
              new Art.O().anchor("center"));
        }
        art.drawSurf(g, "rail", x + 24, y + 36, new Art.O().anchor("center").scale(0.9));
        art.drawZel(g, x + 112, y + 58, "down", t * 6, "zel",
            new Art.O().scale(0.11).rot(0.14));
        art.drawSurf(g, "gate", x + 286, y + 74, new Art.O().anchor("center").scale(0.7));
        art.drawSurf(g, "buoy_yel", x + 246, y + 86, new Art.O().anchor("center").scale(0.5));
      }
      case "cobra" -> {
        for (int d = 0; d < 7; d++) {
          for (int gx = 0; gx <= d && gx < 5; gx++) {
            int gy = d - gx;
            if (gy > 4) continue;
            art.drawIsoTile(g, "grass", cx - 120 + (gx - gy) * 24, y + 26 + (gx + gy) * 12, new Art.O());
          }
        }
        art.drawIsoTile(g, "pool", cx - 96, y + 74, new Art.O());
        art.drawIsoTile(g, "ice", cx - 120, y + 86, new Art.O());
        art.drawAtlas(g, "ic_berry", cx + 24, y + 60, new Art.O().anchor("center"));
        art.drawAtlas(g, "ic_berry", cx + 72, y + 80, new Art.O().anchor("center"));
      }
      case "campo" -> {
        for (int r = 0; r < 4; r++) {
          for (int c = 0; c < 6; c++) {
            art.drawAtlas(g, "slot", cx - 72 + c * 24, y + 22 + r * 24, new Art.O().anchor("topleft"));
          }
        }
        art.drawSurf(g, "ic_shark", cx - 44, y + 34, new Art.O().anchor("center").scale(0.8));
        art.drawAtlas(g, "ic_berry", cx + 28, y + 58, new Art.O().anchor("center").alpha(0.85));
        art.drawSurf(g, "buoy_red", cx - 20, y + 58, new Art.O().anchor("center").scale(0.4));
      }
      default -> {
        for (int r = 0; r < 3; r++) {
          for (int c = 0; c < 6; c++) {
            art.drawSurf(g, "deck" + ((r + c) % 4), x + 46 + c * 40, y + 22 + r * 18,
                new Art.O().anchor("center"));
          }
        }
        art.drawSurf(g, "deck1", cx, y + 86, new Art.O().anchor("center").scale(1.2));
        art.drawAtlas(g, "ic_orb", cx + 24, y + 56, new Art.O().anchor("center"));
        art.drawSurf(g, "floodlight", x + 24, y + 92, new Art.O().scale(0.6));
      }
    }
    g.restore();
  }

  private void drawFieldHeader(Painter g) {
    Def d = def();
    g.setFill("rgba(6,14,30,0.88)");
    g.fillRect(PFX, PFY, PFW, 18);
    g.setFill(d.color);
    g.fillRect(PFX, PFY, 3, 18);
    Fx.text(g, d.title, PFX + 10, PFY + 5, 6, CREAM);
    Fx.text(g, d.tag, PFX + PFW - 10, PFY + 6, 4, DIM, "right");
  }

  private void drawFooter(Painter g, String hint) {
    game.art.panel(g, 14, 320, 612, 20);
    Fx.text(g, hint, 24, 325, 5, CREAM);
    Fx.text(g, "SURFN · FLIPERAMA DA LAN", 614, 325, 4, DIM, "right");
  }

  private void drawDone(Painter g) {
    boolean won = Json.bool(result, "won", false);
    int points = Json.i(result, "score", 0);
    double w = 340, h = 148;
    double x = PFX + Math.round((PFW - w) / 2);
    double y = PFY + Math.round((PFH - h) / 2) - 6;
    g.setFill("rgba(6,12,26,0.72)");
    g.fillRect(PFX, PFY, PFW, PFH);
    game.art.panel(g, x, y, w, h);
    Fx.text(g, won ? "VOCÊ VENCEU" : "GAME OVER", x + w / 2, y + 12, 15,
        won ? GOLD : ROSE, "center", INK, true);
    Fx.text(g, def().title, x + w / 2, y + 32, 6, BLUE, "center");
    Fx.text(g, String.valueOf(points), x + w / 2, y + 46, 22, CREAM, "center", null, true);
    Fx.text(g, "PONTOS", x + w / 2, y + 70, 4, DIM, "center");
    Map<String, Object> rec = Json.obj(game.save.map("minigames"), id);
    Fx.text(g, "RECORDE " + Math.max(Json.i(rec, "best", 0), points), x + w / 2, y + 80, 5,
        BLUE, "center");
    if (chapterIndex != null) {
      Fx.text(g, won ? "PROVA DO CAPÍTULO VENCIDA" : "A PROVA DO CAPÍTULO AINDA ESTÁ ABERTA",
          x + w / 2, y + 94, 5, won ? GREEN : ROSE, "center");
      if (!won) {
        Fx.text(g, "FALHAS " + fails.getOrDefault(id, 0) + "/" + SKIP_AFTER,
            x + w - 14, y + 94, 4, DIM, "right");
      }
    }
    if (skipReady()) {
      button(g, "mg:skip", x + 18, y + 104, w - 36, 22, "PULAR A PROVA  ·  S", false, BLUE, 6);
      Fx.text(g, "S pula sem XP, sem recorde e sem bônus", x + w / 2, y + 131, 4, DIM, "center");
    } else {
      Fx.text(g, "E continua  ·  R de novo", x + w / 2, y + 116, 6, GOLD, "center", null, true);
    }
  }

  private void button(Painter g, String buttonId, double x, double y, double w, double h,
                      String label, boolean selected, String accent, double size) {
    game.ui.rect(buttonId, x, y, w, h);
    boolean hot = selected || buttonId.equals(game.ui.hit(game.input.mx, game.input.my));
    game.art.panel(g, x, y, w, h);
    if (hot) {
      g.setFill("rgba(143,211,232,0.18)");
      g.fillRect(x + 4, y + 4, w - 8, h - 8);
      g.setStroke(GOLD);
      g.setLineWidth(1);
      g.strokeRect(x + 4.5, y + 4.5, w - 9, h - 9);
    }
    if (accent != null) {
      g.setFill(accent);
      g.fillRect(x, y, 3, h);
    }
    Fx.text(g, label, x + 10, y + Math.round((h - 7) / 2), size, hot ? GOLD : CREAM,
        "left", INK, true);
    if (hot) Fx.text(g, ">", x + w - 10, y + Math.round((h - 7) / 2), 6, GOLD, "right");
  }

  private void drawKite(Painter g, double x, double y, double size, String color,
                        double time, double tilt, boolean hot) {
    g.save();
    g.translate(Math.round(x), Math.round(y));
    g.rotate(tilt + Math.sin(time * 2.2) * 0.12);
    g.setFill(color);
    g.beginPath();
    g.moveTo(0, -size);
    g.lineTo(size * 0.74, 0);
    g.lineTo(0, size * 0.92);
    g.lineTo(-size * 0.74, 0);
    g.closePath();
    g.fill();
    g.setStroke(hot ? WHITE : "rgba(27,23,40,0.85)");
    g.setLineWidth(hot ? 1.6 : 1);
    g.beginPath();
    g.moveTo(0, -size);
    g.lineTo(size * 0.74, 0);
    g.lineTo(0, size * 0.92);
    g.lineTo(-size * 0.74, 0);
    g.closePath();
    g.strokePath();
    g.setStroke("rgba(27,23,40,0.35)");
    g.setLineWidth(1);
    g.beginPath();
    g.moveTo(0, -size);
    g.lineTo(0, size * 0.92);
    g.moveTo(-size * 0.74, 0);
    g.lineTo(size * 0.74, 0);
    g.strokePath();
    g.setStroke("rgba(251,238,200,0.55)");
    g.beginPath();
    g.moveTo(0, size * 0.92);
    for (int i = 1; i <= 6; i++) {
      double k = i / 6.0;
      g.lineTo(size * (0.3 * k - 0.2 * k * k), size * (0.92 + k * 1.1));
    }
    g.strokePath();
    g.restore();
  }

  /** draws from whichever atlas carries the frame (web's drawAny) */
  private void drawAny(Painter g, String name, double x, double y, Art.O o) {
    if (game.art.surfFrames.containsKey(name)) game.art.drawSurf(g, name, x, y, o);
    else if (game.art.atlasFrames.containsKey(name)) game.art.drawAtlas(g, name, x, y, o);
    else if (game.art.props.containsKey(name)) game.art.drawProp(g, name, x, y, o);
  }

  private void drawProp(Painter g, String name, double x, double y, double scale) {
    game.art.drawProp(g, name, x, y, new Art.O().scale(scale));
  }

  public int menuIndex() { return index; }
}
