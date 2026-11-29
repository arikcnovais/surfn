/* =========================================================================
   SURFN 2000 — asset loader and sprite drawing on top of the Paperwing engine.
   Reuses the original skyblock atlas (panels, palms, clouds) and adds the
   sliced shark protagonist atlas (real-shark coats + hair overlays) plus the
   generated pool/sea atlas.
   ========================================================================= */
import { clamp } from '../engine/core.js';
import { TerrainPainter } from './terrain.js';

/* The single-file build injects every atlas and PNG as a data URI in
   window.__SURFN_EMBED, so the same code runs from disk without a server. */
const embed = () => (typeof globalThis !== 'undefined' && globalThis.__SURFN_EMBED) || null;

/* Playable coats, baked from the Shark Protagonist V3 sheet by
   tools/slice_shark.py. Every entry is a real shark's colouring: the painted
   shading (dark back, pale belly) is kept while the hue changes, so these read
   as sharks rather than dye jobs. */
export const SURFER_SKINS = [
  { key: 'branco', name: 'TUBARÃO-BRANCO', short: 'BRANCO' },
  { key: 'tigre', name: 'TUBARÃO-TIGRE', short: 'TIGRE' },
  { key: 'azul', name: 'TUBARÃO-AZUL', short: 'AZUL' },
  { key: 'martelo', name: 'MARTELO', short: 'MARTELO' },
  { key: 'limao', name: 'TUBARÃO-LIMÃO', short: 'LIMÃO' },
  { key: 'lixa', name: 'TUBARÃO-LIXA', short: 'LIXA' },
  { key: 'baleia', name: 'TUBARÃO-BALEIA', short: 'BALEIA' },
  { key: 'salmao', name: 'TUBARÃO-SALMÃO', short: 'SALMÃO' },
];

export const SURFER_SKIN_KEYS = SURFER_SKINS.map((s) => s.key);

/* Hair is an overlay, so every coat can wear every colour without a new
   spritesheet: 9 coats x 13 hair = 117 looks from one sheet per layer. */
export const HAIR_COLORS = [
  { key: 'verde', name: 'VERDE', css: '#7fd06a' },
  { key: 'azul', name: 'AZUL', css: '#5aa9e6' },
  { key: 'ciano', name: 'CIANO', css: '#5fe0d8' },
  { key: 'turquesa', name: 'TURQUESA', css: '#45c8b0' },
  { key: 'violeta', name: 'VIOLETA', css: '#a98cf0' },
  { key: 'magenta', name: 'MAGENTA', css: '#e05ad0' },
  { key: 'rosa', name: 'ROSA', css: '#f08cbf' },
  { key: 'ruivo', name: 'RUIVO', css: '#e2693a' },
  { key: 'loiro', name: 'LOIRO', css: '#e8c05a' },
  { key: 'castanho', name: 'CASTANHO', css: '#8a6039' },
  { key: 'lima', name: 'LIMA', css: '#b6e04a' },
  { key: 'prata', name: 'PRATA', css: '#d8dfe8' },
  { key: 'branco', name: 'BRANCO', css: '#f3f7fb' },
  { key: 'preto', name: 'PRETO', css: '#30353f' },
];

export const HAIR_KEYS = HAIR_COLORS.map((h) => h.key);

/* The v4 sheet wears an orange tee and denim shorts. Both are baked as
   overlays, so the outfit is independent of the shark coat and the hair. */
