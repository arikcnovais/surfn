package surfn;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** SURFN 2000 — Java port. Swing window, 640x360 stage, same assets as the web build. */
public final class Main {
  public static void main(String[] args) throws Exception {
    System.setProperty("sun.java2d.opengl", "false");
    String shotScreen = null, shotPath = null;
    for (int i = 0; i < args.length; i++) {
      if ("--shot".equals(args[i]) && i + 2 < args.length) {
        shotScreen = args[i + 1];
        shotPath = args[i + 2];
        i += 2;
      } else if ("--home".equals(args[i]) && i + 1 < args.length) {
        System.setProperty("surfn.home", args[i + 1]);
        i++;
      } else if ("--locale".equals(args[i]) && i + 1 < args.length) {
        System.setProperty("surfn.locale", args[i + 1]);
        i++;
      }
    }
    if (System.getProperty("surfn.locale") != null) {
      I18n.locale = System.getProperty("surfn.locale");
    }

    if (shotScreen != null) {
      renderShot(shotScreen, shotPath);
      return;
    }
    for (String a : args) {
      if ("--selftest".equals(a)) { selfTest(); return; }
      if ("--bench".equals(a)) { bench(); return; }
      if ("--audiotest".equals(a)) {
        Data.init();
        Audio audio = new Audio();
        audio.init(Data.audio);
        System.out.print(audio.audit());
        audio.ensure();
        try {
          for (int i = 0; i < 120 && audio.sampleCount() < 20; i++) Thread.sleep(50);
          System.out.println("device=" + audio.enabled() + " samples=" + audio.sampleCount());
          audio.setSfxVolume(1.0);
          double max = 0;
          for (int i = 0; i < 40; i++) {
            audio.sfx("select");
            Thread.sleep(20);
            max = Math.max(max, audio.meter);
          }
          System.out.println("mix peak while playing select=" + max);
        } catch (InterruptedException ignored) { }
        return;
      }
    }

    Screen screen = new Screen("SURFN 2000");
    Game game = new Game(screen);
    game.boot();
    screen.attach(game.input);
    game.applyWindowMode();
    for (String a : args) {
      if ("--fullscreen".equals(a)) { game.windowMode = 3; game.applyWindowMode(); }
    }
    for (int i = 0; i + 1 < args.length; i++) {
      if ("--window".equals(args[i])) {
        String[] wh = args[i + 1].toLowerCase().split("x");
        try {
          if (wh.length == 2) {
            int w = Integer.parseInt(wh[0]), h = Integer.parseInt(wh[1]);
            game.windowMode = w >= 1920 ? 2 : w >= 1600 ? 1 : 0;
            screen.setFullscreen(false);
            screen.setWindowSize(w, h);
          }
        } catch (NumberFormatException ignored) { }
      } else if ("--music".equals(args[i])) {
        try { game.musicVol = Math.max(0, Math.min(1, Double.parseDouble(args[i + 1])));
              game.audio.setMusicVolume(game.musicVol); } catch (NumberFormatException ignored) { }
      } else if ("--sfx".equals(args[i])) {
        try { game.sfxVol = Math.max(0, Math.min(1, Double.parseDouble(args[i + 1])));
              game.audio.setSfxVolume(game.sfxVol); } catch (NumberFormatException ignored) { }
      }
    }
    final double[] last = {System.nanoTime()};
    Timer timer = new Timer(16, e -> {
      long now = System.nanoTime();
      double dt = Math.min(0.05, (now - last[0]) / 1e9);
      last[0] = now;
      try {
        if (game.input.hit("F11")) screen.toggleFullscreen();
        game.tick(dt);
        Painter p = screen.begin();
        game.drawFrame(p);
        screen.present();
      } catch (Throwable t) {
        t.printStackTrace();
      }
    });
    timer.setCoalesce(true);
    timer.start();
  }

  /** Headless logic check: physics, gates, periods, results and save writes. */
  private static void selfTest() {
    System.setProperty("surfn.save", System.getProperty("java.io.tmpdir") + "/surfn-selftest.json");
    Game game = new Game(null);
    game.boot();
    game.ui.closeDialogSilently();
    game.startChapter(0);
    game.ui.closeDialogSilently();
    game.run.phase = "race";
    game.run.countdown = 0;
    Rider p = game.run.player;
    double startX = p.x, startY = p.y;
    int gates0 = p.gates;
    game.input.keys.add("KeyD");
    for (int i = 0; i < 900; i++) {
      game.tick(1 / 60.0);
      if (i == 450) { game.input.keys.remove("KeyD"); game.input.keys.add("KeyW"); }
    }
    System.out.println("selftest: screen=" + game.screenName
        + " x=" + String.format("%.2f", p.x) + " y=" + String.format("%.2f", p.y)
        + " speed=" + String.format("%.2f", p.speed())
        + " score=" + (int) p.score + " gates=" + p.gates + " combo=" + p.bestCombo
        + " time=" + String.format("%.1f", game.run.time)
        + " moved=" + (Math.hypot(p.x - startX, p.y - startY) > 0.5));
    // force the clock out on each remaining period
    for (int k = 0; k < 4 && game.run != null; k++) {
      game.run.time = 0.001;
      for (int i = 0; i < 5; i++) game.tick(1 / 60.0);
      if (game.run != null) { game.run.phase = "race"; game.run.countdown = 0; }
    }
    System.out.println("selftest: screen=" + game.screenName
        + (game.result != null ? " win=" + game.result.win + " stars=" + game.result.stars
            + " score=" + game.result.score + " mare=" + game.result.mareTotal
            + " reward=" + game.result.reward : ""));
    game.continueAfterResult();
    System.out.println("selftest: chapters=" + game.save.i("chapters") + " xp=" + game.save.i("xp")
        + " mare=" + game.tide() + " screen=" + game.screenName
        + " save=" + Save.file());
    System.exit(0);
  }

