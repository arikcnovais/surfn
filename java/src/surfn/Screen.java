package surfn;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The 640x360 stage, letterboxed into a resizable window with a pixel grid. */
public final class Screen extends JPanel {
  public static final int VW = 640, VH = 360;

  public final JFrame frame;
  public Painter painter = new Painter();
  public BufferedImage buffer;
  private Graphics2D bufferG;
  public double scale = 2;
  public int ox, oy;
  public int winW = 1280, winH = 720;
  private int lastW = -1, lastH = -1;
  private int windowedW = 1280, windowedH = 720;
  public boolean fullscreen;

  public Screen(String title) {
    setPreferredSize(new Dimension(winW, winH));
    setBackground(new Color(0x0b1026));
    setDoubleBuffered(true);
    setFocusable(true);
    setRequestFocusEnabled(true);
    frame = new JFrame(title);
    applyAppIcon(frame);
    frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    frame.setContentPane(this);
    frame.pack();
    frame.setLocationRelativeTo(null);
    frame.setMinimumSize(new Dimension(320, 180));
    frame.setAutoRequestFocus(true);
    resizeStage();
  }

  public void resizeStage() {
    Dimension d = getSize();
    if (d.width <= 1 || d.height <= 1) { d = new Dimension(winW, winH); }
    if (d.width == lastW && d.height == lastH && buffer != null) return;
    lastW = d.width;
    lastH = d.height;
    winW = d.width;
    winH = d.height;
    double s = Math.min(winW / (double) VW, winH / (double) VH);
    // 1/16 steps keep the pixel grid even, exactly like the web build
    scale = Math.max(0.5, Math.floor(s * 16) / 16.0);
    int bw = Math.max(1, (int) Math.round(VW * scale));
    int bh = Math.max(1, (int) Math.round(VH * scale));
    if (buffer == null || buffer.getWidth() != bw || buffer.getHeight() != bh) {
      if (bufferG != null) bufferG.dispose();
      buffer = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_ARGB);
      bufferG = buffer.createGraphics();
      painter.bind(bufferG);
      painter.fontFamily = pickFont();
    }
    ox = (winW - bw) / 2;
    oy = (winH - bh) / 2;
  }

  /** The web favicon, scaled for window bars, the Windows/Linux taskbar and the macOS dock. */
  public static void applyAppIcon(JFrame f) {
    List<Image> icons = appIcons();
    if (icons.isEmpty()) return;
    f.setIconImages(icons);
    try {
      Taskbar tb = Taskbar.getTaskbar();
      tb.setIconImage(icons.get(icons.size() - 1));
    } catch (Throwable ignored) { }
  }

  private static List<Image> appIcons() {
    BufferedImage src = null;
    try (InputStream in = Screen.class.getResourceAsStream("/icon.png")) {
      if (in != null) src = javax.imageio.ImageIO.read(in);
    } catch (Exception ignored) { }
    if (src == null) {
      try {
        java.nio.file.Path p = Data.home.resolve("assets/favicon.png");
        if (java.nio.file.Files.exists(p)) src = javax.imageio.ImageIO.read(p.toFile());
      } catch (Exception ignored) { }
    }
    List<Image> out = new ArrayList<>();
    if (src == null) return out;
    for (int size : new int[]{16, 24, 32, 48, 64, 128, 256}) {
      BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = dst.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.drawImage(src, 0, 0, size, size, null);
      g.dispose();
      out.add(dst);
    }
    return out;
  }

  public static String pickFont() {
    // Ship the typeface with the port so the look never depends on the host.
    try {
      java.nio.file.Path ttf = Data.home.resolve("java/assets/ComicRelief-Regular.ttf");
      if (java.nio.file.Files.exists(ttf)) {
        java.awt.Font f = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, ttf.toFile());
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
      }
    } catch (Exception ignored) { }
    java.util.Set<String> fams = new java.util.HashSet<>(java.util.Arrays.asList(
        GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
    for (String want : new String[]{"Comic Relief", "Comic Sans MS", "Comic Neue", "Trebuchet MS", "DejaVu Sans"}) {
      if (fams.contains(want)) return want;
    }
    return "SansSerif";
  }

  /** begin a frame: clear and set the logical->device transform */
  public Painter begin() {
    resizeStage();
    Graphics2D g = bufferG;
    painter.bind(g);
    g.setTransform(new java.awt.geom.AffineTransform());
    g.setComposite(AlphaComposite.Src);
    g.setColor(new Color(0, 0, 0, 0));
    g.fillRect(0, 0, buffer.getWidth(), buffer.getHeight());
    g.setComposite(AlphaComposite.SrcOver);
    painter.reset(scale, scale);
    return painter;
  }

  public void present() {
    repaint();
  }

  @Override
  protected void paintComponent(Graphics g0) {
    super.paintComponent(g0);
    Graphics2D g = (Graphics2D) g0;
    g.setColor(new Color(0x0b1026));
    g.fillRect(0, 0, getWidth(), getHeight());
    if (buffer != null) {
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
      g.drawImage(buffer, ox, oy, null);
    }
  }

  /** screenshot path used by --shot and by the in-game F12 key */
  public BufferedImage snapshot() {
    BufferedImage copy = new BufferedImage(buffer.getWidth(), buffer.getHeight(), BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = copy.createGraphics();
    g.drawImage(buffer, 0, 0, null);
    g.dispose();
    return copy;
  }

  public Point toLogical(int px, int py) {
    return new Point((int) Math.floor((px - ox) / scale), (int) Math.floor((py - oy) / scale));
  }

  /** Windowed <-> borderless fullscreen (F11), keeping the last window size. */
  public void toggleFullscreen() { setFullscreen(!fullscreen); }

  public void setFullscreen(boolean on) {
    if (on == fullscreen) return;
    GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
    boolean visible = frame.isVisible();
    try {
      if (visible) frame.dispose();
      if (on) {
        if (!frame.isUndecorated()) frame.setUndecorated(true);
        frame.setVisible(true);
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        gd.setFullScreenWindow(frame);
      } else {
        gd.setFullScreenWindow(null);
        if (frame.isUndecorated()) frame.setUndecorated(false);
        frame.setVisible(true);
        frame.setSize(windowedW, windowedH);
        frame.setLocationRelativeTo(null);
      }
    } catch (Exception e) {
      System.err.println("[surfn] window mode: " + e.getMessage());
      fullscreen = false;
      if (!frame.isVisible()) frame.setVisible(true);
      frame.setSize(windowedW, windowedH);
      frame.setLocationRelativeTo(null);
    }
    fullscreen = on;
    lastW = -1;
    resizeStage();
    frame.requestFocus();
    requestFocusInWindow();
  }

  public void setWindowSize(int w, int h) {
    windowedW = Math.max(320, w);
    windowedH = Math.max(180, h);
    if (!fullscreen) {
      frame.setSize(windowedW, windowedH);
      frame.setLocationRelativeTo(null);
      lastW = -1;
      resizeStage();
    }
  }

  /** Attach input; must be called once after construction. */
  public void attach(Input input) {
    frame.addKeyListener(input);
    addKeyListener(input);
    addMouseListener(input);
    addMouseMotionListener(input);
    frame.setFocusable(true);
    // Swing only delivers KeyEvents to the focused component. A global
    // dispatcher means WASD works even when a JPanel or the root pane owns
    // focus, which is what was swallowing every keystroke before.
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
      input.feed(e);
      return false;
    });
    frame.addWindowFocusListener(new WindowAdapter() {
      @Override public void windowGainedFocus(WindowEvent e) { requestFocusInWindow(); }
      @Override public void windowLostFocus(WindowEvent e) { input.releaseAll(); }
    });
    addMouseListener(new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) { requestFocusInWindow(); }
    });
    frame.setVisible(true);
    frame.toFront();
    frame.requestFocus();
    requestFocusInWindow();
    SwingUtilities.invokeLater(() -> { frame.requestFocus(); requestFocusInWindow(); });
    frame.addComponentListener(new ComponentAdapter() {
      @Override public void componentResized(ComponentEvent e) { lastW = -1; resizeStage(); }
    });
  }
}