export const SHIRT_COLORS = [
  { key: 'laranja', name: 'LARANJA', css: '#ef6d1f' },
  { key: 'azul', name: 'AZUL', css: '#3b74d0' },
  { key: 'verde', name: 'VERDE', css: '#3fae6a' },
  { key: 'amarelo', name: 'AMARELO', css: '#f2c94c' },
  { key: 'rosa', name: 'ROSA', css: '#f06aa0' },
  { key: 'roxo', name: 'ROXO', css: '#8a5fd0' },
  { key: 'preto', name: 'PRETO', css: '#262a33' },
  { key: 'branco', name: 'BRANCO', css: '#e8eef5' },
  { key: 'turquesa', name: 'TURQUESA', css: '#40e0d0' },
  { key: 'vermelho', name: 'VERMELHO', css: '#d62828' },
  { key: 'vermelho_debian', name: 'VERMELHO DEBIAN', css: '#d70a53' },
  { key: 'ciano', name: 'CIANO', css: '#00e5ff' },
  { key: 'laranja_ubuntu', name: 'LARANJA UBUNTU', css: '#e95420' },
  { key: 'azul_celeste', name: 'AZUL CELESTE', css: '#87ceeb' },
  { key: 'verde_manjaro', name: 'VERDE MANJARO', css: '#35bf5c' },
];

export const SHIRT_KEYS = SHIRT_COLORS.map((s) => s.key);

export const PANTS_COLORS = [
  { key: 'jeans', name: 'JEANS', css: '#3f6fa8' },
  { key: 'preto', name: 'PRETO', css: '#25282f' },
  { key: 'branco', name: 'BRANCO', css: '#e9edf2' },
  { key: 'vermelho', name: 'VERMELHO', css: '#c23a38' },
  { key: 'verde', name: 'VERDE', css: '#357a4a' },
  { key: 'roxo', name: 'ROXO', css: '#6a4a9a' },
  { key: 'amarelo', name: 'AMARELO', css: '#d8b03a' },
  { key: 'rosa', name: 'ROSA', css: '#d97aa0' },
  { key: 'turquesa', name: 'TURQUESA', css: '#40e0d0' },
  { key: 'vermelho_debian', name: 'VERMELHO DEBIAN', css: '#d70a53' },
  { key: 'ciano', name: 'CIANO', css: '#00e5ff' },
  { key: 'laranja_ubuntu', name: 'LARANJA UBUNTU', css: '#e95420' },
  { key: 'azul_celeste', name: 'AZUL CELESTE', css: '#87ceeb' },
  { key: 'verde_manjaro', name: 'VERDE MANJARO', css: '#35bf5c' },
];

export const PANTS_KEYS = PANTS_COLORS.map((p) => p.key);

/* Deck themes baked by the slicer; 'onda' is the painted blue board. */
export const BOARD_STYLES = [
  { key: 'onda', name: 'ONDA', css: '#2f8fc4' },
  { key: 'agua', name: 'ÁGUA', css: '#2fc2c0' },
  { key: 'lava', name: 'LAVA', css: '#e05a12' },
  { key: 'natureza', name: 'NATUREZA', css: '#6fae3f' },
  { key: 'areia', name: 'AREIA', css: '#d8b06a' },
  { key: 'ouro', name: 'OURO', css: '#e8c24a' },
  { key: 'neon', name: 'NEON', css: '#c04ae8' },
  { key: 'gelo', name: 'GELO', css: '#9fe0ee' },
];

export const BOARD_KEYS = BOARD_STYLES.map((b) => b.key);

/* Pre-rendered accessories. `key: ''` means no accessory and is handled by the
   character-creation tab, not by a PNG. */
export const ACCESSORY_STYLES = [
  { key: 'grandpa_glasses', name: 'ÓCULOS DO VOVÔ', short: 'VOVÔ' },
  { key: 'glasses', name: 'ÓCULOS', short: 'ÓCULOS' },
  { key: 'witch_hat', name: 'CHAPÉU DE BRUXA', short: 'BRUXA' },
  { key: 'golden_helmet', name: 'ELMO DOURADO', short: 'ELMO' },
  { key: 'lan_cap', name: 'BONÉ DA LAN', short: 'BONÉ' },
  { key: 'sunglasses', name: 'ÓCULOS ESCUROS', short: 'ESCURO' },
  { key: 'sun_visor', name: 'VISEIRA SOL', short: 'VISEIRA' },
  { key: 'headset', name: 'HEADSET', short: 'HEADSET' },
  { key: 'flower', name: 'FLOR', short: 'FLOR' },
  { key: 'halo', name: 'AURÉOLA', short: 'AURÉOLA' },
  { key: 'bandana', name: 'BANDANA', short: 'BANDANA' },
  { key: 'pirate_patch', name: 'TAPA-OLHO', short: 'TAPA-OLHO' },
  { key: 'snorkel', name: 'SNORKEL', short: 'SNORKEL' },
];

