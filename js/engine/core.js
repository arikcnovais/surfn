/* =========================================================================
   Journeys to the Skies — "Paperwing" mini engine
   A tiny component engine for 2.5D billboard sprites on an isometric island.
   ========================================================================= */

import { t } from './i18n.js';

export const VIEW = { W: 640, H: 360 };

/* Pixel-art grid: the stage is rendered at (close to) one buffer pixel per
   device pixel, then nearest-neighbour scaled by an exact whole block count.
   It used to sit at 0.75, which on a 2x display meant every art pixel became
   a 3-device-pixel brick; a full 1.0 keeps the chunky edges the art has but
   stops the tiles and sprites from looking blurred-up. */
export const PIXEL_SCALE = 1.0;

/* One UI typeface for the whole game. Comic Relief (an open Comic Sans) is
   shipped in assets/fonts and inlined into the single-file build, so the look
   never depends on the machine having Comic Sans installed. */
export const UI_FONT = '"Comic Relief", "Comic Sans MS", "Comic Sans", "Comic Neue", "Trebuchet MS", "DejaVu Sans", Verdana, sans-serif';
export const textSize = (s) => (s <= 10 ? s + 2 : s + 1);
export const TILE = { W: 48, H: 24 };

export const clamp = (v, a, b) => (v < a ? a : v > b ? b : v);
export const lerp = (a, b, t) => a + (b - a) * t;
export const rand = (a = 0, b = 1) => a + Math.random() * (b - a);
export const randInt = (a, b) => Math.floor(rand(a, b + 1));
export const pick = (arr) => arr[Math.floor(Math.random() * arr.length)];
export const dist = (x1, y1, x2, y2) => Math.hypot(x2 - x1, y2 - y1);

export const isoX = (gx, gy) => (gx - gy) * (TILE.W / 2);
export const isoY = (gx, gy) => (gx + gy) * (TILE.H / 2);
export function screenToIso(sx, sy) {
  const a = sx / (TILE.W / 2);
  const b = sy / (TILE.H / 2);
  return { gx: (a + b) / 2, gy: (b - a) / 2 };
}

