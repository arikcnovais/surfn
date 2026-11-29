package surfn;

import java.util.*;

/** Text helpers, the camera, and the particle system. */
public final class Fx {
  private Fx() {}

  /** Comic Relief has no dingbats: keep the meaning with ASCII stand-ins. */
  private static final java.util.HashMap<String, String> SANI = new java.util.HashMap<>();

  public static String sani(String in) {
    if (in == null) return "";
    String hit = SANI.get(in);
    if (hit != null) return hit;
    String out = in.replace("★", "*").replace("☆", "·")
        .replace("♥", "<3").replace("▶", ">").replace("◀", "<")
        .replace("▮", "|").replace("▯", "|")
        .replace("←", "<-").replace("→", "->")
        .replace("↑", "^").replace("↓", "v");
    if (SANI.size() < 4096) SANI.put(in, out);
    return out;
  }

  public static void text(Painter p, String str, double x, double y, double size,
                          String color, String align, String shadow, boolean bold) {
    String s = sani(I18n.t(str));
    p.setAlign(align == null ? "left" : align);
    p.setBaseline("top");
    if (shadow != null) {
      p.setFill(shadow);
      p.text(s, Math.round(x) + 1, Math.round(y) + 1, size, bold);
    }
    p.setFill(color == null ? "#fbeec8" : color);
    p.text(s, Math.round(x), Math.round(y), size, bold);
    p.setAlign("left");
  }

  public static void text(Painter p, String str, double x, double y, double size, String color) {
    text(p, str, x, y, size, color, "left", null, false);
  }

  public static void text(Painter p, String str, double x, double y, double size,
                          String color, String align) {
    text(p, str, x, y, size, color, align, null, false);
  }

  public static List<String> wrap(Painter p, String text, double maxW, double size) {
    List<String> out = new ArrayList<>();
    String[] words = sani(I18n.t(text)).split(" ");
    StringBuilder line = new StringBuilder();
    for (String w : words) {
      String test = line.length() == 0 ? w : line + " " + w;
      if (p.measure(test, size, false) > maxW && line.length() > 0) {
        out.add(line.toString());
        line = new StringBuilder(w);
      } else line = new StringBuilder(test);
    }
    out.add(line.toString());
    return out;
  }

  public static String fit(Painter p, String text, double maxW, double size) {
    String s = sani(I18n.t(text));
    if (p.measure(s, size, false) <= maxW) return s;
    while (s.length() > 3 && p.measure(s + "…", size, false) > maxW) s = s.substring(0, s.length() - 1);
    return s + "…";
  }

  /** dithered paper-cutout shadow, same trick as the web build */
  public static void shadow(Painter p, double x, double y, double rx, double ry, double alpha) {
    p.save();
    p.setAlpha(alpha);
    p.setFill("#1b1728");
    for (int i = (int) -rx; i <= rx; i++) {
      double t = 1 - Math.pow(i / rx, 2);
      if (t <= 0) continue;
      double hh = Math.round(ry * Math.sqrt(t));
      if (((int) (i + Math.round(y))) % 2 == 0) {
        p.fillRect(Math.round(x + i), Math.round(y - hh), 1, Math.max(1, hh * 2));
      }
    }
    p.restore();
  }

  public static void roundRect(Painter p, double x, double y, double w, double h, double r) {
    p.beginPath();
    p.moveTo(x + r, y);
    p.lineTo(x + w - r, y);
    p.quadTo(x + w, y, x + w, y + r);
    p.lineTo(x + w, y + h - r);
    p.quadTo(x + w, y + h, x + w - r, y + h);
    p.lineTo(x + r, y + h);
    p.quadTo(x, y + h, x, y + h - r);
    p.lineTo(x, y + r);
    p.quadTo(x, y, x + r, y);
    p.closePath();
  }

  public static double clamp(double v, double a, double b) { return v < a ? a : Math.min(v, b); }
  public static int clamp(int v, int a, int b) { return v < a ? a : Math.min(v, b); }
  public static double lerp(double a, double b, double t) { return a + (b - a) * t; }
  public static double rand(double a, double b) { return a + Math.random() * (b - a); }
  public static int randInt(int a, int b) { return a + (int) Math.floor(Math.random() * (b - a + 1)); }
  public static <T> T pick(List<T> list) { return list.get((int) Math.floor(Math.random() * list.size())); }
  public static String pickStr(List<Object> list) {
    if (list.isEmpty()) return "";
    return String.valueOf(list.get((int) Math.floor(Math.random() * list.size())));
  }

