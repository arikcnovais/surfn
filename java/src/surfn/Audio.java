package surfn;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Audio: the 2000s soundtrack (MP3/OGG via JLayer) mixed with the same SFX
 * deck as the web build. One mixer thread feeds a single output line so tracks
 * and samples overlap properly instead of fighting over the sound card.
 */
public final class Audio {
  private static final int RATE = 44100, CH = 2;

  private SourceDataLine line;
  private Thread thread;
  private volatile boolean running;
  private volatile boolean enabled;
  private volatile boolean jlayer = true;

  public volatile double musicVol = 0.4, sfxVol = 0.5;
  public volatile boolean muted;
  public volatile boolean musicOn = true;

  private Map<String, Object> events = new LinkedHashMap<>();
  private Map<String, String> sampleFiles = new LinkedHashMap<>();
  private Map<String, Map<String, Object>> musicDefs = new LinkedHashMap<>();
  private Map<String, Object> themeTracks = new LinkedHashMap<>();
  private final Map<String, short[]> samples = new HashMap<>();
  private final Map<String, Integer> sampleCh = new HashMap<>();
  private final Map<String, Double> sampleRate = new HashMap<>();

  private volatile short[] musicPcm;
  private volatile int musicCh;
  private volatile double musicRate = RATE, musicPos;
  private volatile double musicGain = 1;
  private volatile String track = "";
  private List<String> queue = new ArrayList<>();
  private int queueAt;
  private volatile boolean musicLoading;
  private volatile boolean trackDone;
  private volatile int musicFails;

  private static final class Voice {
    short[] pcm; int ch; double rate, pos, gain, rateMul; boolean loop;
  }

  private final ConcurrentLinkedQueue<Voice> voices = new ConcurrentLinkedQueue<>();
  /** peak of the last mixed block, used by --audiotest to prove sound is flowing */
  public volatile double meter;
  private final Random rng = new Random();

  public void init(Map<String, Object> manifest) {
    events = Json.obj(manifest, "events");
    for (Map.Entry<String, Object> e : Json.obj(manifest, "sfx").entrySet()) {
      sampleFiles.put(e.getKey(), String.valueOf(e.getValue()));
    }
    for (Object o : Json.list(manifest, "music")) {
      Map<String, Object> m = Json.obj(o);
      musicDefs.put(Json.str(m, "id"), m);
    }
    themeTracks = Json.obj(manifest, "themes");
  }

  public synchronized void ensure() {
    if (enabled) return;
    enabled = true;
    AudioFormat fmt = new AudioFormat(RATE, 16, CH, true, false);
    try {
      DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
      line = (SourceDataLine) AudioSystem.getLine(info);
      line.open(fmt, 4096 * 8);
      line.start();
    } catch (Exception e) {
      System.err.println("[surfn] no audio device: " + e.getMessage());
      enabled = false;
      return;
    }
    running = true;
    thread = new Thread(this::mixLoop, "surfn-audio");
    thread.setDaemon(true);
    thread.start();
    new Thread(this::loadSamples, "surfn-samples").start();
    if (!track.isEmpty()) forceTrack(track);
  }

  /* --------------------------------------------------------------- decoding */
  private static short[] decode(byte[] bytes, int[] meta) {
    try {
      Class.forName("javazoom.jl.decoder.Decoder");
    } catch (Throwable t) {
      return null;
    }
    try {
      javazoom.jl.decoder.Decoder dec = new javazoom.jl.decoder.Decoder();
      javazoom.jl.decoder.Bitstream bs =
          new javazoom.jl.decoder.Bitstream(new ByteArrayInputStream(bytes));
      java.io.ByteArrayOutputStream pcm = new java.io.ByteArrayOutputStream(bytes.length * 4);
      int ch = 2, rate = 44100;
      java.io.DataOutputStream out = new java.io.DataOutputStream(pcm);
      while (true) {
        javazoom.jl.decoder.Header h = bs.readFrame();
        if (h == null) break;
        javazoom.jl.decoder.SampleBuffer sb =
            (javazoom.jl.decoder.SampleBuffer) dec.decodeFrame(h, bs);
        if (sb != null) {
          ch = sb.getChannelCount();
          rate = sb.getSampleFrequency();
          short[] buf = sb.getBuffer();
          int n = sb.getBufferLength();
          for (int i = 0; i < n; i++) out.writeShort(buf[i]);
        }
        bs.closeFrame();
      }
      out.flush();
      byte[] raw = pcm.toByteArray();
      short[] samples = new short[raw.length / 2];
      for (int i = 0; i < samples.length; i++) {
        samples[i] = (short) (((raw[i * 2] & 255) << 8) | (raw[i * 2 + 1] & 255));
      }
      if (meta != null) { meta[0] = ch; meta[1] = rate; }
      return samples;
    } catch (Throwable t) {
      return null;
    }
  }