export const ACCESSORY_KEYS = ACCESSORY_STYLES.map((a) => a.key);


export function resolveHair(key) { return HAIR_KEYS.includes(key) ? key : 'verde'; }
export function resolveShirt(key) { return SHIRT_KEYS.includes(key) ? key : 'laranja'; }
export function resolvePants(key) { return PANTS_KEYS.includes(key) ? key : 'jeans'; }
export function resolveBoard(key) { return BOARD_KEYS.includes(key) ? key : 'onda'; }

/* The cast still rides on the old costume keys; each one resolves to a coat
   and a hair colour taken from real sharks and real hair. */
export const RIVAL_COAT = {
  zel: 'branco', roxo: 'tigre', verde: 'limao', azul: 'azul',
  rosa: 'salmao', dourado: 'lixa', sombra: 'baleia', gelo: 'branco',
  lenda: 'ponta',
};

export const RIVAL_HAIR = {
  roxo: 'violeta', verde: 'rosa', azul: 'azul', rosa: 'prata',
  dourado: 'loiro', sombra: 'preto', gelo: 'prata', lenda: 'prata',
};

/* Old saves carried the wolf-coat keys; keep them playing the same way. */
export const SURFER_SKIN_ALIASES = {
  zel: 'branco', roxo: 'tigre', verde: 'limao', dourado: 'lixa',
  sombra: 'baleia', gelo: 'branco', lenda: 'branco',
};

export function resolveSkin(key) {
  if (SURFER_SKIN_KEYS.includes(key)) return key;
  if (RIVAL_COAT[key]) return RIVAL_COAT[key];
  return 'branco';
}

function getJson(url) {
  const e = embed();
  if (e && e.json && e.json[url]) return Promise.resolve(e.json[url]);
  return fetch(url).then((r) => {
    if (!r.ok) throw new Error(`404 ${url}`);
    return r.json();
  });
}

function getImg(url) {
  const e = embed();
  const src = (e && e.img && e.img[url]) || url;
  return new Promise((res, rej) => {
    const i = new Image();
    i.onload = () => res(i);
    i.onerror = () => rej(new Error(`failed to load ${url}`));
    i.src = src;
  });
}

export class Art {
  constructor() {
    this.images = {};
    this.atlas = {};      // skyblock atlas frames (panel, palms, clouds...)
    this.surf = {};       // generated surf atlas frames
    this.surfer = null;   // sliced protagonist frame metadata
    this.surferImgs = {}; // coat name -> image
    this.hairImgs = {};   // hair colour name -> transparent overlay
    this.shirtImgs = {};  // shirt colour name -> transparent overlay
    this.pantsImgs = {};  // shorts colour name -> transparent overlay
    this.boardImgs = {};  // deck theme -> transparent overlay
    this.accessoryDefs = {}; // pre-rendered hats/glasses/helmets
    this.accessoryImgs = {};
    // Procedural terrain, adapted from Oceanidatic: no terrain atlas at all.
    this.terrain = new TerrainPainter();
  }

