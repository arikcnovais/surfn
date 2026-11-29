package surfn;

import java.util.*;

/** Minimal JSON reader/writer so the port can consume the same data the web build uses. */
public final class Json {
  private Json() {}

  /* ------------------------------------------------------------------ read */
  public static Object parse(String s) {
    Reader r = new Reader(s);
    r.ws();
    Object v = r.value();
    r.ws();
    return v;
  }

  private static final class Reader {
    final String s; int i;
    Reader(String s) { this.s = s; }
    void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    char peek() { if (i >= s.length()) throw new IllegalArgumentException("json: eof"); return s.charAt(i); }
    void expect(char c) { if (peek() != c) throw new IllegalArgumentException("json: expected " + c + " at " + i); i++; }
    Object value() {
      ws();
      char c = peek();
      if (c == '{') return object();
      if (c == '[') return array();
      if (c == '"') return string();
      if (c == 't') { lit("true"); return Boolean.TRUE; }
      if (c == 'f') { lit("false"); return Boolean.FALSE; }
      if (c == 'n') { lit("null"); return null; }
      return number();
    }
    void lit(String w) { if (!s.startsWith(w, i)) throw new IllegalArgumentException("json: bad literal at " + i); i += w.length(); }
    Map<String, Object> object() {
      Map<String, Object> m = new LinkedHashMap<>();
      expect('{'); ws();
      if (peek() == '}') { i++; return m; }
      while (true) {
        ws(); String k = string(); ws(); expect(':');
        m.put(k, value()); ws();
        char c = peek(); i++;
        if (c == '}') return m;
        if (c != ',') throw new IllegalArgumentException("json: expected , at " + i);
      }
    }
    List<Object> array() {
      List<Object> a = new ArrayList<>();
      expect('['); ws();
      if (peek() == ']') { i++; return a; }
      while (true) {
        a.add(value()); ws();
        char c = peek(); i++;
        if (c == ']') return a;
        if (c != ',') throw new IllegalArgumentException("json: expected , at " + i);
      }
    }
    String string() {
      expect('"');
      StringBuilder b = new StringBuilder();
      while (true) {
        char c = s.charAt(i++);
        if (c == '"') return b.toString();
        if (c == '\\') {
          char e = s.charAt(i++);
          switch (e) {
            case 'n': b.append('\n'); break;
            case 't': b.append('\t'); break;
            case 'r': b.append('\r'); break;
            case 'b': b.append('\b'); break;
            case 'f': b.append('\f'); break;
            case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
            default: b.append(e);
          }
        } else b.append(c);
      }
    }
    Double number() {
      int st = i;
      while (i < s.length() && "-+.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
      if (st == i) throw new IllegalArgumentException("json: bad number at " + i);
      return Double.valueOf(s.substring(st, i));
    }
  }

  /* ----------------------------------------------------------------- write */
  public static String write(Object v) {
    StringBuilder b = new StringBuilder();
    write(b, v);
    return b.toString();
  }

  @SuppressWarnings("unchecked")
  private static void write(StringBuilder b, Object v) {
    if (v == null) { b.append("null"); return; }
    if (v instanceof String str) { quote(b, str); return; }
    if (v instanceof Boolean bool) { b.append(bool); return; }
    if (v instanceof Number n) {
      double d = n.doubleValue();
      if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d);
      else b.append(d);
      return;
    }
    if (v instanceof Map<?, ?> m) {
      b.append('{');
      boolean first = true;
      for (Map.Entry<?, ?> e : m.entrySet()) {
        if (!first) b.append(',');
        first = false;
        quote(b, String.valueOf(e.getKey()));
        b.append(':');
        write(b, e.getValue());
      }
      b.append('}');
      return;
    }
    if (v instanceof Iterable<?> it) {
      b.append('[');
      boolean first = true;
      for (Object o : it) {
        if (!first) b.append(',');
        first = false;
        write(b, o);
      }
      b.append(']');
      return;
    }
    if (v instanceof Object[] arr) { write(b, Arrays.asList(arr)); return; }
    quote(b, String.valueOf(v));
  }

  private static void quote(StringBuilder b, String s) {
    b.append('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"': b.append("\\\""); break;
        case '\\': b.append("\\\\"); break;
        case '\n': b.append("\\n"); break;
        case '\r': b.append("\\r"); break;
        case '\t': b.append("\\t"); break;
        default:
          if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
          else b.append(c);
      }
    }
    b.append('"');
  }

  /* --------------------------------------------------------------- helpers */
  @SuppressWarnings("unchecked")
  public static Map<String, Object> obj(Object o) {
    return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
  }

  @SuppressWarnings("unchecked")
  public static List<Object> list(Object o) {
    return o instanceof List ? (List<Object>) o : new ArrayList<>();
  }

  public static Map<String, Object> obj(Map<String, Object> m, String key) {
    return obj(m == null ? null : m.get(key));
  }

  public static List<Object> list(Map<String, Object> m, String key) {
    return list(m == null ? null : m.get(key));
  }

  public static String str(Map<String, Object> m, String key, String def) {
    Object v = m == null ? null : m.get(key);
    return v == null ? def : String.valueOf(v);
  }

  public static String str(Map<String, Object> m, String key) { return str(m, key, ""); }

  public static double num(Map<String, Object> m, String key, double def) {
    Object v = m == null ? null : m.get(key);
    if (v instanceof Number n) return n.doubleValue();
    if (v instanceof String s) { try { return Double.parseDouble(s); } catch (Exception ignored) { } }
    return def;
  }

  public static int i(Map<String, Object> m, String key, int def) {
    return (int) Math.round(num(m, key, def));
  }

  public static boolean bool(Map<String, Object> m, String key, boolean def) {
    Object v = m == null ? null : m.get(key);
    if (v instanceof Boolean b) return b;
    return def;
  }

  public static Map<String, Object> map(Object... kv) {
    Map<String, Object> m = new LinkedHashMap<>();
    for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
    return m;
  }
}