  private byte[] file(String rel) {
    try {
      return Files.readAllBytes(Data.home.resolve("audio").resolve(rel));
    } catch (Exception e) {
      return null;
    }
  }

  private void loadSamples() {
    int loaded = 0;
    for (Map.Entry<String, String> e : sampleFiles.entrySet()) {
      byte[] bytes = file(e.getValue());
      if (bytes == null) continue;
      int[] meta = new int[2];
      short[] pcm = decode(bytes, meta);
      if (pcm == null || pcm.length == 0) continue;
      synchronized (samples) {
        samples.put(e.getKey(), pcm);
        sampleCh.put(e.getKey(), meta[0]);
        sampleRate.put(e.getKey(), (double) meta[1]);
        loaded++;
      }
    }
    if (!jlayer) System.err.println("[surfn] JLayer missing: music/samples disabled");
    else System.err.println("[surfn] audio: " + loaded + " samples ready");
  }

  /* ------------------------------------------------------------------- sfx */
  public void sfx(String name) {
    if (!enabled || muted || name == null) return;
    List<Object> layers = Json.list(events, name);
    boolean played = false;
    for (Object o : layers) played |= playLayer(Json.obj(o));
    if (played) return;
    // a tiny synthesized fallback for names without a (loaded) sample layer
    {
      int n = (int) (RATE * 0.07);
      short[] blip = new short[n * CH];
      double f = switch (name) {
        case "deny" -> 180; case "select" -> 760; case "gate", "pickup" -> 990;
        case "quest" -> 620; default -> 520;
      };
      for (int i = 0; i < n; i++) {
        double env = Math.exp(-i / (n * 0.25));
        short v = (short) (Math.sin(2 * Math.PI * f * i / RATE) * 9000 * env);
        blip[i * 2] = v; blip[i * 2 + 1] = v;
      }
      Voice vo = new Voice();
      vo.pcm = blip; vo.ch = 2; vo.rate = RATE; vo.gain = 0.5;
      voices.add(vo);
    }
  }

  public int sampleCount() {
    synchronized (samples) { return samples.size(); }
  }

  public boolean enabled() { return enabled; }

  private boolean playLayer(Map<String, Object> layer) {
    String id = Json.str(layer, "sample");
    short[] pcm;
    int ch;
    double rate;
    synchronized (samples) {
      pcm = samples.get(id);
      ch = sampleCh.getOrDefault(id, 2);
      rate = sampleRate.getOrDefault(id, (double) RATE);
    }
    if (pcm == null) return false;
    Voice v = new Voice();
    v.pcm = pcm;
    v.ch = ch;
    v.rate = rate;
    v.gain = Json.num(layer, "gain", 1) * 0.62;
    v.rateMul = Json.num(layer, "rate", 1);
    v.pos = Json.num(layer, "offset", 0) * rate;
    voices.add(v);
    return true;
  }

  /* ----------------------------------------------------------------- music */
  public String track() { return track; }

  public void setTrack(String name) {
    if (name == null || name.equals(track)) return;
    forceTrack(name);
  }

  public void forceTrack(String name) {
    if (name == null) return;
    track = name;
    queue = new ArrayList<>();
    Object raw = themeTracks.get(name);
    if (raw != null) {
      if (raw instanceof List<?> l) for (Object o : l) queue.add(String.valueOf(o));
      else queue.add(String.valueOf(raw));
    }
    queue.removeIf(id -> !musicDefs.containsKey(id));
    queueAt = 0;
    musicFails = 0;
    musicPcm = null;
    musicPos = 0;
    trackDone = false;
    if (!queue.isEmpty()) loadMusic(queue.get(0));
  }

  private void loadMusic(String id) {
    Map<String, Object> def = musicDefs.get(id);
    if (def == null) return;
    String rel = Json.str(def, "file");
    musicLoading = true;
    musicPcm = null;
    new Thread(() -> {
      byte[] bytes = file(rel);
      int[] meta = new int[2];
      short[] pcm = bytes == null ? null : decode(bytes, meta);
      if (pcm != null) {
        musicPcm = pcm;
        musicCh = meta[0];
        musicRate = meta[1];
        musicPos = 0;
        trackDone = false;
        musicLoading = false;
      } else {
        // Some tracks ship as OGG, which JLayer cannot read. Skip to the next
        // queued track instead of sitting in silence.
        System.err.println("[surfn] cannot decode music track: " + rel);
        musicFails++;
        if (musicFails < Math.max(1, queue.size())) {
          queueAt = (queueAt + 1) % queue.size();
          loadMusic(queue.get(queueAt));
        } else {
          musicLoading = false;
        }
      }
    }, "surfn-music").start();
  }