  /** Frame-time benchmark at 1280x720: baked tile layer vs. per-tile drawing. */
  private static void bench() throws Exception {
    System.setProperty("surfn.save", System.getProperty("java.io.tmpdir") + "/surfn-bench.json");
    Game game = new Game(null);
    game.boot();
    game.ui.closeDialogSilently();
    game.startChapter(0);
    game.ui.closeDialogSilently();
    game.run.phase = "race";
    game.run.countdown = 0;
    game.input.keys.add("KeyD");
    int scale = 2;
    BufferedImage img = new BufferedImage(Screen.VW * scale, Screen.VH * scale,
        BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    Painter p = new Painter();
    p.bind(g);
    p.fontFamily = Screen.pickFont();
    for (boolean baked : new boolean[]{false}) {
      for (int i = 0; i < 60; i++) runBenchFrame(game, g, p);
      double tick = 0, draw = 0;
      double[] ms = new double[240];
      for (int i = 0; i < ms.length; i++) {
        long t0 = System.nanoTime();
        game.tick(1 / 60.0);
        long t1 = System.nanoTime();
        clearAndDraw(game, g, p);
        long t2 = System.nanoTime();
        tick += (t1 - t0) / 1e6;
        draw += (t2 - t1) / 1e6;
        ms[i] = (t2 - t0) / 1e6;
      }
      double sum = 0;
      for (double v : ms) sum += v;
      java.util.Arrays.sort(ms);
      System.out.printf("bench %s: total %.2f ms (tick %.2f + draw %.2f)  p95 %.2f  (%.0f fps)%n",
          baked ? "baked" : "per-tile", sum / ms.length, tick / ms.length, draw / ms.length,
          ms[(int) (ms.length * 0.95)], 1000.0 / (sum / ms.length));
    }
    g.dispose();
    System.exit(0);
  }

  private static void runBenchFrame(Game game, Graphics2D g, Painter p) {
    game.tick(1 / 60.0);
    clearAndDraw(game, g, p);
  }

  private static void clearAndDraw(Game game, Graphics2D g, Painter p) {
    g.setComposite(java.awt.AlphaComposite.Src);
    g.setColor(new java.awt.Color(0, 0, 0, 0));
    g.fillRect(0, 0, Screen.VW * 2, Screen.VH * 2);
    g.setComposite(java.awt.AlphaComposite.SrcOver);
    p.reset(2, 2);
    game.drawFrame(p);
  }

  /** Offscreen render for visual checks: java -jar surfn.jar --shot main out.png */
  private static void renderShot(String screenName, String path) throws Exception {
    Game game = new Game(null);
    game.boot();
    if (!"water".equals(screenName)) game.setScreen(screenName, true);
    int scale = 2;
    BufferedImage img = new BufferedImage(Screen.VW * scale, Screen.VH * scale, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    Painter p = new Painter();
    p.bind(g);
    p.fontFamily = Screen.pickFont();
    p.reset(scale, scale);
    if ("play".equals(screenName)) {
      game.startChapter(0);
      if (game.ui.active()) game.ui.revealAll();
    }
    if ("water".equals(screenName)) {
      game.startExplore("fy_pool_day");
      if (game.ui.active()) game.ui.revealAll();
      if (game.run != null) {
        game.run.player.x = 30.5;
        game.run.player.y = 22.5;
        game.camera.snapTo(Iso.x(30.5, 22.5), Iso.y(30.5, 22.5) - 18);
      }
    }
    if ("paused".equals(screenName)) {
      game.startChapter(0);
      if (game.ui.active()) game.ui.revealAll();
      game.setScreen("paused", true);
    }
    if (screenName.startsWith("mg:")) {
      game.openMinigame(screenName.substring(3), null);
      for (int i = 0; i < 30; i++) game.minigames.update(1 / 60.0);
    }
    if ("results".equals(screenName) && game.run == null) {
      game.startChapter(0);
      game.run.player.score = 2400;
      game.run.periodWins.add(true);
      game.finishRun(true);
    }
    game.drawFrame(p);
    ImageIO.write(img, "png", new File(path));
    g.dispose();
    System.out.println("wrote " + path + " (" + img.getWidth() + "x" + img.getHeight() + ")");
    System.exit(0);
  }
}
