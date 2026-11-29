package surfn;

import java.awt.image.BufferedImage;
import java.util.*;

/** Every screen, panel, dialogue box and HUD element, drawn with the game's atlas. */
public final class UI {
  public static final String CREAM = "#fbeec8", GOLD = "#ffe066", BLUE = "#8fd3e8",
      DIM = "#9aa2b3", GREEN = "#8ecf63", INK = "#1b1728", ROSE = "#ff8f6b",
      VIOLET = "#b07cff", WHITE = "#fffbe8", RED = "#ff5a5f", OLIVE = "#cfc9a8";

  public final Art art;
  public double offsetX, offsetY;
  private final List<double[]> rects = new ArrayList<>();
  private final List<String> ids = new ArrayList<>();

  public static final class Page {
    public String who = "", text = "";
    public List<Map<String, Object>> choices = new ArrayList<>();
  }

  public List<Page> dialogPages;
  public int dialogIndex;
  public Runnable dialogDone;
  private double dialogChars;

  public static final class Toast { public String text, color; public double life, max; }
  public final List<Toast> toasts = new ArrayList<>();
  public String banner, bannerSub, bannerColor;
  public double bannerT, bannerLife;
  public String popup, popupColor;
  public double popupT, popupLife;

  public UI(Art art) { this.art = art; }

  public void begin() { rects.clear(); ids.clear(); }

  public void rect(String id, double x, double y, double w, double h) {
    rects.add(new double[]{x, y, w, h});
    ids.add(id);
  }

  public String hit(double x, double y) {
    for (int i = rects.size() - 1; i >= 0; i--) {
      double[] r = rects.get(i);
      if (x >= r[0] && y >= r[1] && x <= r[0] + r[2] && y <= r[1] + r[3]) return ids.get(i);
    }
    return null;
  }

  /* ------------------------------------------------------------ chrome */
  public void panel(Painter p, double x, double y, double w, double h, double alpha) {
    p.save();
    p.setAlpha(alpha);
    p.setFill("rgba(11,16,38,0.78)");
    p.fillRect(x, y, w, h);
    p.setStroke("rgba(143,211,232,0.35)");
    p.setLineWidth(1);
    p.strokeRect(x + 0.5, y + 0.5, w - 1, h - 1);
    p.setFill("rgba(255,224,102,0.9)");
    p.fillRect(x + 2, y + 2, 10, 1);
    p.fillRect(x + 2, y + h - 3, 10, 1);
    p.restore();
  }

  public void shade(Painter p, double a) {
    p.setFill("rgba(11,16,38," + a + ")");
    p.fillRect(0, 0, Screen.VW, Screen.VH);
  }

  public void button(Painter p, String id, double x, double y, double w, double h,
                     String label, boolean hot, String sub) {
    rect(id, x, y, w, h);
    p.save();
    p.setFill(hot ? "rgba(255,224,102,0.92)" : "rgba(17,25,48,0.86)");
    Fx.roundRect(p, x, y, w, h, 3);
    p.fill();
    p.setStroke(hot ? "#fffbe8" : "rgba(143,211,232,0.35)");
    p.setLineWidth(1);
    p.strokePath();
    Fx.text(p, Fx.fit(p, label, w - 12, 9), x + 6, y + (sub == null ? h / 2 - 5 : 3),
        9, hot ? INK : CREAM, "left", hot ? null : "#0b1026", hot);
    if (sub != null) Fx.text(p, Fx.fit(p, sub, w - 12, 6), x + 6, y + h - 10, 6, hot ? "#3b3317" : DIM);
    p.restore();
  }

  public void header(Painter p, String title, String sub) {
    p.setFill("rgba(9,14,32,0.86)");
    p.fillRect(0, 0, Screen.VW, 34);
    p.setFill(GOLD);
    p.fillRect(0, 34, Screen.VW, 1);
    Fx.text(p, title, 10, 6, 13, CREAM, "left", "#1b1728", true);
    if (sub != null) Fx.text(p, sub, Screen.VW - 10, 12, 7, DIM, "right", null, false);
  }

  public void bar(Painter p, double x, double y, double w, double h, double v, String color) {
    p.setFill("rgba(9,14,32,0.8)");
    p.fillRect(x, y, w, h);
    p.setFill(color);
    p.fillRect(x, y, Math.max(0, Math.min(1, v)) * w, h);
    p.setStroke("rgba(255,255,255,0.22)");
    p.setLineWidth(1);
    p.strokeRect(x + 0.5, y + 0.5, w - 1, h - 1);
  }

  public static double[] panelRects(double x, double y, double w, double h, int[] f, int b) {
    return new double[]{x, y, w, h};
  }

  /* ------------------------------------------------------------ dialogue */
  public void say(List<Map<String, Object>> pages, Runnable done) {
    dialogPages = new ArrayList<>();
    for (Map<String, Object> raw : pages) {
      Page pg = new Page();
      pg.who = Json.str(raw, "who");
      pg.text = Json.str(raw, "text");
      for (Object o : Json.list(raw, "choices")) pg.choices.add(Json.obj(o));
      dialogPages.add(pg);
    }
    dialogIndex = 0;
    dialogChars = 0;
    dialogDone = done;
  }

  private final List<Map<String, Object>> choicePages = new ArrayList<>();

  public boolean active() { return dialogPages != null; }

  public void closeDialog() {
    dialogPages = null;
    Runnable d = dialogDone;
    dialogDone = null;
    if (d != null) d.run();
  }

  /** Drop the current dialogue without firing its completion hook. */
  public void closeDialogSilently() {
    dialogPages = null;
    dialogDone = null;
  }

  public void revealAll() { dialogChars = 1e9; }

  public void advance() {
    if (dialogPages == null) return;
    Page pg = dialogPages.get(dialogIndex);
    String full = I18n.t(pg.text);
    if (dialogChars < full.length()) { dialogChars = full.length(); return; }
    if (!pg.choices.isEmpty()) return;
    dialogIndex++;
    dialogChars = 0;
    if (dialogIndex >= dialogPages.size()) closeDialog();
  }

  public void choose(int i) {
    if (dialogPages == null) return;
    Page pg = dialogPages.get(dialogIndex);
    if (pg.choices.isEmpty() || i < 0 || i >= pg.choices.size()) return;
    Map<String, Object> choice = pg.choices.get(i);
    dialogIndex++;
    dialogChars = 0;
    if (dialogIndex >= dialogPages.size()) closeDialog();
    if (dialogDone == null && choice != null) {
      // parent handles the effect through the run's choice hook
    }
  }

  public void updateDialog(double dt, Input input) {
    if (dialogPages == null) return;
    Page pg = dialogPages.get(dialogIndex);
    double n = I18n.t(pg.text).length();
    dialogChars = Math.min(n, dialogChars + dt * 62);
    if (input.hit("KeyE", "Enter", "Space", "MouseLeft", "Escape")) advance();
    if (!pg.choices.isEmpty()) {
      for (int i = 0; i < pg.choices.size(); i++) {
        if (input.hit("Digit" + (i + 1))) { choose(i); return; }
      }
      if (input.clicked) {
        String id = hit(input.mx, input.my);
        if (id != null && id.startsWith("dlg:")) choose(Integer.parseInt(id.substring(4)));
      }
    }
  }