  /** Headless health report for the soundtrack and sample deck. */
  public String audit() {
    int ok = 0, bad = 0;
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<String, Map<String, Object>> e : musicDefs.entrySet()) {
      Map<String, Object> def = e.getValue();
      String rel = Json.str(def, "file");
      byte[] bytes = file(rel);
      int[] meta = new int[2];
      short[] pcm = bytes == null ? null : decode(bytes, meta);
      if (pcm == null || pcm.length == 0) {
        bad++;
        sb.append("  FAIL ").append(e.getKey()).append(" (").append(rel).append(")\n");
      } else {
        ok++;
        double secs = pcm.length / (double) Math.max(1, meta[0] * meta[1]);
        sb.append("  ok ").append(e.getKey()).append(" ")
            .append(String.format(java.util.Locale.ROOT, "%.1fs %dch %dHz", secs, meta[0], meta[1]))
            .append('\n');
      }
    }
    return "music: " + ok + " decodable, " + bad + " unsupported (JLayer reads MP3, not OGG)\n" + sb;
  }

  public void setMusicVolume(double v) { musicVol = clamp(v); }
  public void setSfxVolume(double v) { sfxVol = clamp(v); }
  public void setMuted(boolean m) { muted = m; }
  private static double clamp(double v) { return v < 0 ? 0 : Math.min(1, v); }

  /* ----------------------------------------------------------------- mixer */
  private void mixLoop() {
    byte[] out = new byte[1024 * 2 * 2];
    short[] mix = new short[1024 * 2];
    while (running) {
      Arrays.fill(mix, (short) 0);
      boolean silent = muted || (musicVol <= 0 && sfxVol <= 0);
      if (!silent) {
        short[] m = musicPcm;
        if (m != null && musicOn && musicVol > 0) {
          double step = musicRate / RATE;
          int ch = Math.max(1, musicCh);
          double pos = musicPos;
          for (int i = 0; i < 1024; i++) {
            int base = (int) pos * ch;
            if (base + ch - 1 >= m.length) {
              pos = 0;
              trackDone = true;
              break;
            }
            double l = m[base] / 32768.0, r = ch > 1 ? m[base + 1] / 32768.0 : l;
            mix[i * 2] += (short) (l * musicVol * musicGain * 32000);
            mix[i * 2 + 1] += (short) (r * musicVol * musicGain * 32000);
            pos += step;
          }
          musicPos = pos;
        }
        for (Iterator<Voice> it = voices.iterator(); it.hasNext(); ) {
          Voice v = it.next();
          int ch = v.ch;
          double step = v.rate / RATE * v.rateMul;
          for (int i = 0; i < 1024; i++) {
            int base = (int) v.pos * ch;
            if (base + ch - 1 >= v.pcm.length) {
              if (v.loop) { v.pos = 0; base = 0; }
              else { it.remove(); break; }
            }
            double g = v.gain * sfxVol;
            double l = v.pcm[base] / 32768.0 * g;
            double r = ch > 1 ? v.pcm[base + 1] / 32768.0 * g : l;
            mix[i * 2] = (short) Math.max(-32767, Math.min(32767, mix[i * 2] + l * 32000));
            mix[i * 2 + 1] = (short) Math.max(-32767, Math.min(32767, mix[i * 2 + 1] + r * 32000));
            v.pos += step;
          }
        }
      }
      double peak = 0;
      for (int i = 0; i < mix.length; i++) {
        peak = Math.max(peak, Math.abs(mix[i]));
        out[i * 2] = (byte) (mix[i] & 255);
        out[i * 2 + 1] = (byte) ((mix[i] >> 8) & 255);
      }
      meter = peak / 32768.0;
      try {
        line.write(out, 0, out.length);
      } catch (Exception e) {
        break;
      }
    }
  }

  /** Called from the game loop: advances the theme playlist. */
  public void update(double dt) {
    if (trackDone && !musicLoading) {
      trackDone = false;
      if (queue.size() > 1) {
        queueAt = (queueAt + 1) % queue.size();
        loadMusic(queue.get(queueAt));
      } else if (musicPcm != null) {
        musicPos = 0; // single song: loop it
      }
    }
  }

  public void shutdown() {
    running = false;
    if (line != null) { line.flush(); line.close(); }
  }
}
