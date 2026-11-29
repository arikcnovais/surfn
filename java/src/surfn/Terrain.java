package surfn;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;

/**
 * Terrain renderer ported from the web build's js/surf/world.js.
 *
 * Instead of tiling the Journey iso sprites, every tile is a crisp pixel diamond
 * shelf with a stacked body underneath, stepped cliff walls on the coastline,
 * dithered sand, shells, coral deco and live caustics. Palettes are per theme
 * and deliberately saturated: beaches read as warm sand against turquoise
 * water, with dunes and sandcastles dressing the open stretches.
 *
 * Static art is baked per (theme, kind, variant, edge) into 64x96 sprites, the
 * same cache strategy world.js uses, so a frame is a few hundred blits.
 */
public final class Terrain {
  /* ------------------------------------------------------------- palettes */
  private static final class Pal {
    String top, top2, under, body, bodyDark, rim;
    String waterTop, waterMid, waterDeep, foam;
    String sandTop, sandMid, sandLow, wet;
    String rockTop, rockFace, rockDark;
    String grassTop, grassMid;
    String coral1, coral2, coral3, algae, glow;
    boolean beach;
  }

  private static final Map<String, Pal> PALS = new HashMap<>();

  private static Pal pal(String top, String top2, String under, String body, String bodyDark,
                         String sandTop, String sandMid, String sandLow, String wet,
                         String waterTop, String waterMid, String waterDeep,
                         String rockTop, String rockFace, String rockDark,
                         String grassTop, String grassMid,
                         String coral1, String coral2, String coral3,
                         String algae, String glow, boolean beach) {
    Pal p = new Pal();
    p.top = top; p.top2 = top2; p.under = under; p.body = body; p.bodyDark = bodyDark;
    p.rim = "#fff8dc";
    p.sandTop = sandTop; p.sandMid = sandMid; p.sandLow = sandLow; p.wet = wet;
    p.waterTop = waterTop; p.waterMid = waterMid; p.waterDeep = waterDeep;
    p.foam = "#eafffb";
    p.rockTop = rockTop; p.rockFace = rockFace; p.rockDark = rockDark;
    p.grassTop = grassTop; p.grassMid = grassMid;
    p.coral1 = coral1; p.coral2 = coral2; p.coral3 = coral3;
    p.algae = algae; p.glow = glow; p.beach = beach;
    return p;
  }

  static {
    PALS.put("pool", pal("#ffe8a8", "#f8d489", "#c79a58", "#e6b970", "#b4844a",
        "#ffe08a", "#ffd27a", "#d9a85f", "#c08f4c",
        "#42f7e3", "#0fc9da", "#075f8c",
        "#f3d59b", "#d3a86c", "#9c7047",
        "#8fe06a", "#59bf4f",
        "#ff5f8a", "#ffa32e", "#9a5cff", "#22d6bd", "#ffffff", true));
    PALS.put("sun", pal("#ffe3a0", "#ffc96e", "#c98f45", "#eab25f", "#b87a36",
        "#ffdc8a", "#ffc45e", "#e0a047", "#bd853f",
        "#4cf4ff", "#0fb6ef", "#075a9c",
        "#ffd9a0", "#e0a962", "#a97642",
        "#9fe06a", "#63bf4a",
        "#ff6a45", "#ffc21f", "#7373ff", "#1fd8b2", "#f6ffff", true));
    PALS.put("ice", pal("#eefcff", "#cfefff", "#8fc4dd", "#b6e0f2", "#7eaecb",
        "#f4fdff", "#d9f2ff", "#a9d4e8", "#8fbdd4",
        "#a8f6ff", "#4fc3e8", "#1d6f9e",
        "#e9f8ff", "#b6d6e6", "#7fa3ba",
        "#bfe9d9", "#7fb9a8",
        "#ff8fa8", "#ffd6a0", "#9f8fff", "#4fd6c2", "#ffffff", false));
    PALS.put("dust", pal("#f3c98b", "#dcab63", "#9c6c36", "#c28c48", "#8f6330",
        "#f3c98b", "#d9a45f", "#a9773f", "#8f6636",
        "#6fd6b0", "#2f9f8f", "#155f62",
        "#e8c58f", "#c49a5f", "#8d6638",
        "#c9c25f", "#8f9f45",
        "#ff8f5c", "#ffd166", "#b07cff", "#45b59a", "#fff4d6", true));
    PALS.put("storm", pal("#d8c39a", "#bfa67a", "#7f6a47", "#a58a5f", "#73603f",
        "#d8c39a", "#bda079", "#8f7750", "#7a6543",
        "#7fe6e0", "#2f9fb8", "#134f6f",
        "#c9b48f", "#9f8862", "#6d5a3c",
        "#9fbf6a", "#6f9f4f",
        "#ff7a8a", "#ffb15c", "#8f8fff", "#3fbfa8", "#eafcff", true));
    PALS.put("night", pal("#c9b7d9", "#a58fbe", "#5f4a78", "#83699e", "#4f3b66",
        "#c9b7d9", "#a58fbe", "#7a6390", "#685278",
        "#7fe0ff", "#2f7fc9", "#173f78",
        "#b9a8cf", "#8f7aa8", "#5f4a78",
        "#8fbf9a", "#5f9f7a",
        "#ff8fd6", "#ffd166", "#7fb0ff", "#3fa8a8", "#f2f6ff", false));
    PALS.put("glitch", pal("#ffd166", "#ff9f6b", "#8f3f6a", "#c95f7a", "#7a2f52",
        "#ffd166", "#ff9f6b", "#c96f6a", "#a85f6a",
        "#5ef6ff", "#1fa8d6", "#0a3f8f",
        "#ffc9a0", "#d68f7a", "#8f5f6a",
        "#8fffb0", "#3fdf8f",
        "#ff5ad1", "#ffe066", "#5ad1ff", "#2fe0c0", "#ffffff", true));
  }

