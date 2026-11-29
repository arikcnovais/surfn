/* =========================================================================
   Sea — layered, animated ocean: swells, foam, spray, rain, lightning,
   snow, gulls and the cinematic title screen waves.
   ========================================================================= */
import { VIEW, clamp, rand, lerp } from '../engine/core.js';
import { paletteFor } from './terrain.js';
import { Underwater } from './underwater.js';

const WEATHER = {
  sun: { waves: 1, rain: 0, snow: 0, gloom: 0, bolts: 0 },
  dusk: { waves: 1.15, rain: 0, snow: 0, gloom: 0.15, bolts: 0 },
  snow: { waves: 0.85, rain: 0, snow: 1, gloom: 0.25, bolts: 0 },
  night: { waves: 0.9, rain: 0, snow: 0, gloom: 0.55, bolts: 0 },
  storm: { waves: 2.3, rain: 1, snow: 0, gloom: 0.5, bolts: 1 },
  rain: { waves: 1.35, rain: 1, snow: 0, gloom: 0.2, bolts: 0 },
  glitch: { waves: 1.5, rain: 0.3, snow: 0, gloom: 0.65, bolts: 0.5 },
};

export class Sea {
  constructor() {
    this.t = 0;
    this.weather = 'sun';
    this.cfg = WEATHER.sun;
    this.rain = [];
    this.snow = [];
    this.gulls = [];
    this.flash = 0;
    this.boltT = rand(4, 10);
    this.rogue = null;
    this.spray = [];
    this.shimmer = [];
    this.density = 1;
    // The camera is underwater now: Oceanidatic's water column replaces the
    // sky, sun and surface bands with shafts, caustics, reef and marine life.
    this.under = new Underwater();
    this.rebuild();
  }

  /** Quality tier sets how many weather particles exist at all. */
  setDensity(d) {
    const next = Math.max(0, Math.min(1, d));
    if (next === this.density) return;
    this.density = next;
    this.rebuild();
  }

  rebuild() {
    const n = (base) => Math.max(2, Math.round(base * this.density));
    this.rain.length = 0;
    this.snow.length = 0;
    this.gulls.length = 0;
    this.shimmer.length = 0;
    for (let i = 0; i < n(46); i++) {
      this.rain.push({ x: rand(0, VIEW.W), y: rand(0, VIEW.H), s: rand(180, 340), l: rand(4, 12) });
    }
    for (let i = 0; i < n(60); i++) {
      this.snow.push({ x: rand(0, VIEW.W), y: rand(0, VIEW.H), s: rand(10, 30), r: rand(0.6, 1.8) });
    }
    for (let i = 0; i < n(5); i++) {
      this.gulls.push({ x: rand(-40, VIEW.W + 40), y: rand(30, 130), s: rand(6, 12),
        ph: rand(0, 6), sp: rand(4, 12) });
    }
    for (let i = 0; i < n(18); i++) {
      this.shimmer.push({ x: rand(0, VIEW.W), y: rand(120, VIEW.H), ph: rand(0, 6), s: rand(1, 2) });
    }
  }

  reset(weather) {
    this.setWeather(weather || 'sun');
    this.t = 0;
    this.flash = 0;
    this.rogue = null;
    this.spray.length = 0;
  }

  setWeather(w) {
    this.weather = WEATHER[w] ? w : 'sun';
    this.cfg = WEATHER[this.weather];
  }

  triggerRogue() {
    this.rogue = { t: 0, dur: 2.6, warned: true };
  }

  /** wave speed multiplier for the physics ask */
  get wavePower() { return this.cfg.waves; }

  /** gentle iso-space current, different at every point of the pool */
  forceAt(gx, gy) {
    const t = this.t;
    const a = Math.sin(gx * 0.55 + gy * 0.31 + t * 1.15);
    const b = Math.cos(gy * 0.47 - gx * 0.24 + t * 0.83);
    const k = 1.6 * this.cfg.waves;
    return { x: (a * 1.5 + b * 0.7) * k * 0.45, y: (b * 1.5 - a * 0.7) * k * 0.45 };
  }

