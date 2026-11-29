/* =========================================================================
   Underwater — SURFN's world is submerged.

   Adapted from Oceanidatic's backdrop (js/game/sky.js + sealife.js): instead
   of a sky, clouds and a sun, the camera sits in the water column. The surface
   is overhead, light shafts and caustics fall through it, a far reef fades
   into the blue, kelp sways in the foreground and fish, jellyfish, plankton
   and bubbles drift past. Weather still changes the light: a storm turns the
   water grey-green, night goes ink blue with glowing jellies.
   ========================================================================= */
import { VIEW, clamp, lerp, rand } from '../engine/core.js';

const hex = (h) => [
  parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16),
];
const mix = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
const css = (c, a = 1) => `rgba(${Math.round(c[0])},${Math.round(c[1])},${Math.round(c[2])},${a})`;

/* Deterministic layout so the reef does not reshuffle on every resize. */
function seeded(seed = 1337) {
  let s = seed;
  return () => {
    s = (s * 9301 + 49297) % 233280;
    return s / 233280;
  };
}

const FISH_COLORS = ['#ffd166', '#7ee0d0', '#ff9f9f', '#c9a0ff', '#9fe0ff'];

export class Underwater {
  constructor() {
    this.t = 0;
    this.gradKey = '';
    this.causticPat = null;
    this.rnd = seeded();
    const r = this.rnd;

    this.rays = [];
    for (let i = 0; i < 15; i++) {
      this.rays.push({
        x: r() * 760 - 60, w: 10 + r() * 34, drift: 2 + r() * 7,
        speed: 0.12 + r() * 0.3, phase: r() * 6.28, alpha: 0.05 + r() * 0.09,
      });
    }
    this.bubbles = [];
    for (let i = 0; i < 38; i++) {
      this.bubbles.push({
        x: r() * VIEW.W, y: r() * VIEW.H, rad: 1 + Math.floor(r() * 3),
        sp: 9 + r() * 22, sway: r() * 6.28,
      });
    }
    this.kelp = [];
    for (let i = 0; i < 13; i++) {
      // keep the middle third clearer so riders are never buried in weed
      const side = i % 2 ? 0.78 + r() * 0.24 : r() * 0.22;
      this.kelp.push({
        x: side * VIEW.W, h: 30 + r() * 70, phase: r() * 6.28,
        lean: (r() - 0.5) * 26, tone: r(), blades: 2 + Math.floor(r() * 3),
      });
    }
    this.schools = [];
    for (let i = 0; i < 6; i++) {
      this.schools.push({
        x: r() * VIEW.W, y: 96 + r() * 150, v: 9 + r() * 16,
        size: 0.55 + r() * 0.7, n: 4 + Math.floor(r() * 5),
        phase: r() * 6.28, col: FISH_COLORS[i % FISH_COLORS.length], dir: r() < 0.5 ? -1 : 1,
      });
    }
    this.jellies = [];
    for (let i = 0; i < 3; i++) {
      this.jellies.push({
        x: r() * VIEW.W, y: 90 + r() * 170, s: 6 + r() * 7,
        phase: r() * 6.28, sp: 2 + r() * 4, hue: i % 2 ? '#d8a0ff' : '#8fe8ff',
      });
    }
    this.motes = [];
    for (let i = 0; i < 44; i++) {
      this.motes.push({
        x: r() * VIEW.W, y: r() * VIEW.H, p: r() * 6.28, sp: 0.8 + r() * 2.4,
      });
    }
    this.caustics = [];
    for (let i = 0; i < 20; i++) {
      this.caustics.push({
        x: r() * VIEW.W, y: r() * 150, w: 10 + r() * 30, p: r() * 6.28,
      });
    }
    this.manta = { x: -200, y: 150, dir: 1, wait: 12 + r() * 10, phase: r() * 6.28 };
  }

