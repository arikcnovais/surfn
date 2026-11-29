package surfn;

import java.util.*;

/** Layered, animated ocean: swells, rain, lightning, snow, gulls and menu waves. */
public final class Sea {
  private static final Map<String, double[]> WEATHER = new HashMap<>();
  static {
    //           waves rain snow gloom bolts
    WEATHER.put("sun", new double[]{1, 0, 0, 0, 0});
    WEATHER.put("dusk", new double[]{1.15, 0, 0, 0.15, 0});
    WEATHER.put("snow", new double[]{0.85, 0, 1, 0.25, 0});
    WEATHER.put("night", new double[]{0.9, 0, 0, 0.55, 0});
    WEATHER.put("storm", new double[]{2.3, 1, 0, 0.5, 1});
    WEATHER.put("rain", new double[]{1.35, 1, 0, 0.2, 0});
    WEATHER.put("glitch", new double[]{1.5, 0.3, 0, 0.65, 0.5});
  }

  private static final class Drop { double x, y, s, l, r, ph; }
  private static final class Spray { double x, y, vx, vy, tt, life; String col; }

  public double t;
  public String weather = "sun";
  private double[] cfg = WEATHER.get("sun");
  private final List<Drop> rain = new ArrayList<>(), snow = new ArrayList<>(), gulls = new ArrayList<>(), shimmer = new ArrayList<>();
  private final List<Spray> spray = new ArrayList<>();
  public double flash;
  private double boltT = 6;
  public double[] rogue;
  public double density = 1;

  public Sea() { rebuild(); }

  public void setDensity(double d) {
    d = Math.max(0, Math.min(1, d));
    if (d == density) return;
    density = d;
    rebuild();
  }

  private void rebuild() {
    rain.clear(); snow.clear(); gulls.clear(); shimmer.clear();
    int n = (int) Math.max(2, Math.round(46 * density));
    for (int i = 0; i < n; i++) {
      Drop d = new Drop();
      d.x = Fx.rand(0, Screen.VW); d.y = Fx.rand(0, Screen.VH);
      d.s = Fx.rand(180, 340); d.l = Fx.rand(4, 12);
      rain.add(d);
    }
    n = (int) Math.max(2, Math.round(60 * density));
    for (int i = 0; i < n; i++) {
      Drop d = new Drop();
      d.x = Fx.rand(0, Screen.VW); d.y = Fx.rand(0, Screen.VH);
      d.s = Fx.rand(10, 30); d.r = Fx.rand(0.6, 1.8);
      snow.add(d);
    }
    n = (int) Math.max(2, Math.round(5 * density));
    for (int i = 0; i < n; i++) {
      Drop d = new Drop();
      d.x = Fx.rand(-40, Screen.VW + 40); d.y = Fx.rand(30, 130);
      d.s = Fx.rand(6, 12); d.ph = Fx.rand(0, 6); d.r = Fx.rand(4, 12);
      gulls.add(d);
    }
    n = (int) Math.max(2, Math.round(18 * density));
    for (int i = 0; i < n; i++) {
      Drop d = new Drop();
      d.x = Fx.rand(0, Screen.VW); d.y = Fx.rand(120, Screen.VH);
      d.ph = Fx.rand(0, 6); d.s = Fx.rand(1, 2);
      shimmer.add(d);
    }
  }

  public void reset(String w) {
    setWeather(w == null ? "sun" : w);
    t = 0; flash = 0; rogue = null; spray.clear();
  }

  public void setWeather(String w) {
    weather = WEATHER.containsKey(w) ? w : "sun";
    cfg = WEATHER.get(weather);
  }

  public void triggerRogue() { rogue = new double[]{0, 2.6}; }

  public double wavePower() { return cfg[0]; }

  /** gentle iso-space current, different at every point of the pool */
  public double[] forceAt(double gx, double gy) {
    double a = Math.sin(gx * 0.55 + gy * 0.31 + t * 1.15);
    double b = Math.cos(gy * 0.47 - gx * 0.24 + t * 0.83);
    double k = 1.6 * cfg[0];
    return new double[]{(a * 1.5 + b * 0.7) * k * 0.45, (b * 1.5 - a * 0.7) * k * 0.45};
  }