  private static Pal palette(String theme) {
    return PALS.getOrDefault(theme, PALS.get("pool"));
  }

  /* --------------------------------------------------------------- caching */
  private final Map<String, BufferedImage> sprites = new HashMap<>();
  private BufferedImage shadow, glowGold, glowCyan, glowWarm;

  private static final int SPR_W = 64, SPR_H = 132;

  /* --------------------------------------------------------------- state */
  private final Deque<double[]> prints = new ArrayDeque<>();
  private double printT;

  /* ------------------------------------------------------------ pixel util */
  private static double hash(int x, int y) {
    double n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
    return n - Math.floor(n);
  }

  /** Crisp stepped isometric diamond, exactly like world.js pixDiamond. */
  private static void diamond(Graphics2D g, int cx, int cy, int rx, int ry, Color color) {
    g.setColor(color);
    for (int dy = -ry; dy <= ry; dy++) {
      double t = 1 - Math.abs(dy) / (ry + 0.5);
      int w = (int) Math.round(rx * Math.sqrt(Math.max(0, t)));
      if (w > 0) g.fillRect(cx - w, cy + dy, w * 2, 1);
    }
  }

  private static int[] rgb(String hex) {
    Color c = Painter.color(hex);
    return new int[]{c.getRed(), c.getGreen(), c.getBlue(), c.getAlpha()};
  }

  /* ------------------------------------------------------------ sprite bake */
  private BufferedImage sprite(String theme, char kind, int v, int edge, boolean wet) {
    String key = theme + "|" + kind + "|" + v + "|" + edge + "|" + (wet ? 1 : 0);
    BufferedImage hit = sprites.get(key);
    if (hit != null) return hit;
    BufferedImage img = Painter.newImage(SPR_W, SPR_H);
    Graphics2D g = img.createGraphics();
    g.setComposite(AlphaComposite.SrcOver);
    Pal p = palette(theme);
    switch (kind) {
      case 'W', 'w' -> bakeWater(g, p, v, kind == 'w');
      case 'X' -> bakeWall(g, p, v, edge);
      case 'D' -> bakeDune(g, p, v);
      case 'C' -> bakeCastle(g, p, v);
      case 'R', 'M' -> bakeRamp(g, p, v);
      case 'g', 'G' -> bakeGrass(g, p, v);
      default -> bakeSand(g, p, v, wet, edge);
    }
    g.dispose();
    sprites.put(key, img);
    return img;
  }

  private void bakeSand(Graphics2D g, Pal p, int v, boolean wet, int edge) {
    String top = wet ? p.wet : p.sandTop;
    String mid = wet ? p.sandLow : p.sandMid;
    // only shore tiles get a sand lip: interior beach stays seamless instead of
    // repeating a dark diamond under every tile
    if (wet || edge >= 2) {
      diamond(g, 32, 38, 22, 10, Painter.color(p.sandLow));
      diamond(g, 32, 34, 23, 11, Painter.color(mid));
      diamond(g, 32, 30, 24, 12, Painter.color(p.under));
    }
    diamond(g, 32, 24, 24, 12, Painter.color(top));
    // dither: warm flecks and cool shade, in 2x1 pixel clumps
    for (int y = 14; y <= 34; y += 2) {
      int w = diamondHalf(y - 24, 24, 12);
      for (int x = 32 - w; x < 32 + w; x += 4) {
        double h = hash(x + v * 31, y);
        if (h < 0.07) {
          g.setColor(Painter.color(p.sandLow));
          g.fillRect(x, y, 2, 1);
        } else if (h > 0.962) {
          g.setColor(Painter.color(p.rim));
          g.fillRect(x, y, 2, 1);
        }
      }
    }
    // wind ripples
    g.setColor(new Color(0, 0, 0, 16));
    for (int k = 0; k < 2; k++) {
      int yy = 21 + k * 4 + (v % 2);
      for (int x = -18 + v * 3; x < 18; x += 2) {
        int w = diamondHalf(yy - 24, 24, 12);
        int px = 32 + x;
        if (Math.abs(px - 32) < w) {
          int dy = (int) Math.round(Math.sin((x + v * 7) * 0.32) * 1.2);
          g.fillRect(px, yy + dy + 3, 2, 1);
        }
      }
    }
    // rim light on the sunward edge
    g.setColor(new Color(255, 248, 220, 120));
    for (int i = 0; i < 22; i++) {
      int x = 10 + i;
      int y = 24 - i / 2;
      g.fillRect(x, y, 1, 2);
    }
    if (!wet && v == 0) shell(g, p, v);
  }