  public void drawDialog(Painter p, Game game) {
    if (dialogPages == null) return;
    Page pg = dialogPages.get(dialogIndex);
    double x = 18, y = 244, w = Screen.VW - 36, h = 104;
    p.save();
    panel(p, x, y, w, h, 0.96);
    Map<String, Object> cast = Data.cast(pg.who);
    String name = Json.str(cast, "name", pg.who.isEmpty() ? "ZEL" : pg.who.toUpperCase());
    String color = Json.str(cast, "color", GOLD);
    art.face(p, pg.who, x + 34, y + 46, 56, Json.str(cast, "rider", "zel"));
    Fx.text(p, name, x + 70, y + 8, 9, color, "left", "#0b1026", true);
    String full = I18n.t(pg.text);
    String shown = full.substring(0, (int) Math.min(full.length(), Math.floor(dialogChars)));
    List<String> lines = Fx.wrap(p, shown, w - 92, 8);
    for (int i = 0; i < Math.min(6, lines.size()); i++) {
      Fx.text(p, lines.get(i), x + 70, y + 24 + i * 12, 8, CREAM);
    }
    if (!pg.choices.isEmpty() && dialogChars >= full.length()) {
      double by = y + h - 14 - pg.choices.size() * 14;
      for (int i = 0; i < pg.choices.size(); i++) {
        Map<String, Object> c = pg.choices.get(i);
        String id = "dlg:" + i;
        rect(id, x + 70, by + i * 14, 250, 12);
        boolean hot = id.equals(hit(game.input.mx, game.input.my));
        Fx.text(p, (i + 1) + ") " + Json.str(c, "text", Json.str(c, "label")), x + 74,
            by + i * 14, 7, hot ? GOLD : BLUE, "left", null, hot);
      }
    } else if (dialogChars >= full.length()) {
      Fx.text(p, "[E] continuar", x + w - 10, y + h - 14, 6, DIM, "right", null, false);
    }
    Fx.text(p, (dialogIndex + 1) + "/" + dialogPages.size(), x + w - 10, y + 6, 6, DIM, "right", null, false);
    p.restore();
  }

  /* -------------------------------------------------------- toasts/banners */
  public void toast(String text) { toast(text, CREAM, 2.6); }

  public void toast(String text, String color) { toast(text, color, 2.6); }

  public void toast(String text, String color, double life) {
    Toast t = new Toast();
    t.text = text; t.color = color; t.life = life; t.max = life;
    toasts.add(t);
    if (toasts.size() > 4) toasts.remove(0);
  }

  public void showBanner(String text, String sub, String color, double life) {
    banner = text; bannerSub = sub; bannerColor = color; bannerT = 0; bannerLife = life;
  }

  public void showPopup(String text, String color, double life) {
    popup = text; popupColor = color; popupT = 0; popupLife = life;
  }

  public void update(double dt) {
    for (int i = toasts.size() - 1; i >= 0; i--) {
      toasts.get(i).life -= dt;
      if (toasts.get(i).life <= 0) toasts.remove(i);
    }
    bannerT += dt;
    if (bannerT > bannerLife) banner = null;
    popupT += dt;
    if (popupT > popupLife) popup = null;
  }