  update(dt, weather) {
    this.t += dt;
    this.under.update(dt);
    if (weather) this.setWeather(weather);
    const c = this.cfg;
    // underwater there is no rain: the streaks are suspended silt, sinking
    // slowly enough to read as water, not weather
    for (const d of this.rain) {
      d.y += d.s * 0.12 * dt;
      d.x -= d.s * 0.05 * dt;
      if (d.y > VIEW.H + 12) { d.y = -12; d.x = rand(0, VIEW.W + 120); }
      if (d.x < -12) d.x = VIEW.W + 12;
    }
    for (const d of this.snow) {
      d.y += d.s * 0.5 * dt;
      d.x += Math.sin(this.t * 1.4 + d.r * 3) * 9 * dt;
      if (d.y > VIEW.H + 6) { d.y = -6; d.x = rand(0, VIEW.W); }
    }
    for (const g of this.gulls) {
      g.x += g.sp * dt;
      g.y += Math.sin(this.t * 0.7 + g.ph) * 5 * dt;
      if (g.x > VIEW.W + 50) g.x = -50;
    }
    if (this.flash > 0) this.flash = Math.max(0, this.flash - dt * 4);
    if (c.bolts) {
      this.boltT -= dt;
      if (this.boltT <= 0) {
        this.boltT = rand(3.5, 9);
        this.flash = rand(0.35, 0.9);
      }
    }
    if (this.rogue) {
      this.rogue.t += dt;
      if (this.rogue.t > this.rogue.dur) this.rogue = null;
    }
    for (let i = this.spray.length - 1; i >= 0; i--) {
      const p = this.spray[i];
      p.t += dt;
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      p.vy += (p.rise ? -26 : 120) * dt;
      if (p.rise) p.x += Math.sin(p.t * 6 + (p.sway || 0)) * 8 * dt;
      if (p.t > p.life) this.spray.splice(i, 1);
    }
  }

  /* A board carving underwater throws bubbles, not droplets, so the burst
     rises and slows instead of falling back down. */
  splash(x, y, n = 5) {
    for (let i = 0; i < n; i++) {
      this.spray.push({
        x, y, vx: rand(-26, 26), vy: rand(-46, -10), t: 0, rise: true, sway: rand(0, 6.28),
        life: rand(0.45, 1.0), col: Math.random() < 0.5 ? '#e6feff' : '#9fe6f2',
      });
    }
  }

  /* ------------------------------------------------------------- background */
  drawBackdrop(ctx, theme, opts = {}) {
    this.under.drawBack(ctx, theme, { cam: opts.cam, weather: this.weather });
    // storm gloom is thicker underwater: the light never reaches the reef
    if (this.cfg.gloom) {
      ctx.fillStyle = `rgba(6,22,34,${(this.cfg.gloom * 0.45).toFixed(3)})`;
      ctx.fillRect(0, 0, VIEW.W, VIEW.H);
    }
  }

  waveBand(ctx, y, amp, wavelength, phase, color, alpha = 1) {
    ctx.save();
    ctx.globalAlpha = alpha;
    ctx.beginPath();
    ctx.moveTo(-10, VIEW.H + 10);
    for (let x = -10; x <= VIEW.W + 10; x += 10) {
      const yy = y + Math.sin(x / wavelength + phase) * amp
        + Math.sin(x / (wavelength * 0.37) + phase * 1.7) * amp * 0.35;
      ctx.lineTo(x, yy);
    }
    ctx.lineTo(VIEW.W + 10, VIEW.H + 10);
    ctx.closePath();
    ctx.fillStyle = color;
    ctx.fill();
    ctx.restore();
  }

  /* ------------------------------------------------------- title / menu art */
  drawCinematic(ctx, theme, t = this.t) {
    this.under.drawCinematic(ctx, theme, t);
    if (this.cfg.gloom) {
      ctx.fillStyle = `rgba(6,22,34,${(this.cfg.gloom * 0.4).toFixed(3)})`;
      ctx.fillRect(0, 0, VIEW.W, VIEW.H);
    }
  }