  private void shell(Graphics2D g, Pal p, int v) {
    int bx = 24 + (v * 5) % 15, by = 25 + (v * 3) % 7;
    switch (v & 3) {
      case 0 -> { // spiral shell
        g.setColor(Painter.color(p.coral1));
        g.fillRect(bx, by, 3, 1);
        g.fillRect(bx + 1, by - 2, 2, 2);
        g.setColor(Painter.color(p.rim));
        g.fillRect(bx + 1, by - 1, 1, 1);
      }
      case 1 -> { // starfish
        g.setColor(Painter.color(p.coral2));
        g.fillRect(bx, by - 2, 1, 5);
        g.fillRect(bx - 2, by, 5, 1);
        g.fillRect(bx - 1, by - 1, 1, 1);
        g.fillRect(bx + 1, by - 1, 1, 1);
        g.fillRect(bx - 1, by + 1, 1, 1);
        g.fillRect(bx + 1, by + 1, 1, 1);
      }
      case 2 -> { // pebbles
        g.setColor(Painter.color(p.rockDark));
        g.fillRect(bx, by, 3, 2);
        g.setColor(Painter.color(p.rockFace));
        g.fillRect(bx + 1, by, 1, 1);
        g.setColor(Painter.color(p.coral3));
        g.fillRect(bx + 6, by + 3, 2, 1);
      }
      default -> { // grass tuft
        g.setColor(Painter.color(p.algae));
        g.fillRect(bx, by - 2, 1, 3);
        g.fillRect(bx + 2, by - 3, 1, 4);
        g.fillRect(bx + 4, by - 1, 1, 2);
      }
    }
  }

  private void bakeGrass(Graphics2D g, Pal p, int v) {
    diamond(g, 32, 36, 22, 10, Painter.color(p.grassMid));
    diamond(g, 32, 32, 23, 11, Painter.color(p.grassMid));
    diamond(g, 32, 28, 24, 12, Painter.color("#7aa85a"));
    diamond(g, 32, 24, 24, 12, Painter.color(p.grassTop));
    for (int i = 0; i < 9; i++) {
      int x = 16 + (int) (hash(i + v * 9, v) * 32);
      int y = 18 + (int) (hash(v, i * 3) * 12);
      g.setColor(Painter.color(i % 3 == 0 ? p.coral3 : p.grassMid));
      g.fillRect(x, y, 1, 3);
      g.fillRect(x + 2, y - 1, 1, 4);
    }
    g.setColor(new Color(255, 255, 220, 90));
    for (int i = 0; i < 18; i++) {
      int x = 14 + i;
      g.fillRect(x, 24 - i / 2, 1, 1);
    }
  }

  private void bakeWater(Graphics2D g, Pal p, int v, boolean shallow) {
    // flat shelf, not a nested diamond: the old inner diamond read as a
    // checkerboard across the lagoon
    diamond(g, 32, 38, 22, 10, Painter.color(p.waterDeep));
    diamond(g, 32, 33, 23, 11, Painter.color(p.waterMid));
    diamond(g, 32, 24, 24, 12, Painter.color(shallow ? p.waterTop : p.waterMid));
    // soft diagonal swell bands instead of a per-tile pattern
    g.setColor(new Color(255, 255, 255, shallow ? 42 : 26));
    for (int k = 0; k < 3; k++) {
      int yy = 21 + k * 4 + (v % 2);
      int half = diamondHalf(yy - 24, 24, 12);
      g.fillRect(32 - half + 2, yy, Math.max(2, half * 2 - 6), 1);
    }
    g.setColor(new Color(8, 60, 80, shallow ? 30 : 60));
    int half = diamondHalf(31, 24, 12);
    g.fillRect(32 - half, 31, half * 2, 1);
    if (shallow) {
      g.setColor(new Color(234, 255, 251, 90));
      g.fillRect(22 + v, 26, 5, 1);
    }
  }

  private void bakeWall(Graphics2D g, Pal p, int v, int edge) {
    int d = 22 + edge * 9;
    // top cap
    diamond(g, 32, 30, 24, 12, Painter.color(p.rockDark));
    diamond(g, 32, 24, 24, 12, Painter.color(p.rockTop));
    for (int y = 14; y <= 34; y += 2) {
      int w = diamondHalf(y - 24, 24, 12);
      for (int x = 32 - w; x < 32 + w; x += 4) {
        double h = hash(x + v, y + edge);
        if (h < 0.2) {
          g.setColor(Painter.color(p.rockFace));
          g.fillRect(x, y, 2, 1);
        }
      }
    }
    // cliff face: mostly straight sides with sandstone courses, not a staircase
    for (int k = 0; k < d; k++) {
      int w = 24 - Math.min(5, k / 9);
      int band = k % 11;
      Color c = k < 2 ? Painter.color(p.rockTop)
          : band < 1 ? Painter.color(p.rockDark)
          : band < 4 ? Painter.color(p.rockFace)
          : Painter.color(p.rockTop);
      g.setColor(c);
      g.fillRect(32 - w, 36 + k, w * 2, 1);
    }
    // block seams and cracks break up the flat face
    g.setColor(new Color(60, 40, 26, 70));
    for (int k = 6; k < d; k += 7) g.fillRect(14, 36 + k, 36, 1);
    for (int x = 16; x < 48; x += 9) g.fillRect(x, 36, 1, Math.min(d, 18));
    g.setColor(new Color(255, 245, 215, 60));
    for (int k = 2; k < d; k += 9) g.fillRect(17, 36 + k, 30, 1);
    // algae crust and little fans on the face
    for (int i = 0; i < 6; i++) {
      int wx = 14 + (int) (hash(v * 13 + i, edge) * 36);
      int wy = 34 + (int) (hash(edge + i, v * 7) * Math.max(4, d - 8));
      g.setColor(new Color(63, 191, 154, 140));
      g.fillRect(wx, wy, 2, 3);
      g.fillRect(wx + 2, wy + 1, 2, 2);
    }
    // wet dark base and a foam lip where the wall meets the water
    g.setColor(Painter.color(p.waterDeep));
    g.fillRect(16, 24 + 12 + d - 3, 32, 3);
    g.setColor(new Color(234, 255, 251, 150));
    g.fillRect(20, 24 + 12 + d - 3, 24, 1);
  }

