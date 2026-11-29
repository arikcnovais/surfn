package surfn;

import java.util.*;

/** Arcade surf physics for Zel and his rivals: carving, turbo, ollies, tricks, AI. */
public final class Rider {
  public static final double ACCEL = 56, GRAV = 690;

  public static final Map<String, String> RIVAL_TINT = Map.of(
      "zel", "#ffe066", "roxo", "#b07cff", "verde", "#7ee081", "dourado", "#ffd24d",
      "sombra", "#ff5a5f", "gelo", "#d7dde3", "azul", "#5fb3ff", "rosa", "#ff8fc7",
      "lenda", "#e6cf8e");

  private static final Map<String, String> AI_STYLE = Map.of(
      "zel", "line", "roxo", "hunter", "sombra", "hunter", "dourado", "line",
      "verde", "collector", "azul", "collector", "gelo", "line", "rosa", "steady");

  public String name = "Zel", variant = "zel";
  public boolean isPlayer, legend, ally, teamPlayer;
  public int ai;
  public double speedMul = 1, scoreMul = 1;
  public String style;
  public MapData map;
  public Nav nav;

  public double x, y, vx, vy, z, vz, airT, lean, anim, t, turbo, boostT, jumpCd, rampCd, lockT;
  public boolean air, wipe, wet;
  public Map<String, Object> trick, lastTrick;
  public double comboT, score, topSpeed, flash, aiT, aiWander, aiRelicT, aiEscapeT, gateCd, gateT, contestT, stuckT, sprayT;
  public int combo, gates, relics, pipas, waves, bails, bestCombo, gateIdx = -1, gateDir;
  public double aiDirX, aiDirY, aiBoostT;
  public double[] gatePos;
  public List<double[]> aiPath = new ArrayList<>();
  public double aiPathT;
  public String aiKey = "", dirName = "down", reason = "", contestKey = "";
  public double[] aiTarget, aiRelic, aiEscape;
  public Map<String, Object> landedTrick;
  public boolean justLaunched;

  public Rider(MapData map, Map<String, Object> opts) {
    name = Json.str(opts, "name", "Zel");
    variant = Json.str(opts, "variant", "zel");
    isPlayer = Json.bool(opts, "isPlayer", false);
    ai = Json.i(opts, "ai", 0);
    speedMul = Json.num(opts, "speedMul", 1);
    scoreMul = Json.num(opts, "scoreMul", 1);
    style = AI_STYLE.getOrDefault(variant, "steady");
    reset(map, Json.num(opts, "x", map.spawnX), Json.num(opts, "y", map.spawnY));
  }

  public void reset(MapData map, double x, double y) {
    this.map = map;
    nav = map.nav();
    aiPath = new ArrayList<>();
    aiPathT = 0; aiKey = ""; aiBoostT = 0;
    this.x = x + 0.5; this.y = y + 0.5;
    vx = vy = 0; z = 0; vz = 0; air = false; airT = 0; lean = 0;
    anim = Fx.rand(0, 4); t = 0; turbo = 45; boostT = 0; jumpCd = 0; rampCd = 0; lockT = 0;
    trick = null; lastTrick = null; combo = 0; comboT = 0; score = 0;
    gates = 0; relics = 0; pipas = 0; waves = 0; bails = 0; bestCombo = 0; topSpeed = 0;
    wipe = false; flash = 0; aiT = 0; aiWander = 0; aiRelicT = 0; aiEscapeT = 0;
    gatePos = null; gateIdx = -1; gateDir = ai % 2 == 0 ? 1 : -1; gateCd = 0; gateT = 0;
    contestT = 0; contestKey = ""; stuckT = 0; sprayT = 0; dirName = "down"; wet = false;
    aiPathT = (ai * 0.31) % 0.45;
  }

  public double speed() { return Math.hypot(vx, vy); }

  public String dirNameFor(double vx, double vy) {
    double sx = (vx - vy) * 24, sy = (vx + vy) * 12;
    if (Math.hypot(sx, sy) < 0.3) return dirName;
    if (Math.abs(sx) > Math.abs(sy) * 1.35) return sx > 0 ? "right" : "left";
    if (Math.abs(sy) > Math.abs(sx) * 1.35) return sy > 0 ? "down" : "up";
    return dirName;
  }