  public void update(double dt, String weather) {
    t += dt;
    if (weather != null) setWeather(weather);
    for (Drop d : rain) {
      d.y += d.s * dt; d.x -= d.s * 0.22 * dt;
      if (d.y > Screen.VH + 12) { d.y = -12; d.x = Fx.rand(0, Screen.VW + 120); }
      if (d.x < -12) d.x = Screen.VW + 12;
    }
    for (Drop d : snow) {
      d.y += d.s * dt;
      d.x += Math.sin(t * 1.4 + d.r * 3) * 9 * dt;
      if (d.y > Screen.VH + 6) { d.y = -6; d.x = Fx.rand(0, Screen.VW); }
    }
    for (Drop g : gulls) {
      g.x += g.r * dt;
      g.y += Math.sin(t * 0.7 + g.ph) * 5 * dt;
      if (g.x > Screen.VW + 50) g.x = -50;
    }
    if (flash > 0) flash = Math.max(0, flash - dt * 4);
    if (cfg[4] > 0) {
      boltT -= dt;
      if (boltT <= 0) { boltT = Fx.rand(3.5, 9); flash = Fx.rand(0.35, 0.9); }
    }
    if (rogue != null) {
      rogue[0] += dt;
      if (rogue[0] > rogue[1]) rogue = null;
    }
    for (int i = spray.size() - 1; i >= 0; i--) {
      Spray s = spray.get(i);
      s.tt += dt; s.x += s.vx * dt; s.y += s.vy * dt; s.vy += 120 * dt;
      if (s.tt > s.life) spray.remove(i);
    }
  }

  public void splash(double x, double y, int n) {
    for (int i = 0; i < n; i++) {
      Spray s = new Spray();
      s.x = x; s.y = y;
      s.vx = Fx.rand(-40, 40); s.vy = Fx.rand(-90, -20);
      s.tt = 0; s.life = Fx.rand(0.3, 0.7);
      s.col = Math.random() < 0.5 ? "#c9eef7" : "#8fd3e8";
      spray.add(s);
    }
  }

  /* ------------------------------------------------------------- background */
  // A full-screen gradient costs several ms to rasterise every frame; the sky
  // never changes, so each theme is painted once into a thin strip and stretched.
  private static final Map<String, java.awt.image.BufferedImage> SKY = new HashMap<>();

  private static java.awt.image.BufferedImage sky(String key, String... stops) {
    java.awt.image.BufferedImage im = SKY.get(key);
    if (im != null) return im;
    im = Painter.newImage(8, Screen.VH);
    java.awt.Graphics2D g = im.createGraphics();
    Painter gp = new Painter();
    gp.bind(g);
    gp.reset(1, 1);
    gp.gradient(0, 0, 0, Screen.VH, stops);
    gp.fillRect(0, 0, 8, Screen.VH);
    g.dispose();
    SKY.put(key, im);
    return im;
  }

  public void drawBackdrop(Painter p, Map<String, Object> theme, boolean foreground) {
    if (Game.SKIP_SEA) return;
    List<Object> sky = Json.list(theme, "sky");
    String a = sky.size() > 0 ? String.valueOf(sky.get(0)) : "#2b6f9e";
    String b = sky.size() > 1 ? String.valueOf(sky.get(1)) : "#8fd3e8";
    String deep = Json.str(theme, "deep", "#1d5f88");
    java.awt.image.BufferedImage img = sky("b|" + a + "|" + b + "|" + deep, "0", a, "0.55", b, "1", deep);
    p.setSmoothing(true);
    p.image(img, 0, 0, Screen.VW, Screen.VH);
    p.setSmoothing(false);

    boolean night = weather.equals("night") || weather.equals("glitch");
    p.setAlpha(0.55);
    p.setFill(night ? "#e8ecff" : "#fff3c4");
    p.beginPath();
    p.circle(Screen.VW - 104, 62, night ? 18 : 26);
    p.fill();
    p.setAlpha(1);

    waveBand(p, 150, 10, 170, t * 0.22, "rgba(255,255,255,0.10)", 0.6);
    waveBand(p, 182, 16, 230, t * 0.34, "rgba(255,255,255,0.09)", 0.5);
    if (cfg[3] > 0) {
      p.setFill("rgba(12,20,40," + (cfg[3] * 0.5) + ")");
      p.fillRect(0, 0, Screen.VW, Screen.VH);
    }
    if (!foreground) return;
    waveBand(p, Screen.VH - 40, 22, 260, t * 0.7, "rgba(28,96,140,0.25)", 0.5);
  }