  private void bakeDune(Graphics2D g, Pal p, int v) {
    // One wind-shaped ridge, not stacked blobs: a smooth asymmetric profile
    // with a shaded windward face and a lit lee slope.
    diamond(g, 32, 38, 22, 10, Painter.color(p.sandLow));
    diamond(g, 32, 30, 24, 12, Painter.color(p.sandMid));
    diamond(g, 32, 24, 24, 12, Painter.color(p.sandTop));
    int baseY = 27;
    for (int x = 6; x <= 58; x++) {
      double t = (x - 6) / 52.0;
      double prof = Math.pow(Math.sin(Math.PI * Math.min(1, Math.max(0, t))), 0.8);
      double h = 21 * prof * (0.62 + 0.5 * t * t);
      int top = baseY - (int) Math.round(h);
      if (top >= baseY) continue;
      String col = t < 0.42 ? p.sandLow : t < 0.7 ? p.sandMid : p.sandTop;
      g.setColor(Painter.color(col));
      g.fillRect(x, top, 1, baseY - top);
      g.setColor(Painter.color(t < 0.5 ? p.sandMid : p.rim));
      g.fillRect(x, top, 1, 1);
    }
    g.setColor(new Color(130, 92, 50, 55));
    for (int k = 0; k < 5; k++) {
      int y = 12 + k * 3;
      for (int x = 14 + k; x < 50 - k; x += 2) {
        if ((x + k) % 3 == 0) g.fillRect(x, y + (int) (Math.sin(x * 0.3 + k) * 1.2), 3, 1);
      }
    }
    g.setColor(Painter.color(p.algae));
    g.fillRect(41, 7, 1, 4);
    g.fillRect(43, 8, 1, 3);
    g.setColor(Painter.color(p.grassMid));
    g.fillRect(38, 9, 1, 2);
  }

  private void bakeCastle(Graphics2D g, Pal p, int v) {
    Color outline = new Color(74, 46, 22);
    Color wall = Painter.color("#d99a4c");
    Color lit = Painter.color("#ffcf8a");
    Color shade = Painter.color("#98602a");
    Color roof = Painter.color("#ff5a4f");
    // shadow, moat and island
    g.setColor(new Color(6, 30, 40, 90));
    g.fillRect(10, 46, 44, 5);
    g.setColor(new Color(22, 130, 150, 200));
    g.fillRect(12, 42, 40, 5);
    diamond(g, 32, 40, 24, 12, Painter.color(p.sandMid));
    g.setColor(new Color(234, 255, 251, 200));
    g.fillRect(18, 39, 28, 1);
    // curtain wall
    g.setColor(outline);
    g.fillRect(16, 18, 32, 22);
    g.setColor(wall);
    g.fillRect(18, 20, 28, 18);
    g.setColor(lit);
    g.fillRect(18, 20, 28, 3);
    for (int x = 18; x < 46; x += 7) {
      g.setColor(outline);
      g.fillRect(x, 13, 6, 9);
      g.setColor(lit);
      g.fillRect(x + 1, 14, 4, 7);
      g.setColor(shade);
      g.fillRect(x + 4, 15, 1, 6);
    }
    // stone courses
    g.setColor(new Color(120, 78, 36, 110));
    for (int y = 25; y < 37; y += 4) g.fillRect(19, y, 26, 1);
    g.setColor(new Color(255, 240, 200, 100));
    for (int y = 22; y < 36; y += 4) g.fillRect(19, y, 26, 1);
    // towers with conical roofs
    for (int sd = -1; sd <= 1; sd += 2) {
      int tx = sd < 0 ? 5 : 45;
      g.setColor(outline);
      g.fillRect(tx, 10, 14, 30);
      g.setColor(wall);
      g.fillRect(tx + 2, 12, 10, 26);
      g.setColor(lit);
      g.fillRect(tx + 2, 12, 4, 26);
      g.setColor(shade);
      for (int k = 0; k < 6; k++) g.fillRect(tx + 2, 17 + k * 4, 10, 1);
      // roof: outline then red cone, all inside the sprite
      g.setColor(outline);
      g.fillRect(tx - 1, 2, 16, 10);
      g.setColor(roof);
      for (int k = 0; k < 7; k++) {
        int w = 12 - k * 2;
        if (w < 2) w = 2;
        g.fillRect(tx + 7 - w / 2, 10 - k, w, 1);
      }
      g.setColor(new Color(255, 226, 170));
      g.fillRect(tx + 6, 6, 2, 2);
    }
    // gate and lit window
    g.setColor(outline);
    g.fillRect(25, 27, 14, 13);
    g.fillRect(26, 25, 12, 3);
    g.setColor(new Color(44, 24, 12));
    g.fillRect(27, 29, 10, 11);
    g.setColor(new Color(255, 226, 140));
    g.fillRect(30, 31, 4, 4);
    // flag + shells
    g.setColor(new Color(245, 240, 224));
    g.fillRect(32, 0, 1, 12);
    g.setColor(Painter.color("#ff5a6e"));
    g.fillRect(33, 1, 7, 4);
    g.setColor(Painter.color(p.coral1));
    g.fillRect(20, 40, 2, 1);
    g.setColor(Painter.color(p.coral2));
    g.fillRect(42, 40, 2, 1);
  }

  private void bakeRamp(Graphics2D g, Pal p, int v) {
    diamond(g, 32, 26, 24, 12, Painter.color("#3a2b20"));
    diamond(g, 32, 24, 22, 11, Painter.color("#a9743f"));
    diamond(g, 32, 21, 18, 9, Painter.color("#c78f4f"));
    diamond(g, 32, 18, 13, 7, Painter.color("#e0aa61"));
    g.setColor(new Color(90, 58, 30, 120));
    for (int k = 0; k < 6; k++) g.fillRect(22 + k, 16 + k, 20 - k * 2, 1);
    g.setColor(Painter.color(p.rim));
    g.fillRect(15, 18, 2, 1);
    g.fillRect(47, 18, 2, 1);
  }

