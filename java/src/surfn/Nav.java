package surfn;

import java.util.*;

/** A* over the arena tiles, used by the rival riders (same smoothing as the web build). */
public final class Nav {
  private static final int[][] DIRS = {
      {-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
  private static final double[] STEP = {1, 1, 1, 1, Math.sqrt(2), Math.sqrt(2), Math.sqrt(2), Math.sqrt(2)};

  private final MapData map;
  public final int w, h;
  private final boolean[] walk;
  private final double[] g;
  private final int[] came;
  private final int[] seen;
  private final int[] closed;
  private int gen;

  public Nav(MapData map) {
    this.map = map;
    w = map.w;
    h = map.h;
    walk = new boolean[w * h];
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        walk[y * w + x] = !map.isSolid(x + 0.5, y + 0.5);
      }
    }
    g = new double[w * h];
    came = new int[w * h];
    seen = new int[w * h];
    closed = new int[w * h];
  }

  public boolean walkable(int x, int y) {
    if (x < 0 || y < 0 || x >= w || y >= h) return false;
    return walk[y * w + x];
  }

  private int[] nearest(int x, int y) {
    if (walkable(x, y)) return new int[]{x, y};
    for (int r = 1; r <= 4; r++) {
      for (int dy = -r; dy <= r; dy++) {
        for (int dx = -r; dx <= r; dx++) {
          if (Math.abs(dx) != r && Math.abs(dy) != r) continue;
          if (walkable(x + dx, y + dy)) return new int[]{x + dx, y + dy};
        }
      }
    }
    return null;
  }

  public boolean lineWalkable(double x0, double y0, double x1, double y1) {
    double d = Math.hypot(x1 - x0, y1 - y0);
    int steps = Math.max(1, (int) Math.ceil(d / 0.22));
    for (int i = 0; i <= steps; i++) {
      double t = i / (double) steps;
      if (map.isSolid(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)) return false;
    }
    return true;
  }

  public List<double[]> findPath(double sx, double sy, double tx, double ty) {
    List<double[]> out = new ArrayList<>();
    int[] start = nearest((int) Math.floor(sx), (int) Math.floor(sy));
    int[] goal = nearest((int) Math.floor(tx), (int) Math.floor(ty));
    if (start == null || goal == null) return out;
    if (start[0] == goal[0] && start[1] == goal[1]) {
      out.add(new double[]{tx, ty});
      return out;
    }
    int size = w * h;
    int startI = start[1] * w + start[0], goalI = goal[1] * w + goal[0];
    int g2 = (++gen >>> 0);
    if (g2 == 0) g2 = gen = 1;
    PriorityQueue<long[]> open = new PriorityQueue<>(Comparator.comparingDouble(a -> Double.longBitsToDouble(a[1])));
    g[startI] = 0;
    seen[startI] = g2;
    came[startI] = -1;
    open.add(new long[]{startI, Double.doubleToLongBits(0)});
    boolean found = false;
    int guard = 0;
    while (!open.isEmpty() && guard++ < size * 4) {
      int cur = (int) open.poll()[0];
      if (cur == goalI) { found = true; break; }
      if (closed[cur] == g2) continue;
      closed[cur] = g2;
      int cx = cur % w, cy = cur / w;
      for (int d = 0; d < DIRS.length; d++) {
        int nx = cx + DIRS[d][0], ny = cy + DIRS[d][1];
        if (!walkable(nx, ny)) continue;
        if (DIRS[d][0] != 0 && DIRS[d][1] != 0
            && (!walkable(cx + DIRS[d][0], cy) || !walkable(cx, cy + DIRS[d][1]))) continue;
        int ni = ny * w + nx;
        if (closed[ni] == g2) continue;
        double ng = g[cur] + STEP[d];
        if (seen[ni] == g2 && ng >= g[ni]) continue;
        seen[ni] = g2;
        g[ni] = ng;
        came[ni] = cur;
        int hx = Math.abs(nx - goal[0]), hy = Math.abs(ny - goal[1]);
        double hcost = Math.max(hx, hy) + (Math.sqrt(2) - 1) * Math.min(hx, hy);
        open.add(new long[]{ni, Double.doubleToLongBits(ng + hcost * 1.02)});
      }
    }
    if (!found) return out;

    List<double[]> raw = new ArrayList<>();
    int n = goalI;
    while (n != -1 && n != startI) {
      raw.add(new double[]{(n % w) + 0.5, (n / w) + 0.5});
      n = came[n];
    }
    Collections.reverse(raw);
    raw.add(new double[]{goal[0] + 0.5, goal[1] + 0.5});

    double[] from = {sx, sy};
    int i = 0;
    while (i < raw.size()) {
      int j = raw.size() - 1;
      while (j > i && !lineWalkable(from[0], from[1], raw.get(j)[0], raw.get(j)[1])) j--;
      out.add(raw.get(j));
      from = raw.get(j);
      i = j + 1;
    }
    return out;
  }
}
