package surfn;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Standalone pixel-art launcher, same surf/water look as the game.
 *
 * It draws on the same 640x360 letterboxed stage and Painter API as the game,
 * keeps its preferences next to the save file and starts the game in a child
 * JVM so closing the game brings the launcher back.
 */
public final class Launcher {
  private static final String[] WINDOW_IDS = {"1280x720", "1600x900", "1920x1080", "fullscreen", "960x540"};
  private static final String[] WINDOW_LABELS = {"1280 x 720", "1600 x 900", "1920 x 1080", "TELA CHEIA", "960 x 540"};

  private final Screen screen;
  private final Input input;
  private final Sea sea = new Sea();
  private double time;
  private int selected;
  private int windowAt = 1;
  private double music = 0.5, sfx = 0.6;
  private boolean launching;
  private String status = "";
  private double statusT;
  private Map<String, Object> theme;

  private final List<double[]> rows = new ArrayList<>();

  public Launcher() { this(false); }

  public Launcher(boolean headless) {
    Data.init();
    screen = new Screen("SURFN 2000");
    screen.frame.setSize(1120, 630);
    screen.frame.setLocationRelativeTo(null);
    input = new Input(screen);
    loadPrefs();
    theme = Json.obj(Data.themes, "pool");
    sea.reset("sun");
    sea.setDensity(0.7);
    if (!headless) screen.attach(input);
  }

  private Path prefsFile() {
    return Paths.get(System.getProperty("user.home", "."), ".surfn-2000", "launcher.json");
  }

  private void loadPrefs() {
    try {
      Path p = prefsFile();
      if (!Files.exists(p)) return;
      Map<String, Object> m = Json.obj(Json.parse(Files.readString(p, StandardCharsets.UTF_8)));
      String win = Json.str(m, "window", "1600x900");
      for (int i = 0; i < WINDOW_IDS.length; i++) if (WINDOW_IDS[i].equals(win)) windowAt = i;
      music = Json.num(m, "music", 0.5);
      sfx = Json.num(m, "sfx", 0.6);
    } catch (Exception ignored) { }
  }

  private void savePrefs() {
    try {
      Path p = prefsFile();
      Files.createDirectories(p.getParent());
      Files.writeString(p, Json.write(Json.map(
          "window", WINDOW_IDS[windowAt], "music", music, "sfx", sfx)), StandardCharsets.UTF_8);
    } catch (Exception ignored) { }
  }

  public static void main(String[] args) throws Exception {
    if (args.length >= 2 && "--shot".equals(args[0])) { shot(args[1]); return; }
    if (args.length >= 1 && ("--audiotest".equals(args[0]) || "--bench".equals(args[0])
        || "--selftest".equals(args[0]))) {
      Main.main(args);
      return;
    }
    try {
      UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
    } catch (Exception ignored) { }
    Launcher launcher = new Launcher();
    launcher.run();
  }

  /** Offscreen launcher render: java -jar surfn.jar --shot launcher.png */
  private static void shot(String path) throws Exception {
    Launcher l = new Launcher(true);
    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
        1280, 720, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    Painter p = new Painter();
    p.bind(g);
    p.fontFamily = Screen.pickFont();
    p.reset(2, 2);
    l.time = 1.4;
    l.selected = 0;
    l.draw(p);
    javax.imageio.ImageIO.write(img, "png", new File(path));
    g.dispose();
    System.out.println("wrote " + path);
    System.exit(0);
  }

  private void run() {
    double[] last = {System.nanoTime()};
    javax.swing.Timer timer = new javax.swing.Timer(16, e -> {
      long now = System.nanoTime();
      double dt = Math.min(0.05, (now - last[0]) / 1e9);
      last[0] = now;
      time += dt;
      statusT = Math.max(0, statusT - dt);
      sea.update(dt, "sun");
      if (!launching) handleInput();
      Painter p = screen.begin();
      p.fontFamily = Screen.pickFont();
      draw(p);
      screen.present();
      input.endFrame();
    });
    timer.setCoalesce(true);
    timer.start();
    SwingUtilities.invokeLater(() -> {
      screen.requestFocusInWindow();
      input.onFirstInput(() -> { });
    });
  }