  private static int diamondHalf(int dy, int rx, int ry) {
    double t = 1 - Math.abs(dy) / (ry + 0.5);
    return (int) Math.round(rx * Math.sqrt(Math.max(0, t)));
  }

  /* ------------------------------------------------------------- the ground */
  /* ------------------------------------------------------------- landmarks */
  private BufferedImage landmark(String kind) {
    String key = "lm|" + kind;
    BufferedImage hit = sprites.get(key);
    if (hit != null) return hit;
    BufferedImage img = Painter.newImage(96, 140);
    Graphics2D g = img.createGraphics();
    switch (kind) {
      case "lighthouse" -> {
        diamond(g, 48, 100, 26, 12, new Color(210, 180, 130));
        diamond(g, 48, 96, 22, 10, new Color(240, 215, 165));
        for (int y = 0; y < 72; y++) {
          int w = 9 + y / 18;
          g.setColor(y % 24 < 12 ? new Color(250, 248, 238) : new Color(230, 76, 76));
          g.fillRect(48 - w, 26 + y, w * 2, 1);
        }
        g.setColor(new Color(60, 40, 30));
        g.fillRect(36, 20, 24, 7);
        g.setColor(new Color(255, 232, 150));
        g.fillRect(41, 14, 14, 8);
        g.setColor(new Color(120, 80, 50));
        g.fillRect(39, 10, 18, 5);
        g.fillRect(45, 6, 6, 5);
      }
      case "wreck" -> {
        diamond(g, 48, 100, 26, 12, new Color(224, 198, 148));
        g.setColor(new Color(86, 55, 35));
        g.fillRect(24, 84, 48, 14);
        g.setColor(new Color(120, 78, 46));
        g.fillRect(24, 80, 48, 5);
        for (int i = 0; i < 5; i++) {
          g.setColor(new Color(70, 44, 28));
          g.fillRect(28 + i * 9, 70 - (i % 2) * 3, 3, 16);
        }
        g.setColor(new Color(150, 105, 62));
        g.fillRect(46, 26, 3, 56);
        g.setColor(new Color(244, 235, 210));
        g.fillRect(49, 30, 18, 20);
        g.setColor(new Color(210, 190, 160));
        g.fillRect(49, 44, 18, 3);
      }
      case "hut" -> {
        diamond(g, 48, 100, 26, 12, new Color(240, 215, 160));
        g.setColor(new Color(140, 95, 55));
        g.fillRect(30, 76, 4, 22);
        g.fillRect(62, 76, 4, 22);
        for (int i = 0; i < 34; i++) {
          g.setColor(i % 4 < 2 ? new Color(228, 186, 92) : new Color(255, 214, 120));
          g.fillRect(24 + i, 58 + Math.abs(17 - i) / 2, 2, 44 - Math.abs(17 - i) * 2);
        }
        g.setColor(new Color(110, 70, 40));
        g.fillRect(44, 88, 8, 14);
        g.setColor(new Color(255, 226, 140));
        g.fillRect(53, 84, 3, 4);
      }
      default -> {
        diamond(g, 48, 100, 26, 12, new Color(240, 215, 160));
        g.setColor(new Color(160, 108, 62));
        g.fillRect(34, 70, 3, 26);
        g.fillRect(59, 70, 3, 26);
        g.setColor(new Color(245, 240, 230));
        g.fillRect(30, 56, 36, 15);
        g.setColor(new Color(240, 84, 84));
        g.fillRect(30, 56, 36, 4);
        g.setColor(new Color(255, 255, 255));
        g.fillRect(34, 62, 12, 7);
        g.setColor(new Color(90, 60, 40));
        g.fillRect(28, 52, 40, 4);
        g.fillRect(56, 34, 2, 18);
        g.setColor(new Color(255, 120, 80));
        g.fillRect(58, 34, 12, 7);
      }
    }
    g.dispose();
    sprites.put(key, img);
    return img;
  }

  public void drawLandmarks(Painter p, MapData map, Fx.Camera cam, double time) {
    for (int i = 0; i < map.landmarks.size(); i++) {
      double[] l = map.landmarks.get(i);
      String kind = map.landmarkKinds.get(i);
      double sx = cam.sx(Iso.x(l[0], l[1]));
      double sy = cam.sy(Iso.y(l[0], l[1]));
      if (sx < -80 || sx > Screen.VW + 80 || sy < -140 || sy > Screen.VH + 140) continue;
      p.image(landmark(kind), Math.round(sx) - 48, Math.round(sy) - 100, 96, 140);
      if ("lighthouse".equals(kind)) {
        double sweep = Math.sin(time * 1.2) * 60;
        p.setFill("rgba(255,240,180,0.18)");
        p.beginPath();
        p.moveTo(sx, sy - 84);
        p.lineTo(sx + sweep - 26, sy - 128);
        p.lineTo(sx + sweep + 26, sy - 128);
        p.closePath();
        p.fill();
      } else if ("hut".equals(kind)) {
        double flick = 0.5 + Math.sin(time * 9 + i) * 0.22;
        p.setFill("rgba(255,190,90," + String.format(Locale.ROOT, "%.2f", flick) + ")");
        p.fillRect(sx + 5, sy - 16, 2, 3);
      }
    }
  }

