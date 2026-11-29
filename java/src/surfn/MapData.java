package surfn;

import java.util.*;

/** One arena: the same generated grid, gates, relics, props and theme art. */
public final class MapData {
  public final String id, name, theme;
  public final int w, h;
  public final String[] rows;
  public final List<Map<String, Object>> props = new ArrayList<>();
  public final List<double[]> gates = new ArrayList<>();
  public final List<double[]> relics = new ArrayList<>();
  public final List<String> relicIds = new ArrayList<>();
  public final List<double[]> solidProps = new ArrayList<>();
  public final List<Map<String, Object>> pois = new ArrayList<>();
  public final List<Map<String, Object>> labels = new ArrayList<>();
  public final List<double[]> landmarks = new ArrayList<>();
  public final List<String> landmarkKinds = new ArrayList<>();
  public double spawnX, spawnY;
  public Map<String, Object> themeDef;
  public Nav nav;
  public String weather = "sun";

  public MapData(Map<String, Object> raw) {
    id = Json.str(raw, "id");
    name = Json.str(raw, "name", id);
    theme = Json.str(raw, "theme", "pool");
    w = Json.i(raw, "w", 40);
    h = Json.i(raw, "h", 40);
    List<Object> r = Json.list(raw, "rows");
    rows = new String[Math.max(1, r.size())];
    for (int i = 0; i < rows.length; i++) {
      Object o = r.get(i);
      // exported grids are arrays of one-character strings; older ones are strings
      if (o instanceof List<?> l) {
        StringBuilder sb = new StringBuilder(l.size());
        for (Object c : l) {
          String v = String.valueOf(c);
          sb.append(v.isEmpty() ? '?' : v.charAt(0));
        }
        rows[i] = sb.toString();
      } else {
        rows[i] = String.valueOf(o);
      }
    }
    for (Object o : Json.list(raw, "props")) props.add(Json.obj(o));
    for (Object o : Json.list(raw, "gates")) {
      Map<String, Object> g = Json.obj(o);
      gates.add(new double[]{Json.num(g, "x", 0), Json.num(g, "y", 0)});
    }
    for (Object o : Json.list(raw, "relics")) {
      Map<String, Object> g = Json.obj(o);
      relics.add(new double[]{Json.num(g, "x", 0), Json.num(g, "y", 0)});
      relicIds.add(Json.str(g, "id", "cd"));
    }
    Map<String, Object> sp = Json.obj(raw, "spawn");
    spawnX = Json.num(sp, "x", w / 2.0);
    spawnY = Json.num(sp, "y", h / 2.0);
    for (Object o : Json.list(raw, "pois")) pois.add(Json.obj(o));
    for (Object o : Json.list(raw, "labels")) labels.add(Json.obj(o));
    themeDef = Data.theme(theme);
    weather = Json.str(raw, "weather", "sun");

    for (Map<String, Object> p : props) {
      if (Json.bool(p, "solid", false)) {
        solidProps.add(new double[]{Json.num(p, "gx", 0), Json.num(p, "gy", 0), 0.42});
      }
    }
    shapeLagoon();
    fixLayout();
  }