  public void launch(double power) {
    if (air) return;
    air = true; z = 1; vz = (250 + speed() * 9) * power; airT = 0; rampCd = 0.55;
  }

  public boolean ollie() {
    if (air || jumpCd > 0) return false;
    air = true; z = 1; vz = 215; jumpCd = 0.28;
    return true;
  }

  public Map<String, Object> doTrick(String key) {
    if (!air || trick != null) return null;
    Map<String, Object> def = Json.obj(Json.obj(Data.story, "TRICKS"), key);
    if (def.isEmpty()) return null;
    trick = new LinkedHashMap<>(def);
    trick.put("id", key);
    trick.put("t", 0.0);
    return trick;
  }

  public void addScore(double n) { score += n * scoreMul; }

  public void comboUp() {
    combo = Math.min(9, combo + 1);
    comboT = 5.5;
    bestCombo = Math.max(bestCombo, combo);
  }

  public void bail(String why) {
    if (lockT > 0) return;
    lockT = 1.05; wipe = true; bails++; combo = 0;
    vx *= 0.12; vy *= 0.12; trick = null; air = false; z = 0; vz = 0; flash = 1; reason = why;
  }

  public boolean startBoost() {
    if (boostT > 0.2 || turbo < 12) return false;
    boostT = 1.2; turbo -= 9;
    return true;
  }

  public interface Env {
    MapData map();
    Sea sea();
    double inX();
    double inY();
    default boolean canControl() { return true; }
    default void onBail(String why) {}
    default void onTrick(Map<String, Object> tr, double pts, int combo) {}
    default void onLand(Rider r) {}
  }

  /* ---------------------------------------------------------------- physics */
  public void update(double dt, Env env) {
    MapData map = env.map();
    this.map = map;
    if (nav == null) nav = map.nav();
    t += dt;
    anim += dt * Math.min(7.5, 2.6 + speed() * 0.3);
    boostT = Math.max(0, boostT - dt);
    jumpCd = Math.max(0, jumpCd - dt);
    rampCd = Math.max(0, rampCd - dt);
    lockT = Math.max(0, lockT - dt);
    flash = Math.max(0, flash - dt * 2.6);
    if (comboT > 0) {
      comboT -= dt;
      if (comboT <= 0) combo = 0;
    }
    boolean controllable = env.canControl() && lockT <= 0;
    char tile = map.at(x, y);
    wet = tile == 'W' || tile == 'w';

    double[] f = env.sea() == null ? new double[]{0, 0} : env.sea().forceAt(x, y);
    vx += f[0] * dt;
    vy += f[1] * dt;

    if (controllable) {
      double ix = env.inX(), iy = env.inY();
      double il = Math.hypot(ix, iy);
      if (il > 0.05) {
        double nx = ix / il, ny = iy / il;
        boolean ice = tile == 'I';
        vx += nx * ACCEL * dt * (ice ? 0.6 : 1) * (air ? 0.55 : 1);
        vy += ny * ACCEL * dt * (ice ? 0.6 : 1) * (air ? 0.55 : 1);
        double sp = speed();
        if (sp > 3.5 && !air) {
          double va = Math.atan2(vy, vx), ia = Math.atan2(ny, nx);
          double diff = Math.abs(((ia - va + Math.PI * 3) % (Math.PI * 2)) - Math.PI);
          if (diff > 0.75) {
            turbo = Fx.clamp(turbo + 24 * dt, 0, 100);
            lean = Fx.clamp(lean + (diff - 0.7) * dt * 3.2, -0.42, 0.42);
          } else lean *= 1 - dt * 4;
          // carving keeps momentum and slingshots you out of a hard turn
          if (diff > 1.5 && sp > 5 && !air) { vx *= 1 + 0.42 * dt; vy *= 1 + 0.42 * dt; }
        }
        sprayT += dt;
      } else {
        lean *= 1 - Math.min(1, dt * 5);
        // low rolling resistance: the board keeps gliding instead of stalling
        double drag = tile == 'I' ? 0.25 : 0.85;
        vx *= Math.exp(-drag * dt);
        vy *= Math.exp(-drag * dt);
      }
      if (boostT > 0 && speed() > 0.1) { vx *= 1 + 3.6 * dt; vy *= 1 + 3.6 * dt; }
    } else if (lockT <= 0) {
      vx *= Math.exp(-2.6 * dt);
      vy *= Math.exp(-2.6 * dt);
    }

    double top = baseTop(tile) * speedMul * (boostT > 0 ? 1.95 : 1);
    double sp = speed();
    if (sp > top) { vx *= top / sp; vy *= top / sp; }
    topSpeed = Math.max(topSpeed, speed());
    if (isPlayer) {
      if (boostT > 0) turbo = Fx.clamp(turbo - dt * 26, 0, 100);
      else turbo = Fx.clamp(turbo + dt * 8, 0, 100);
    }

    if (!air && rampCd <= 0 && map.isRamp(x, y) && speed() > 4.4) {
      launch(1);
      if (isPlayer) justLaunched = true;
    }

    if (air) {
      airT += dt;
      z += vz * dt;
      vz -= GRAV * dt;
      if (z <= 0) land(env);
    }

    move(map, dt);
    dirName = dirNameFor(vx, vy);

    for (double[] pr : map.solidProps) {
      double dx = x - (pr[0] + 0.5), dy = y - (pr[1] + 0.5);
      double d = Math.hypot(dx, dy);
      if (d < 0.68) {
        if (speed() > 10.5 && lockT <= 0) {
          bail("crate");
          env.onBail("crate");
        }
        double push = (0.68 - d) / Math.max(0.01, d);
        x += dx * push; y += dy * push;
        vx *= 0.82; vy *= 0.82;
      }
    }
    stuckT = speed() < 0.8 ? stuckT + dt : 0;
  }