  public void drawGround(Painter p, MapData map, Fx.Camera cam, double time) {
    Pal pal = palette(map.theme);
    int w = map.w, h = map.h;
    // castles are tall: collect them and paint after the ground so no foreground
    // sand shelf can swallow their walls
    java.util.ArrayList<int[]> castles = new java.util.ArrayList<>();
    // back-to-front diagonals keep the stacked shelves overlapping correctly
    for (int d = 0; d <= w + h - 2; d++) {
      int x0 = Math.max(0, d - h + 1), x1 = Math.min(w - 1, d);
      for (int gx = x0; gx <= x1; gx++) {
        int gy = d - gx;
        double sx = cam.sx(Iso.x(gx, gy)) - 32;
        double sy = cam.sy(Iso.y(gx, gy)) - 24;
        if (sx < -80 || sx > Screen.VW + 80 || sy < -140 || sy > Screen.VH + 140) continue;
        char c = map.at(gx, gy);
        char kind = kindFor(map, pal, gx, gy, c);
        int v = (int) (hash(gx * 3 + 1, gy * 7 + 5) * 4) & 3;
        int edge = 0;
        boolean wet = false;
        if (kind == 'X') {
          edge = 2 + (int) (hash(gx, gy) * 3);
        } else if (kind != 'W' && kind != 'w') {
          wet = nearWater(map, gx, gy);
          edge = wet ? 2 : 0;
        }
        if (kind == 'C') { castles.add(new int[]{gx, gy, v}); continue; }
        BufferedImage spr = sprite(map.theme, kind, v, edge, wet);
        double bob = 0;
        if (kind == 'w') bob = Math.sin(time * 1.4 + gx * 0.7 + gy) * 0.6;
        p.image(spr, Math.round(sx), Math.round(sy + bob), SPR_W, SPR_H);

        if (kind == 'C') drawCastleFlag(p, sx + 32, sy + 24, time, pal);
        if (kind == 'W' || kind == 'w') drawCaustics(p, sx + 32, sy + 24, gx, gy, time, pal);
      }
    }
    castles.sort(java.util.Comparator.comparingInt(a -> a[0] + a[1]));
    for (int[] c : castles) {
      double sx = cam.sx(Iso.x(c[0], c[1])) - 32;
      double sy = cam.sy(Iso.y(c[0], c[1])) - 24;
      if (sx < -80 || sx > Screen.VW + 80 || sy < -140 || sy > Screen.VH + 140) continue;
      p.setFill("rgba(6,26,36,0.14)");
      p.ellipse(sx + 32, sy + 23, 26, 7);
      p.fill();
      p.image(sprite(map.theme, 'C', c[2], 0, false), Math.round(sx), Math.round(sy), SPR_W, SPR_H);
      drawCastleFlag(p, sx + 32, sy + 24, time, pal);
    }
    drawShoreFoam(p, map, cam, time, pal);
    drawWaterFx(p, map, cam, time, pal);
  }

  private char kindFor(MapData map, Pal pal, int gx, int gy, char c) {
    // beach maps use scattered rock blocks as decoration; as cliffs they read as
    // floating brown plates, so soften them into sand mounds
    if (c == 'X') return pal.beach ? 'D' : 'X';
    if (c == 'W') return 'W';
    if (c == 'w') return 'w';
    if (c == 'R' || c == 'M') return 'R';
    if (c == 'I') return 'X'; // ice cliffs read as walls
    if (c == 'g' || c == 'G') return 'g';
    double hsh = hash(gx * 11 + 3, gy * 5 + 9);
    boolean sand = pal.beach || c == 'S' || c == 's' || c == 'd' || c == 'D' || c == 'P' || c == 'f';
    if (sand) {
      if (hsh > 0.978 && !nearWater(map, gx, gy)) return 'C';
      if (hsh > 0.965) return 'D';
      return 's';
    }
    return 's';
  }

  private boolean nearWater(MapData map, int gx, int gy) {
    return isWater(map, gx + 1, gy) || isWater(map, gx - 1, gy)
        || isWater(map, gx, gy + 1) || isWater(map, gx, gy - 1);
  }

  private boolean isWater(MapData map, int gx, int gy) {
    if (gx < 0 || gy < 0 || gx >= map.w || gy >= map.h) return false;
    char c = map.at(gx, gy);
    return c == 'W' || c == 'w';
  }

  private void drawCaustics(Painter p, double cx, double cy, int gx, int gy,
                            double time, Pal pal) {
    if (hash(gx, gy) > 0.55) return;
    p.setFill("rgba(230,255,252,0.28)");
    double a = time * 1.5 + gx * 0.9 + gy * 0.4;
    p.fillRect(cx - 12 + (Math.sin(a) + 1) * 9, cy - 3 + Math.cos(a * 1.3) * 1.5, 4, 1);
    if (hash(gy, gx) > 0.8) {
      p.setFill("rgba(255,255,255,0.22)");
      p.fillRect(cx - 2 + Math.sin(time + gx) * 3, cy - 6, 3, 1);
    }
  }