  async load(onProgress) {
    onProgress?.(0.08);
    const [atlasJson, surfJson, surferJson, accessoryJson] = await Promise.all([
      getJson('assets/atlas.json'),
      getJson('assets/surf.json'),
      getJson('assets/shark.json'),
      getJson('assets/accessories/accessories.json').catch(() => ({ items: {} })),
    ]);
    this.accessoryDefs = accessoryJson.items || {};
    this.atlas = atlasJson.frames || {};
    this.surf = surfJson.frames || {};
    this.surfer = surferJson;
    onProgress?.(0.32);

    const coats = Object.entries(surferJson.skins || { branco: surferJson.image });
    const hairs = Object.entries(surferJson.hairs || {});
    const shirts = Object.entries(surferJson.shirts || {});
    const pants = Object.entries(surferJson.pants || {});
    const boards = Object.entries(surferJson.boards || {});
    const accessoryList = Object.entries(this.accessoryDefs);
    const layers = [coats, hairs, shirts, pants, boards];
    const imgs = await Promise.all([
      getImg('assets/' + atlasJson.image),
      getImg('assets/' + surfJson.image),
      ...layers.flatMap((list) => list.map(([, file]) => getImg('assets/' + file))),
      ...accessoryList.map(([, def]) => getImg('assets/' + def.file)),
    ]);
    this.images.atlas = imgs[0];
    this.images.surf = imgs[1];
    // Every coat and every hair colour is baked ahead of time, so no dialogue
    // or race ever hitches on a runtime recolour.
    let at = 2;
    layers.forEach((list, li) => {
      const bucket = [this.surferImgs, this.hairImgs, this.shirtImgs,
        this.pantsImgs, this.boardImgs][li];
      list.forEach(([name]) => { bucket[name] = imgs[at++]; });
    });
    accessoryList.forEach(([name]) => { this.accessoryImgs[name] = imgs[at++]; });
    onProgress?.(0.9);
  }

  /* ------------------------------------------------------------- raw frames */
  surfFrame(name) { return this.surf[name]; }
  atlasFrame(name) { return this.atlas[name]; }
  has(name) { return !!(this.surf[name] || this.atlas[name]); }

  /** draw one surf-atlas frame (bottom-centre anchored by default) */
  drawSurf(ctx, name, x, y, opts = {}) {
    const f = this.surf[name];
    if (!f) return;
    const s = opts.scale ?? 1;
    const w = Math.max(1, Math.round(f[2] * s));
    const h = Math.max(1, Math.round(f[3] * s));
    let dx = Math.round(x - w / 2);
    let dy = Math.round(y - h);
    if (opts.anchor === 'center') { dx = Math.round(x - w / 2); dy = Math.round(y - h / 2); }
    if (opts.anchor === 'top') { dx = Math.round(x - w / 2); dy = Math.round(y); }
    if (opts.anchor === 'topleft') { dx = Math.round(x); dy = Math.round(y); }
    ctx.save();
    if (opts.alpha !== undefined) ctx.globalAlpha = opts.alpha;
    if (opts.rot) {
      ctx.translate(dx + w / 2, dy + h);
      ctx.rotate(opts.rot);
      ctx.drawImage(this.images.surf, f[0], f[1], f[2], f[3], -w / 2, -h, w, h);
    } else if (opts.flip) {
      ctx.translate(dx + w, dy);
      ctx.scale(-1, 1);
      ctx.drawImage(this.images.surf, f[0], f[1], f[2], f[3], 0, 0, w, h);
    } else {
      ctx.drawImage(this.images.surf, f[0], f[1], f[2], f[3], dx, dy, w, h);
    }
    ctx.restore();
  }

  drawAtlas(ctx, name, x, y, opts = {}) {
    const f = this.atlas[name];
    if (!f) return;
    const s = opts.scale ?? 1;
    const w = Math.max(1, Math.round(f[2] * s));
    const h = Math.max(1, Math.round(f[3] * s));
    let dx = Math.round(x - w / 2);
    let dy = Math.round(y - h);
    if (opts.anchor === 'center') { dx = Math.round(x - w / 2); dy = Math.round(y - h / 2); }
    if (opts.anchor === 'top') { dx = Math.round(x - w / 2); dy = Math.round(y); }
    ctx.save();
    if (opts.alpha !== undefined) ctx.globalAlpha = opts.alpha;
    if (opts.flip) {
      ctx.translate(dx + w, dy);
      ctx.scale(-1, 1);
      ctx.drawImage(this.images.atlas, f[0], f[1], f[2], f[3], 0, 0, w, h);
    } else {
      ctx.drawImage(this.images.atlas, f[0], f[1], f[2], f[3], dx, dy, w, h);
    }
    ctx.restore();
  }