  public void drawToasts(Painter p) {
    for (int i = 0; i < toasts.size(); i++) {
      Toast t = toasts.get(i);
      double a = Math.min(1, t.life / 0.3);
      p.save();
      p.setAlpha(a);
      double w = Math.min(420, p.measure(I18n.t(t.text), 7, false) + 18);
      p.setFill("rgba(9,14,32,0.88)");
      Fx.roundRect(p, Screen.VW - w - 10, 72 + i * 17, w, 15, 3);
      p.fill();
      p.setStroke(t.color);
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, Fx.fit(p, t.text, w - 12, 7), Screen.VW - w - 4, 75 + i * 17, 7, t.color);
      p.restore();
    }
  }

  public void drawBanner(Painter p) {
    if (banner == null) return;
    double a = Math.min(1, (bannerLife - bannerT) / 0.4);
    p.save();
    p.setAlpha(a);
    p.setFill("rgba(9,14,32,0.86)");
    p.fillRect(0, 34, Screen.VW, 40);
    p.setFill(bannerColor);
    p.fillRect(0, 34, Screen.VW, 1);
    p.fillRect(0, 73, Screen.VW, 1);
    Fx.text(p, banner, Screen.VW / 2.0, 39, 14, bannerColor, "center", "#0b1026", true);
    if (bannerSub != null && !bannerSub.isEmpty()) {
      Fx.text(p, bannerSub, Screen.VW / 2.0, 58, 8, CREAM, "center", null, false);
    }
    p.restore();
  }

  public void drawPopup(Painter p) {
    if (popup == null) return;
    double a = Math.min(1, (popupLife - popupT) / 0.25);
    p.save();
    p.setAlpha(a);
    Fx.text(p, popup, Screen.VW / 2.0, 96, 11, popupColor, "center", "#0b1026", true);
    p.restore();
  }

  /* ----------------------------------------------------------------- title */
  public void drawTitle(Painter p, Game game) {
    game.sea.drawCinematic(p, Json.obj(Data.themes, "pool"), game.time);
    p.setFill("rgba(6,12,28,0.25)");
    p.fillRect(0, 0, Screen.VW, Screen.VH);
    double bob = Math.sin(game.time * 1.6) * 2;
    p.save();
    p.translate(Screen.VW / 2.0, 112 + bob);
    p.rotate(-0.03);
    p.setFont(52, true);
    p.setAlign("center");
    p.setFill("#1b1728");
    p.text("SURFN", 3, 4, 52, true);
    p.gradient(-150, -44, 150, 44, "0", "#ffe066", "0.5", "#ff9f6b", "1", "#ff5a5f");
    p.text("SURFN", 0, 0, 52, true);
    p.restore();
    p.save();
    p.translate(Screen.VW / 2.0 + 104, 146 + bob);
    p.rotate(0.05);
    p.setFont(17, true);
    p.setAlign("center");
    p.setFill("#0b1026");
    p.text("2000", 2, 3, 17, true);
    p.setFill(BLUE);
    p.text("2000", 0, 0, 17, true);
    p.restore();
    Fx.text(p, "surfe, zoeira e internet discada", Screen.VW / 2.0, 196, 8, CREAM, "center", "#0b1026", false);
    double blink = 0.55 + Math.sin(game.time * 4) * 0.45;
    p.save();
    p.setAlpha(blink);
    Fx.text(p, "PRESSIONE  E  PARA COMEÇAR", Screen.VW / 2.0, 262, 10, GOLD, "center", "#0b1026", true);
    Fx.text(p, "ou clique em qualquer lugar", Screen.VW / 2.0, 278, 6, DIM, "center", null, false);
    p.restore();
    Fx.text(p, "7 mapas · 8 festas · 30 fitas · 28 conquistas · pós-game", Screen.VW / 2.0, 330, 6, OLIVE, "center", null, false);
    Fx.text(p, "software livre de zoeira · java port", Screen.VW - 8, 348, 6, DIM, "right", null, false);
    rect("title:start", 0, 0, Screen.VW, Screen.VH);
  }

  /* ------------------------------------------------------------------ main */
  public void drawMain(Painter p, Game game) {
    if (game.menuRun != null && game.perfLevel > 0) game.renderMenuRun(p);
    else {
      game.sea.drawCinematic(p, Json.obj(Data.themes, "pool"), game.time);
    }
    shade(p, 0.42);
    header(p, "SURFN 2000", game.rankName() + " · " + game.save.i("xp") + " XP");
    List<Map<String, Object>> items = game.mainItems();
    double x = 12, y = 44;
    for (int i = 0; i < items.size(); i++) {
      Map<String, Object> it = items.get(i);
      String id = Json.str(it, "id");
      boolean hot = game.menuIndex == i;
      button(p, "main:" + id, x, y + i * 26.5, 246, 23,
          Json.str(it, "label"), hot, Json.str(it, "sub"));
    }
    // profile card
    double px = 274, py = 44, pw = 354, ph = 244;
    panel(p, px, py, pw, ph, 0.82);
    Fx.text(p, "ZEL (VOCÊ)", px + 10, py + 8, 11, GOLD, "left", "#0b1026", true);
    Fx.text(p, game.rankName(), px + 10, py + 24, 8, CREAM);
    bar(p, px + 10, py + 36, 190, 6, game.rankProgress(), GOLD);
    Fx.text(p, game.nextRankText(), px + 204, py + 35, 6, DIM);
    art.face(p, "zel", px + 300, py + 64, 70, "zel");
    String[][] rows = {
        {"CAPÍTULOS", game.save.i("chapters") + "/" + Data.chapters().size()},
        {"MARÉ", String.valueOf(game.tide())},
        {"RELÍQUIAS", game.save.count("relics") + "/" + Data.relicOrder().size()},
        {"FITAS", game.save.count("tapes") + "/" + Data.tapes().size()},
        {"CONQUISTAS", game.save.count("achievements") + "/" + Data.achievements().size()},
        {"SEGREDOS", game.save.count("eggs") + "/" + Data.secretCodes().size()},
    };
    for (int i = 0; i < rows.length; i++) {
      Fx.text(p, rows[i][0], px + 10, py + 56 + i * 18, 8, DIM);
      Fx.text(p, rows[i][1], px + 250, py + 56 + i * 18, 8, CREAM, "right", null, true);
    }
    Fx.text(p, "1º tempo · " + game.starsTotal() + " estrelas conquistadas", px + 10, py + 168, 7, BLUE);
    Fx.text(p, "PRÓXIMA FESTA: " + game.nextHolidayText(), px + 10, py + 184, 7, OLIVE);
    if (game.save.flag("postgame")) {
      Fx.text(p, "PÓS-GAME ABERTO: A LENDA ZEL", px + 10, py + 204, 8, GOLD, "left", "#0b1026", true);
    }
    Fx.text(p, game.ticker(), px + 10, py + 222, 6, DIM);
    Fx.text(p, "ESC volta · D desafio · F festa · C fitas · M fliperama", 12, 344, 6, DIM);
  }

  /* ---------------------------------------------------------------- career */
  public void drawCareer(Painter p, Game game) {
    game.sea.drawCinematic(p, Json.obj(Data.themes, "pool"), game.time);
    shade(p, 0.55);
    header(p, "HISTÓRIA / CARREIRA", "a jornada do Zel");
    List<Map<String, Object>> chapters = Data.chapters();
    double gx = 10, gy = 44;
    for (int i = 0; i < chapters.size(); i++) {
      Map<String, Object> c = chapters.get(i);
      int col = i % 5, row = i / 5;
      double x = gx + col * 125, y = gy + row * 52;
      boolean unlocked = game.chapterUnlocked(i);
      boolean hot = game.careerIndex == i;
      rect("career:" + i, x, y, 121, 48);
      p.setFill(hot ? "rgba(255,224,102,0.92)" : unlocked ? "rgba(17,25,48,0.88)" : "rgba(17,25,48,0.55)");
      Fx.roundRect(p, x, y, 121, 48, 3);
      p.fill();
      p.setStroke(hot ? "#fffbe8" : unlocked ? "rgba(143,211,232,0.5)" : "rgba(154,162,179,0.25)");
      p.setLineWidth(1);
      p.strokePath();
      String tag = Json.str(c, "tag");
      Fx.text(p, tag, x + 5, y + 4, 6, hot ? INK : DIM);
      Fx.text(p, Fx.fit(p, Json.str(c, "title"), 112, 8), x + 5, y + 13, 8,
          hot ? INK : unlocked ? CREAM : DIM, "left", hot ? null : "#0b1026", true);
      Fx.text(p, Json.str(c, "map"), x + 5, y + 25, 6, hot ? "#3b3317" : BLUE);
      int stars = game.starsFor(Json.str(c, "id"));
      stars(p, x + 9, y + 39, stars, 3, 3.4, false, hot ? "#3b3317" : GOLD);
      if (!unlocked) {
        Fx.text(p, "MARÉ " + game.tide() + "/" + game.tideNeed(i), x + 116, y + 35, 6, ROSE, "right");
      }
    }
    Map<String, Object> c = chapters.get(Math.max(0, Math.min(chapters.size() - 1, game.careerIndex)));
    double dx = 10, dy = 154, dw = Screen.VW - 20, dh = 150;
    panel(p, dx, dy, dw, dh, 0.9);
    Fx.text(p, Json.str(c, "tag") + " · " + Json.str(c, "map"), dx + 10, dy + 8, 7, BLUE);
    Fx.text(p, Json.str(c, "title"), dx + 10, dy + 18, 13, CREAM, "left", "#0b1026", true);
    Fx.text(p, "OBJETIVO: " + game.goalText(c), dx + 10, dy + 36, 8, GOLD);
    boolean unlocked = game.chapterUnlocked(game.careerIndex);
    Fx.text(p, unlocked ? "LIBERADO" : "TRANCADO — " + game.tideHint(),
        dx + 10, dy + 50, 7, unlocked ? GREEN : ROSE);
    Fx.text(p, "DURAÇÃO: " + Math.round(Json.num(c, "duration", 540) / 60.0) + " MIN · 3 TEMPOS",
        dx + 10, dy + 62, 7, DIM);
    double mareNeed = game.tideNeed(game.careerIndex);
    bar(p, dx + 10, dy + 74, 260, 7, mareNeed <= 0 ? 1 : game.tide() / mareNeed, BLUE);
    Fx.text(p, "MARÉ " + game.tide() + " / " + (int) mareNeed, dx + 276, dy + 73, 7, BLUE);
    List<String> tip = Fx.wrap(p, Json.str(c, "tips"), dw - 190, 7);
    for (int i = 0; i < Math.min(4, tip.size()); i++) {
      Fx.text(p, tip.get(i), dx + 10, dy + 90 + i * 10, 7, OLIVE);
    }
    if (game.minigameCleared(Json.str(c, "id"))) Fx.text(p, "PROVA DA LAN: VENCIDA", dx + 10, dy + 130, 7, GREEN);
    button(p, "career:start", dx + dw - 150, dy + dh - 34, 140, 24, "JOGAR CAPÍTULO", unlocked, null);
    Fx.text(p, "← → capítulo · ENTER joga · ESC volta", 10, 336, 6, DIM);
  }

  /* ------------------------------------------------------------------ crew */
  public void drawCrew(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "pool"), true);
    game.sea.drawShimmer(p);
    shade(p, 0.45);
    header(p, "LAN HOUSE · CREW", "a galera que joga com você");
    List<String> order = Data.crewOrder();
    for (int i = 0; i < order.size(); i++) {
      String who = order.get(i);
      Map<String, Object> cast = Data.cast(who);
      boolean hot = game.crewIndex == i;
      double x = 12 + i * 124;
      rect("crew:who:" + i, x, 44, 120, 40);
      p.setFill(hot ? "rgba(255,224,102,0.9)" : "rgba(17,25,48,0.85)");
      Fx.roundRect(p, x, 44, 120, 40, 3);
      p.fill();
      p.setStroke(hot ? "#fffbe8" : "rgba(143,211,232,0.4)");
      p.setLineWidth(1);
      p.strokePath();
      art.face(p, who, x + 20, 64, 30, Json.str(cast, "rider", "zel"));
      Fx.text(p, Fx.fit(p, Json.str(cast, "name", who), 84, 7), x + 38, 52, 7,
          hot ? INK : CREAM, "left", hot ? null : "#0b1026", true);
      int aff = (int) Json.num(game.save.map("relationships"), who, 0);
      Fx.text(p, "♥".repeat(Math.max(0, Math.min(5, aff))), x + 38, 64, 7, hot ? "#8f2f3f" : ROSE);
    }
    String who = order.get(Math.max(0, Math.min(order.size() - 1, game.crewIndex)));
    Map<String, Object> cast = Data.cast(who);
    panel(p, 12, 92, Screen.VW - 24, 224, 0.86);
    art.face(p, who, 58, 150, 66, Json.str(cast, "rider", "zel"));
    Fx.text(p, Json.str(cast, "name", who), 100, 102, 12, CREAM, "left", "#0b1026", true);
    List<String> bio = Fx.wrap(p, Json.str(cast, "bio"), 300, 7);
    for (int i = 0; i < Math.min(4, bio.size()); i++) Fx.text(p, bio.get(i), 100, 118 + i * 9, 7, DIM);
    List<Map<String, Object>> talks = game.crewTalks(who);
    for (int i = 0; i < talks.size(); i++) {
      Map<String, Object> talk = talks.get(i);
      String state = game.crewTalkState(talk);
      boolean hot = game.talkIndex == i;
      double y = 164 + i * 28;
      rect("crew:talk:" + i, 100, y, 300, 25);
      p.setFill(hot ? "rgba(176,124,255,0.30)" : "rgba(9,14,32,0.6)");
      Fx.roundRect(p, 100, y, 300, 25, 3);
      p.fill();
      p.setStroke(hot ? VIOLET : "rgba(143,211,232,0.3)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, Fx.fit(p, Json.str(talk, "title"), 250, 8), 106, y + 3, 8,
          state.equals("locked") ? DIM : CREAM, "left", null, hot);
      String badge = state.equals("done") ? "LIDA" : state.equals("locked")
          ? "CAP. " + (Json.i(talk, "req", 0) + 1) : "NOVA";
      Fx.text(p, badge, 394, y + 4, 7, state.equals("done") ? GREEN : state.equals("locked") ? ROSE : GOLD, "right");
      List<String> prev = Fx.wrap(p, Json.str(Json.obj(Json.list(talk, "pages").isEmpty() ? null
          : Json.obj(Json.list(talk, "pages").get(0)), "text"), ""), 286, 6);
      if (!prev.isEmpty() && state.equals("open")) Fx.text(p, Fx.fit(p, prev.get(0), 286, 6), 106, y + 15, 6, OLIVE);
    }
    int done = 0;
    for (Map<String, Object> talk : Data.crewTalks()) if (game.save.has("talks", Json.str(talk, "id"))) done++;
    Fx.text(p, "CONVERSAS " + done + "/" + Data.crewTalks().size() + " · cada uma paga +15 maré e +1 ♥",
        Screen.VW - 16, 326, 7, BLUE, "right");
    Fx.text(p, "← → pessoa · ↑ ↓ assunto · ENTER conversa · ESC volta", 12, 342, 6, DIM);
    button(p, "crew:back", 12, 322, 90, 20, "VOLTAR", false, null);
  }

  /* ------------------------------------------------------------------ maps */
  public void drawMaps(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "pool"), true);
    game.sea.drawShimmer(p);
    shade(p, 0.45);
    header(p, "ARQUIPÉLAGO 2000", "modo livre entre as ilhas");
    List<String> ids = Data.mapOrder;
    for (int i = 0; i < ids.size(); i++) {
      String id = ids.get(i);
      Map<String, Object> meta = Json.obj(Data.mapMeta, id);
      boolean hot = game.mapIndex == i;
      boolean open = game.mapUnlocked(id);
      int col = i % 4, row = i / 4;
      double x = 14 + col * 154, y = 48 + row * 96;
      rect("map:" + id, x, y, 148, 86);
      p.setFill(hot ? "rgba(255,224,102,0.9)" : open ? "rgba(17,25,48,0.88)" : "rgba(17,25,48,0.5)");
      Fx.roundRect(p, x, y, 148, 86, 4);
      p.fill();
      p.setStroke(hot ? WHITE : "rgba(143,211,232,0.4)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, id, x + 7, y + 6, 9, hot ? INK : CREAM, "left", hot ? null : "#0b1026", true);
      Fx.text(p, Json.str(meta, "note"), x + 7, y + 20, 7, hot ? "#3b3317" : BLUE);
      stars(p, x + 10, y + 37, Json.i(meta, "stars", 1), 3, 3.6, false, hot ? "#3b3317" : GOLD);
      Fx.text(p, "recorde", x + 7, y + 48, 6, hot ? "#3b3317" : DIM);
      Fx.text(p, String.valueOf(game.mapBest(id)), x + 141, y + 48, 8, hot ? INK : CREAM, "right", null, true);
      Fx.text(p, open ? "ABERTO" : "CAP. " + (i + 1), x + 141, y + 68, 6,
          hot ? "#3b3317" : open ? GREEN : ROSE, "right");
    }
    button(p, "maps:start", 14, 300, 160, 24, "EXPLORAR", game.mapUnlocked(ids.get(game.mapIndex)), null);
    Fx.text(p, "← → ↑ ↓ ilha · ENTER explora · ESC volta", 190, 308, 7, DIM);
  }

  /* ----------------------------------------------------------------- world */
  public void drawWorld(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "glitch"), true);
    game.sea.drawShimmer(p);
    shade(p, 0.5);
    header(p, "VILA 2000 · MUNDO", "ilhas, missões e a galera");
    List<Map<String, Object>> islands = Data.islands();
    for (int i = 0; i < islands.size(); i++) {
      Map<String, Object> isl = islands.get(i);
      boolean hot = game.worldIndex == i;
      double y = 44 + i * 30;
      rect("world:" + i, 12, y, 300, 27);
      p.setFill(hot ? "rgba(255,224,102,0.9)" : "rgba(17,25,48,0.85)");
      Fx.roundRect(p, 12, y, 300, 27, 3);
      p.fill();
      p.setStroke(hot ? WHITE : "rgba(143,211,232,0.3)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, Json.str(isl, "name"), 20, y + 3, 9, hot ? INK : CREAM, "left", hot ? null : "#0b1026", true);
      Fx.text(p, Json.str(isl, "note"), 20, y + 15, 6, hot ? "#3b3317" : DIM);
      Fx.text(p, Json.str(isl, "map"), 304, y + 8, 7, hot ? "#3b3317" : BLUE, "right");
    }
    panel(p, 322, 44, Screen.VW - 334, 258, 0.85);
    Fx.text(p, "MISSÕES DO MUNDO", 334, 52, 9, GOLD, "left", "#0b1026", true);
    List<Map<String, Object>> quests = Data.worldQuests();
    for (int i = 0; i < Math.min(7, quests.size()); i++) {
      Map<String, Object> q = quests.get(i);
      int got = (int) Json.num(game.save.map("quests"), Json.str(q, "id"), 0);
      int target = Math.max(1, Json.i(q, "target", 1));
      Fx.text(p, Fx.fit(p, Json.str(q, "title"), 210, 7), 334, 68 + i * 30, 8, CREAM);
      Fx.text(p, got + "/" + target + " · +" + Json.i(q, "reward", 0) + " XP", 600, 68 + i * 30, 6,
          got >= target ? GREEN : DIM, "right");
      bar(p, 334, 78 + i * 30, 266, 5, got / (double) target, got >= target ? GREEN : BLUE);
    }
    Fx.text(p, "MARÉ " + game.tide() + " · XP " + game.save.i("xp"), 334, 284, 7, BLUE);
    button(p, "world:start", 12, 300, 150, 24, "JOGAR ILHA", true, null);
    Fx.text(p, "↑ ↓ ilha · ENTER joga · ESC volta", 174, 308, 7, DIM);
  }

  /* ------------------------------------------------------------------ post */
  public void drawPostgame(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "night"), true);
    game.sea.drawShimmer(p);
    shade(p, 0.5);
    header(p, "PÓS-GAME: A LENDA ZEL", "lenda + rolês + liga");
    List<Map<String, Object>> actions = game.postActions();
    for (int i = 0; i < actions.size(); i++) {
      Map<String, Object> a = actions.get(i);
      boolean hot = game.postIndex == i;
      boolean locked = !Json.bool(a, "open", true);
      double y = 42 + i * 30;
      rect("post:act:" + i, 12, y, 372, 27);
      p.setFill(hot ? "rgba(255,224,102,0.9)" : "rgba(17,25,48,0.86)");
      Fx.roundRect(p, 12, y, 372, 27, 3);
      p.fill();
      p.setStroke(hot ? WHITE : "rgba(143,211,232,0.3)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, Fx.fit(p, Json.str(a, "title"), 330, 8), 20, y + 4, 8,
          locked ? DIM : hot ? INK : CREAM, "left", hot ? null : "#0b1026", true);
      Fx.text(p, Fx.fit(p, Json.str(a, "sub"), 330, 6), 20, y + 15, 6, hot ? "#3b3317" : DIM);
      Fx.text(p, Json.str(a, "badge"), 376, y + 8, 7,
          locked ? ROSE : Json.bool(a, "done", false) ? GREEN : GOLD, "right");
    }
    panel(p, 392, 42, Screen.VW - 404, 262, 0.88);
    Map<String, Object> sel = actions.isEmpty() ? new LinkedHashMap<>()
        : actions.get(Fx.clamp(game.postIndex, 0, actions.size() - 1));
    Fx.text(p, Json.str(sel, "title"), 402, 50, 10, GOLD, "left", "#0b1026", true);
    List<String> desc = Fx.wrap(p, Json.str(sel, "desc"), 224, 7);
    for (int i = 0; i < Math.min(8, desc.size()); i++) Fx.text(p, desc.get(i), 402, 66 + i * 10, 7, CREAM);
    Fx.text(p, "LENDA " + game.save.i("legend") + "/" + Data.legend().size(), 402, 158, 8, VIOLET);
    Fx.text(p, "LIGA · melhor total " + game.save.i("leagueBest"), 402, 172, 7, BLUE);
    Fx.text(p, "ROLÊS " + game.save.map("hangouts").size() + "/" + Data.hangouts().size(), 402, 184, 7, GREEN);
    button(p, "post:start", 402, 268, 190, 26, "COMEÇAR", Json.bool(sel, "open", true), null);
    Fx.text(p, "↑ ↓ escolhe · ENTER começa · ESC volta", 12, 342, 6, DIM);
  }

  /* --------------------------------------------------------------- gallery */
  public void drawGallery(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "dusk"), true);
    shade(p, 0.5);
    header(p, "BÔNUS & ARQUIVO", "conquistas, relíquias, fitas e elenco");
    String[] tabs = {"CONQUISTAS", "RELÍQUIAS", "FITAS", "ELENCO", "CRÉDITOS"};
    for (int i = 0; i < tabs.length; i++) {
      button(p, "gallery:tab:" + i, 12 + i * 96, 40, 92, 18, tabs[i], game.galleryTab == i, null);
    }
    if (game.galleryTab == 0) {
      List<Map<String, Object>> achs = Data.achievements();
      for (int i = 0; i < achs.size(); i++) {
        Map<String, Object> a = achs.get(i);
        boolean done = game.save.has("achievements", Json.str(a, "id"));
        int col = i % 2, row = i / 2;
        double x = 14 + col * 306, y = 64 + row * 20;
        stars(p, x + 4, y + 4, done ? 1 : 0, 1, 4, false, GOLD);
        Fx.text(p, Fx.fit(p, Json.str(a, "title"), 250, 7), x + 12, y, 7, done ? CREAM : DIM);
        Fx.text(p, "+" + Json.i(a, "xp", 0) + " XP", x + 290, y, 6, done ? GREEN : DIM, "right");
      }
    } else if (game.galleryTab == 1) {
      List<String> order = Data.relicOrder();
      for (int i = 0; i < order.size(); i++) {
        String id = order.get(i);
        Map<String, Object> r = Data.relic(id);
        boolean got = game.save.has("relics", id);
        double x = 16 + (i % 4) * 152, y = 68 + (i / 4) * 108;
        panel(p, x, y, 144, 100, 0.8);
        art.icon(p, got ? id : "cd", x + 30, y + 30, 0.8);
        Fx.text(p, got ? Json.str(r, "name") : "???", x + 8, y + 58, 7, got ? GOLD : DIM);
        List<String> desc = Fx.wrap(p, got ? Json.str(r, "desc") : "relíquia não encontrada", 128, 6);
        for (int k = 0; k < Math.min(5, desc.size()); k++) Fx.text(p, desc.get(k), x + 8, y + 68 + k * 8, 6, DIM);
      }
    } else if (game.galleryTab == 2) {
      List<Map<String, Object>> tapes = Data.tapes();
      for (int i = 0; i < tapes.size(); i++) {
        Map<String, Object> t = tapes.get(i);
        boolean got = game.save.has("tapes", Json.str(t, "id"));
        int col = i % 3, row = i / 3;
        Fx.text(p, got ? "▮ " + Json.str(t, "title") : "▯ ???", 16 + col * 205, 66 + row * 14, 7,
            got ? CREAM : DIM);
      }
      button(p, "gallery:tape", 16, 250, 180, 22, "ABRIR O TOCA-FITAS", true, null);
    } else if (game.galleryTab == 3) {
      List<String> order = Data.crewOrder();
      for (int i = 0; i < order.size(); i++) {
        String who = order.get(i);
        Map<String, Object> c = Data.cast(who);
        double x = 16 + i * 124;
        panel(p, x, 68, 116, 190, 0.8);
        art.face(p, who, x + 58, 118, 64, Json.str(c, "rider", "zel"));
        Fx.text(p, Fx.fit(p, Json.str(c, "name", who), 104, 7), x + 6, 154, 7, GOLD, "left", "#0b1026", true);
        List<String> bio = Fx.wrap(p, Json.str(c, "bio"), 104, 6);
        for (int k = 0; k < Math.min(8, bio.size()); k++) Fx.text(p, bio.get(k), x + 6, 166 + k * 8, 6, DIM);
      }
    } else {
      List<Map<String, Object>> credits = Data.credits();
      for (int i = 0; i < Math.min(10, credits.size()); i++) {
        Map<String, Object> c = credits.get(i);
        Fx.text(p, Json.str(c, "role"), 16, 64 + i * 24, 7, DIM);
        Fx.text(p, Json.str(c, "name"), 16, 73 + i * 24, 9, CREAM, "left", null, true);
      }
    }
    Fx.text(p, "← → aba · ESC volta", 12, 342, 6, DIM);
  }

  /* ------------------------------------------------------------------ tape */
  public void drawTape(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "night"), true);
    shade(p, 0.55);
    header(p, "FITAS", "o toca-fitas da lan house");
    List<Map<String, Object>> tapes = Data.tapes();
    for (int i = 0; i < tapes.size(); i++) {
      Map<String, Object> t = tapes.get(i);
      boolean got = game.save.has("tapes", Json.str(t, "id"));
      boolean hot = game.tapeIndex == i;
      int col = i % 3, row = i / 3;
      rect("tape:" + i, 12 + col * 206, 44 + row * 20, 200, 18);
      p.setFill(hot ? "rgba(255,224,102,0.85)" : "rgba(17,25,48,0.7)");
      p.fillRect(12 + col * 206, 44 + row * 20, 200, 18);
      Fx.text(p, got ? Json.str(t, "title") : "??? (trancada)", 17 + col * 206, 47 + row * 20, 7,
          hot ? INK : got ? CREAM : DIM);
      if (got) Fx.text(p, "▮", 205 + col * 206, 47 + row * 20, 7, hot ? "#3b3317" : GREEN, "right");
    }
    Map<String, Object> sel = tapes.isEmpty() ? new LinkedHashMap<>()
        : tapes.get(Fx.clamp(game.tapeIndex, 0, tapes.size() - 1));
    panel(p, 12, 252, Screen.VW - 24, 68, 0.9);
    boolean got = game.save.has("tapes", Json.str(sel, "id"));
    Fx.text(p, got ? Json.str(sel, "title") : "FITA TRANCADA", 22, 258, 10, got ? GOLD : DIM,
        "left", "#0b1026", true);
    Fx.text(p, got ? game.tapeUnlockText(sel) : game.tapeUnlockText(sel), 22, 274, 7, DIM);
    Fx.text(p, game.tapePlaying ? "TOCANDO AGORA" : "PARADO", 22, 290, 7, game.tapePlaying ? GREEN : DIM);
    button(p, "tape:toggle", Screen.VW - 156, 264, 134, 22,
        game.tapePlaying ? "PAUSAR" : "TOCAR", got, null);
    Fx.text(p, "PISTA: " + game.secretHint(), 22, 304, 7, BLUE);
    Fx.text(p, "DIGITE O CÓDIGO EM QUALQUER MENU", 22, 314, 6, OLIVE);
    Fx.text(p, "← → ↑ ↓ escolhe · ENTER toca · ESC volta", 12, 342, 6, DIM);
  }

  /* ----------------------------------------------------------------- remix */
  public void drawRemix(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "glitch"), true);
    shade(p, 0.55);
    header(p, "BÔNUS & ARQUIVO · REMIX", "liga, desliga e joga do seu jeito");
    List<Map<String, Object>> list = game.remixMods();
    for (int i = 0; i < list.size(); i++) {
      Map<String, Object> m = list.get(i);
      String id = Json.str(m, "id");
      boolean on = game.mods.isOn(id);
      boolean hot = game.remixIndex == i;
      double y = 44 + i * 26;
      rect("remix:toggle:" + id, 12, y, 396, 23);
      p.setFill(hot ? "rgba(255,224,102,0.85)" : "rgba(17,25,48,0.8)");
      Fx.roundRect(p, 12, y, 396, 23, 3);
      p.fill();
      p.setStroke(hot ? WHITE : "rgba(143,211,232,0.3)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, Json.str(m, "title"), 20, y + 3, 8, hot ? INK : CREAM, "left", hot ? null : "#0b1026", true);
      Fx.text(p, Fx.fit(p, Json.str(m, "desc"), 250, 6), 20, y + 13, 6, hot ? "#3b3317" : DIM);
      Fx.text(p, on ? "LIGADO" : "DESLIGADO", 400, y + 7, 7, on ? "#1d5f2a" : DIM, "right");
    }
    button(p, "remix:preset", 12, 316, 200, 22, "ZOEIRA TOTAL (LIGA TUDO)", false, null);
    button(p, "remix:back", 224, 316, 90, 22, "VOLTAR", true, null);
    Fx.text(p, "↑ ↓ item · ENTER liga · R zoeira total · ESC volta", 12, 342, 6, DIM);
  }

  /* --------------------------------------------------------------- options */
  public void drawOptions(Painter p, Game game) {
    game.sea.drawBackdrop(p, Json.obj(Data.themes, "dusk"), true);
    shade(p, 0.55);
    header(p, "OPÇÕES", "som, CRT, tela");
    Fx.text(p, "Ajuste o som e o nível de nostalgia.", 14, 42, 7, DIM);
    String[][] rows = {
        {"Música", String.valueOf((int) Math.round(game.musicVol * 100))},
        {"Efeitos", String.valueOf((int) Math.round(game.sfxVol * 100))},
        {"Janela", game.windowLabel()},
        {"Qualidade", game.qualityLabel()},
        {"Tremor de tela", game.settings.flag("shake") ? "LIGADO" : "DESLIGADO"},
        {"Scanlines CRT", game.settings.flag("scanlines") ? "LIGADO" : "DESLIGADO"},
        {"Minimapa", game.settings.flag("minimap") ? "LIGADO" : "DESLIGADO"},
        {"Textos de zoeira", game.settings.flag("banter") ? "LIGADO" : "DESLIGADO"},
        {"Idioma", I18n.label()},
        {"ZERAR PROGRESSO", game.resetConfirm > 0 ? "Aperte de novo pra confirmar." : "apaga tudo"},
    };
    for (int i = 0; i < rows.length; i++) {
      boolean hot = game.optIndex == i;
      double y = 58 + i * 26;
      rect("opt:" + i, 14, y, Screen.VW - 28, 23);
      p.setFill(hot ? "rgba(255,224,102,0.85)" : "rgba(17,25,48,0.75)");
      Fx.roundRect(p, 14, y, Screen.VW - 28, 23, 3);
      p.fill();
      p.setStroke(hot ? WHITE : "rgba(143,211,232,0.25)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, rows[i][0], 24, y + 6, 8, hot ? INK : CREAM, "left", hot ? null : "#0b1026", hot);
      Fx.text(p, rows[i][1], Screen.VW - 60, y + 6, 8, hot ? "#3b3317" : BLUE, "right");
      if (i != rows.length - 1) {
        Fx.text(p, "◀", Screen.VW - 96, y + 6, 8, hot ? "#3b3317" : DIM);
        Fx.text(p, "▶", Screen.VW - 28, y + 6, 8, hot ? "#3b3317" : DIM);
        rect("opt:left:" + i, Screen.VW - 104, y, 20, 23);
        rect("opt:right:" + i, Screen.VW - 36, y, 20, 23);
      }
    }
    Fx.text(p, "← → ajusta · ENTER confirma · ESC volta", 14, 336, 6, DIM);
    button(p, "options:back", Screen.VW - 110, 326, 96, 20, "VOLTAR", true, null);
  }

  /* --------------------------------------------------------------- results */
  /** Vector sparkles, because the pixel typeface has no dingbat glyphs. */
  public static void stars(Painter p, double x, double y, int earned, int total,
                           double r, boolean rightAlign, String color) {
    double step = r * 2.4;
    double start = rightAlign ? x - (total - 1) * step : x;
    for (int i = 0; i < total; i++) {
      double cx = start + i * step;
      p.beginPath();
      p.moveTo(cx, y - r);
      p.lineTo(cx + r * 0.34, y - r * 0.34);
      p.lineTo(cx + r, y);
      p.lineTo(cx + r * 0.34, y + r * 0.34);
      p.lineTo(cx, y + r);
      p.lineTo(cx - r * 0.34, y + r * 0.34);
      p.lineTo(cx - r, y);
      p.lineTo(cx - r * 0.34, y - r * 0.34);
      p.closePath();
      if (i < earned) {
        p.setFill(color);
        p.fill();
      } else {
        p.setStroke("rgba(200,210,230,0.35)");
        p.setLineWidth(1);
        p.strokePath();
      }
    }
  }

  public void drawResults(Painter p, Game game) {
    Game.Result r = game.result;
    game.sea.drawBackdrop(p, Json.obj(Data.themes, r != null && r.win ? "sun" : "night"), true);
    game.sea.drawWeather(p, Json.obj(Data.themes, "sun"));
    shade(p, 0.55);
    if (r == null) return;
    double x = 40, y = 30, w = Screen.VW - 80, h = 300;
    panel(p, x, y, w, h, 0.92);
    Fx.text(p, r.win ? "VITÓRIA!" : "QUASE LÁ...", x + 20, y + 14, 22,
        r.win ? GOLD : ROSE, "left", "#0b1026", true);
    Fx.text(p, r.title, x + 20, y + 44, 10, CREAM);
    stars(p, x + w - 20, y + 24, r.stars, 3, 8.5, true, GOLD);
    Fx.text(p, "PONTOS", x + 20, y + 74, 8, DIM);
    Fx.text(p, String.valueOf(r.score), x + 20, y + 84, 20, CREAM, "left", "#0b1026", true);
    Fx.text(p, "LUGAR", x + 150, y + 74, 8, DIM);
    Fx.text(p, r.pos + "º de " + r.total, x + 150, y + 84, 14, BLUE, "left", "#0b1026", true);
    Fx.text(p, "MELHOR COMBO", x + 270, y + 74, 8, DIM);
    Fx.text(p, "x" + r.bestCombo, x + 270, y + 84, 14, VIOLET, "left", "#0b1026", true);
    String[][] stats = {
        {"GATES", String.valueOf(r.gates)}, {"RELÍQUIAS", String.valueOf(r.relics)},
        {"QUEDAS", String.valueOf(r.bails)}, {"MILESTONES", String.valueOf(r.milestones)},
        {"PIPAS", String.valueOf(r.pipas)}, {"ONDAS", String.valueOf(r.waves)},
        {"MARÉ +", String.valueOf(r.mare)}, {"RECORDE", String.valueOf(r.best)},
    };
    for (int i = 0; i < stats.length; i++) {
      double sx = x + 20 + (i % 4) * 132, sy = y + 122 + (i / 4) * 32;
      Fx.text(p, stats[i][0], sx, sy, 7, DIM);
      Fx.text(p, stats[i][1], sx, sy + 9, 11, CREAM, "left", null, true);
    }
    Fx.text(p, "MARÉ +" + r.mare + " · TOTAL " + r.mareTotal, x + 20, y + 190, 9, BLUE, "left", "#0b1026", true);
    Fx.text(p, r.goalLine, x + 20, y + 206, 7, OLIVE);
    List<String> reward = Fx.wrap(p, r.reward, w - 40, 8);
    for (int i = 0; i < Math.min(3, reward.size()); i++) {
      Fx.text(p, reward.get(i), x + 20, y + 222 + i * 10, 8, GOLD);
    }
    Fx.text(p, "PRESSIONE  E  PARA CONTINUAR", x + w / 2, y + h - 20, 9, BLUE, "center", null, true);
    rect("results:ok", x, y, w, h);
  }

  /* ----------------------------------------------------------------- pause */
  public void drawPause(Painter p, Game game) {
    shade(p, 0.62);
    double x = 190, y = 66, w = 260, h = 232;
    panel(p, x, y, w, h, 0.95);
    Fx.text(p, "PAUSA", x + w / 2, y + 12, 18, GOLD, "center", "#0b1026", true);
    Fx.text(p, "respira. o mar espera.", x + w / 2, y + 36, 7, DIM, "center");
    String[] labels = {"Continuar", "Reiniciar", "Menu principal", "Fechar o jogo"};
    for (int i = 0; i < labels.length; i++) {
      button(p, "pause:" + i, x + 24, y + 58 + i * 34, w - 48, 28, labels[i], game.pauseIndex == i, null);
    }
    Fx.text(p, "WASD desliza · SHIFT turbo · ESPAÇO ollie · J/K/L manobra", x + w / 2, y + h - 22, 5, DIM, "center");
    Fx.text(p, "F11 tela cheia · ESC volta ao jogo", x + w / 2, y + h - 12, 5, OLIVE, "center");
  }

  public void drawCountdown(Painter p, Game game) {
    if (game.run == null || dialogPages != null) return;
    if (!"countdown".equals(game.run.phase)) return;
    double t = game.run.countdown;
    if (t <= 0) return;
    String label = t > 2.4 ? "PREPARA" : t > 1.2 ? "3" : t > 0.6 ? "2" : "VAI!";
    if (game.run.phase.equals("countdown") && game.run.countdown < 0.4) label = "VAI!";
    Fx.text(p, label, Screen.VW / 2.0, 132, 26, GOLD, "center", "#0b1026", true);
  }

  /* -------------------------------------------------------------------- HUD */
  public void drawHUD(Painter p, Game game) {
    Game.Run run = game.run;
    if (run == null) return;
    double t = game.time;
    p.setFill("rgba(9,14,32,0.72)");
    p.fillRect(0, 0, Screen.VW, 26);
    Fx.text(p, run.modeLabel, 8, 4, 7, run.defGoalType().equals("place") ? VIOLET : GOLD);
    Fx.text(p, game.clockText(run), 8, 14, 7, DIM);
    String goal = switch (run.defGoalType()) {
      case "gates" -> "GATES " + (int) run.player.gates + "/" + run.goalValue();
      case "relics" -> "RELÍQUIAS " + (int) run.player.relics + "/" + run.goalValue();
      case "pipa" -> "PIPAS " + (int) run.player.pipas + "/" + run.goalValue();
      case "surf" -> "ONDAS " + (int) run.player.waves + "/" + run.goalValue();
      case "flags" -> "CAPTURAS " + run.flagsScorePlayer() + "/" + run.goalValue();
      case "team" -> "TIME " + (int) run.teamScore + "/" + run.goalValue();
      case "place" -> "LUGAR " + (run.boardPos() <= run.goalValue() ? "1º" : run.boardPos() + "º");
      default -> "PONTOS " + (int) run.player.score + "/" + run.goalValue();
    };
    Fx.text(p, goal, Screen.VW / 2.0, 4, 8, CREAM, "center", null, true);
    Fx.text(p, String.format(Locale.ROOT, "%02d:%02d", (int) (run.time / 60), (int) (run.time % 60)),
        Screen.VW - 8, 4, 9, CREAM, "right", null, true);
    Fx.text(p, game.periodLabel(run), Screen.VW - 8, 14, 6, DIM, "right");

    // goal meter
    double gp = run.goalProgress();
    bar(p, 8, 30, 180, 6, gp, gp >= 1 ? GREEN : BLUE);
    Fx.text(p, Math.round(Math.min(1, gp) * 100) + "%", 192, 29, 6, DIM);

    // position board
    List<Rider> board = run.board();
    for (int i = 0; i < Math.min(4, board.size()); i++) {
      Rider r = board.get(i);
      String tag = (i + 1) + " " + r.name + "  " + (int) r.score;
      Fx.text(p, Fx.fit(p, tag, 118, 6), Screen.VW - 128, 30 + i * 9, 6,
          r.isPlayer ? GOLD : Rider.RIVAL_TINT.getOrDefault(r.variant, DIM),
          "right", "#0b1026", r.isPlayer);
    }

    // turbo + combo
    bar(p, 8, Screen.VH - 20, 110, 8, run.player.turbo / 100.0, run.player.boostT > 0 ? GOLD : BLUE);
    Fx.text(p, run.player.boostT > 0 ? "TURBO!" : "TURBO", 8 + 55, Screen.VH - 20, 6, INK, "center", null, true);
    if (run.player.combo > 1) {
      Fx.text(p, "COMBO x" + run.player.combo, 8, Screen.VH - 34, 10, GOLD, "left", "#0b1026", true);
    }
    if (run.player.lockT > 0) {
      Fx.text(p, "WIPEOUT!", Screen.VW / 2.0, 100, 16, ROSE, "center", "#0b1026", true);
    }
    if (dialogPages == null) drawMinimap(p, game, run);
  }

  public void drawMinimap(Painter p, Game game, Game.Run run) {
    if (!game.settings.flag("minimap")) return;
    double size = 78, x = Screen.VW - size - 8, y = Screen.VH - size - 8;
    p.save();
    p.setFill("rgba(9,14,32,0.62)");
    p.fillRect(x, y, size, size);
    p.setStroke("rgba(143,211,232,0.5)");
    p.setLineWidth(1);
    p.strokeRect(x + 0.5, y + 0.5, size - 1, size - 1);
    MapData m = run.map;
    double sx = size / m.w, sy = size / m.h;
    p.setSmoothing(false);
    p.image(miniMap(m), 0, 0, m.w, m.h, x, y, size, size);
    double[] g = run.gatePos;
    if (g != null) {
      p.setFill(GOLD);
      p.fillRect(x + g[0] * sx - 1, y + g[1] * sy - 1, 3, 3);
    }
    for (Rider r : run.rivals) {
      p.setFill(Rider.RIVAL_TINT.getOrDefault(r.variant, DIM));
      p.fillRect(x + r.x * sx - 1, y + r.y * sy - 1, 2, 2);
    }
    p.setFill(WHITE);
    p.fillRect(x + run.player.x * sx - 1.5, y + run.player.y * sy - 1.5, 3, 3);
    p.restore();
  }

  // The minimap grid is static per arena; painting ~900 rects a frame was
  // measurable, so it is rasterised once and blitted.
  private static final java.util.Map<String, java.awt.image.BufferedImage> MINI = new java.util.HashMap<>();

  private static java.awt.image.BufferedImage miniMap(MapData m) {
    java.awt.image.BufferedImage im = MINI.get(m.id);
    if (im != null) return im;
    im = Painter.newImage(m.w, m.h);
    java.awt.Graphics2D g = im.createGraphics();
    java.awt.Color floor = new java.awt.Color(143, 211, 232, 72);
    java.awt.Color water = new java.awt.Color(47, 131, 176, 230);
    java.awt.Color ice = new java.awt.Color(191, 228, 242, 255);
    for (int gy = 0; gy < m.h; gy++) {
      for (int gx = 0; gx < m.w; gx++) {
        char c = m.at(gx, gy);
        if (c == 'X') continue;
        g.setColor(c == 'W' || c == 'w' ? water : c == 'I' ? ice : floor);
        g.fillRect(gx, gy, 1, 1);
      }
    }
    g.dispose();
    MINI.put(m.id, im);
    return im;
  }

  /* ------------------------------------------------------------------- load */
  public void drawLoading(Painter p, double progress) {
    p.gradient(0, 0, 0, Screen.VH, "0", "#0b1026", "1", "#1d3b5c");
    p.fillRect(0, 0, Screen.VW, Screen.VH);
    Fx.text(p, "SURFN", Screen.VW / 2.0, 116, 30, CREAM, "center", "#1b1728", true);
    Fx.text(p, "discando para a lan house…", Screen.VW / 2.0, 158, 8, DIM, "center");
    bar(p, 170, 186, 300, 8, progress, GOLD);
    Fx.text(p, "se demorar, é o modem. nunca é a gente.", Screen.VW / 2.0, 204, 6, OLIVE, "center");
  }

  public void drawCRT(Painter p, Game game) {
    if (!game.settings.flag("scanlines")) return;
    p.save();
    p.setAlpha(0.09);
    p.setFill("#000000");
    for (int y = 0; y < Screen.VH; y += 3) p.fillRect(0, y, Screen.VW, 1);
    p.restore();
  }

  public void drawTicker(Painter p, String text) {
    p.setFill("rgba(9,14,32,0.7)");
    p.fillRect(0, Screen.VH - 10, Screen.VW, 10);
    Fx.text(p, text, Screen.VW - 4, Screen.VH - 9, 6, BLUE, "right");
  }

  public void drawHolidayFX(Painter p, Game game) {}
}