  /**
   * Live water surface: sun glitter (a reflection column under the drifting sun),
   * refraction bands and a wobbling sand shimmer where the lagoon meets the beach.
   */
  private void drawWaterFx(Painter p, MapData map, Fx.Camera cam, double time, Pal pal) {
    double sunX = Screen.VW - 104 + Math.sin(time * 0.07) * 10;
    for (int gy = 0; gy < map.h; gy++) {
      for (int gx = 0; gx < map.w; gx++) {
        if (!isWater(map, gx, gy)) continue;
        double cx = cam.sx(Iso.x(gx, gy));
        double cy = cam.sy(Iso.y(gx, gy));
        if (cx < -40 || cx > Screen.VW + 40 || cy < -30 || cy > Screen.VH + 30) continue;
        double wob = Math.sin(time * 2.1 + gx * 1.4 + gy * 0.8);
        // refraction: pale wobbling bands just under the surface
        p.setFill("rgba(140,255,242,0.09)");
        p.fillRect(cx - 20 + wob * 2.5, cy - 10, 17, 1);
        p.fillRect(cx - 5 - wob * 2.0, cy - 5, 15, 1);
        boolean shore = !isWater(map, gx + 1, gy) || !isWater(map, gx - 1, gy)
            || !isWater(map, gx, gy + 1) || !isWater(map, gx, gy - 1);
        if (shore) {
          // sand seen through the water, refracted by the surface
          p.setFill("rgba(255,222,150,0.16)");
          p.fillRect(cx - 16 + wob * 3, cy - 3, 12, 2);
          p.setFill("rgba(255,255,255,0.30)");
          p.fillRect(cx - 9 - wob * 2, cy - 6, 8, 1);
        }
        // sun reflection column: brightest on the line from the sun down the lagoon
        double colDist = Math.abs(cx - (sunX - (cy - 62) * 0.55));
        if (colDist < 120) {
          double tw = 0.5 + 0.5 * Math.sin(time * 3.4 + gx * 2.1 + gy * 1.3);
          double a = (0.10 + 0.34 * tw) * (1 - colDist / 120);
          p.setFill("rgba(255,252,225," + String.format(Locale.ROOT, "%.2f", a) + ")");
          p.fillRect(cx - 7 + tw * 3, cy - 6, 9, 1);
          if (tw > 0.84) p.fillRect(cx - 1, cy - 9, 2, 6);
        }
        if (hash(gx * 13, gy * 7) > 0.78) {
          p.setFill("rgba(210,255,250,0.22)");
          p.fillRect(cx - 8 + Math.sin(time * 1.8 + gx) * 4, cy - 2, 5, 1);
        }
      }
    }
  }