  /* ------------------------------------------------------------------ input */
  private void handleInput() {
    rows.clear();
    double x = 356, y = 72, w = 252, h = 32;
    for (int i = 0; i < 5; i++) rows.add(new double[]{x, y + i * 37, w, h});

    if (input.hit("ArrowUp", "KeyW")) selected = Math.floorMod(selected - 1, 5);
    if (input.hit("ArrowDown", "KeyS")) selected = Math.floorMod(selected + 1, 5);

    for (int i = 0; i < rows.size(); i++) {
      double[] r = rows.get(i);
      boolean over = input.mx >= r[0] && input.mx <= r[0] + r[2] && input.my >= r[1] && input.my <= r[1] + r[3];
      if (over && input.clicked) { selected = i; activate(); return; }
      if (over) selected = i;
    }

    if (input.hit("ArrowLeft", "KeyA") && (selected == 1 || selected >= 2)) adjust(-1);
    if (input.hit("ArrowRight", "KeyD") && (selected == 1 || selected >= 2)) adjust(1);
    if (input.hit("Enter", "Space", "NumpadEnter")) activate();
    if (input.hit("Escape")) System.exit(0);
  }

  private void adjust(int dir) {
    if (selected == 1) {
      windowAt = Math.floorMod(windowAt + dir, WINDOW_IDS.length);
      savePrefs();
      return;
    }
    if (selected == 2) { music = Fx.clamp(Math.round((music + dir * 0.1) * 10) / 10.0, 0, 1); savePrefs(); }
    if (selected == 3) { sfx = Fx.clamp(Math.round((sfx + dir * 0.1) * 10) / 10.0, 0, 1); savePrefs(); }
    if (selected == 4) System.exit(0);
  }

  private void activate() {
    switch (selected) {
      case 0 -> launchGame();
      case 1 -> adjust(1);
      case 2 -> adjust(1);
      case 3 -> adjust(1);
      default -> System.exit(0);
    }
  }

  /* ----------------------------------------------------------------- launch */
  private void launchGame() {
    List<String> cmd = new ArrayList<>();
    cmd.add(Paths.get(System.getProperty("java.home"), "bin", "java").toString());
    cmd.add("-cp");
    cmd.add(childClasspath());
    cmd.add("surfn.Main");
    if ("fullscreen".equals(WINDOW_IDS[windowAt])) cmd.add("--fullscreen");
    else { cmd.add("--window"); cmd.add(WINDOW_IDS[windowAt]); }
    cmd.add("--music");
    cmd.add(String.format(Locale.ROOT, "%.2f", music));
    cmd.add("--sfx");
    cmd.add(String.format(Locale.ROOT, "%.2f", sfx));
    try {
      Process process = new ProcessBuilder(cmd).inheritIO().start();
      launching = true;
      screen.frame.setVisible(false);
      new Thread(() -> {
        try { process.waitFor(); } catch (InterruptedException ignored) { }
        SwingUtilities.invokeLater(() -> {
          launching = false;
          screen.frame.setVisible(true);
          screen.frame.toFront();
          screen.frame.requestFocus();
          screen.requestFocusInWindow();
          status = "de volta ao lançador";
          statusT = 3;
        });
      }, "surfn-launcher-wait").start();
    } catch (Exception e) {
      status = "não consegui abrir o jogo: " + e.getMessage();
      statusT = 6;
    }
  }

  private static String childClasspath() {
    String cp = System.getProperty("java.class.path", "surfn.jar");
    String sep = File.pathSeparator;
    try {
      Path self = Paths.get(Launcher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
      Path dir = Files.isDirectory(self) ? self : self.getParent();
      Path lib = dir == null ? null : dir.resolve("lib");
      if (lib != null && Files.isDirectory(lib)) {
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(lib, "*.jar")) {
          StringBuilder sb = new StringBuilder(cp);
          for (Path j : ds) sb.append(sep).append(j.toAbsolutePath());
          return sb.toString();
        }
      }
    } catch (Exception ignored) { }
    return cp;
  }