  crest(ctx, y, amp, wavelength, phase, fill, foam) {
    ctx.beginPath();
    ctx.moveTo(-10, VIEW.H);
    for (let x = -10; x <= VIEW.W + 10; x += 8) {
      const yy = y + Math.sin(x / wavelength + phase) * amp
        + Math.sin(x / (wavelength * 0.33) - phase) * amp * 0.3;
      ctx.lineTo(x, yy);
    }
    ctx.lineTo(VIEW.W + 10, VIEW.H);
    ctx.closePath();
    ctx.fillStyle = fill;
    ctx.fill();
    ctx.strokeStyle = foam;
    ctx.lineWidth = 2;
    ctx.stroke();
  }

  /* ---------------------------------------------------------------- overlay */
  drawWeather(ctx, theme) {
    const c = this.cfg;
    if (c.rain) {
      ctx.globalAlpha = 0.26;
      ctx.strokeStyle = '#a9d8dc';
      ctx.lineWidth = 1;
      for (const d of this.rain) {
        ctx.beginPath();
        ctx.moveTo(d.x, d.y);
        ctx.lineTo(d.x - d.l * 0.2, d.y + d.l * 0.6);
        ctx.stroke();
      }
      ctx.globalAlpha = 1;
    }
    if (c.snow) {
      ctx.globalAlpha = 0.55;
      for (const d of this.snow) {
        ctx.fillStyle = d.r > 1.3 ? '#ffffff' : '#dbeaf6';
        ctx.fillRect(Math.round(d.x), Math.round(d.y), Math.ceil(d.r), Math.ceil(d.r));
      }
      ctx.globalAlpha = 1;
    }
    // bubbles, kelp and the caustic net ride in front of the world
    this.under.drawFront(ctx, theme, { weather: this.weather });
    if (this.flash > 0) {
      ctx.fillStyle = `rgba(200,240,255,${this.flash * 0.45})`;
      ctx.fillRect(0, 0, VIEW.W, VIEW.H);
    }
    for (const p of this.spray) {
      ctx.globalAlpha = clamp(1 - p.t / p.life, 0, 1);
      ctx.fillStyle = p.col;
      ctx.fillRect(Math.round(p.x), Math.round(p.y), 2, 2);
    }
    ctx.globalAlpha = 1;
  }

  drawRogue(ctx) {
    if (!this.rogue) return null;
    const p = clamp(this.rogue.t / this.rogue.dur, 0, 1);
    const y = VIEW.H + 80 - p * (VIEW.H + 220);
    ctx.save();
    ctx.globalAlpha = 0.85;
    ctx.beginPath();
    ctx.moveTo(-20, VIEW.H);
    ctx.lineTo(-20, y + 30);
    for (let x = -20; x <= VIEW.W + 20; x += 12) {
      const yy = y + 30 - 70 - Math.sin(x / 55 + this.t * 3) * 16;
      ctx.lineTo(x, yy);
    }
    ctx.lineTo(VIEW.W + 20, VIEW.H);
    ctx.closePath();
    const g = ctx.createLinearGradient(0, y - 80, 0, VIEW.H);
    g.addColorStop(0, 'rgba(150,220,236,0.95)');
    g.addColorStop(0.35, 'rgba(56,150,190,0.9)');
    g.addColorStop(1, 'rgba(16,70,110,0.75)');
    ctx.fillStyle = g;
    ctx.fill();
    ctx.strokeStyle = 'rgba(255,255,255,0.9)';
    ctx.lineWidth = 4;
    ctx.stroke();
    ctx.restore();
    return p;
  }
}

/* --------------------------------------------------------- menu wave sparks */
export function drawSparkles(ctx, t, theme) {
  ctx.save();
  for (let i = 0; i < 24; i++) {
    const x = (i * 83 + t * (12 + (i % 4) * 6)) % VIEW.W;
    const y = 250 + Math.sin(i + t * 0.8) * 40;
    ctx.globalAlpha = 0.25 + (Math.sin(t * 3 + i) + 1) * 0.2;
    ctx.fillStyle = i % 5 === 0 ? (theme?.ui || '#ffe066') : '#eafaff';
    ctx.fillRect(Math.round(x), Math.round(y), 1 + (i % 2), 1);
  }
  ctx.globalAlpha = 1;
  ctx.restore();
}

export { lerp };