  private void drawShoreFoam(Painter p, MapData map, Fx.Camera cam, double time, Pal pal) {
    // live foam line on water tiles touching land, with a gentle pulse
    for (int gy = 0; gy < map.h; gy++) {
      for (int gx = 0; gx < map.w; gx++) {
        if (!isWater(map, gx, gy)) continue;
        boolean land = false;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
          int nx = gx + d[0], ny = gy + d[1];
          if (nx < 0 || ny < 0 || nx >= map.w || ny >= map.h) continue;
          char c = map.at(nx, ny);
          if (c != 'W' && c != 'w') land = true;
        }
        if (!land) continue;
        double sx = cam.sx(Iso.x(gx, gy)), sy = cam.sy(Iso.y(gx, gy));
        if (sx < -60 || sx > Screen.VW + 60 || sy < -60 || sy > Screen.VH + 60) continue;
        double a = 0.22 + Math.sin(time * 2.2 + gx * 1.7 + gy) * 0.08;
        p.setFill("rgba(240,255,252," + String.format(Locale.ROOT, "%.2f", a) + ")");
        p.fillRect(sx - 16, sy - 2, 12, 1);
        p.fillRect(sx + 4, sy - 2, 12, 1);
        p.setFill("rgba(255,255,255,0.35)");
        p.fillRect(sx - 6, sy - 4, 6, 1);
      }
    }
  }

  private void drawCastleFlag(Painter p, double x, double y, double time, Pal pal) {
    p.setFill("#f7f2e0");
    p.fillRect(x + 36, y - 52, 1, 18);
    p.setFill("#ff5a6e");
    for (int i = 0; i < 9; i++) {
      double wave = Math.sin(time * 4 + i * 0.6) * 1.4;
      p.fillRect(x + 37 + i, y - 51 + wave + i * 0.2, 1, 7 - i / 2);
    }
  }

  /* --------------------------------------------------------------- shadows */
  public void drawSoft(Painter p, Game.Run run, Fx.Camera cam, double time) {
    if (shadow == null) shadow = radial(64, new Color(6, 24, 40, 120));
    if (glowGold == null) glowGold = radial(128, new Color(255, 214, 120, 150));
    if (glowCyan == null) glowCyan = radial(128, new Color(150, 240, 255, 140));
    if (glowWarm == null) glowWarm = radial(160, new Color(255, 190, 120, 120));

    for (Rider r : all(run)) {
      double sx = cam.sx(Iso.x(r.x, r.y)), sy = cam.sy(Iso.y(r.x, r.y));
      if (sx < -40 || sx > Screen.VW + 40) continue;
      p.setSmoothing(true);
      p.image(shadow, sx - 22, sy - 8, 44, 18);
      p.setSmoothing(false);
    }
    drawPrints(p, cam, time);
  }

  public void drawLight(Painter p, Game.Run run, Fx.Camera cam, double time) {
    // vibrant grade: warm sun kiss up top, cool bounce in the shadows
    p.setFill("rgba(255,140,60,0.045)");
    p.fillRect(0, 0, Screen.VW, Screen.VH);
    p.setFill("rgba(40,210,255,0.035)");
    p.fillRect(0, 0, Screen.VW, Screen.VH);

    if (glowGold == null) glowGold = radial(128, new Color(255, 214, 120, 150));
    if (glowCyan == null) glowCyan = radial(128, new Color(150, 240, 255, 140));
    if (glowWarm == null) glowWarm = radial(160, new Color(255, 190, 120, 120));

    // dynamic sun: drifts a little, breathes, and throws slowly turning god rays
    double sunX = Screen.VW - 104 + Math.sin(time * 0.07) * 10;
    double sunY = 62 + Math.sin(time * 0.11) * 3;
    double flare = 0.82 + Math.sin(time * 0.9) * 0.18;
    p.setSmoothing(true);
    p.setAlpha(0.75 + flare * 0.25);
    p.image(glowWarm, sunX - 60, sunY - 60, 120, 120);
    p.setAlpha(1);
    p.setSmoothing(false);
    p.setFill("rgba(255,250,214,0.6)");
    p.beginPath();
    p.circle(sunX, sunY, 11);
    p.fill();
    p.setFill("rgba(255,246,200,0.07)");
    double sway = Math.sin(time * 0.25) * 0.12;
    for (int i = 0; i < 4; i++) {
      p.beginPath();
      p.moveTo(sunX, sunY);
      p.lineTo(sunX - 150 - i * 44 + sway * 180, Screen.VH);
      p.lineTo(sunX - 96 - i * 44 + sway * 180, Screen.VH);
      p.closePath();
      p.fill();
    }
    p.setFill("rgba(255,255,235,0.08)");
    for (int i = 0; i < 3; i++) {
      double rr = 26 + i * 18 + (1 - flare) * 10;
      p.beginPath();
      p.circle(sunX, sunY, rr);
      p.fill();
    }

    // gate / relic bloom so objectives pop against the sand
    for (int i = 0; i < run.map.gates.size(); i++) {
      double[] g = run.map.gates.get(i);
      double x = cam.sx(Iso.x(g[0], g[1])), y = cam.sy(Iso.y(g[0], g[1]));
      boolean main = run.gatePos != null && run.gatePos[0] == g[0] && run.gatePos[1] == g[1];
      if (!main) continue;
      double s = 60 + Math.sin(time * 3) * 6;
      p.setSmoothing(true);
      p.setAlpha(0.45);
      p.image(glowGold, x - s / 2, y - s / 2 - 10, s, s);
      p.setAlpha(1);
      p.setSmoothing(false);
    }
    for (Map<String, Object> rel : run.relics) {
      if (Json.bool(rel, "taken", false)) continue;
      double x = cam.sx(Iso.x(Json.num(rel, "x", 0), Json.num(rel, "y", 0)));
      double y = cam.sy(Iso.y(Json.num(rel, "x", 0), Json.num(rel, "y", 0)));
      double s = 34 + Math.sin(time * 4 + x) * 4;
      p.setSmoothing(true);
      p.setAlpha(0.5);
      p.image(glowCyan, x - s / 2, y - s / 2 - 6, s, s);
      p.setAlpha(1);
      p.setSmoothing(false);
    }

    // warm player light at dusk/night
    String w = run.weather;
    if ("night".equals(w) || "dusk".equals(w) || "storm".equals(w)) {
      double x = cam.sx(Iso.x(run.player.x, run.player.y));
      double y = cam.sy(Iso.y(run.player.x, run.player.y));
      p.setSmoothing(true);
      p.setAlpha("night".equals(w) ? 0.4 : 0.22);
      p.image(glowWarm, x - 90, y - 80, 180, 180);
      p.setAlpha(1);
      p.setSmoothing(false);
    }

    // floating motes over the beach
    p.setFill("rgba(255,250,220,0.5)");
    for (int i = 0; i < 14; i++) {
      double x = (i * 97 + time * 9 * (1 + i % 3)) % (Screen.VW + 20) - 10;
      double y = (i * 53 + Math.sin(time * 0.8 + i) * 14) % (Screen.VH - 40) + 20;
      p.fillRect(x, y, 1 + (i % 2), 1);
    }
  }

  /** footprint trail behind the player, fading on the sand */
  public void update(double dt, Game.Run run) {
    if (run == null) return;
    printT -= dt;
    if (printT <= 0 && run.player.speed() > 1.2) {
      printT = 0.18;
      prints.addLast(new double[]{run.player.x, run.player.y, 1.0});
      if (prints.size() > 26) prints.removeFirst();
    }
    for (double[] pr : prints) pr[2] -= dt * 0.18;
    prints.removeIf(pr -> pr[2] <= 0);
  }

  private void drawPrints(Painter p, Fx.Camera cam, double time) {
    for (double[] pr : prints) {
      double x = cam.sx(Iso.x(pr[0], pr[1])), y = cam.sy(Iso.y(pr[0], pr[1]));
      p.setFill("rgba(92,64,38," + String.format(Locale.ROOT, "%.2f", 0.34 * pr[2]) + ")");
      p.fillRect(x - 4, y + 2, 3, 1);
      p.fillRect(x + 2, y + 3, 3, 1);
    }
  }

  private static java.util.List<Rider> all(Game.Run run) {
    java.util.List<Rider> out = new java.util.ArrayList<>(run.rivals);
    out.add(run.player);
    return out;
  }

  /** cached soft radial sprite */
  private static BufferedImage radial(int size, Color c) {
    BufferedImage img = Painter.newImage(size, size);
    double r = size / 2.0;
    for (int y = 0; y < size; y++) {
      for (int x = 0; x < size; x++) {
        double d = Math.hypot(x + 0.5 - r, y + 0.5 - r) / r;
        int a = d >= 1 ? 0 : (int) (c.getAlpha() * Math.pow(1 - d, 2.2));
        img.setRGB(x, y, (Math.max(0, Math.min(255, a)) << 24)
            | (c.getRed() << 16) | (c.getGreen() << 8) | c.getBlue());
      }
    }
    return img;
  }
}