/* --------------------------------------------------------------- renderer */
export class Screen {
  constructor(canvas) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.buffer = document.createElement('canvas');
    this.buffer.width = VIEW.W;
    this.buffer.height = VIEW.H;
    this.ctx2 = this.buffer.getContext('2d');
    this.ctx2.imageSmoothingEnabled = false;
    // The HUD and menus live on their own full-resolution layer: the island
    // keeps the chunky pixel grid, but type is drawn at native screen pixels
    // so it stays crisp instead of being blown up with the world buffer.
    this.uiCanvas = document.createElement('canvas');
    this.uiCtx = this.uiCanvas.getContext('2d', { alpha: true });
    this.uiBlocks = 1;
    this.scale = 1; this.ox = 0; this.oy = 0; this.dpr = 1;
    // Quality caps: potato phones render the 640x360 frame 1:1, strong
    // machines supersample up to 4x. game.applyPerf() sets these.
    this.dprCap = 2;
    this.resize();
    window.addEventListener('resize', () => this.resize());
    // mobile browsers resize the visual viewport when the address bar shows
    // or hides, and that does not always fire a window resize
    window.visualViewport?.addEventListener('resize', () => this.resize());
  }
  resize() {
    const w = Math.max(320, window.innerWidth);
    const h = Math.max(240, window.innerHeight);
    this.w = w; this.h = h;
    this.dpr = Math.min(this.dprCap, window.devicePixelRatio || 1);
    this.canvas.width = Math.floor(w * this.dpr);
    this.canvas.height = Math.floor(h * this.dpr);
    this.canvas.style.width = w + 'px';
    this.canvas.style.height = h + 'px';
    this.uiCanvas.width = this.canvas.width;
    this.uiCanvas.height = this.canvas.height;
    // The world view follows the browser aspect ratio. The UI keeps a 360px
    // tall safe frame; on ultrawide screens (21:9, 21:6) it widens up to 960
    // logical pixels so menus use the extra space instead of floating in a
    // tiny 640px island. 16:9 stays exactly 640x360; 4:3 letterboxes vertically.
    const aspect = w / h;
    if (aspect >= 16 / 9) {
      VIEW.H = 360;
      VIEW.W = Math.max(640, Math.round(360 * aspect));
    } else {
      VIEW.W = 640;
      VIEW.H = Math.max(360, Math.round(640 / aspect));
    }
    this.uiW = aspect > 16 / 9 ? Math.min(960, Math.round(360 * aspect)) : 640;
    this.uiH = 360;
    this.uiX = Math.round((VIEW.W - this.uiW) / 2);
    this.uiY = Math.round((VIEW.H - this.uiH) / 2);
    // 1/16 steps fill small phones and odd laptop sizes much better than the
    // old 1/8 ladder, which left big letterbox bars on 1366-wide screens.
    const s = Math.min(w / VIEW.W, h / VIEW.H);
    this.scale = Math.max(0.25, Math.floor(s * 16) / 16);
    this.ox = Math.round((w - VIEW.W * this.scale) / 2);
    this.oy = Math.round((h - VIEW.H * this.scale) / 2);
    // Pixel-art grid: render the stage below its logical size, then stretch
    // the buffer back by an exact whole-number factor in present(). Without
    // that integer step a 0.75 buffer lands on screen as uneven 2px/3px
    // stripes, which turns the tiles' dither into fizzing noise.
    const grid = this.scale * this.dpr;
    this.pixelBlocks = Math.max(1, Math.round(grid / PIXEL_SCALE));
    this.renderScale = grid / this.pixelBlocks;
    this.buffer.width = Math.max(1, Math.round(VIEW.W * this.renderScale));
    this.buffer.height = Math.max(1, Math.round(VIEW.H * this.renderScale));
    this.ctx.imageSmoothingEnabled = false;
    // The UI layer uses the exact stage scale: canvas type is vector, so it
    // stays sharp at fractional scales, and the layer never outgrows the
    // letterbox (rounding up used to clip the right/bottom of every menu).
    this.uiBlocks = Math.max(0.5, this.scale * this.dpr);
  }
  begin() {
    const c = this.ctx2;
    c.setTransform(this.renderScale, 0, 0, this.renderScale, 0, 0);
    c.clearRect(0, 0, VIEW.W, VIEW.H);
    c.imageSmoothingEnabled = false;
    return c;
  }
  /* Full-resolution layer for the HUD and menus. Logical coordinates match
     the world stage (same origin, same safe frame), but the transform uses
     whole device pixels so text renders sharply. */
  beginUI() {
    const c = this.uiCtx;
    c.setTransform(1, 0, 0, 1, 0, 0);
    c.clearRect(0, 0, this.uiCanvas.width, this.uiCanvas.height);
    c.imageSmoothingEnabled = false;
    const k = this.uiBlocks || this.scale * this.dpr || 1;
    c.setTransform(k, 0, 0, k, Math.round(this.ox * this.dpr), Math.round(this.oy * this.dpr));
    return c;
  }

  present() {
    // catch panel/window changes that do not fire a resize event
    if (window.innerWidth !== this.w || window.innerHeight !== this.h) this.resize();
    const c = this.ctx;
    const w = window.innerWidth, h = window.innerHeight;
    c.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    // Leave the letterbox transparent: the page's sky gradient shows through.
    c.clearRect(0, 0, w, h);
    // The buffer is deliberately smaller than the screen: stretch it by its
    // exact block count with nearest-neighbour so every art pixel becomes the
    // same square on screen.
    const b = this.pixelBlocks || 1;
    c.imageSmoothingEnabled = false;
    c.drawImage(this.buffer, this.ox, this.oy,
      (this.buffer.width * b) / this.dpr, (this.buffer.height * b) / this.dpr);
    // the crisp layer rides on top at native resolution
    c.drawImage(this.uiCanvas, 0, 0, w, h);
  }
  toInternal(clientX, clientY) {
    const r = this.canvas.getBoundingClientRect();
    return {
      x: (clientX - r.left - this.ox) / this.scale,
      y: (clientY - r.top - this.oy) / this.scale,
    };
  }
}

