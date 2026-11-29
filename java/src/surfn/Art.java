package surfn;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Assets and sprite drawing: the same atlases the web build ships. */
public final class Art {
  public BufferedImage atlas, surf, iso, zelBase;
  public Map<String, int[]> atlasFrames = new HashMap<>();
  public Map<String, int[]> surfFrames = new HashMap<>();
  public Map<String, int[]> isoFrames = new HashMap<>();
  public Map<String, BufferedImage> zelImgs = new HashMap<>();
  public Map<String, BufferedImage> zelTints = new HashMap<>();
  public Map<String, BufferedImage> props = new HashMap<>();
  public Map<String, Object> zel;
  public List<Map<String, Object>> zelFrames = new ArrayList<>();
  public Map<String, List<Object>> zelAnims = new HashMap<>();
  public int isoW = 48, isoH = 24;

  private final Map<String, BufferedImage> cache = new HashMap<>();
  private static final Map<String, String> TINT_HEX = Map.of(
      "gelo", "#e1e5ea", "azul", "#5fb3ff", "rosa", "#ff8fc7");

  public void load() throws IOException {
    Map<String, Object> atlasJson = json("assets/atlas.json");
    Map<String, Object> surfJson = json("assets/surf.json");
    Map<String, Object> zelJson = json("assets/zel.json");
    Map<String, Object> isoJson = json("assets/journey.json");

    atlasFrames = frames(atlasJson);
    surfFrames = frames(surfJson);
    isoFrames = frames(isoJson);
    // Journey terrain frames are all 48x24 isometric diamonds.
    isoW = 48;
    isoH = 24;
    atlas = img("assets/" + Json.str(atlasJson, "image", "atlas.png"));
    surf = img("assets/" + Json.str(surfJson, "image", "surf.png"));
    iso = img("assets/" + Json.str(isoJson, "image", "journey.png"));

    zel = zelJson;
    zelFrames = Data.rows(zelJson.get("frames"));
    for (Map.Entry<String, Object> e : Json.obj(zelJson, "anims").entrySet()) {
      zelAnims.put(e.getKey(), Json.list(e.getValue()));
    }
    Map<String, Object> variants = Json.obj(zelJson, "variants");
    if (variants.isEmpty()) variants = Json.map("zel", Json.str(zelJson, "image", "zel_atlas.png"));
    for (Map.Entry<String, Object> e : variants.entrySet()) {
      try {
        zelImgs.put(e.getKey(), img("assets/" + e.getValue()));
      } catch (IOException ex) {
        System.err.println("[surfn] missing zel variant " + e.getKey());
      }
    }
    zelBase = zelImgs.get("zel");
    for (String name : TINT_HEX.keySet()) {
      if (!zelImgs.containsKey(name)) {
        BufferedImage t = tintedZel(name);
        if (t != null) zelImgs.put(name, t);
      }
    }

  }

  /* --------------------------------------------------------------- loading */
  private static Map<String, Object> json(String rel) throws IOException {
    String s = Files.readString(Data.home.resolve(rel));
    return Json.obj(Json.parse(s));
  }

  private static Map<String, int[]> frames(Map<String, Object> j) {
    Map<String, int[]> out = new HashMap<>();
    for (Map.Entry<String, Object> e : Json.obj(j, "frames").entrySet()) {
      List<Object> a = Json.list(e.getValue());
      if (a.size() >= 4) {
        out.put(e.getKey(), new int[]{
            (int) Math.round(((Number) a.get(0)).doubleValue()),
            (int) Math.round(((Number) a.get(1)).doubleValue()),
            (int) Math.round(((Number) a.get(2)).doubleValue()),
            (int) Math.round(((Number) a.get(3)).doubleValue())});
      }
    }
    return out;
  }

  public BufferedImage img(String rel) throws IOException {
    BufferedImage hit = cache.get(rel);
    if (hit != null) return hit;
    Path p = Data.home.resolve(rel);
    try (InputStream in = Files.newInputStream(p)) {
      BufferedImage im = ImageIO.read(in);
      if (im == null) throw new IOException("not an image: " + rel);
      cache.put(rel, im);
      return im;
    }
  }