  public static double baseTop(char tile) {
    return switch (tile) {
      case 'I' -> 12.5;
      case 'D', 'd' -> 8.2;
      case 'G' -> 8.6;
      case 'P', 'S' -> 7.4;
      case 'w' -> 9.2;
      case 'W' -> 10.2;
      default -> 8.2;
    };
  }

  public void move(MapData map, double dt) {
    double r = 0.34;
    double travel = speed() * dt;
    int steps = Math.max(1, (int) Math.ceil(travel / 0.16));
    double sdt = dt / steps;
    for (int s = 0; s < steps; s++) {
      boolean bx = false, by = false;
      double nx = x + vx * sdt;
      if (!map.isSolid(nx + Math.signum(vx) * r, y)) x = nx;
      else { vx = 0; bx = true; }
      double ny = y + vy * sdt;
      if (!map.isSolid(x, ny + Math.signum(vy) * r)) y = ny;
      else { vy = 0; by = true; }
      if (bx && by) break;
    }
    x = Fx.clamp(x, 0.6, map.w - 1.6);
    y = Fx.clamp(y, 0.6, map.h - 1.6);
  }

  public void land(Env env) {
    z = 0; vz = 0; air = false;
    Map<String, Object> tr = trick;
    trick = null;
    if (tr != null) {
      double dur = Json.num(tr, "dur", 0.2), tt = Json.num(tr, "t", 0);
      if (dur - tt > 0.09) {
        bail("trick");
        env.onBail("trick");
      } else {
        comboUp();
        double pts = Json.num(tr, "points", 0) * combo;
        addScore(pts);
        turbo = Fx.clamp(turbo + 10, 0, 100);
        landedTrick = Json.map("name", Json.str(tr, "name"), "points", pts,
            "combo", combo, "color", Json.str(tr, "color"));
        env.onTrick(tr, pts, combo);
      }
    }
    // landing pump: a clean touchdown keeps the flow going
    if (speed() > 5.5 && lockT <= 0) boostT = Math.max(boostT, 0.3);
    env.onLand(this);
  }

  /* ------------------------------------------------------------- race gates */
  public double[] pickGate(Map<String, Object> run, double[] skip, double minDist) {
    List<double[]> gates = map.gates;
    if (gates.isEmpty()) { gatePos = null; return null; }
    if (gateIdx < 0) {
      double best = Double.MAX_VALUE;
      int bi = 0;
      for (int i = 0; i < gates.size(); i++) {
        double d = Math.hypot(gates.get(i)[0] - x, gates.get(i)[1] - y);
        if (d < best) { best = d; bi = i; }
      }
      gateIdx = bi;
    }
    int dir = gateDir == 0 ? 1 : gateDir;
    for (int k = 1; k <= gates.size(); k++) {
      int i = Math.floorMod(gateIdx + dir * k, gates.size());
      double[] g = gates.get(i);
      if (skip != null && g[0] == skip[0] && g[1] == skip[1]) continue;
      if (Math.hypot(g[0] - x, g[1] - y) < minDist) continue;
      gateIdx = i;
      gatePos = new double[]{g[0], g[1]};
      aiPathT = 0; aiKey = "";
      return gatePos;
    }
    gatePos = null;
    return null;
  }

