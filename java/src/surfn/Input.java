package surfn;

import java.awt.Point;
import java.awt.event.*;
import java.util.HashSet;
import java.util.Set;

/** Keyboard + mouse, reduced to the same codes the JS game reads. */
public final class Input extends MouseAdapter implements KeyListener {
  private final Screen screen;
  public final Set<String> keys = new HashSet<>();
  public final Set<String> pressed = new HashSet<>();
  public String typed = "";
  public int mx = -99, my = -99;
  public boolean down, clicked;
  public boolean anyInput;
  private Runnable onFirst = () -> {};

  public Input(Screen screen) { this.screen = screen; }

  public void onFirstInput(Runnable r) { onFirst = r; }

  @Override public void keyTyped(KeyEvent e) { feed(e); }

  @Override public void keyPressed(KeyEvent e) { feed(e); }

  @Override public void keyReleased(KeyEvent e) { feed(e); }

  /**
   * Single entry point for key events, fed by a global KeyEventDispatcher as
   * well as the listeners, so the game keeps working no matter which Swing
   * component happens to own keyboard focus.
   */
  public void feed(KeyEvent e) {
    switch (e.getID()) {
      case KeyEvent.KEY_PRESSED -> {
        String code = code(e);
        if (code == null) return;
        if (!keys.contains(code)) pressed.add(code);
        keys.add(code);
        anyInput = true;
        onFirst.run();
      }
      case KeyEvent.KEY_RELEASED -> {
        String code = code(e);
        if (code != null) keys.remove(code);
      }
      case KeyEvent.KEY_TYPED -> {
        char c = e.getKeyChar();
        if (c >= 32 && c != 127) typed += c;
      }
      default -> { }
    }
  }

  public void releaseAll() { keys.clear(); }

  private static String code(KeyEvent e) {
    int k = e.getKeyCode();
    switch (k) {
      case KeyEvent.VK_LEFT: return "ArrowLeft";
      case KeyEvent.VK_RIGHT: return "ArrowRight";
      case KeyEvent.VK_UP: return "ArrowUp";
      case KeyEvent.VK_DOWN: return "ArrowDown";
      case KeyEvent.VK_SPACE: return "Space";
      case KeyEvent.VK_ENTER: return "Enter";
      case KeyEvent.VK_ESCAPE: return "Escape";
      case KeyEvent.VK_SHIFT: return "ShiftLeft";
      case KeyEvent.VK_CONTROL: return "ControlLeft";
      case KeyEvent.VK_TAB: return "Tab";
      case KeyEvent.VK_BACK_SPACE: return "Backspace";
      default: break;
    }
    if (k >= KeyEvent.VK_A && k <= KeyEvent.VK_Z) {
      char c = (char) ('A' + (k - KeyEvent.VK_A));
      return "Key" + c;
    }
    if (k >= KeyEvent.VK_0 && k <= KeyEvent.VK_9) return "Digit" + (k - KeyEvent.VK_0);
    return null;
  }

  @Override public void mouseMoved(MouseEvent e) { track(e); }
  @Override public void mouseDragged(MouseEvent e) { track(e); }

  private void track(MouseEvent e) {
    if (screen == null) { mx = e.getX(); my = e.getY(); return; }
    Point p = screen.toLogical(e.getX(), e.getY());
    mx = p.x; my = p.y;
  }

  @Override public void mousePressed(MouseEvent e) {
    track(e);
    down = true;
    clicked = true;
    anyInput = true;
    onFirst.run();
    if (screen != null) screen.requestFocusInWindow();
  }

  @Override public void mouseReleased(MouseEvent e) { down = false; }

  /* ------------------------------------------------------------------ query */
  public boolean down(String... codes) {
    for (String c : codes) if (keys.contains(c)) return true;
    return false;
  }

  public boolean hit(String... codes) {
    for (String c : codes) if (pressed.contains(c)) return true;
    return false;
  }

  public void endFrame() {
    pressed.clear();
    typed = "";
    clicked = false;
  }
}
