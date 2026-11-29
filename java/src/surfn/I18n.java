package surfn;

import java.util.*;

/**
 * PT-BR / EN / ES, keyed by the Portuguese source string, exactly like the web
 * build: dialogue dictionaries first, the HUD lexicon next, then the small set
 * of sentence rules that carry numbers ("Passe 12 gates" → "Clear 12 gates").
 */
public final class I18n {
  public static final String[] LOCALES = {"auto", "pt", "en", "es"};
  private static final Map<String, String> NAMES = Map.of(
      "auto", "AUTO", "pt", "PORTUGUÊS", "en", "ENGLISH", "es", "ESPAÑOL");

  public static String locale = "auto";
  public static String lang = "pt";

  private static Map<String, Object> lexicon = new LinkedHashMap<>();
  private static final Map<String, Object> dict = new LinkedHashMap<>();
  private static final Map<String, String> cache = new HashMap<>();

  private I18n() {}

  public static void init(Map<String, Object> lex, Map<String, Object> dialogue, Map<String, Object> text) {
    lexicon = lex == null ? new LinkedHashMap<>() : lex;
    dict.clear();
    if (text != null) dict.putAll(text);
    if (dialogue != null) dict.putAll(dialogue);
    setLocale(locale);
  }

  public static void setLocale(String l) {
    locale = Arrays.asList(LOCALES).contains(l) ? l : "auto";
    lang = resolve(locale);
    cache.clear();
  }

  public static String resolve(String l) {
    if ("en".equals(l) || "es".equals(l) || "pt".equals(l)) return l;
    String sys = Locale.getDefault().getLanguage();
    if (sys.startsWith("en")) return "en";
    if (sys.startsWith("es")) return "es";
    return "pt";
  }

  public static String cycle(int dir) {
    int at = Math.max(0, Arrays.asList(LOCALES).indexOf(locale));
    int n = LOCALES.length;
    locale = LOCALES[(at + (dir > 0 ? 1 : n - 1)) % n];
    lang = resolve(locale);
    cache.clear();
    return locale;
  }

  public static String label() {
    if ("auto".equals(locale)) return "AUTO · " + lang.toUpperCase();
    return NAMES.getOrDefault(locale, "AUTO");
  }

  private static String pick(Object v, int idx) {
    if (v instanceof List<?> l && l.size() > idx) return String.valueOf(l.get(idx));
    return null;
  }

  private static String lookup(String s) {
    Object hit = dict.get(s);
    if (hit == null) hit = lexicon.get(s);
    if (hit != null) {
      String out = pick(hit, "en".equals(lang) ? 0 : 1);
      if (out != null) return out;
    }
    return rules(s);
  }