  drawAny(ctx, name, x, y, opts = {}) {
    if (this.surf[name]) this.drawSurf(ctx, name, x, y, opts);
    else this.drawAtlas(ctx, name, x, y, opts);
  }

  /** flat procedural ground diamond, top-left anchored (minigames, menus) */
  drawGroundTile(ctx, name, x, y, opts = {}) {
    return this.terrain.drawGroundTile(ctx, name, x, y, opts);
  }

  /** pixel palm grown from the same palette as the terrain */
  drawPalm(ctx, x, y, opts = {}) {
    this.terrain.drawPalm(ctx, x, y, opts);
  }

  drawStump(ctx, x, y, opts = {}) {
    this.terrain.drawStump(ctx, x, y, opts);
  }

  /** Procedural reef panel: deep-water body, caustic texture and pixel trim,
      so the HUD reads as part of the island instead of a separate game. */
  panel(ctx, x, y, w, h) {
    x = Math.round(x); y = Math.round(y); w = Math.round(w); h = Math.round(h);
    ctx.save();
    // soft contact shadow on the water
    ctx.fillStyle = 'rgba(2,14,20,0.30)';
    ctx.fillRect(x + 2, y + 3, w, h);
    // deep-water body, lighter near the surface
    const g = ctx.createLinearGradient(0, y, 0, y + h);
    g.addColorStop(0, 'rgba(15,72,86,0.94)');
    g.addColorStop(0.38, 'rgba(9,48,62,0.95)');
    g.addColorStop(1, 'rgba(4,25,37,0.96)');
    ctx.fillStyle = g;
    ctx.fillRect(x, y, w, h);
    // caustic streaks and plankton, clipped inside the frame
    ctx.save();
    ctx.beginPath();
    ctx.rect(x + 2, y + 2, w - 4, h - 4);
    ctx.clip();
    for (let yy = y + 5; yy < y + h - 3; yy += 5) {
      const seed = Math.sin(yy * 12.9898 + x * 4.1) * 0.5 + 0.5;
      ctx.globalAlpha = 0.04 + seed * 0.04;
      ctx.fillStyle = '#bff7ee';
      const off = Math.floor(seed * 26);
      for (let xx = x + 5 + off; xx < x + w - 6; xx += 30) ctx.fillRect(xx, yy, 9, 1);
    }
    for (let i = 0; i < Math.min(14, Math.floor((w * h) / 900)); i++) {
      const hx = Math.sin(i * 78.233 + x) * 0.5 + 0.5;
      const hy = Math.cos(i * 37.719 + y) * 0.5 + 0.5;
      ctx.globalAlpha = 0.18;
      ctx.fillStyle = i % 3 ? '#8fe0d8' : '#ffe6b0';
      ctx.fillRect(x + 8 + Math.floor(hx * (w - 16)), y + 8 + Math.floor(hy * (h - 16)), 1, 1);
    }
    ctx.globalAlpha = 1;
    ctx.restore();
    // frame: dark waterline, bright reef lip, sunlit top edge
    ctx.strokeStyle = '#02141c';
    ctx.lineWidth = 2;
    ctx.strokeRect(x + 1, y + 1, w - 2, h - 2);
    ctx.strokeStyle = 'rgba(86,208,196,0.40)';
    ctx.lineWidth = 1;
    ctx.strokeRect(x + 4.5, y + 4.5, w - 9, h - 9);
    ctx.globalAlpha = 0.45;
    ctx.fillStyle = '#8ff0e0';
    ctx.fillRect(x + 6, y + 4, Math.max(0, w - 12), 1);
    ctx.globalAlpha = 1;
    // warm corner brackets, like coral growing on the frame
    const b = 7;
    ctx.fillStyle = '#ffd166';
    ctx.fillRect(x + 3, y + 3, b, 2); ctx.fillRect(x + 3, y + 3, 2, b);
    ctx.fillRect(x + w - 3 - b, y + 3, b, 2); ctx.fillRect(x + w - 5, y + 3, 2, b);
    ctx.fillStyle = 'rgba(255,154,114,0.85)';
    ctx.fillRect(x + 3, y + h - 5, b, 2); ctx.fillRect(x + 3, y + h - 3 - b, 2, b);
    ctx.fillRect(x + w - 3 - b, y + h - 5, b, 2); ctx.fillRect(x + w - 5, y + h - 3 - b, 2, b);
    // two lazy bubbles in the body
    ctx.globalAlpha = 0.22;
    ctx.fillStyle = '#bff7ee';
    ctx.fillRect(x + w - 17, y + 10, 3, 3);
    ctx.fillRect(x + w - 11, y + 16, 2, 2);
    ctx.globalAlpha = 1;
    ctx.restore();
  }