  /**
   * Level dressing: every arena gets a lagoon ring, shallow rim and a handful
   * of small sand islands carrying landmarks, so races weave through water
   * instead of a flat plaza.
   */
  private void shapeLagoon() {
    if (w < 20 || h < 20) return;
    char[][] g = new char[h][w];
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) g[y][x] = at(x, y);
    int cx = w / 2, cy = h / 2;
    double rx = w * 0.31, ry = h * 0.31;
    for (int y = 2; y < h - 2; y++) {
      for (int x = 2; x < w - 2; x++) {
        if (g[y][x] == 'X') continue;
        if (Math.hypot(x - spawnX, y - spawnY) < 4) continue;
        double d = Math.hypot((x - cx) / rx, (y - cy) / ry);
        double n = hash(x * 13 + 3, y * 7 + 11);
        if (d > 0.9 && d < 1.35 && n > 0.2) {
          g[y][x] = (d < 0.99 || d > 1.28) ? 'w' : 'W';
        }
      }
    }
    // small islands on the ring, each with something worth looking at
    String[] kinds = {"lighthouse", "wreck", "hut", "tower"};
    for (int i = 0; i < kinds.length; i++) {
      double a = Math.PI * 2 * i / kinds.length + 0.6;
      int ix = (int) Math.round(cx + Math.cos(a) * rx * 1.12);
      int iy = (int) Math.round(cy + Math.sin(a) * ry * 1.12);
      if (ix < 4 || iy < 4 || ix >= w - 4 || iy >= h - 4) continue;
      for (int dy = -2; dy <= 2; dy++) {
        for (int dx = -2; dx <= 2; dx++) {
          if (Math.abs(dx) + Math.abs(dy) > 3) continue;
          g[iy + dy][ix + dx] = (Math.abs(dx) == 2 || Math.abs(dy) == 2) ? 'w' : '.';
        }
      }
      g[iy][ix] = '.';
      landmarks.add(new double[]{ix + 0.5, iy + 0.5});
      landmarkKinds.add(kinds[i]);
      // palms and beach furniture so the island reads as a place
      props.add(new LinkedHashMap<>(Map.of("kind", "tree_palm", "gx", (double) (ix + 1),
          "gy", (double) (iy + 1), "flip", false, "solid", true)));
      props.add(new LinkedHashMap<>(Map.of("kind", i == 0 ? "tiki" : "hammock",
          "gx", (double) (ix - 1), "gy", (double) (iy), "flip", true, "solid", false)));
    }
    for (int y = 0; y < h; y++) rows[y] = new String(g[y]);
  }

  private static double hash(int x, int y) {
    double n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
    return n - Math.floor(n);
  }

  /**
   * Level-design pass: the generated arenas occasionally spawn the player in a
   * sealed pocket, put gates inside a wall or stack gates on the same tile.
   * Clear the spawn, drop one-tile wall pillars, flood-fill the walkable area
   * and move anything unreachable (or too tightly clustered) onto open ground.
   */
  private void fixLayout() {
    if (w < 5 || h < 5) return;
    char[][] g = new char[h][w];
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) g[y][x] = at(x, y);

    int sx = Math.max(1, Math.min(w - 2, (int) Math.floor(spawnX)));
    int sy = Math.max(1, Math.min(h - 2, (int) Math.floor(spawnY)));

    // clear a little plaza so the run never starts wedged against a cliff
    for (int dy = -2; dy <= 2; dy++) {
      for (int dx = -2; dx <= 2; dx++) {
        int x = sx + dx, y = sy + dy;
        if (x > 0 && y > 0 && x < w - 1 && y < h - 1 && g[y][x] == 'X') g[y][x] = '.';
      }
    }
    // single-pixel pillars read as visual noise and snag the board
    for (int y = 1; y < h - 1; y++) {
      for (int x = 1; x < w - 1; x++) {
        if (g[y][x] != 'X') continue;
        int n = 0;
        if (g[y][x + 1] == 'X') n++;
        if (g[y][x - 1] == 'X') n++;
        if (g[y + 1][x] == 'X') n++;
        if (g[y - 1][x] == 'X') n++;
        if (n <= 1) g[y][x] = '.';
      }
    }

    boolean[][] reach = new boolean[h][w];
    ArrayDeque<int[]> q = new ArrayDeque<>();
    q.add(new int[]{sx, sy});
    reach[sy][sx] = true;
    List<int[]> open = new ArrayList<>();
    while (!q.isEmpty()) {
      int[] c = q.poll();
      open.add(c);
      int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
      for (int[] d : dirs) {
        int nx = c[0] + d[0], ny = c[1] + d[1];
        if (nx < 1 || ny < 1 || nx >= w - 1 || ny >= h - 1) continue;
        if (reach[ny][nx] || g[ny][nx] == 'X') continue;
        reach[ny][nx] = true;
        q.add(new int[]{nx, ny});
      }
    }

    List<double[]> placed = new ArrayList<>();
    for (double[] gate : gates) {
      int gx = (int) Math.floor(gate[0]), gy = (int) Math.floor(gate[1]);
      boolean ok = gx > 0 && gy > 0 && gx < w - 1 && gy < h - 1 && reach[gy][gx];
      if (ok) {
        for (double[] other : placed) {
          if (Math.hypot(other[0] - gx, other[1] - gy) < 5) { ok = false; break; }
        }
      }
      if (!ok) {
        int[] spot = pickOpen(open, placed, 6);
        gate[0] = spot[0] + 0.5;
        gate[1] = spot[1] + 0.5;
      }
      placed.add(gate);
    }
    for (double[] rel : relics) {
      int rx = (int) Math.floor(rel[0]), ry = (int) Math.floor(rel[1]);
      if (rx < 1 || ry < 1 || rx >= w - 1 || ry >= h - 1 || !reach[ry][rx]) {
        int[] spot = pickOpen(open, placed, 0);
        rel[0] = spot[0] + 0.5;
        rel[1] = spot[1] + 0.5;
      }
    }

    // spawn must stay on dry land: step outward from the plaza to sand
    if (g[sy][sx] == 'W' || g[sy][sx] == 'w') {
      outer:
      for (int r = 1; r < 10; r++) {
        for (int dy = -r; dy <= r; dy++) {
          for (int dx = -r; dx <= r; dx++) {
            int x = sx + dx, y = sy + dy;
            if (x < 1 || y < 1 || x >= w - 1 || y >= h - 1) continue;
            if (g[y][x] != 'W' && g[y][x] != 'w' && g[y][x] != 'X') {
              sx = x; sy = y;
              break outer;
            }
          }
        }
      }
    }
    for (int y = 0; y < h; y++) rows[y] = new String(g[y]);
    spawnX = sx + 0.5;
    spawnY = sy + 0.5;
  }

  private int[] pickOpen(List<int[]> open, List<double[]> avoid, double minDist) {
    if (open.isEmpty()) return new int[]{w / 2, h / 2};
    int[] best = open.get(0);
    double bestScore = -1;
    for (int i = 0; i < 220; i++) {
      int[] c = open.get((int) (Math.random() * open.size()));
      double min = 999;
      for (double[] a : avoid) min = Math.min(min, Math.hypot(a[0] - c[0], a[1] - c[1]));
      if (min >= minDist) return c;
      if (min > bestScore) { bestScore = min; best = c; }
    }
    return best;
  }

  public char at(double x, double y) {
    int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
    return at(ix, iy);
  }

  public char at(int x, int y) {
    if (y < 0 || y >= rows.length) return 'X';
    String row = rows[y];
    if (x < 0 || x >= row.length()) return 'X';
    return row.charAt(x);
  }

  public boolean isWall(double x, double y) { return at(x, y) == 'X'; }
  public boolean isWater(double x, double y) {
    char c = at(x, y);
    return c == 'W' || c == 'w';
  }
  public boolean isRamp(double x, double y) {
    char c = at(x, y);
    return c == 'R' || c == 'M';
  }

  public boolean isSolid(double x, double y) {
    if (isWall(x, y)) return true;
    for (double[] p : solidProps) {
      double dx = p[0] + 0.5 - x, dy = p[1] + 0.5 - y;
      if (Math.hypot(dx, dy) < p[2]) return true;
    }
    return false;
  }

  public Nav nav() {
    if (nav == null) nav = new Nav(this);
    return nav;
  }

  public double[] gate(int i) {
    if (gates.isEmpty()) return new double[]{w / 2.0, h / 2.0};
    return gates.get(Math.floorMod(i, gates.size()));
  }
}