  /* ------------------------------------------------------------ light state */
  state(theme, weather = 'sun') {
    const sky = theme?.sky || ['#1e7fa0', '#8fe9f2'];
    const deep = theme?.deep || '#083b58';
    // Sunlit water: a bright turquoise ceiling, a saturated mid column and a
    // blue floor that still reads as depth instead of turning the frame navy.
    let top = mix(hex(sky[1]), [225, 255, 248], 0.68);
    let mid = mix(hex(sky[0]), hex(deep), 0.18);
    let bot = mix(hex(deep), [48, 154, 174], 0.44);
    let light = 1;
    let tint = [46, 164, 178, 0.035];
    let glow = 0;                 // bioluminescence at night
    switch (weather) {
      case 'night':
        light = 0.40; glow = 1;
        top = mix(top, [14, 42, 80], 0.62);
        mid = mix(mid, [8, 28, 58], 0.56);
        bot = mix(bot, [4, 18, 38], 0.62);
        tint = [26, 54, 122, 0.20];
        break;
      case 'storm':
        light = 0.60;
        top = mix(top, [92, 138, 140], 0.42);
        mid = mix(mid, [58, 110, 118], 0.40);
        bot = mix(bot, [22, 64, 78], 0.44);
        tint = [18, 48, 58, 0.22];
        break;
      case 'rain':
        light = 0.74;
        top = mix(top, [110, 180, 180], 0.28);
        mid = mix(mid, [52, 130, 142], 0.20);
        tint = [24, 70, 90, 0.14];
        break;
      case 'dusk':
        light = 0.78;
        top = mix(top, [255, 200, 140], 0.30);
        mid = mix(mid, [160, 130, 120], 0.18);
        tint = [120, 90, 90, 0.08];
        break;
      case 'snow':
        light = 0.82;
        top = mix(top, [210, 250, 255], 0.4);
        mid = mix(mid, [120, 190, 220], 0.28);
        tint = [90, 170, 210, 0.08];
        break;
      case 'glitch':
        light = 0.70; glow = 0.6;
        top = mix(top, [120, 70, 180], 0.55);
        mid = mix(mid, [40, 120, 110], 0.5);
        tint = [90, 60, 150, 0.16];
        break;
      default:
        break;
    }
    return {
      key: `${weather}|${theme?.name || ''}`, top, mid, bot, light, tint, glow,
      surface: mix(top, [235, 255, 250], 0.66),
      reef: mix(mid, bot, 0.6),
    };
  }

  buildGradient(st) {
    const cv = this.grad || (this.grad = document.createElement('canvas'));
    cv.width = VIEW.W; cv.height = VIEW.H;
    const c = cv.getContext('2d');
    const g = c.createLinearGradient(0, 0, 0, VIEW.H);
    g.addColorStop(0, css(st.top));
    g.addColorStop(0.34, css(st.mid));
    g.addColorStop(1, css(st.bot));
    c.fillStyle = g;
    c.fillRect(0, 0, VIEW.W, VIEW.H);
    // dithered bands keep the gradient in the game's pixel language
    for (let y = 2; y < VIEW.H; y += 4) {
      const f = y / VIEW.H;
      const col = f < 0.34 ? mix(st.top, st.mid, f / 0.34) : mix(st.mid, st.bot, (f - 0.34) / 0.66);
      c.fillStyle = css(col, 0.5);
      for (let x = (y / 4) % 3; x < VIEW.W; x += 3) c.fillRect(x, y, 1, 1);
    }
    this.gradKey = st.key;
  }