  /** dialogue portrait
   * Not a separate drawing: this crops the head-and-shoulders box baked into
   * the surfing atlas, so the portrait is always the same shark the player
   * rides, in the chosen coat and hair colour.
   */
  face(ctx, who, x, y, size = 48, variant = 'branco', hair = null,
    shirt = null, pants = null, accessory = null) {
    const p = this.surfer?.portrait;
    if (!p) return;
    const fr = this.surfer.frames[p.frame];
    const coat = resolveSkin(variant);
    const img = this.surferImgs[coat] || this.surferImgs.branco;
    const hairKey = resolveHair(hair || RIVAL_HAIR[variant] || 'verde');
    const shirtKey = resolveShirt(shirt);
    const pantsKey = resolvePants(pants);
    const overlays = [
      this.shirtImgs[shirtKey], this.pantsImgs[pantsKey],
      hairKey !== 'verde' ? this.hairImgs[hairKey] : null,
    ].filter(Boolean);
    if (!fr || !img) return;
    const scale = Math.max(size / p.w, size / p.h);
    const w = p.w * scale;
    const h = p.h * scale;
    const dx = x - w / 2;
    const dy = y - h / 2;
    const boxX = Math.round(x - size / 2);
    const boxY = Math.round(y - size / 2);
    ctx.save();
    ctx.beginPath();
    ctx.rect(boxX, boxY, size, size);
    ctx.clip();
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    const sx = fr.x + p.x;
    const sy = fr.y + p.y;
    ctx.drawImage(img, sx, sy, p.w, p.h, dx, dy, w, h);
    for (const layer of overlays) {
      ctx.drawImage(layer, sx, sy, p.w, p.h, dx, dy, w, h);
    }
    ctx.restore();
    this.drawAccessory(ctx, accessory, x, y - size * 0.04, size * 0.70);
  }

  /** Pre-rendered accessory drawn over a portrait or a rider pose. */
  drawAccessory(ctx, key, cx, cy, size, opts = {}) {
    if (!key) return;
    const def = this.accessoryDefs?.[key];
    const img = this.accessoryImgs?.[key];
    if (!def || !img) return;
    // 32x32 source art, drawn at whole-pixel multiples. No bilinear smoothing:
    // the accessory keeps the same hard pixel grid as the shark sprites.
    const target = Math.max(16, size * (def.scale ?? 1));
    const unit = Math.max(1, Math.round(target / 32));
    const s = unit * 32;
    const gear = opts.gear || null;
    // gear is a tiny spring-damper rig owned by the rider. Keeping its offset
    // integer-aligned preserves the pixel grid while the hat lags the turn.
    const gx = gear ? Math.round(gear.x) : 0;
    const gy = gear ? Math.round(gear.y) : 0;
    const dx = Math.round(cx + (def.dx || 0) * s + gx);
    const dy = Math.round(cy + (def.dy || 0) * s + gy);
    ctx.save();
    if (opts.flip) ctx.scale(-1, 1);
    ctx.globalAlpha = opts.alpha ?? 1;
    ctx.imageSmoothingEnabled = false;
    if (gear && Math.abs(gear.rot) > 0.002) {
      ctx.translate(dx, dy);
      ctx.rotate(gear.rot);
      ctx.drawImage(img, -s / 2, -s / 2, s, s);
    } else {
      ctx.drawImage(img, dx - s / 2, dy - s / 2, s, s);
    }
    ctx.restore();
  }