  /* ------------------------------------------------------------------- draw */
  private void draw(Painter p) {
    sea.drawCinematic(p, theme, time);
    drawSun(p);
    drawIsland(p);
    drawWaves(p);
    drawTitle(p);
    drawMenu(p);
    drawFooter(p);
  }

  private void drawSun(Painter p) {
    double x = 520, y = 74;
    for (int i = 6; i >= 1; i--) {
      p.setFill("rgba(255,236,160," + String.format(Locale.ROOT, "%.2f", 0.035 * i) + ")");
      p.beginPath();
      p.circle(x, y, 22 + i * 7);
      p.fill();
    }
    p.setFill("#fff3c4");
    p.beginPath();
    p.circle(x, y, 18);
    p.fill();
    p.setFill("rgba(255,255,255,0.55)");
    p.beginPath();
    p.circle(x - 5, y - 5, 7);
    p.fill();
  }

  private void drawWaves(Painter p) {
    sea.waveBand(p, 196, 9, 150, time * 0.5, "rgba(255,255,255,0.13)", 0.7);
    sea.waveBand(p, 222, 12, 210, time * 0.75, "rgba(255,255,255,0.10)", 0.6);
    // foam dashes
    p.setFill("rgba(235,255,252,0.5)");
    for (int i = 0; i < 16; i++) {
      double x = (i * 43 + time * 14) % (Screen.VW + 30) - 15;
      double y = 244 + Math.sin(time * 1.2 + i) * 6;
      p.fillRect(x, y, 3 + (i % 3), 1);
    }
  }

  private void drawIsland(Painter p) {
    double bx = 132, by = 316;
    // wet sand shelf
    for (int k = 0; k < 5; k++) {
      double w = 150 - k * 20;
      p.setFill(k < 2 ? "#c99a5e" : k == 2 ? "#e2b878" : k == 3 ? "#f6d493" : "#ffe3a8");
      p.fillRect(bx - w / 2, by - k * 7, w, 8);
    }
    // dunes
    p.setFill("#f2c97a");
    p.beginPath();
    p.moveTo(bx - 70, by - 26);
    p.quadTo(bx - 34, by - 52, bx - 6, by - 26);
    p.closePath();
    p.fill();
    p.setFill("#ffe3a8");
    p.beginPath();
    p.moveTo(bx - 12, by - 26);
    p.quadTo(bx + 20, by - 44, bx + 46, by - 26);
    p.closePath();
    p.fill();

    // palm
    double px = bx - 70, py = by - 26;
    p.setFill("#8a5a34");
    for (int i = 0; i < 46; i++) {
      double sway = Math.sin(time * 0.7 + i * 0.05) * 3 * (i / 46.0);
      p.fillRect(px + sway, py - i, 5 - i / 16, 1);
    }
    double tx = px + 2, ty = py - 46;
    for (int i = 0; i < 6; i++) {
      double a = -1.9 + i * 0.5 + Math.sin(time * 0.9 + i) * 0.06;
      p.setFill(i % 2 == 0 ? "#2f9f5f" : "#59c96a");
      for (int k = 0; k < 18; k++) {
        double fx = tx + Math.cos(a) * k * 1.6;
        double fy = ty + Math.sin(a) * k * 1.2 + Math.sin(k * 0.4 + time) * 1.4;
        p.fillRect(fx - 1, fy - 1, 3 + (k < 8 ? 2 : 0), 2);
      }
    }
    p.setFill("#c98a4a");
    p.beginPath();
    p.circle(tx + 2, ty + 3, 3);
    p.fill();

    // sandcastle with cone roofs
    double cx = bx + 34, cy = by - 26;
    p.setFill("#c9954d");
    p.fillRect(cx - 22, cy - 12, 44, 14);
    p.setFill("#e6b777");
    p.fillRect(cx - 22, cy - 14, 44, 3);
    for (int i = 0; i < 3; i++) {
      double mx = cx - 20 + i * 16;
      p.setFill("#e6b777");
      p.fillRect(mx, cy - 21, 10, 8);
      p.setFill("#b9813f");
      p.fillRect(mx + 8, cy - 20, 2, 7);
    }
    // towers + roofs
    for (int s = -1; s <= 1; s += 2) {
      double tx2 = cx + s * 20;
      p.setFill("#e6b777");
      p.fillRect(tx2 - 6, cy - 30, 12, 24);
      p.setFill("#ffd79a");
      p.fillRect(tx2 - 6, cy - 30, 4, 24);
      p.setFill("#ff6a5a");
      p.beginPath();
      p.moveTo(tx2 - 8, cy - 30);
      p.lineTo(tx2, cy - 42);
      p.lineTo(tx2 + 8, cy - 30);
      p.closePath();
      p.fill();
    }
    // gate + flag
    p.setFill("#6b4526");
    p.fillRect(cx - 5, cy - 9, 10, 11);
    p.setFill("#ffe066");
    p.fillRect(cx - 2, cy - 7, 4, 4);
    p.setFill("#f4efe0");
    p.fillRect(cx, cy - 44, 1, 12);
    p.setFill("#ff5a6e");
    p.fillRect(cx + 1, cy - 44, 7, 4);
  }

