package surfn;

/** Isometric helpers: 48x24 diamonds, exactly the web build's grid. */
public final class Iso {
  public static final int TW = 48, TH = 24;
  private Iso() {}

  public static double x(double gx, double gy) { return (gx - gy) * (TW / 2.0); }
  public static double y(double gx, double gy) { return (gx + gy) * (TH / 2.0); }

  public static double[] toScreen(double gx, double gy) {
    return new double[]{x(gx, gy), y(gx, gy)};
  }
}