  public void waveBand(Painter p, double y, double amp, double wavelength, double phase, String color, double alpha) {
    p.save();
    p.setAlpha(alpha);
    p.beginPath();
    p.moveTo(-10, Screen.VH + 10);
    for (double x = -10; x <= Screen.VW + 10; x += 10) {
      double yy = y + Math.sin(x / wavelength + phase) * amp
          + Math.sin(x / (wavelength * 0.37) + phase * 1.7) * amp * 0.35;
      p.lineTo(x, yy);
    }
    p.lineTo(Screen.VW + 10, Screen.VH + 10);
    p.closePath();
    p.setFill(color);
    p.fill();
    p.restore();
  }

  /* -------------------------------------------------------- title/menu art */
  public void drawCinematic(Painter p, Map<String, Object> theme, double tt) {
    if (Game.SKIP_SEA) return;
    List<Object> sky = Json.list(theme, "sky");
    String a = sky.size() > 0 ? String.valueOf(sky.get(0)) : "#2b6f9e";
    String b = sky.size() > 1 ? String.valueOf(sky.get(1)) : "#8fd3e8";
    String deep = Json.str(theme, "deep", "#1d5f88");
    java.awt.image.BufferedImage img = sky("c|" + a + "|" + b + "|" + deep,
        "0", a, "0.46", b, "0.62", "#4fa6c8", "1", deep);
    p.setSmoothing(true);
    p.image(img, 0, 0, Screen.VW, Screen.VH);
    p.setSmoothing(false);

    p.setAlpha(0.7);
    p.setFill(weather.equals("night") ? "#e8ecff" : "#fff3c4");
    p.beginPath(); p.circle(468, 74, 34); p.fill();
    p.setAlpha(0.15);
    p.beginPath(); p.circle(468, 74, 52); p.fill();
    p.setAlpha(1);

    crest(p, 132, 12, 210, tt * 0.25, "#5fbedd", "rgba(255,255,255,0.25)");
    crest(p, 176, 18, 260, tt * 0.38, "#3f9fc8", "rgba(255,255,255,0.38)");
    crest(p, 222, 24, 320, tt * 0.55, "#2f83b0", "rgba(255,255,255,0.42)");

    p.save();
    double base = 332 + Math.sin(tt * 0.8) * 5;
    p.beginPath();
    p.moveTo(-20, Screen.VH + 20);
    p.lineTo(-20, base);
    for (double x = -20; x <= Screen.VW + 20; x += 12) {
      double k = Fx.clamp((x - 250) / 260, -1, 1);
      double yy = base - 40 - Math.cos(k * 1.35) * 46 - Math.sin(x / 90 + tt * 0.9) * 7;
      p.lineTo(x, yy);
    }
    p.lineTo(Screen.VW + 20, Screen.VH + 20);
    p.closePath();
    p.gradient(0, 230, 0, 360, "0", "#2a7ea8", "1", "#134b74");
    p.fill();
    p.setStroke("rgba(233,250,255,0.75)");
    p.setLineWidth(3);
    p.strokePath();
    p.restore();

    for (int i = 0; i < 40; i++) {
      double px = ((i * 97 + tt * 24) % (Screen.VW + 50)) - 25;
      double py = 300 + Math.sin(i * 1.7 + tt) * 22;
      p.setAlpha(0.25 + (i % 3) * 0.2);
      p.setFill("#eafaff");
      p.fillRect(Math.round(px), Math.round(py), (i % 3) + 1, (i % 2) + 1);
    }
    p.setAlpha(1);

    for (Drop gl : gulls) {
      if (gl.y > 150) continue;
      boolean flap = Math.sin(tt * 4 + gl.ph) > 0;
      p.setStroke("rgba(24,40,60,0.55)");
      p.setLineWidth(1);
      p.beginPath();
      p.moveTo(gl.x - 5, gl.y);
      p.lineTo(gl.x, gl.y + (flap ? -3 : 2));
      p.lineTo(gl.x + 5, gl.y);
      p.strokePath();
      p.beginPath();
      p.moveTo(gl.x + 1, gl.y);
      p.lineTo(gl.x, gl.y + (flap ? -3 : 2));
      p.strokePath();
    }
  }