  update(dt) {
    this.t += dt;
    const t = this.t;
    for (const b of this.bubbles) {
      b.y -= b.sp * dt;
      b.x += Math.sin(t * 1.4 + b.sway) * 5 * dt;
      if (b.y < -8) { b.y = VIEW.H + 8; b.x = rand(0, VIEW.W); }
    }
    for (const s of this.schools) {
      s.x += s.v * s.dir * dt;
      const pad = 60;
      if (s.x > VIEW.W + pad) s.x = -pad;
      if (s.x < -pad) s.x = VIEW.W + pad;
    }
    for (const j of this.jellies) {
      j.y -= j.sp * dt;
      j.x += Math.sin(t * 0.3 + j.phase) * 5 * dt;
      if (j.y < 40) { j.y = VIEW.H + 30; j.x = rand(0, VIEW.W); }
    }
    for (const m of this.motes) {
      m.x += Math.sin(m.p + t * 0.22) * m.sp * dt;
      m.y -= m.sp * 0.5 * dt;
      if (m.y < -6) { m.y = VIEW.H + 6; m.x = rand(0, VIEW.W); }
      if (m.x < -6) m.x = VIEW.W + 6;
      if (m.x > VIEW.W + 6) m.x = -6;
    }
    const ma = this.manta;
    ma.wait -= dt;
    if (ma.wait <= 0) {
      ma.x += ma.dir * (34 + dt * 20) * dt * 3;
      if (ma.x > VIEW.W + 220 || ma.x < -220) {
        ma.dir *= -1;
        ma.wait = 18 + rand(0, 16);
        ma.y = 90 + rand(0, 120);
      }
    }
  }