  /** scale that keeps the new rig the same on-screen size as the old atlas */
  get surferScale() { return this.surfer?.drawScale ?? 0.62; }

  /**
   * Draw a rider. (x,y) is the surfboard's contact point with the water.
   *
   * The Shark V3 sheet is drawn in profile, facing left, with no back or right
   * view: the old four-direction grid does not exist any more. So `dir` only
   * decides the horizontal flip ('right' mirrors the left-facing art, 'up' and
   * 'down' keep whatever facing the rider already had), while `opts.state`
   * picks the pose set (cruise/carve/boost/air/wipe). That is what lets the
   * rider carve and turn without a missing frame.
   */
  drawSurfer(ctx, x, y, dir, frame, variant = 'branco', opts = {}) {
    if (!this.surfer) return;
    const s = opts.scale ?? this.surferScale;
    const flip = opts.flip ?? (dir === 'right');
    ctx.save();
    ctx.translate(Math.round(x), Math.round(y));
    if (opts.rot) ctx.rotate(opts.rot);
    if (flip) ctx.scale(-1, 1);
    if (opts.squash) ctx.scale(1, clamp(opts.squash, 0.5, 1.5));
    if (opts.alpha !== undefined) ctx.globalAlpha = opts.alpha;
    // the art is baked at half res; a quality downsample keeps the sprite
    // crisp and, unlike nearest-neighbour, stops it shimmering while it moves
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    this.surferPose(ctx, frame, variant, opts, s);
    ctx.restore();
  }

  /** One pose with every outfit layer, in the transform drawSurfer sets up. */
  surferPose(ctx, frame, variant, opts, s) {
    const state = opts.state && this.surfer.anims[opts.state] ? opts.state : 'cruise';
    const anim = this.surfer.anims[state] || this.surfer.anims.cruise;
    const idx = anim[((Math.floor(frame) % anim.length) + anim.length) % anim.length];
    const fr = this.surfer.frames[idx];
    const coat = resolveSkin(variant);
    const img = this.surferImgs[coat] || this.surferImgs.branco;
    if (!fr || !img) return;
    const hairKey = resolveHair(opts.hair || RIVAL_HAIR[variant] || 'verde');
    const shirtKey = resolveShirt(opts.shirt);
    const pantsKey = resolvePants(opts.pants);
    const boardKey = opts.board ? resolveBoard(opts.board) : 'onda';
    // Outfit layers are already baked per cell, so they share the pose rect.
    const layers = [
      this.shirtImgs[shirtKey], this.pantsImgs[pantsKey],
      boardKey !== 'onda' ? this.boardImgs[boardKey] : null,
      hairKey !== 'verde' ? this.hairImgs[hairKey] : null,
    ];
    const w = Math.max(1, fr.w * s);
    const h = Math.max(1, fr.h * s);
    const dx = Math.round(-fr.ax * s);
    const dy = Math.round(-fr.ay * s);
    ctx.drawImage(img, fr.x, fr.y, fr.w, fr.h, dx, dy, w, h);
    for (const layer of layers) {
      if (!layer) continue;
      ctx.drawImage(layer, fr.x, fr.y, fr.w, fr.h, dx, dy, w, h);
    }
    if (opts.accessory) {
      // The head anchor is baked per animation frame from the hair overlay's
      // alpha, so the hat/glasses travel with the pose instead of floating at
      // one fixed spot. The gear spring adds the lag and impact motion.
      const head = this.surfer.heads?.[idx];
      const hx = head ? dx + head.x * s : dx + w * 0.52;
      const hy = head ? dy + head.y * s : dy + h * 0.36;
      this.drawAccessory(ctx, opts.accessory, hx, hy,
        Math.min(w, h) * 0.30, { gear: opts.accessoryGear }); 
    }
  }

  icon(ctx, name, x, y, scale = 1) {
    this.drawSurf(ctx, 'ic_' + name, x, y, { anchor: 'center', scale });
  }
}