  /** recolour the base Zel atlas once per coat, with the web build's rules */
  public BufferedImage tintedZel(String variant) {
    if (zelTints.containsKey(variant)) return zelTints.get(variant);
    String hex = TINT_HEX.get(variant);
    if (hex == null || zelBase == null) return null;
    int tr = Integer.parseInt(hex.substring(1, 3), 16);
    int tg = Integer.parseInt(hex.substring(3, 5), 16);
    int tb = Integer.parseInt(hex.substring(5, 7), 16);
    BufferedImage out = new BufferedImage(zelBase.getWidth(), zelBase.getHeight(), BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < zelBase.getHeight(); y++) {
      for (int x = 0; x < zelBase.getWidth(); x++) {
        int px = zelBase.getRGB(x, y);
        int a = (px >>> 24) & 255;
        if (a < 8) { out.setRGB(x, y, px); continue; }
        int r = (px >> 16) & 255, g = (px >> 8) & 255, b = px & 255;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        double v = max / 255.0;
        double sat = max > 0 ? (max - min) / (double) max : 0;
        if (v < 0.18) { out.setRGB(x, y, px); continue; }
        if (b > r * 1.06 && b > g * 0.95) { out.setRGB(x, y, px); continue; }
        if (v > 0.94 && sat < 0.08) { out.setRGB(x, y, px); continue; }
        double lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
        double shade = 0.55 + lum * 0.6;
        int nr = (int) Math.min(255, Math.round(tr * shade));
        int ng = (int) Math.min(255, Math.round(tg * shade));
        int nb = (int) Math.min(255, Math.round(tb * shade));
        out.setRGB(x, y, (a << 24) | (nr << 16) | (ng << 8) | nb);
      }
    }
    zelTints.put(variant, out);
    return out;
  }

  /* ----------------------------------------------------------- draw options */
  public static final class O {
    public boolean flip, tint;
    public double alpha = 1, scale = 1, rot, squash = 1;
    public String anchor = "bottom";
    public O() {}
    public O scale(double s) { scale = s; return this; }
    public O alpha(double a) { alpha = a; return this; }
    public O flip(boolean f) { flip = f; return this; }
    public O rot(double r) { rot = r; return this; }
    public O anchor(String a) { anchor = a; return this; }
    public O squash(double s) { squash = s; return this; }
  }

  /* ------------------------------------------------------------ surf atlas */
  public void drawSurf(Painter p, String name, double x, double y, O o) {
    int[] f = surfFrames.get(name);
    if (f == null) return;
    if (o == null) o = new O();
    double w = Math.max(1, Math.round(f[2] * o.scale));
    double h = Math.max(1, Math.round(f[3] * o.scale));
    double dx = Math.round(x - w / 2), dy = Math.round(y - h);
    if ("center".equals(o.anchor)) dy = Math.round(y - h / 2);
    if ("top".equals(o.anchor)) dy = Math.round(y);
    if ("topleft".equals(o.anchor)) { dx = Math.round(x); dy = Math.round(y); }
    // Fast path: no transform, no per-sprite save/restore (hundreds per frame).
    if (o.rot == 0 && !o.flip) {
      if (o.alpha != 1) {
        double prev = p.alpha;
        p.setAlpha(o.alpha);
        p.image(surf, f[0], f[1], f[2], f[3], dx, dy, w, h);
        p.setAlpha(prev);
      } else {
        p.image(surf, f[0], f[1], f[2], f[3], dx, dy, w, h);
      }
      return;
    }
    p.save();
    p.setAlpha(o.alpha);
    if (o.rot != 0) {
      p.translate(dx + w / 2, dy + h);
      p.rotate(o.rot);
      p.image(surf, f[0], f[1], f[2], f[3], -w / 2, -h, w, h);
    } else if (o.flip) {
      p.translate(dx + w, dy);
      p.scale(-1, 1);
      p.image(surf, f[0], f[1], f[2], f[3], 0, 0, w, h);
    } else {
      p.image(surf, f[0], f[1], f[2], f[3], dx, dy, w, h);
    }
    p.restore();
  }