  private void crest(Painter p, double y, double amp, double wavelength, double phase, String fill, String foam) {
    p.beginPath();
    p.moveTo(-10, Screen.VH);
    for (double x = -10; x <= Screen.VW + 10; x += 8) {
      double yy = y + Math.sin(x / wavelength + phase) * amp
          + Math.sin(x / (wavelength * 0.33) - phase) * amp * 0.3;
      p.lineTo(x, yy);
    }
    p.lineTo(Screen.VW + 10, Screen.VH);
    p.closePath();
    p.setFill(fill);
    p.fill();
    p.setStroke(foam);
    p.setLineWidth(2);
    p.strokePath();
  }

  /* ---------------------------------------------------------------- overlay */
  public void drawWeather(Painter p, Map<String, Object> theme) {
    if (Game.SKIP_SEA) return;
    if (cfg[1] > 0) {
      p.setAlpha(0.55);
      p.setStroke("#b6d9ef");
      p.setLineWidth(1);
      for (Drop d : rain) {
        p.beginPath();
        p.moveTo(d.x, d.y);
        p.lineTo(d.x - d.l * 0.4, d.y + d.l);
        p.strokePath();
      }
      p.setAlpha(1);
    }
    if (cfg[2] > 0) {
      p.setAlpha(0.8);
      for (Drop d : snow) {
        p.setFill(d.r > 1.3 ? "#ffffff" : "#dbeaf6");
        p.fillRect(Math.round(d.x), Math.round(d.y), (int) Math.ceil(d.r), (int) Math.ceil(d.r));
      }
      p.setAlpha(1);
    }
    if (flash > 0) {
      p.setFill("rgba(240,250,255," + (flash * 0.5) + ")");
      p.fillRect(0, 0, Screen.VW, Screen.VH);
    }
    for (Spray s : spray) {
      p.setAlpha(Fx.clamp(1 - s.tt / s.life, 0, 1));
      p.setFill(s.col);
      p.fillRect(Math.round(s.x), Math.round(s.y), 2, 2);
    }
    p.setAlpha(1);
  }

  public Double drawRogue(Painter p) {
    if (rogue == null) return null;
    double prog = Fx.clamp(rogue[0] / rogue[1], 0, 1);
    double y = Screen.VH + 80 - prog * (Screen.VH + 220);
    p.save();
    p.setAlpha(0.85);
    p.beginPath();
    p.moveTo(-20, Screen.VH);
    p.lineTo(-20, y + 30);
    for (double x = -20; x <= Screen.VW + 20; x += 12) {
      double yy = y + 30 - 70 - Math.sin(x / 55 + t * 3) * 16;
      p.lineTo(x, yy);
    }
    p.lineTo(Screen.VW + 20, Screen.VH);
    p.closePath();
    p.gradient(0, y - 80, 0, Screen.VH,
        "0", "rgba(150,220,236,0.95)", "0.35", "rgba(56,150,190,0.9)", "1", "rgba(16,70,110,0.75)");
    p.fill();
    p.setStroke("rgba(255,255,255,0.9)");
    p.setLineWidth(4);
    p.strokePath();
    p.restore();
    return prog;
  }

  public void drawShimmer(Painter p) {
    if (Game.SKIP_SEA) return;
    p.save();
    for (Drop d : shimmer) {
      p.setAlpha(0.18 + (Math.sin(t * 2 + d.ph) + 1) * 0.12);
      p.setFill("#eafaff");
      p.fillRect(Math.round(d.x + Math.sin(t + d.ph) * 6), Math.round(d.y), (int) d.s, 1);
    }
    p.setAlpha(1);
    p.restore();
  }

  public void drawSparkles(Painter p, double t, Map<String, Object> theme) {
    p.save();
    for (int i = 0; i < 24; i++) {
      double x = (i * 83 + t * (12 + (i % 4) * 6)) % Screen.VW;
      double y = 250 + Math.sin(i + t * 0.8) * 40;
      p.setAlpha(0.25 + (Math.sin(t * 3 + i) + 1) * 0.2);
      p.setFill(i % 5 == 0 ? Json.str(theme, "ui", "#ffe066") : "#eafaff");
      p.fillRect(Math.round(x), Math.round(y), 1 + (i % 2), 1);
    }
    p.setAlpha(1);
    p.restore();
  }
}
