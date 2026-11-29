package surfn;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/**
 * The HTML canvas API, close enough that the game's drawing code ports over
 * line by line: save/restore, globalAlpha, translate/rotate/scale, clip paths,
 * gradients, 9-slice-free drawImage and text with the same baselines.
 *
 * All coordinates are logical (640x360 stage); the Graphics2D is already scaled
 * to device pixels by Screen, so type stays crisp at any window size.
 */
public final class Painter {
  public Graphics2D g;
  public String fontFamily = "Comic Relief";
  public double alpha = 1;
  public String fill = "#000000";
  public String stroke = "#000000";
  public double lineWidth = 1;
  public String align = "left";
  public String baseline = "top";
  public boolean smoothing = false;
  public boolean bold = false;

  private final Deque<State> states = new ArrayDeque<>();
  private Path2D path = new Path2D.Double();
  private Paint paint = Color.BLACK;

  // Every text call used to allocate a Font and ask for FontMetrics; a frame
  // draws hundreds of strings, so both are cached. Colours and gradients are
  // parsed once as well (the theme never changes at runtime).
  private static final java.util.HashMap<Long, Font> FONTS = new java.util.HashMap<>();
  private final java.util.HashMap<Long, FontMetrics> metrics = new java.util.HashMap<>();
  private static final java.util.HashMap<String, Color> COLORS = new java.util.HashMap<>();
  private static final java.util.LinkedHashMap<String, Paint> GRADS =
      new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Paint> e) { return size() > 96; }
      };

  private record State(double alpha, String fill, String stroke, double lw, String align,
                       String baseline, boolean smoothing, boolean bold, Shape clip) {}

  public void bind(Graphics2D g) {
    if (this.g != g) metrics.clear();
    this.g = g;
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  }

  /* ------------------------------------------------------------- transform */
  public void save() {
    stackTransform.push(new AffineTransform(g.getTransform()));
    states.push(new State(alpha, fill, stroke, lineWidth, align, baseline, smoothing, bold, g.getClip()));
  }

  private final Deque<AffineTransform> stackTransform = new ArrayDeque<>();

  public void restore() {
    if (stackTransform.isEmpty()) return;
    g.setTransform(stackTransform.pop());
    State s = states.pop();
    alpha = s.alpha; fill = s.fill; stroke = s.stroke; lineWidth = s.lw;
    align = s.align; baseline = s.baseline; smoothing = s.smoothing; bold = s.bold;
    g.setClip(s.clip);
    applyAlpha();
    paint = color(fill);
    g.setStroke(new BasicStroke((float) lineWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
  }

  public void translate(double x, double y) { g.translate(x, y); }
  public void rotate(double a) { g.rotate(a); }
  public void scale(double x, double y) { g.scale(x, y); }

  public void reset(double sx, double sy) {
    g.setTransform(new AffineTransform(sx, 0, 0, sy, 0, 0));
    alpha = 1; fill = "#000000"; stroke = "#000000"; lineWidth = 1;
    align = "left"; baseline = "top"; smoothing = false; bold = false;
    stackTransform.clear(); states.clear();
    g.setClip(null);
    applyAlpha();
    paint = color(fill);
    g.setStroke(new BasicStroke(1f));
  }

  /* ----------------------------------------------------------------- paint */
  public void setAlpha(double a) {
    a = clamp01(a);
    if (Math.abs(a - alpha) < 0.0005) return;
    alpha = a;
    applyAlpha();
  }

  private void applyAlpha() {
    if (g == null) return;
    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp01(alpha)));
  }

  private static double clamp01(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

  public void setFill(String c) { fill = c; paint = color(c); }
  public void setStroke(String c) { stroke = c; }
  public void setLineWidth(double w) {
    lineWidth = w;
    g.setStroke(new BasicStroke((float) w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
  }

  public void setSmoothing(boolean on) {
    if (smoothing == on) return;
    smoothing = on;
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, on
        ? RenderingHints.VALUE_INTERPOLATION_BILINEAR
        : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  }

  public void setAlign(String a) { align = a; }
  public void setBaseline(String b) { baseline = b; }
  public Font font(double size, boolean isBold) {
    int px = Math.max(1, (int) Math.round(size));
    long key = ((long) px << 33) ^ ((long) fontFamily.hashCode() << 1) ^ (isBold ? 1 : 0);
    Font f = FONTS.get(key);
    if (f == null) {
      f = new Font(fontFamily, isBold ? Font.BOLD : Font.PLAIN, px);
      FONTS.put(key, f);
    }
    return f;
  }

  private FontMetrics metrics(double size, boolean isBold) {
    int px = Math.max(1, (int) Math.round(size));
    long key = ((long) px << 33) ^ ((long) fontFamily.hashCode() << 1) ^ (isBold ? 1 : 0);
    FontMetrics m = metrics.get(key);
    if (m == null) { m = g.getFontMetrics(font(size, isBold)); metrics.put(key, m); }
    return m;
  }

  public void setFont(double size, boolean isBold) { g.setFont(font(size, isBold)); bold = isBold; }

  /* ----------------------------------------------------------------- shapes */
  public void beginPath() { path = new Path2D.Double(); }
  public void moveTo(double x, double y) { path.moveTo(x, y); }
  public void lineTo(double x, double y) { path.lineTo(x, y); }
  public void quadTo(double cx, double cy, double x, double y) { path.quadTo(cx, cy, x, y); }
  public void closePath() { path.closePath(); }
  public void rect(double x, double y, double w, double h) { path.append(new Rectangle2D.Double(x, y, w, h), false); }
  public void ellipse(double cx, double cy, double rx, double ry) {
    path.append(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2), false);
  }
  public void arc(double cx, double cy, double r, double from, double to) {
    path.append(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2,
        -Math.toDegrees(from), -Math.toDegrees(to - from), Arc2D.OPEN), false);
  }
  public void circle(double cx, double cy, double r) { ellipse(cx, cy, r, r); }

  public void fill() { g.setPaint(paint); g.fill(path); }
  public void strokePath() { g.setColor(color(stroke)); g.draw(path); }
  public void clip() { g.clip(path); }

  public void fillRect(double x, double y, double w, double h) {
    if (paint instanceof Color c) {
      g.setColor(c);
      g.fillRect((int) Math.round(x), (int) Math.round(y),
          (int) Math.round(w), (int) Math.round(h));
    } else {
      g.setPaint(paint);
      g.fill(new Rectangle2D.Double(x, y, w, h));
    }
  }

  public void strokeRect(double x, double y, double w, double h) {
    g.setColor(color(stroke));
    g.draw(new Rectangle2D.Double(x, y, w, h));
  }

  public void line(double x0, double y0, double x1, double y1) {
    g.setColor(color(stroke));
    g.draw(new Line2D.Double(x0, y0, x1, y1));
  }

  public void gradient(double x0, double y0, double x1, double y1, String... stops) {
    float[] fr = new float[stops.length / 2];
    Color[] cols = new Color[stops.length / 2];
    for (int i = 0; i < fr.length; i++) {
      fr[i] = Float.parseFloat(stops[i * 2]);
      cols[i] = color(stops[i * 2 + 1]);
    }
    if (fr.length == 0) return;
    if (fr.length == 1) { paint = cols[0]; return; }
    if (x0 == x1 && y0 == y1) { paint = cols[0]; return; }
    StringBuilder k = new StringBuilder(48).append(x0).append(',').append(y0).append(',')
        .append(x1).append(',').append(y1);
    for (String s : stops) k.append('|').append(s);
    String key = k.toString();
    Paint cached = GRADS.get(key);
    if (cached == null) {
      cached = new LinearGradientPaint((float) x0, (float) y0, (float) x1, (float) y1, fr, cols);
      GRADS.put(key, cached);
    }
    paint = cached;
  }

  /* ----------------------------------------------------------------- images */
  public void image(Image img, double dx, double dy) {
    if (img == null) return;
    g.drawImage(img, (int) Math.round(dx), (int) Math.round(dy), null);
  }

  public void image(Image img, double dx, double dy, double dw, double dh) {
    if (img == null) return;
    g.drawImage(img, (int) Math.round(dx), (int) Math.round(dy),
        (int) Math.round(dw), (int) Math.round(dh), null);
  }

  public void image(Image img, double sx, double sy, double sw, double sh,
                    double dx, double dy, double dw, double dh) {
    if (img == null) return;
    g.drawImage(img, (int) Math.round(dx), (int) Math.round(dy),
        (int) Math.round(dx + dw), (int) Math.round(dy + dh),
        (int) Math.round(sx), (int) Math.round(sy),
        (int) Math.round(sx + sw), (int) Math.round(sy + sh), null);
  }

  /* ------------------------------------------------------------------- text */
  public double measure(String text, double size, boolean isBold) {
    return metrics(size, isBold).stringWidth(text == null ? "" : text);
  }

  public double measure(String text, double size) { return measure(text, size, bold); }

  public void text(String text, double x, double y, double size, boolean isBold) {
    if (text == null) return;
    FontMetrics fm = metrics(size, isBold);
    g.setFont(font(size, isBold));
    double tx = x;
    if ("center".equals(align)) tx = x - fm.stringWidth(text) / 2.0;
    else if ("right".equals(align) || "end".equals(align)) tx = x - fm.stringWidth(text);
    double ty = y;
    if ("top".equals(baseline)) ty = y + fm.getAscent();
    else if ("middle".equals(baseline)) ty = y + fm.getAscent() / 2.0 - fm.getDescent() / 2.0;
    g.setPaint(paint);
    g.drawString(text, (float) tx, (float) ty);
  }

  public void text(String text, double x, double y) { text(text, x, y, 9, false); }

  /* ----------------------------------------------------------------- colors */
  public static Color color(String c) {
    if (c == null) return Color.BLACK;
    c = c.trim();
    Color hit = COLORS.get(c);
    if (hit != null) return hit;
    Color made = parseColor(c);
    if (COLORS.size() < 4096) COLORS.put(c, made);
    return made;
  }

  private static Color parseColor(String c) {
    try {
      if (c.startsWith("#")) {
        String h = c.substring(1);
        if (h.length() == 3) {
          h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        }
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int gg = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        int a = h.length() >= 8 ? Integer.parseInt(h.substring(6, 8), 16) : 255;
        return new Color(r, gg, b, a);
      }
      if (c.startsWith("rgba") || c.startsWith("rgb")) {
        int i = c.indexOf('(');
        String[] p = c.substring(i + 1, c.length() - 1).split(",");
        int r = (int) Double.parseDouble(p[0].trim());
        int gg = (int) Double.parseDouble(p[1].trim());
        int b = (int) Double.parseDouble(p[2].trim());
        int a = p.length > 3 ? (int) (Double.parseDouble(p[3].trim()) * 255) : 255;
        return new Color(clampI(r), clampI(gg), clampI(b), clampI(a));
      }
      return Color.decode(c);
    } catch (Exception e) {
      return Color.MAGENTA;
    }
  }

  private static int clampI(int v) { return v < 0 ? 0 : Math.min(v, 255); }

  public static BufferedImage newImage(int w, int h) {
    return new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
  }
}