  public void drawAtlas(Painter p, String name, double x, double y, O o) {
    int[] f = atlasFrames.get(name);
    if (f == null) return;
    if (o == null) o = new O();
    double w = Math.max(1, Math.round(f[2] * o.scale));
    double h = Math.max(1, Math.round(f[3] * o.scale));
    double dx = Math.round(x - w / 2), dy = Math.round(y - h);
    if ("center".equals(o.anchor)) dy = Math.round(y - h / 2);
    if ("top".equals(o.anchor)) dy = Math.round(y);
    if (o.alpha != 1) {
      double prev = p.alpha;
      p.setAlpha(o.alpha);
      p.image(atlas, f[0], f[1], f[2], f[3], dx, dy, w, h);
      p.setAlpha(prev);
    } else {
      p.image(atlas, f[0], f[1], f[2], f[3], dx, dy, w, h);
    }
  }

  public void drawAny(Painter p, String name, double x, double y, O o) {
    if (surfFrames.containsKey(name)) drawSurf(p, name, x, y, o);
    else drawAtlas(p, name, x, y, o);
  }

  public boolean drawIsoTile(Painter p, String name, double x, double y, O o) {
    String frame = switch (name) {
      case "grass" -> "grass0";
      case "pool" -> "water0";
      case "ice", "cork" -> "sand0";
      case "stone", "classic", "bathroom", "abstract", "goth" -> "stone0";
      case "wood" -> "soil";
      case "metal" -> "stone1";
      default -> name;
    };
    int[] f = isoFrames.get(frame);
    if (f == null || iso == null) return false;
    double s = o == null ? 1 : o.scale;
    double w = Math.max(1, Math.round(isoW * s)), h = Math.max(1, Math.round(isoH * s));
    // No save/restore and no hint flip per tile: this runs ~600x a frame.
    if (o != null && o.alpha != 1) {
      double prev = p.alpha;
      p.setAlpha(o.alpha);
      p.image(iso, f[0], f[1], f[2], f[3], Math.round(x), Math.round(y), w, h);
      p.setAlpha(prev);
    } else {
      p.image(iso, f[0], f[1], f[2], f[3], Math.round(x), Math.round(y), w, h);
    }
    return true;
  }

  public boolean drawProp(Painter p, String name, double x, double y, O o) {
    BufferedImage im = props.get(name);
    if (im == null) return false;
    double s = o == null ? 0.4 : o.scale;
    double w = Math.max(1, Math.round(im.getWidth() * s));
    double h = Math.max(1, Math.round(im.getHeight() * s));
    double dx = Math.round(x - w / 2), dy = Math.round(y - h);
    if (o != null && "center".equals(o.anchor)) dy = Math.round(y - h / 2);
    if (o == null || (!o.flip && o.alpha == 1)) {
      p.setSmoothing(true);
      p.image(im, 0, 0, im.getWidth(), im.getHeight(), dx, dy, w, h);
      return true;
    }
    p.save();
    if (o.alpha != 1) p.setAlpha(o.alpha);
    p.setSmoothing(true);
    if (o.flip) {
      p.translate(dx + w, dy);
      p.scale(-1, 1);
      p.image(im, 0, 0, im.getWidth(), im.getHeight(), 0, 0, w, h);
    } else {
      p.image(im, 0, 0, im.getWidth(), im.getHeight(), dx, dy, w, h);
    }
    p.restore();
    return true;
  }