  /* ------------------------------------------------------------------ camera */
  public static final class Camera {
    public double x, y, tx, ty, shake, ox, oy;
    public double[] bounds;
    public double shakeT;
    public double zoom = 1, zoomT = 1;

    public void snapTo(double x, double y) { this.x = tx = x; this.y = ty = y; }

    public void follow(double x, double y, double dt) {
      tx = x; ty = y;
      double k = 1 - Math.pow(0.0002, dt);
      this.x = lerp(this.x, tx, k);
      this.y = lerp(this.y, ty, k);
      zoom = lerp(zoom, zoomT, 1 - Math.pow(0.01, dt));
      if (bounds != null) {
        this.x = clamp(this.x, bounds[0], bounds[1]);
        this.y = clamp(this.y, bounds[2], bounds[3]);
      }
      shake = Math.max(0, shake - dt * 26);
      shakeT += dt;
      ox = shake > 0 ? Math.sin(shakeT * 41) * shake : 0;
      oy = shake > 0 ? Math.cos(shakeT * 29) * shake * 0.7 : 0;
    }

    public double sx(double wx) { return Math.round(wx - x + Screen.VW / 2.0 + ox); }
    public double sy(double wy) { return Math.round(wy - y + Screen.VH / 2.0 + oy); }
    public void kick(double n) { shake = Math.min(9, shake + n); }
  }

  /* --------------------------------------------------------------- particles */
  public static final class Particles {
    private static final Map<String, String[]> COLORS = new HashMap<>();
    static {
      COLORS.put("leaf", new String[]{"#3d6b3a", "#4f8a4a", "#68ab50", "#8ecf63"});
      COLORS.put("wood", new String[]{"#7a4d2f", "#9a6840", "#bd8b5c"});
      COLORS.put("stone", new String[]{"#5a6273", "#767e91", "#9aa2b3"});
      COLORS.put("water", new String[]{"#59a9c9", "#92d2e4", "#c9eef7"});
      COLORS.put("spark", new String[]{"#ffe066", "#ffc978", "#fffbe8"});
      COLORS.put("dust", new String[]{"#dcb282", "#bd8b5c", "#9a6840"});
      COLORS.put("heart", new String[]{"#ff5a5f", "#ff8f6b"});
      COLORS.put("star", new String[]{"#ffe14d", "#fffbe8", "#f2c531"});
      COLORS.put("ember", new String[]{"#ff8f6b", "#ffe066", "#e8702b"});
    }

    private static final class P {
      double x, y, vx, vy, life, max, size, grav; String color; boolean glow;
    }

    public final List<P> list = new ArrayList<>();
    public int cap = 520;

    public void burst(double x, double y, String type, int n, boolean big) {
      String[] cols = COLORS.getOrDefault(type, COLORS.get("dust"));
      for (int i = 0; i < n; i++) {
        double a = rand(0, Math.PI * 2);
        double sp = rand(12, 46);
        P p = new P();
        p.x = x; p.y = y;
        p.vx = Math.cos(a) * sp;
        p.vy = Math.sin(a) * sp - 14;
        p.life = rand(0.35, 0.8);
        p.max = p.life;
        p.size = rand(1, big ? 3.4 : 2.4);
        p.color = cols[(int) Math.floor(Math.random() * cols.length)];
        p.grav = 90;
        list.add(p);
      }
      if (list.size() > cap) list.subList(0, list.size() - cap).clear();
    }

    public void burst(double x, double y, String type, int n) { burst(x, y, type, n, false); }

    public void update(double dt) {
      for (int i = list.size() - 1; i >= 0; i--) {
        P p = list.get(i);
        p.life -= dt;
        if (p.life <= 0) { list.remove(i); continue; }
        p.x += p.vx * dt; p.y += p.vy * dt;
        p.vy += p.grav * dt;
        p.vx *= 1 - 1.6 * dt;
      }
    }

    public void draw(Painter p) {
      for (P q : list) {
        p.setAlpha(clamp(q.life / q.max, 0, 1));
        p.setFill(q.color);
        p.fillRect(Math.round(q.x - q.size / 2), Math.round(q.y - q.size / 2),
            Math.round(q.size), Math.round(q.size));
      }
      p.setAlpha(1);
    }
  }
}