  /** The number-carrying labels the HUD builds by concatenation. */
  private static String rules(String s) {
    boolean en = "en".equals(lang);
    java.util.regex.Matcher m;
    if ((m = java.util.regex.Pattern.compile("^(\\d+)º LUGAR$").matcher(s)).find())
      return en ? m.group(1) + "ST PLACE" : m.group(1) + ".º PUESTO";
    if ((m = java.util.regex.Pattern.compile("^(\\d+)º de (\\d+)$").matcher(s)).find())
      return m.group(1) + " of " + m.group(2);
    if ((m = java.util.regex.Pattern.compile("^CAPÍTULO (\\d+) DESBLOQUEADO$").matcher(s)).find())
      return en ? "CHAPTER " + m.group(1) + " UNLOCKED" : "CAPÍTULO " + m.group(1) + " DESBLOQUEADO";
    if ((m = java.util.regex.Pattern.compile("^CAPÍTULO (\\d+) ABERTO · PEDE MARÉ (\\d+)/(\\d+)$").matcher(s)).find())
      return en ? "CHAPTER " + m.group(1) + " OPEN · NEEDS TIDE " + m.group(2) + "/" + m.group(3)
                : "CAPÍTULO " + m.group(1) + " ABIERTO · PIDE MAREA " + m.group(2) + "/" + m.group(3);
    if ((m = java.util.regex.Pattern.compile("^Passe (\\d+) gates$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Clear " + m.group(1) + " gates" : "Pasa " + m.group(1) + " puertas";
    if ((m = java.util.regex.Pattern.compile("^Pegue (\\d+) relíquias$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Collect " + m.group(1) + " relics" : "Recoge " + m.group(1) + " reliquias";
    if ((m = java.util.regex.Pattern.compile("^Corte (\\d+) pipas( rivais)?$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Cut " + m.group(1) + " kites" : "Corta " + m.group(1) + " cometas";
    if ((m = java.util.regex.Pattern.compile("^Surfe (\\d+) ondas clássicas$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Surf " + m.group(1) + " classic waves" : "Surfea " + m.group(1) + " olas clásicas";
    if ((m = java.util.regex.Pattern.compile("^Capture (\\d+) bandeiras$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Capture " + m.group(1) + " flags" : "Captura " + m.group(1) + " banderas";
    if ((m = java.util.regex.Pattern.compile("^Faça (.+) pontos$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Score " + m.group(1) + " points" : "Haz " + m.group(1) + " puntos";
    if ((m = java.util.regex.Pattern.compile("^Faça (.+) pontos com o time$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(s)).find())
      return en ? "Score " + m.group(1) + " points with the team" : "Haz " + m.group(1) + " puntos con el equipo";
    if ((m = java.util.regex.Pattern.compile("^(\\d+) XP pro próximo$").matcher(s)).find())
      return en ? m.group(1) + " XP to next" : m.group(1) + " XP para el próximo";
    if ((m = java.util.regex.Pattern.compile("^(\\d+)º TEMPO$").matcher(s)).find())
      return (en ? "PERIOD " : "TIEMPO ") + m.group(1);
    if ((m = java.util.regex.Pattern.compile("^(\\d+)º TEMPO (FECHADO|· ★(\\d+))$").matcher(s)).find())
      return en ? "PERIOD " + m.group(1) + " CLOSED" : "TIEMPO " + m.group(1) + " CERRADO";
    if ((m = java.util.regex.Pattern.compile("^GATE \\+(\\d+)$").matcher(s)).find())
      return (en ? "GATE +" : "PUERTA +") + m.group(1);
    if ((m = java.util.regex.Pattern.compile("^MARÉ \\+(\\d+) · (\\d+)$").matcher(s)).find())
      return (en ? "TIDE +" : "MAREA +") + m.group(1) + " · " + m.group(2);
    if ((m = java.util.regex.Pattern.compile("^Qualidade: (.+)$").matcher(s)).find())
      return (en ? "Quality: " : "Calidad: ") + t(m.group(1));
    if ((m = java.util.regex.Pattern.compile("^AUTO \\((.+)\\)$").matcher(s)).find())
      return "AUTO (" + t(m.group(1)) + ")";
    if ((m = java.util.regex.Pattern.compile("^CONQUISTAS (\\d+)/(\\d+)$").matcher(s)).find())
      return (en ? "ACHIEVEMENTS " : "LOGROS ") + m.group(1) + "/" + m.group(2);
    if ((m = java.util.regex.Pattern.compile("^RELÍQUIAS (\\d+)/(\\d+)$").matcher(s)).find())
      return (en ? "RELICS " : "RELIQUIAS ") + m.group(1) + "/" + m.group(2);
    if ((m = java.util.regex.Pattern.compile("^FITAS (\\d+)/(\\d+)$").matcher(s)).find())
      return (en ? "TAPES " : "CINTAS ") + m.group(1) + "/" + m.group(2);
    if ((m = java.util.regex.Pattern.compile("^SEGREDOS (\\d+)$").matcher(s)).find())
      return (en ? "SECRETS " : "SECRETOS ") + m.group(1);
    if ((m = java.util.regex.Pattern.compile("^MISSÕES (\\d+)/(\\d+)$").matcher(s)).find())
      return (en ? "MISSIONS " : "MISIONES ") + m.group(1) + "/" + m.group(2);
    if ((m = java.util.regex.Pattern.compile("^CONVERSA NOVA · (.+) · \\+1 ♥ · \\+15 maré$").matcher(s)).find())
      return en ? "NEW TALK · " + t(m.group(1)) + " · +1 ♥ · +15 tide"
                : "CHARLA NUEVA · " + t(m.group(1)) + " · +1 ♥ · +15 marea";
    return s;
  }

  private static final java.util.regex.Pattern DECO =
      java.util.regex.Pattern.compile("^[<>\\u25C0\\u25B6\\u2665\\u00B7\\u2022\\s]+|[<>\\u25C0\\u25B6\\u2665\\u00B7\\u2022\\s]+$");

  /** Translate a PT string. Unknown strings pass through untouched. */
  public static String t(String s) {
    if ("pt".equals(lang) || s == null || s.isEmpty()) return s;
    if (!s.matches(".*[A-Za-zÀ-ÿ].*")) return s;
    String key = lang + "\u0000" + s;
    String memo = cache.get(key);
    if (memo != null) return memo;
    String out = translate(s);
    if (cache.size() > 4000) cache.clear();
    cache.put(key, out);
    return out;
  }

  private static String translate(String s) {
    String direct = lookup(s);
    if (!direct.equals(s)) return direct;
    if (s.contains(" · ")) {
      String[] parts = s.split(" · ", -1);
      boolean changed = false;
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < parts.length; i++) {
        String loc = lookup(parts[i]);
        if (!loc.equals(parts[i])) changed = true;
        if (i > 0) b.append(" · ");
        b.append(loc);
      }
      if (changed) return b.toString();
    }
    String core = DECO.matcher(s).replaceAll("");
    if (!core.isEmpty() && !core.equals(s)) {
      String inner = lookup(core);
      if (!inner.equals(core)) {
        int at = s.indexOf(core);
        return s.substring(0, at) + inner + s.substring(at + core.length());
      }
    }
    return s;
  }
}