  /* --------------------------------------------------------------- backdrop */
  drawBack(ctx, theme, opts = {}) {
    const st = this.state(theme, opts.weather);
    if (this.gradKey !== st.key || this.grad?.width !== VIEW.W || this.grad?.height !== VIEW.H) {
      this.buildGradient(st);
    }
    ctx.drawImage(this.grad, 0, 0);
    const cam = opts.cam || { x: 0, y: 0 };
    const t = this.t;

    // The surface overhead, seen from below: a bright ceiling with ripples.
    ctx.save();
    ctx.globalAlpha = 0.34 + st.light * 0.38;
    ctx.fillStyle = css(st.surface, 0.55);
    ctx.beginPath();
    ctx.moveTo(-12, -12);
    for (let x = -12; x <= VIEW.W + 12; x += 6) {
      const y = 22 + Math.sin(x / 44 + t * 0.6) * 5 + Math.sin(x / 15 - t * 1.1) * 2;
      ctx.lineTo(x, y);
    }
    ctx.lineTo(VIEW.W + 12, -12);
    ctx.closePath();
    ctx.fill();
    ctx.globalAlpha = 0.20 + st.light * 0.25;
    ctx.strokeStyle = css(mix(st.surface, [255, 255, 255], 0.5), 0.5);
    ctx.lineWidth = 1;
    for (let k = 0; k < 2; k++) {
      ctx.beginPath();
      for (let x = -12; x <= VIEW.W + 12; x += 8) {
        const y = 46 + k * 9 + Math.sin(x / 52 + t * 0.8 + k) * 4
          + Math.sin(x / 19 - t * 1.4) * 1.5;
        if (x === -12) ctx.moveTo(x, y); else ctx.lineTo(x, y);
      }
      ctx.stroke();
    }
    ctx.restore();

    // Light shafts falling from the surface.
    if (st.light > 0.24) {
      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      for (const r of this.rays) {
        const span = VIEW.W + 220;
        const x = ((r.x + t * r.drift - cam.x * 0.03) % span + span) % span - 110;
        ctx.globalAlpha = r.alpha * st.light * 1.35 * (0.7 + 0.3 * Math.sin(t * r.speed + r.phase));
        ctx.fillStyle = css(st.surface, 0.72);
        ctx.beginPath();
        ctx.moveTo(x, 30);
        ctx.lineTo(x + r.w, 30);
        ctx.lineTo(x + r.w * 2.2 + 60, VIEW.H);
        ctx.lineTo(x + r.w * 0.2 + 16, VIEW.H);
        ctx.closePath();
        ctx.fill();
      }
      ctx.restore();
    }

    // Caustic ribbons just under the surface.
    if (st.light > 0.3) {
      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      for (const c of this.caustics) {
        const span = VIEW.W + 80;
        const x = ((c.x + Math.sin(t * 0.4 + c.p) * 18 - cam.x * 0.04) % span + span) % span - 40;
        const y = c.y + Math.sin(t * 0.7 + c.p) * 5;
        ctx.globalAlpha = (0.05 + 0.05 * Math.sin(t * 1.2 + c.p)) * st.light;
        ctx.fillStyle = '#e8fff8';
        ctx.beginPath();
        ctx.ellipse(x, y, c.w, 2.4, 0, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    }

    this.drawReef(ctx, st, cam);
    this.drawFish(ctx, st, cam);
    this.drawJellies(ctx, st, cam);

    // drifting marine snow in the middle distance
    ctx.save();
    for (const m of this.motes) {
      const tw = 0.5 + 0.5 * Math.sin(t * 2 + m.p);
      ctx.globalAlpha = (0.10 + tw * 0.20) * (0.35 + st.light * 0.65);
      ctx.fillStyle = st.glow > 0.5 ? '#bffcff' : '#d9fff2';
      ctx.fillRect(Math.round(m.x), Math.round(m.y), 1, 1);
    }
    ctx.restore();
  }

  drawReef(ctx, st, cam) {
    // far seabed silhouettes with pixel sea fans on the ridge
    const baseY = 288 - cam.y * 0.045;
    ctx.save();
    for (let i = 0; i < 7; i++) {
      const span = VIEW.W + 260;
      const bx = ((i * 132 - cam.x * 0.05) % span + span) % span - 130;
      const h = 46 + (i % 3) * 28;
      ctx.globalAlpha = 0.26 + (i % 2) * 0.07;
      ctx.fillStyle = css(st.reef, 0.9);
      for (let row = 0; row < 12; row++) {
        const w = 92 - Math.abs(row - 6) * 9;
        ctx.fillRect(Math.round(bx - w), Math.round(baseY - row * (h / 12)),
          Math.round(w * 2), Math.ceil(h / 12) + 1);
      }
      ctx.globalAlpha = 0.34 + (i % 2) * 0.08;
      ctx.fillStyle = css(mix(st.reef, [70, 190, 160], 0.45), 0.8);
      for (let f = 0; f < 3; f++) {
        const fx = bx - 48 + f * 42;
        const fh = 14 + (f % 2) * 9;
        for (let k = 0; k < fh; k++) {
          const w = Math.max(1, Math.round((fh - k) / 3));
          ctx.fillRect(Math.round(fx - w), Math.round(baseY - h - k), w * 2, 1);
        }
      }
      ctx.globalAlpha = 1;
    }
    ctx.restore();
  }

  drawFish(ctx, st, cam) {
    const t = this.t;
    for (const s of this.schools) {
      const px0 = s.x - cam.x * 0.06;
      const py0 = s.y - cam.y * 0.04;
      for (let i = 0; i < s.n; i++) {
        const a = i * 1.7 + s.phase;
        const px = px0 + Math.cos(a) * (10 + i * 4) * s.size;
        const py = py0 + Math.sin(a * 1.3 + t * 1.2) * (4 + i * 1.6) * s.size;
        const w = 8 * s.size, h = 3.4 * s.size;
        if (px < -30 || px > VIEW.W + 30) continue;
        ctx.save();
        ctx.translate(Math.round(px), Math.round(py));
        if (s.dir < 0) ctx.scale(-1, 1);
        ctx.globalAlpha = 0.42 + st.light * 0.12;
        ctx.fillStyle = s.col;
        ctx.beginPath();
        ctx.ellipse(0, 0, w, h, 0, 0, Math.PI * 2);
        ctx.fill();
        ctx.beginPath();
        ctx.moveTo(-w, 0);
        ctx.lineTo(-w - 4 * s.size, -3 * s.size + Math.sin(t * 7 + i) * 1.4);
        ctx.lineTo(-w - 4 * s.size, 3 * s.size + Math.sin(t * 7 + i) * 1.4);
        ctx.closePath();
        ctx.fill();
        ctx.restore();
      }
    }
  }

  drawJellies(ctx, st, cam) {
    const t = this.t;
    for (const j of this.jellies) {
      const px = j.x - cam.x * 0.08;
      const py = j.y - cam.y * 0.05;
      if (px < -40 || px > VIEW.W + 40) continue;
      const pulse = 1 + Math.sin(t * 1.5 + j.phase) * 0.12;
      ctx.save();
      ctx.translate(Math.round(px), Math.round(py));
      ctx.globalAlpha = 0.22 + st.glow * 0.26;
      ctx.fillStyle = j.hue;
      ctx.beginPath();
      ctx.ellipse(0, 0, j.s * pulse, j.s * 0.7, 0, Math.PI, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = 0.14 + st.glow * 0.2;
      ctx.strokeStyle = j.hue;
      ctx.lineWidth = 1;
      for (let k = 0; k < 4; k++) {
        const ox = -j.s * 0.6 + k * j.s * 0.4;
        ctx.beginPath();
        ctx.moveTo(ox, 1);
        for (let y = 0; y < 12; y += 3) {
          ctx.lineTo(ox + Math.sin(t * 2 + k + y * 0.4) * 1.5, 1 + y + j.s * 0.4);
        }
        ctx.stroke();
      }
      ctx.restore();
    }
    ctx.globalAlpha = 1;
  }

  /* ------------------------------------------------------------- foreground */
  drawFront(ctx, theme, opts = {}) {
    const st = this.state(theme, opts.weather);
    const cam = opts.cam || { x: 0, y: 0 };
    const t = this.t;

    // A slow caustic net over the whole scene: the strongest cue that the
    // camera itself is underwater.
    if (st.light > 0.25) {
      const pat = this.causticPattern(ctx);
      if (pat) {
        ctx.save();
        ctx.globalCompositeOperation = 'lighter';
        ctx.globalAlpha = 0.085 * st.light;
        ctx.translate(-((t * 7 + cam.x * 0.2) % 128), -((t * 3.5 + cam.y * 0.2) % 64));
        ctx.fillStyle = pat;
        ctx.fillRect(0, 0, VIEW.W + 128, VIEW.H + 128);
        ctx.restore();
      }
    }

    // swaying kelp in the near field
    for (const k of this.kelp) {
      const x = k.x - cam.x * 0.13;
      if (x < -40 || x > VIEW.W + 40) continue;
      const sway = Math.sin(t * 1.1 + k.phase) * 10 + k.lean;
      ctx.save();
      ctx.globalAlpha = 0.5;
      ctx.strokeStyle = k.tone > 0.5 ? 'rgba(46,150,120,0.55)' : 'rgba(70,180,135,0.45)';
      ctx.lineWidth = 3;
      for (let b = 0; b < k.blades; b++) {
        const bx = x + (b - (k.blades - 1) / 2) * 9;
        const hh = k.h * (0.7 + b * 0.15);
        ctx.beginPath();
        ctx.moveTo(bx, VIEW.H + 8);
        ctx.quadraticCurveTo(bx + sway * 0.35, VIEW.H - hh * 0.55, bx + sway, VIEW.H - hh);
        ctx.stroke();
      }
      ctx.globalAlpha = 0.22;
      ctx.strokeStyle = 'rgba(170,255,200,0.8)';
      ctx.lineWidth = 1;
      for (let b = 0; b < k.blades; b++) {
        const bx = x + (b - (k.blades - 1) / 2) * 9;
        const hh = k.h * (0.7 + b * 0.15);
        ctx.beginPath();
        ctx.moveTo(bx, VIEW.H);
        ctx.quadraticCurveTo(bx + sway * 0.35, VIEW.H - hh * 0.55, bx + sway, VIEW.H - hh);
        ctx.stroke();
      }
      ctx.restore();
    }

    // rising bubbles
    ctx.save();
    ctx.strokeStyle = '#d9fbff';
    for (const b of this.bubbles) {
      const x = b.x - cam.x * 0.1;
      ctx.globalAlpha = 0.26;
      ctx.lineWidth = 1;
      ctx.beginPath();
      ctx.arc(x, b.y, b.rad, 0, Math.PI * 2);
      ctx.stroke();
    }
    ctx.restore();

    // the occasional manta gliding overhead
    const ma = this.manta;
    if (ma.wait <= 0) {
      const wing = Math.sin(t * 2 + ma.phase) * 7;
      ctx.save();
      ctx.translate(ma.x - cam.x * 0.05, ma.y - cam.y * 0.03);
      if (ma.dir < 0) ctx.scale(-1, 1);
      ctx.globalAlpha = 0.24;
      ctx.fillStyle = st.glow > 0.5 ? '#8fb8d8' : '#0d3b52';
      ctx.beginPath();
      ctx.moveTo(0, -6);
      ctx.quadraticCurveTo(38, -26 + wing, 54, 2);
      ctx.quadraticCurveTo(30, 10, 0, 8);
      ctx.quadraticCurveTo(-30, 10, -54, 2);
      ctx.quadraticCurveTo(-38, -26 + wing, 0, -6);
      ctx.closePath();
      ctx.fill();
      ctx.fillStyle = css(st.reef, 0.9);
      ctx.beginPath();
      ctx.moveTo(0, 8);
      ctx.lineTo(-6, 26);
      ctx.lineTo(6, 26);
      ctx.closePath();
      ctx.fill();
      ctx.restore();
    }
  }

  causticPattern(ctx) {
    if (!this.causticCv) {
      const cv = document.createElement('canvas');
      cv.width = 128; cv.height = 64;
      const c = cv.getContext('2d');
      c.strokeStyle = 'rgba(190,255,245,0.55)';
      c.lineWidth = 1;
      const r = seeded(77);
      for (let i = 0; i < 12; i++) {
        const y = r() * 64;
        c.beginPath();
        for (let x = 0; x <= 128; x += 8) {
          const yy = y + Math.sin(x / 18 + i) * 4 + Math.cos(x / 9 - i) * 2;
          if (x === 0) c.moveTo(x, yy); else c.lineTo(x, yy);
        }
        c.stroke();
      }
      for (let i = 0; i < 8; i++) {
        c.globalAlpha = 0.5;
        c.beginPath();
        c.ellipse(r() * 128, r() * 64, 6 + r() * 10, 2, 0, 0, Math.PI * 2);
        c.stroke();
        c.globalAlpha = 1;
      }
      this.causticCv = cv;
    }
    if (!this.causticPat) this.causticPat = ctx.createPattern(this.causticCv, 'repeat');
    return this.causticPat;
  }

  /* ---------------------------------------------------- title/menu backdrop */
  drawCinematic(ctx, theme, t) {
    const st = this.state(theme, 'sun');
    if (this.gradKey !== st.key || this.grad?.width !== VIEW.W || this.grad?.height !== VIEW.H) {
      this.buildGradient(st);
    }
    ctx.drawImage(this.grad, 0, 0);
    const cam = { x: t * 6, y: 0 };

    // surface far overhead
    ctx.save();
    ctx.globalAlpha = 0.4;
    ctx.fillStyle = css(st.surface, 0.6);
    ctx.beginPath();
    ctx.moveTo(-10, -10);
    for (let x = -10; x <= VIEW.W + 10; x += 6) {
      ctx.lineTo(x, 20 + Math.sin(x / 40 + t * 0.5) * 5);
    }
    ctx.lineTo(VIEW.W + 10, -10);
    ctx.closePath();
    ctx.fill();
    ctx.restore();

    // wide shafts
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    for (let i = 0; i < 12; i++) {
      const x = (i * 83 + t * 6) % (VIEW.W + 160) - 80;
      ctx.globalAlpha = 0.05 + (i % 3) * 0.025;
      ctx.fillStyle = '#bffff4';
      ctx.beginPath();
      ctx.moveTo(x, 12);
      ctx.lineTo(x + 26 + (i % 4) * 8, 12);
      ctx.lineTo(x + 120 + (i % 5) * 22, VIEW.H);
      ctx.lineTo(x + 20, VIEW.H);
      ctx.closePath();
      ctx.fill();
    }
    ctx.restore();

    this.drawReef(ctx, st, cam);

    // big foreground reef shelf and kelp framing the title
    ctx.save();
    ctx.globalAlpha = 0.75;
    ctx.fillStyle = css(mix(st.bot, [6, 24, 40], 0.4), 0.9);
    ctx.beginPath();
    ctx.moveTo(-20, VIEW.H + 10);
    ctx.lineTo(-20, 300);
    for (let x = -20; x <= VIEW.W + 20; x += 16) {
      ctx.lineTo(x, 300 + Math.sin(x / 90 + t * 0.4) * 10 + Math.sin(x / 33) * 4);
    }
    ctx.lineTo(VIEW.W + 20, VIEW.H + 10);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
    for (const k of this.kelp.slice(0, 6)) {
      const x = k.x * 0.4 + (k.x > VIEW.W / 2 ? VIEW.W * 0.62 : 0);
      const sway = Math.sin(t * 1.1 + k.phase) * 12;
      ctx.save();
      ctx.globalAlpha = 0.42;
      ctx.strokeStyle = 'rgba(60,170,130,0.6)';
      ctx.lineWidth = 4;
      ctx.beginPath();
      ctx.moveTo(x, VIEW.H);
      ctx.quadraticCurveTo(x + sway * 0.4, VIEW.H - k.h * 0.6, x + sway, VIEW.H - k.h * 1.4);
      ctx.stroke();
      ctx.restore();
    }

    this.drawFish(ctx, st, cam);
    this.drawJellies(ctx, st, cam);

    // a manta crossing the hero shot
    const ma = this.manta;
    ma.x += 0.0;
    const mx = VIEW.W * 0.56 + Math.sin(t * 0.16) * 60;
    const my = 128 + Math.sin(t * 0.3) * 8;
    const wing = Math.sin(t * 1.7) * 9;
    ctx.save();
    ctx.translate(mx, my);
    ctx.globalAlpha = 0.35;
    ctx.fillStyle = '#0a3247';
    ctx.beginPath();
    ctx.moveTo(0, -10);
    ctx.quadraticCurveTo(64, -40 + wing, 92, 4);
    ctx.quadraticCurveTo(50, 16, 0, 12);
    ctx.quadraticCurveTo(-50, 16, -92, 4);
    ctx.quadraticCurveTo(-64, -40 + wing, 0, -10);
    ctx.closePath();
    ctx.fill();
    ctx.fillStyle = '#0a3247';
    ctx.beginPath();
    ctx.moveTo(0, 12);
    ctx.lineTo(-8, 52);
    ctx.lineTo(8, 52);
    ctx.closePath();
    ctx.fill();
    ctx.restore();

    // bubbles
    ctx.save();
    ctx.strokeStyle = '#dcfeff';
    for (const b of this.bubbles) {
      ctx.globalAlpha = 0.28;
      ctx.beginPath();
      ctx.arc(b.x, b.y, b.rad, 0, Math.PI * 2);
      ctx.stroke();
    }
    ctx.restore();

    // drifting motes
    ctx.save();
    for (const m of this.motes) {
      ctx.globalAlpha = 0.16 + 0.16 * Math.sin(t * 2 + m.p);
      ctx.fillStyle = '#c7fff2';
      ctx.fillRect(Math.round(m.x), Math.round(m.y), 1, 1);
    }
    ctx.restore();
  }

  ambient(theme, weather) {
    const st = this.state(theme, weather);
    return css(st.tint, st.tint[3]);
  }
}

export { clamp };