/* ------------------------------------------------------------------ input */
export class Input {
  constructor(screen) {
    this.screen = screen;
    this.keys = new Set();
    this.pressed = new Set();
    this.virtual = new Set();
    this.virtualPressed = new Set();
    this.typed = '';
    this.mouse = { x: -99, y: -99, down: false, clicked: false, moved: false };
    this.anyInput = false;
    // Gamepads: every pad is polled once per frame and folded into separate
    // key sets, so a pad never fights the keyboard or the touch stick.
    this.pads = [];
    this.padKeys = new Set();
    this.padPressed = new Set();
    this.padPrev = [];
    this.padLayouts = ['p1', 'p2', 'p1', 'p2'];

    window.addEventListener('keydown', (e) => {
      // Tab opens the scoring card, so it must not move focus off the canvas
      if (['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'Space', 'Tab'].includes(e.code)) e.preventDefault();
      if (!this.keys.has(e.code)) this.pressed.add(e.code);
      this.keys.add(e.code);
      if (e.key && e.key.length === 1) this.typed += e.key;
      this.anyInput = true;
    });
    window.addEventListener('keyup', (e) => this.keys.delete(e.code));
    window.addEventListener('blur', () => this.keys.clear());

    const move = (e) => {
      const p = this.screen.toInternal(e.clientX, e.clientY);
      this.mouse.x = p.x; this.mouse.y = p.y; this.mouse.moved = true;
    };
    screen.canvas.addEventListener('mousemove', move);
    screen.canvas.addEventListener('mousedown', (e) => {
      move(e);
      this.mouse.down = true;
      this.mouse.clicked = true;
      this.anyInput = true;
    });
    screen.canvas.addEventListener('pointerdown', (e) => {
      if (e.pointerType !== 'touch') return;
      e.preventDefault();
      move(e);
      this.mouse.down = true;
      this.mouse.clicked = true;
      this.anyInput = true;
    }, { passive: false });
    window.addEventListener('mouseup', () => (this.mouse.down = false));
    screen.canvas.addEventListener('contextmenu', (e) => e.preventDefault());
  }
  pressVirtual(code) {
    if (!this.virtual.has(code)) this.virtualPressed.add(code);
    this.virtual.add(code);
    this.anyInput = true;
  }
  releaseVirtual(code) { this.virtual.delete(code); }
  clearVirtual() { this.virtual.clear(); this.virtualPressed.clear(); }
  down(...codes) {
    return codes.some((c) => this.keys.has(c) || this.virtual.has(c) || this.padKeys.has(c));
  }
  hit(...codes) {
    return codes.some((c) => this.pressed.has(c) || this.virtualPressed.has(c) || this.padPressed.has(c));
  }

  /* Read every connected pad. Standard-mapped Xbox, PlayStation (3/4/5),
     Switch Pro and most USB/PS2 adapters expose the same axes/buttons, so one
     positional map covers them; non-standard pads still get axes + face
     buttons by index instead of being ignored. */
  pollPads() {
    const api = navigator.getGamepads || navigator.webkitGetGamepads;
    if (!api) return;
    let list;
    try { list = api.call(navigator) || []; } catch { return; }
    const pads = [];
    for (let i = 0; i < list.length && pads.length < 4; i++) {
      const p = list[i];
      if (!p) continue;
      pads.push(p);
    }
    this.pads = pads.map((p, i) => ({
      index: p.index, id: p.id, mapping: p.mapping || 'non-standard', slot: i,
    }));
    const held = new Set();
    pads.forEach((p, slot) => {
      const mine = new Set();
      const ax = p.axes && p.axes.length ? p.axes : [0, 0];
      const b = p.buttons || [];
      const btn = (i) => !!(b[i] && (b[i].pressed || b[i].value > 0.5));
      const up = btn(12) || ax[1] < -0.35;
      const down = btn(13) || ax[1] > 0.35;
      const left = btn(14) || ax[0] < -0.35;
      const right = btn(15) || ax[0] > 0.35;
      // swap face buttons on Nintendo-style pads so A stays the jump button
      const swap = /nintendo|switch|joy-con/i.test(p.id || '');
      const face = swap ? { a: 1, b: 0, x: 3, y: 2 } : { a: 0, b: 1, x: 2, y: 3 };
      const layout = this.padLayouts[slot] || (slot % 2 ? 'p2' : 'p1');
      const K = layout === 'p2'
        ? { up: 'ArrowUp', down: 'ArrowDown', left: 'ArrowLeft', right: 'ArrowRight',
          jump: 'Enter', grab: 'Comma', spin: 'Period', flip: 'Slash',
          boost: 'ShiftRight', menu: 'Escape' }
        : { up: 'KeyW', down: 'KeyS', left: 'KeyA', right: 'KeyD',
          jump: 'Space', grab: 'KeyJ', spin: 'KeyK', flip: 'KeyL',
          boost: 'ShiftLeft', menu: 'Escape' };
      const add = (code, on) => { if (on) { held.add(code); mine.add(code); } };
      add(K.up, up); add(K.down, down); add(K.left, left); add(K.right, right);
      add(K.jump, btn(face.a));
      add(K.grab, btn(face.x));
      add(K.spin, btn(face.y));
      add(K.flip, btn(face.b));
      add(K.boost, btn(6) || btn(7) || btn(4) || btn(5));
      add(K.menu, btn(9));
      // edge presses for menus / jump / tricks
      for (const code of mine) {
        if (!this.padPrev[slot] || !this.padPrev[slot].has(code)) this.padPressed.add(code);
      }
      this.padPrev[slot] = mine;
    });
    this.padKeys = held;
    for (let i = 0; i < this.padPrev.length; i++) {
      if (!pads[i]) this.padPrev[i] = null;
    }
  }

  endFrame() {
    this.pressed.clear();
    this.virtualPressed.clear();
    this.padPressed.clear();
    this.typed = '';
    this.mouse.clicked = false;
  }
}

/* ----------------------------------------------------------------- assets */
export class Assets {
  constructor() {
    this.images = {};
    this.atlas = {};
  }
  async load() {
    const img = (src) => new Promise((res, rej) => {
      const i = new Image();
      i.onload = () => res(i);
      i.onerror = () => rej(new Error('failed to load ' + src));
      i.src = src;
    });
    const atlasJson = await fetch('assets/atlas.json').then((r) => r.json());
    this.atlas = atlasJson.frames;
    this.images.atlas = await img('assets/' + atlasJson.image);
  }
  has(name) { return !!this.atlas[name]; }
  frame(name) { return this.atlas[name]; }
  /** draw an atlas frame anchored at its bottom-centre unless told otherwise */
  draw(ctx, name, x, y, opts = {}) {
    const f = this.atlas[name];
    if (!f) return;
    const { flip = false, alpha = 1, anchor = 'bottom', scale = 1 } = opts;
    let dx = Math.round(x - f[2] * scale / 2);
    let dy = Math.round(y - f[3] * scale);
    if (anchor === 'center') { dx = Math.round(x - f[2] * scale / 2); dy = Math.round(y - f[3] * scale / 2); }
    if (anchor === 'top') { dx = Math.round(x - f[2] * scale / 2); dy = Math.round(y); }
    if (flip) {
      ctx.save();
      ctx.translate(dx + f[2] * scale, dy);
      ctx.scale(-1, 1);
      if (alpha < 1) ctx.globalAlpha = alpha;
      ctx.drawImage(this.images.atlas, f[0], f[1], f[2], f[3], 0, 0,
        Math.round(f[2] * scale), Math.round(f[3] * scale));
      ctx.restore();
      return;
    }
    if (alpha < 1) ctx.globalAlpha = alpha;
    ctx.drawImage(this.images.atlas, f[0], f[1], f[2], f[3], dx, dy,
      Math.round(f[2] * scale), Math.round(f[3] * scale));
    if (alpha < 1) ctx.globalAlpha = 1;
  }
}

/* ------------------------------------------------------------ paper actors */
export class Entity {
  constructor(x = 0, y = 0) { this.x = x; this.y = y; this.components = {}; }
  add(name, comp) { comp.entity = this; this.components[name] = comp; return comp; }
  get(name) { return this.components[name]; }
  update(dt) { for (const k in this.components) this.components[k].update?.(dt, this); }
}

export class Animator {
  constructor(clips, start = 'idle') {
    this.clips = clips;
    this.name = start;
    this.time = 0;
    this.index = 0;
    this.playing = true;
    this.onEnd = null;
  }
  play(name, { restart = false } = {}) {
    if (this.name === name && !restart) return;
    this.name = name; this.time = 0; this.index = 0; this.playing = true;
  }
  get clip() { return this.clips[this.name]; }
  update(dt) {
    const c = this.clip;
    if (!c || !this.playing) return;
    this.time += dt;
    const step = c.duration / 1000;
    const count = c.frames.length;
    while (this.time >= step) {
      this.time -= step;
      if (this.index + 1 >= count) {
        if (c.loop) this.index = 0;
        else { this.playing = false; this.onEnd?.(); return; }
      } else this.index++;
    }
  }
}

/* ----------------------------------------------------------------- camera */
export class Camera {
  constructor() {
    this.x = 0; this.y = 0;
    this.tx = 0; this.ty = 0;
    this.shake = 0;
    this.ox = 0; this.oy = 0;
    this.bounds = null;
  }
  snapTo(x, y) { this.x = this.tx = x; this.y = this.ty = y; }
  follow(x, y, dt) {
    this.tx = x; this.ty = y;
    const k = 1 - Math.pow(0.0008, dt);
    this.x = lerp(this.x, this.tx, k);
    this.y = lerp(this.y, this.ty, k);
    if (this.bounds) {
      const b = this.bounds;
      this.x = clamp(this.x, b.minX, b.maxX);
      this.y = clamp(this.y, b.minY, b.maxY);
    }
    this.shake = Math.max(0, this.shake - dt * 26);
    if (this.shakeEnabled === false) this.shake = 0;
    // A decaying two-tone wobble reads as an impact. Per-frame randomness
    // (the old rand(-shake, shake)) just looked like a broken picture.
    this.shakeT = (this.shakeT || 0) + dt;
    this.ox = this.shake ? Math.sin(this.shakeT * 41) * this.shake : 0;
    this.oy = this.shake ? Math.cos(this.shakeT * 29) * this.shake * 0.7 : 0;
  }
  toScreen(wx, wy) {
    return { x: Math.round(wx - this.x + VIEW.W / 2 + this.ox), y: Math.round(wy - this.y + VIEW.H / 2 + this.oy) };
  }
  toWorld(sx, sy) {
    return { x: sx + this.x - VIEW.W / 2, y: sy + this.y - VIEW.H / 2 };
  }
  kick(n) { this.shake = Math.min(6, this.shake + n); }
}

/* --------------------------------------------------------------- particles */
const P_COLORS = {
  leaf: ['#3d6b3a', '#4f8a4a', '#68ab50', '#8ecf63'],
  wood: ['#7a4d2f', '#9a6840', '#bd8b5c'],
  stone: ['#5a6273', '#767e91', '#9aa2b3'],
  water: ['#59a9c9', '#92d2e4', '#c9eef7'],
  spark: ['#ffe066', '#ffc978', '#fffbe8'],
  dust: ['#dcb282', '#bd8b5c', '#9a6840'],
  fiber: ['#8ecf63', '#b7e07a', '#3d6b3a'],
  heart: ['#ff5a5f', '#ff8f6b'],
  star: ['#ffe14d', '#fffbe8', '#f2c531'],
  ember: ['#ff8f6b', '#ffe066', '#e8702b'],
};

export class Particles {
  constructor() { this.list = []; this.texts = []; this.cap = 520; }
  burst(x, y, type, n = 8, opts = {}) {
    const cols = P_COLORS[type] || P_COLORS.dust;
    for (let i = 0; i < n; i++) {
      const a = opts.angle !== undefined
        ? opts.angle + rand(-(opts.spread ?? 1.2), opts.spread ?? 1.2)
        : rand(0, Math.PI * 2);
      const sp = rand(opts.speed?.[0] ?? 12, opts.speed?.[1] ?? 46);
      this.list.push({
        x, y, vx: Math.cos(a) * sp, vy: Math.sin(a) * sp - (opts.lift ?? 14),
        life: rand(opts.life?.[0] ?? 0.35, opts.life?.[1] ?? 0.8), max: 1,
        size: rand(1, opts.big ? 3.4 : 2.4), color: pick(cols),
        grav: opts.grav ?? 90, glow: opts.glow ?? false, type,
      });
    }
    for (const p of this.list) p.max = p.life;
    // A hard ceiling keeps a long combo from turning into a frame drop.
    if (this.list.length > this.cap) this.list.splice(0, this.list.length - this.cap);
  }
  text(x, y, str, color = '#fbeec8') {
    this.texts.push({ x, y, str, color, life: 1.1, max: 1.1 });
  }
  update(dt) {
    for (let i = this.list.length - 1; i >= 0; i--) {
      const p = this.list[i];
      p.life -= dt;
      if (p.life <= 0) {
        // swap-pop: no splice shifting the whole list on every dead spark
        this.list[i] = this.list[this.list.length - 1];
        this.list.pop();
        continue;
      }
      p.x += p.vx * dt; p.y += p.vy * dt;
      p.vy += p.grav * dt;
      p.vx *= 1 - 1.6 * dt;
    }
    for (let i = this.texts.length - 1; i >= 0; i--) {
      const t = this.texts[i];
      t.life -= dt; t.y -= 16 * dt;
      if (t.life <= 0) this.texts.splice(i, 1);
    }
  }
  draw(ctx) {
    for (const p of this.list) {
      const a = clamp(p.life / p.max, 0, 1);
      ctx.globalAlpha = a;
      ctx.fillStyle = p.color;
      const s = p.size;
      ctx.fillRect(Math.round(p.x - s / 2), Math.round(p.y - s / 2), Math.round(s), Math.round(s));
    }
    ctx.globalAlpha = 1;
  }
  drawTexts(ctx) {
    for (const t of this.texts) {
      const a = clamp(t.life / t.max, 0, 1);
      ctx.globalAlpha = a;
      drawText(ctx, t.str, t.x, t.y, { size: 7, color: t.color, align: 'center', shadow: '#1b1728' });
    }
    ctx.globalAlpha = 1;
  }
}

/* ------------------------------------------------------------------- audio */
export { AudioEngine } from './audio.js';

/* ---------------------------------------------------------------- drawing */
export function drawText(ctx, str, x, y, opts = {}) {
  const { size = 8, color = '#fbeec8', align = 'left', weight = 'normal' } = opts;
  // one place localises every label the game draws
  const text = t(str);
  // Small type sits on the striped panel art, so it always gets a 1px ink
  // drop shadow unless the caller asks for something else.
  // A 1px shadow is opt-in: at these sizes a translucent copy just reads as
  // double-struck text, and the panel art already gives enough contrast.
  const shadow = opts.shadow === undefined ? null : opts.shadow;
  ctx.font = `${weight} ${textSize(size)}px ${UI_FONT}`;
  ctx.textAlign = align;
  ctx.textBaseline = 'top';
  if (shadow) {
    ctx.fillStyle = shadow;
    ctx.fillText(text, Math.round(x) + 1, Math.round(y) + 1);
  }
  ctx.fillStyle = color;
  ctx.fillText(text, Math.round(x), Math.round(y));
}

/** 9-slice a 24x24 panel frame for a w x h box */
export function drawPanel(ctx, img, rect, x, y, w, h, border = 6) {
  const [fx, fy, fw, fh] = rect;
  x = Math.round(x); y = Math.round(y); w = Math.round(w); h = Math.round(h);
  const b = border;
  const sw = fw - b * 2, sh = fh - b * 2;
  const dw = w - b * 2, dh = h - b * 2;
  // corners
  ctx.drawImage(img, fx, fy, b, b, x, y, b, b);
  ctx.drawImage(img, fx + fw - b, fy, b, b, x + w - b, y, b, b);
  ctx.drawImage(img, fx, fy + fh - b, b, b, x, y + h - b, b, b);
  ctx.drawImage(img, fx + fw - b, fy + fh - b, b, b, x + w - b, y + h - b, b, b);
  // edges
  ctx.drawImage(img, fx + b, fy, sw, b, x + b, y, dw, b);
  ctx.drawImage(img, fx + b, fy + fh - b, sw, b, x + b, y + h - b, dw, b);
  ctx.drawImage(img, fx, fy + b, b, sh, x, y + b, b, dh);
  ctx.drawImage(img, fx + fw - b, fy + b, b, sh, x + w - b, y + b, b, dh);
  // middle
  ctx.drawImage(img, fx + b, fy + b, sw, sh, x + b, y + b, dw, dh);
}

export function shadow(ctx, x, y, rx = 13, ry = 5, alpha = 0.28) {
  ctx.save();
  ctx.globalAlpha = alpha;
  ctx.fillStyle = '#1b1728';
  // dithered pixel ellipse for a paper-cutout shadow
  for (let i = -rx; i <= rx; i++) {
    const t = 1 - (i / rx) ** 2;
    if (t <= 0) continue;
    const h = Math.round(ry * Math.sqrt(t));
    if ((i + Math.round(y)) % 2 === 0) {
      ctx.fillRect(Math.round(x + i), Math.round(y - h), 1, Math.max(1, h * 2));
    }
  }
  ctx.restore();
}

export function roundRect(ctx, x, y, w, h, r) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r);
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
}