  private void drawTitle(Painter p) {
    p.save();
    p.translate(170, 118);
    p.rotate(-0.035);
    p.setFont(50, true);
    p.setAlign("center");
    p.setFill("#1b1728");
    p.text("SURFN", 3, 4, 50, true);
    p.gradient(-140, -40, 140, 40, "0", "#ffe066", "0.5", "#ff9f6b", "1", "#ff5a5f");
    p.text("SURFN", 0, 0, 50, true);
    p.restore();

    p.save();
    p.translate(246, 168);
    p.rotate(0.05);
    p.setFont(18, true);
    p.setAlign("center");
    p.setFill("#0b1026");
    p.text("2000", 2, 3, 18, true);
    p.setFill(UI.BLUE);
    p.text("2000", 0, 0, 18, true);
    p.restore();

    Fx.text(p, "surfe, zoeira e internet discada", 168, 190, 8, UI.CREAM, "center", "#0b1026", false);
    Fx.text(p, "LAUNCHER · JAVA PORT", 168, 202, 6, UI.BLUE, "center");
  }

  private void drawMenu(Painter p) {
    double x = 356, y = 72, w = 252, h = 32;
    Fx.text(p, "MENU", x + 2, y - 36, 7, UI.BLUE);
    // panel
    p.setFill("rgba(8,16,36,0.78)");
    Fx.roundRect(p, x - 10, y - 22, w + 20, 5 * 37 + 22, 4);
    p.fill();
    p.setStroke("rgba(143,211,232,0.55)");
    p.setLineWidth(1);
    p.strokePath();

    String[] labels = {"JOGAR", "JANELA", "MÚSICA", "SFX", "SAIR"};
    String[] values = {null, WINDOW_LABELS[windowAt],
        Math.round(music * 100) + "%", Math.round(sfx * 100) + "%", null};
    for (int i = 0; i < labels.length; i++) {
      double ry = y + i * 37;
      boolean hot = i == selected;
      p.setFill(hot ? "rgba(255,224,102,0.92)" : "rgba(17,25,48,0.86)");
      Fx.roundRect(p, x, ry, w, h, 3);
      p.fill();
      p.setStroke(hot ? "#fffbe8" : "rgba(143,211,232,0.35)");
      p.setLineWidth(1);
      p.strokePath();
      Fx.text(p, (hot ? "> " : "") + labels[i], x + 10, ry + 10, 10,
          hot ? UI.INK : UI.CREAM, "left", hot ? null : "#0b1026", true);
      if (values[i] != null) {
        Fx.text(p, "< " + values[i] + " >", x + w - 10, ry + 12, 7,
            hot ? "#3b3317" : UI.BLUE, "right");
      }
    }
    if (statusT > 0) Fx.text(p, status, x + w / 2, y + 5 * 37 + 6, 6, UI.GOLD, "center");
  }

  private void drawFooter(Painter p) {
    Fx.text(p, "ENTER joga · ↑↓ escolhe · ←→ ajusta · ESC sai", 320, Screen.VH - 22, 6,
        "rgba(255,255,255,0.72)", "center");
    Fx.text(p, "F11 alterna tela cheia dentro do jogo", 320, Screen.VH - 12, 6,
        "rgba(143,211,232,0.75)", "center");
  }
}