  /** 9-slice panel from the skyblock atlas */
  public void panel(Painter p, double x, double y, double w, double h) {
    int[] f = atlasFrames.get("panel");
    if (f == null) f = atlasFrames.get("slot");
    if (f == null) return;
    int b = 6;
    double sw = f[2] - b * 2.0, sh = f[3] - b * 2.0;
    double dw = w - b * 2.0, dh = h - b * 2.0;
    p.image(atlas, f[0], f[1], b, b, x, y, b, b);
    p.image(atlas, f[0] + f[2] - b, f[1], b, b, x + w - b, y, b, b);
    p.image(atlas, f[0], f[1] + f[3] - b, b, b, x, y + h - b, b, b);
    p.image(atlas, f[0] + f[2] - b, f[1] + f[3] - b, b, b, x + w - b, y + h - b, b, b);
    p.image(atlas, f[0] + b, f[1], sw, b, x + b, y, dw, b);
    p.image(atlas, f[0] + b, f[1] + f[3] - b, sw, b, x + b, y + h - b, dw, b);
    p.image(atlas, f[0], f[1] + b, b, sh, x, y + b, b, dh);
    p.image(atlas, f[0] + f[2] - b, f[1] + b, b, sh, x + w - b, y + b, b, dh);
    p.image(atlas, f[0] + b, f[1] + b, sw, sh, x + b, y + b, dw, dh);
  }

  /** dialogue portrait: the actual in-game sprite, cropped and recoloured */
  public void face(Painter p, String who, double x, double y, double size, String variant) {
    double boxX = Math.round(x - size / 2), boxY = Math.round(y - size / 2);
    p.save();
    p.beginPath();
    p.rect(boxX, boxY, size, size);
    p.clip();
    drawZel(p, x, boxY + size * 2.15, "down", 4, variant == null ? "zel" : variant,
        new O().scale(size / 126.0));
    p.restore();
  }

  public void icon(Painter p, String name, double x, double y, double scale) {
    drawSurf(p, "ic_" + name, x, y, new O().anchor("center").scale(scale));
  }

  /** Draw Zel; (x,y) is the board's contact point with the water. */
  public void drawZel(Painter p, double x, double y, String dir, double frame, String variant, O o) {
    if (zelFrames.isEmpty()) return;
    List<Object> anim = zelAnims.get(dir);
    if (anim == null) anim = zelAnims.get("down");
    if (anim == null || anim.isEmpty()) return;
    int idx = (int) Math.round(((Number) anim.get(Math.floorMod((int) Math.floor(frame), anim.size()))).doubleValue());
    if (idx < 0 || idx >= zelFrames.size()) return;
    Map<String, Object> fr = zelFrames.get(idx);
    BufferedImage im = zelImgs.get(variant);
    if (im == null) im = zelBase;
    if (im == null) return;
    if (o == null) o = new O();
    double s = o.scale == 1 ? 0.24 : o.scale;
    double fw = Json.num(fr, "w", 1), fh = Json.num(fr, "h", 1);
    double ax = Json.num(fr, "ax", 0), ay = Json.num(fr, "ay", 0);
    double w = Math.max(1, fw * s), h = Math.max(1, fh * s);
    if (o.rot == 0 && !o.flip && o.squash == 1) {
      double px = Math.round(x) + Math.round(-ax * s);
      double py = Math.round(y) + Math.round(-ay * s);
      if (o.alpha != 1) {
        double prev = p.alpha;
        p.setAlpha(o.alpha);
        p.image(im, Json.num(fr, "x", 0), Json.num(fr, "y", 0), fw, fh, px, py, w, h);
        p.setAlpha(prev);
      } else {
        p.image(im, Json.num(fr, "x", 0), Json.num(fr, "y", 0), fw, fh, px, py, w, h);
      }
      return;
    }
    p.save();
    p.translate(Math.round(x), Math.round(y));
    if (o.rot != 0) p.rotate(o.rot);
    if (o.flip) p.scale(-1, 1);
    if (o.squash != 1) p.scale(1, 1);
    if (o.squash != 1) {
      // squash is vertical only, and never below half or above 1.5x
      p.scale(1, Math.max(0.5, Math.min(1.5, o.squash)));
    }
    p.setAlpha(o.alpha);
    p.setSmoothing(true);
    p.image(im, Json.num(fr, "x", 0), Json.num(fr, "y", 0), fw, fh,
        Math.round(-ax * s), Math.round(-ay * s), w, h);
    p.restore();
  }
}