  public double[] raceTarget(Map<String, Object> run) {
    if (gatePos == null) pickGate(run, null, 1.6);
    return gatePos;
  }

  public double bankGate(Map<String, Object> run, double[] gate) {
    gates++;
    comboUp();
    double pts = Math.round((110 + ai * 20) * Math.max(1, combo * 0.8));
    addScore(pts);
    turbo = Fx.clamp(turbo + 12, 0, 100);
    gateCd = style.equals("hunter") ? 1.2 : 1.6;
    pickGate(run, gate, 2.2);
    return pts;
  }

  /* --------------------------------------------------------------------- AI */
  public double[] think(double dt, MapData map, double[] target, Map<String, Object> world) {
    if (lockT > 0) return new double[]{0, 0};
    aiT -= dt; aiWander -= dt; aiEscapeT = Math.max(0, aiEscapeT - dt);

    contestT -= dt;
    if (contestT <= 0 && ai >= 2 && style.equals("hunter") && world != null
        && world.get("player") instanceof Rider pl && world.get("gatePos") instanceof double[] gp && !air) {
      contestT = 0.8 + Math.random() * 0.7;
      String key = gp[0] + "," + gp[1];
      double mine = Math.hypot(gp[0] - x, gp[1] - y);
      double theirs = Math.hypot(gp[0] - pl.x, gp[1] - pl.y);
      if (!key.equals(contestKey) && mine < 8 && mine < theirs - 0.7) {
        contestKey = key;
        contestT = 4.5 + Math.random() * 2.5;
        gatePos = new double[]{gp[0], gp[1]};
        for (int i = 0; i < map.gates.size(); i++) {
          if (map.gates.get(i)[0] == gp[0] && map.gates.get(i)[1] == gp[1]) { gateIdx = i; break; }
        }
        aiPathT = 0; aiKey = "";
        target = gatePos;
      }
    }

    aiRelicT -= dt;
    double[] relicTarget = null;
    List<Map<String, Object>> relics = worldRelics(world);
    if (!relics.isEmpty() && (AiGoal.isRelicGoal(world) ? ai >= 2 : style.equals("collector") && ai >= 3)) {
      if (aiRelicT <= 0 || aiRelic == null || Json.bool((Map<String, Object>) world.get("relicTaken"), "x", false)) {
        aiRelicT = 0.85 + Math.random() * 0.4;
        double best = Double.MAX_VALUE;
        double[] bestP = null;
        for (Map<String, Object> rel : relics) {
          if (Json.bool(rel, "taken", false)) continue;
          double dd = Math.pow(Json.num(rel, "x", 0) - x, 2) + Math.pow(Json.num(rel, "y", 0) - y, 2);
          if (dd < best) { best = dd; bestP = new double[]{Json.num(rel, "x", 0), Json.num(rel, "y", 0)}; }
        }
        aiRelic = bestP;
      }
      if (aiRelic != null) relicTarget = aiRelic;
    }

    Double txv = relicTarget != null ? relicTarget[0] : (target != null ? target[0] : null);
    Double tyv = relicTarget != null ? relicTarget[1] : (target != null ? target[1] : null);
    if (txv == null || (aiWander > 0 && relicTarget == null)) {
      if (aiTarget == null || aiWander <= 0) {
        double gx = 0, gy = 0;
        int tries = 0;
        do {
          gx = Fx.rand(2, map.w - 3);
          gy = Fx.rand(2, map.h - 3);
          tries++;
        } while (map.isSolid(gx, gy) && tries < 40);
        aiTarget = new double[]{gx, gy};
      }
      txv = aiTarget[0];
      tyv = aiTarget[1];
      if (Math.hypot(txv - x, tyv - y) < 1.2) aiWander = Fx.rand(0.4, 1.4);
    }
    double tx = txv, ty = tyv;
    aiPathT -= dt;
    String key = (int) Math.floor(tx) + "," + (int) Math.floor(ty);
    if (aiPathT <= 0 || !key.equals(aiKey)) {
      aiPath = nav.findPath(x, y, tx, ty);
      aiKey = key;
      aiPathT = Math.max(0.3, 0.72 - ai * 0.05 + Math.random() * 0.16);
    }
    while (!aiPath.isEmpty()) {
      double[] wp = aiPath.get(0);
      if (Math.hypot(wp[0] - x, wp[1] - y) < 0.7) aiPath.remove(0);
      else break;
    }
    if (!aiPath.isEmpty()) {
      if (ai >= 4 && aiPath.size() > 1 && nav.lineWalkable(x, y, aiPath.get(1)[0], aiPath.get(1)[1])) {
        aiPath.remove(0);
      }
      tx = aiPath.get(0)[0];
      ty = aiPath.get(0)[1];
    }
    double dx = tx - x, dy = ty - y;
    double d = Math.hypot(dx, dy);
    if (d == 0) d = 1;
    dx /= d; dy /= d;

    if (map.isSolid(x + dx * 1.25, y + dy * 1.25)) {
      double[][] options = {{-dy, dx}, {dy, -dx}, {-dx, -dy}};
      double[] best = options[0];
      double bestScore = 1e9;
      for (double[] o : options) {
        for (int k = 1; k <= 3; k++) {
          if (!map.isSolid(x + o[0] * k * 0.9, y + o[1] * k * 0.9)) {
            if (k < bestScore) { bestScore = k; best = o; }
            break;
          }
        }
      }
      dx = best[0]; dy = best[1];
    }

    if (stuckT > 0.55 && !air && aiEscapeT <= 0) {
      aiEscapeT = 0.6;
      aiEscape = Math.random() < 0.5 ? new double[]{-dy, dx} : new double[]{dy, -dx};
      aiPath = new ArrayList<>();
      aiPathT = 0;
    }
    if (aiEscapeT > 0 && aiEscape != null) { dx = aiEscape[0]; dy = aiEscape[1]; }

    aiBoostT = Math.max(0, aiBoostT - dt);
    double boostAt = ai >= 3 ? (style.equals("hunter") ? 26 : 32) : 40;
    if (!air && aiBoostT <= 0 && turbo > boostAt && d > 3.0
        && nav.lineWalkable(x, y, x + dx * 4.5, y + dy * 4.5) && startBoost()) {
      double styleBonus = ai >= 3 && style.equals("hunter") ? 0.7 : 0;
      aiBoostT = Math.max(0.9, 3.1 + Math.random() * 1.8 - ai * 0.22 - styleBonus);
    }

    double wobAmp = style.equals("line") ? 0.05 : style.equals("hunter") ? 0.08 : 0.11;
    double wob = Math.sin(t * (1.4 + ai * 0.1) + ai) * Math.max(0.03, wobAmp - ai * 0.007);
    double cs = Math.cos(wob), sn = Math.sin(wob);
    double rx = dx * cs - dy * sn, ry = dx * sn + dy * cs;

    if (air) {
      if (trick == null) {
        double landIn = (vz + Math.sqrt(Math.max(0, vz * vz + 2 * GRAV * z))) / GRAV;
        Map<String, Object> tricks = Json.obj(Data.story, "TRICKS");
        List<String> pool = new ArrayList<>();
        if (landIn > Json.num(Json.obj(tricks, "grab"), "dur", 0.22) + 0.12) pool.add("grab");
        if (landIn > Json.num(Json.obj(tricks, "spin"), "dur", 0.4) + 0.14) pool.add("spin");
        if (landIn > Json.num(Json.obj(tricks, "flip"), "dur", 0.52) + 0.16) pool.add("flip");
        if (!pool.isEmpty()) {
          double skill = Fx.clamp(0.28 + ai * 0.105, 0.28, 1);
          if (Math.random() < dt * (1.1 + ai * 0.38) * skill) {
            int span = Math.max(1, Math.min(pool.size(), 1 + (int) Math.floor(skill * pool.size())));
            doTrick(pool.get(Math.min(pool.size() - 1, (int) Math.floor(Math.random() * span))));
          }
        }
      }
      if (trick != null) trick.put("t", Json.num(trick, "t", 0) + dt);
    }
    return new double[]{rx, ry};
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> worldRelics(Map<String, Object> world) {
    List<Map<String, Object>> out = new ArrayList<>();
    if (world == null) return out;
    Object raw = world.get("relics");
    if (raw instanceof List<?> l) for (Object o : l) if (o instanceof Map) out.add((Map<String, Object>) o);
    return out;
  }

  private static final class AiGoal {
    static boolean isRelicGoal(Map<String, Object> world) {
      if (world == null) return false;
      Map<String, Object> def = Json.obj(world, "def");
      Map<String, Object> goal = Json.obj(def, "goal");
      return "relics".equals(Json.str(goal, "type"));
    }
  }

  /* ------------------------------------------------------------------- draw */
  public void draw(Painter p, Art art, double t, Fx.Camera cam, MapData map) {
    double wx = Iso.x(x, y), wy = Iso.y(x, y);
    double sx = Math.round(wx - (cam != null ? cam.x - Screen.VW / 2.0 - cam.ox : 0));
    double sy = Math.round(wy - (cam != null ? cam.y - Screen.VH / 2.0 - cam.oy : 0));
    String tint = RIVAL_TINT.getOrDefault(variant, "#ffe066");
    double frame = air ? Math.floor(t * 6) % 4 : anim;
    double hump = air ? z : 0;
    double rot = air && trick != null
        ? ("spin".equals(Json.str(trick, "id"))
            ? (Json.num(trick, "t", 0) / Json.num(trick, "dur", 1)) * Math.PI * 2
            : "flip".equals(Json.str(trick, "id")) ? Math.sin(Json.num(trick, "t", 0) * 18) * 0.5 : 0.2)
        : lean * 0.5;
    double squash = trick != null && "grab".equals(Json.str(trick, "id")) ? 0.82 : 1;
    double scale = 0.34;

    int gx0 = (int) Math.floor(x), gy0 = (int) Math.floor(y);
    List<int[]> waterTiles = new ArrayList<>();
    if (map != null) {
      for (int dy = -3; dy <= 3; dy++) {
        for (int dx = -3; dx <= 3; dx++) {
          if (map.isWater(gx0 + dx, gy0 + dy)) waterTiles.add(new int[]{gx0 + dx, gy0 + dy});
        }
      }
    }
    boolean onWater = map != null && map.isWater(gx0, gy0);
    if (!waterTiles.isEmpty() && !air) {
      // Mirror the rider into whatever water is actually on screen: the clip is
      // built from the water tiles' own diamonds, so no reflection bleeds onto
      // the beach the way the old screen-space bands did.
      int nearX = gx0, nearY = gy0;
      double best = 1e9;
      for (int[] wt : waterTiles) {
        double dd = Math.pow(wt[0] - x, 2) + Math.pow(wt[1] - y, 2);
        if (dd < best) { best = dd; nearX = wt[0]; nearY = wt[1]; }
      }
      double waterline = onWater ? sy + 2
          : (cam != null ? cam.sy(Iso.y(nearX, nearY)) : Iso.y(nearX, nearY)) - 2;
      double reflAlpha = onWater ? 0.34 : 0.22;
      p.save();
      p.beginPath();
      for (int[] wt : waterTiles) {
        double cx = cam != null ? cam.sx(Iso.x(wt[0], wt[1])) : Iso.x(wt[0], wt[1]);
        double cy = cam != null ? cam.sy(Iso.y(wt[0], wt[1])) : Iso.y(wt[0], wt[1]);
        // discard water diamonds that cannot intersect the mirror
        if (cx < sx - 56 || cx > sx + 56 || cy < waterline - 22 || cy > waterline + 36) continue;
        p.moveTo(cx, cy - 12);
        p.lineTo(cx + 24, cy);
        p.lineTo(cx, cy + 12);
        p.lineTo(cx - 24, cy);
        p.closePath();
      }
      p.clip();
      for (int b = 0; b < 5; b++) {
        p.save();
        p.beginPath();
        p.rect(sx - 46, waterline + b * 5, 92, 5);
        p.clip();
        p.translate(sx + Math.sin(t * 2.6 + b * 1.35 + x * 0.4) * (0.7 + b * 0.28),
            waterline);
        p.scale(1, -0.42);
        art.drawZel(p, 0, 0, dirName, frame, variant,
            new Art.O().scale(scale).alpha(reflAlpha * (1 - b * 0.15)));
        p.restore();
      }
      p.setAlpha(0.42);
      p.setStroke("rgba(226,255,250,0.75)");
      p.setLineWidth(1);
      p.beginPath();
      p.ellipse(sx, waterline + 1, 9 + Math.sin(t * 1.8 + x) * 2, 2.4);
      p.strokePath();
      p.restore();
      p.save();
      p.beginPath();
      p.rect(sx - 46, waterline, 92, onWater ? 26 : 18);
      p.clip();
      for (int b = 0; b < 5; b++) {
        p.save();
        p.beginPath();
        p.rect(sx - 46, waterline + b * 5, 92, 5);
        p.clip();
        p.translate(sx + Math.sin(t * 2.6 + b * 1.35 + x * 0.4) * (0.7 + b * 0.28),
            waterline);
        p.scale(1, -0.40);
        art.drawZel(p, 0, 0, dirName, frame, variant,
            new Art.O().scale(scale).alpha(reflAlpha * (1 - b * 0.15)));
        p.restore();
      }
      p.setAlpha(0.4);
      p.setStroke("rgba(226,255,250,0.75)");
      p.setLineWidth(1);
      p.beginPath();
      p.ellipse(sx, waterline + 1, 9 + Math.sin(t * 1.8 + x) * 2, 2.4);
      p.strokePath();
      p.restore();
      p.save();
      p.setStroke("rgba(223,246,255,0.7)");
      p.setLineWidth(1);
      for (int i = 0; i < 3; i++) {
        double k = (t * 0.85 + i / 3.0) % 1;
        p.setAlpha((1 - k) * 0.24);
        p.beginPath();
        p.ellipse(sx, sy + 3, 11 + k * 25, 3.5 + k * 7);
        p.strokePath();
      }
      p.restore();
      double foam = Math.min(1.15, 0.7 + speed() * 0.05);
      art.drawSurf(p, "foam" + ((int) (Math.floor(t * 8) + 1) % 2), sx, sy + 3,
          new Art.O().anchor("center").alpha(0.16 + Math.min(0.16, speed() * 0.015)).scale(foam));
    }
    Fx.shadow(p, sx, sy + 2, 21, 7, 0.26);
    if (!isPlayer) {
      p.save();
      p.setAlpha(0.30 + Math.sin(t * 3 + ai) * 0.08);
      p.setStroke(tint);
      p.setLineWidth(1.5);
      p.beginPath();
      p.ellipse(sx, sy + 2, 20, 8.5);
      p.strokePath();
      p.restore();
    }
    art.drawZel(p, sx, sy - hump, dirName, frame, variant,
        new Art.O().scale(scale).rot(rot).alpha(lockT > 0 ? 0.85 : 1).squash(squash));

    if (!air && speed() > 3.5) {
      sprayT += 0.016;
      if (sprayT > 0.05) {
        sprayT = 0;
        double bx = sx - (vx - vy) * 7, by = sy - (vx + vy) * 7;
        p.setAlpha(0.5);
        p.setFill("#dff6ff");
        p.fillRect(Math.round(bx + Fx.rand(-5, 5)), Math.round(by + Fx.rand(-2, 2)), 2, 1);
        p.setAlpha(1);
      }
    }
    if (trick != null) {
      p.setAlpha(0.9);
      double prog = Fx.clamp(Json.num(trick, "t", 0) / Json.num(trick, "dur", 1), 0, 1);
      for (int i = 0; i < 4; i++) {
        double a = prog * 10 + i * 1.6;
        p.setFill(i % 2 == 0 ? "#ffffff" : Json.str(trick, "color", "#ffe066"));
        p.fillRect(Math.round(sx + Math.cos(a) * 18),
            Math.round(sy - 26 - hump + Math.sin(a) * 8), 2, 2);
      }
      p.setAlpha(1);
    }
    if (flash > 0) {
      p.setAlpha(flash * 0.6);
      p.setFill("#fff3c4");
      p.fillRect(Math.round(sx - 20), Math.round(sy - 42), 40, 40);
      p.setAlpha(1);
    }
    if (!isPlayer) {
      p.setFont(7, true);
      p.setAlign("center");
      p.setBaseline("top");
      String label = I18n.t(name);
      double w = p.measure(label, 7, true) + 8;
      double top = Math.round(sy - hump - 296 * scale - 2);
      p.setFill("rgba(8,16,30,0.72)");
      p.fillRect(Math.round(sx - w / 2), top, w, 9);
      p.setFill(tint);
      p.text(label, Math.round(sx), top + 1, 7, true);
      p.setAlign("left");
    }
  }
}
