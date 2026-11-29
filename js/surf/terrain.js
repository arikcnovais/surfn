/* =========================================================================
   Terrain — the tile painter, taken from Oceanidatic's world renderer.

   Every tile is a crisp pixel diamond with a blocky shelf body under it, a
   stepped reef wall on the seaward edges, dithered algae/coral dressing and a
   little growing deco. Tiles are baked into sprites and blitted, exactly like
   Oceanidatic does, so the ground reads as stacked painted shelves instead of
   flat diamonds or smeared noise.
   ========================================================================= */
import { VIEW } from '../engine/core.js';

export const TILE_W = 48;
export const TILE_H = 24;
const CW = 64;        // tile sprite, same footprint as Oceanidatic's
const CH = 96;        // includes the shelf face hanging below the diamond

/* Richer palettes: five tones per surface, from shadow to sunlit. */
const PALETTES = {
  pool: {
    // reef floor: algae turf over coral rock, not a lawn
    grass: ['#2f6f5c', '#378063', '#3f8f6e', '#4a9c78', '#58ab88'],
    sand: ['#bcae87', '#c8ba92', '#d4c69d', '#e0d2a8', '#ece0b6'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#2a4650', '#355560', '#426874', '#527d86', '#68959a'],
    wood: ['#513520', '#664327', '#7d542f', '#94673a', '#ad7f4c'],
    water: ['#04283f', '#073d5c', '#0b5574', '#127692', '#2fb4ad'],
    foam: '#eafff8', wet: '#3f8f8a',
    kelp: '#2f9c6a', algae: '#63c46a', moss: '#7fd88a',
    coral: ['#ff6f91', '#ff9f6f', '#ffd166', '#c77dff', '#57d6c4'],
    rockTop: '#3f8f6e', rim: '#dfffe8',
    glow: '#ffe9f0', rubble: '#6f8fbf', rock: '#355560',
  },
  ice: {
    grass: ['#5f8f88', '#6b9c94', '#77a9a0', '#84b6ac', '#92c3b8'],
    sand: ['#c8dde6', '#d4e8ef', '#e0f2f7', '#ebf9fc', '#f6ffff'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#546b7f', '#657d91', '#7890a3', '#8da4b5', '#a3b9c8'],
    wood: ['#4d6a83', '#5d7f9c', '#7195b0', '#87a9c2', '#9fbdd2'],
    water: ['#062c46', '#0a405f', '#0f5f80', '#1a8ba6', '#5fd6d8'],
    foam: '#f2feff', wet: '#7fc4cf',
    kelp: '#3d7f7c', algae: '#5fa29a', moss: '#9fd6cd',
    coral: ['#cdeeff', '#9fd8ee', '#ffffff', '#8fd3e8'],
    rockTop: '#bfe2ee', rim: '#ffffff',
  },
  sun: {
    grass: ['#35795f', '#3f8a6a', '#489b75', '#54ac80', '#64bd8e'],
    sand: ['#c3b58c', '#cfc197', '#dbcea2', '#e7dbaf', '#f2e8c2'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#334d55', '#405f66', '#4e7179', '#5f858b', '#78a0a0'],
    wood: ['#573a22', '#6c4829', '#835a32', '#9a6d3d', '#b2854f'],
    water: ['#06344f', '#0a4b6b', '#0f668a', '#19909f', '#41c7bc'],
    foam: '#f2ffff', wet: '#4fa79a',
    kelp: '#2f9c68', algae: '#6ac474', moss: '#8fd07a',
    coral: ['#ffb26b', '#ffd166', '#ff8f6b', '#f2e28a'],
    rockTop: '#489b75', rim: '#fff4c8',
    glow: '#ffe6c8', rubble: '#7f9fc0', rock: '#405f66',
  },
  dust: {
    grass: ['#a97f4e', '#b78c58', '#c49a64', '#d0a871', '#dcb780'],
    sand: ['#cfa66f', '#dcb47c', '#e7c28a', '#f0cf99', '#f8dcaa'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#7a4a33', '#8f5a3f', '#a36b4b', '#b67d58', '#c9946d'],
    wood: ['#513520', '#664327', '#7d542f', '#94673a', '#ad7f4c'],
    water: ['#073a58', '#0b5776', '#12788f', '#26a5a8', '#7fe4d4'],
    foam: '#fff6e6', wet: '#9a7a52',
    kelp: '#7f7a38', algae: '#a89a4a', moss: '#c2b064',
    coral: ['#ffb26b', '#e8702b', '#ffd08a'],
    rockTop: '#c49a64', rim: '#ffe6bb',
  },
  storm: {
    grass: ['#2c5549', '#355f52', '#3f6a5b', '#497565', '#53806f'],
    sand: ['#73827d', '#7f8e88', '#8a9a94', '#95a59f', '#a1b1ab'],
    ice: ['#8fb0bf', '#9dbecc', '#abccd8', '#b9dae4', '#c7e8f0'],
    stone: ['#29383f', '#36474f', '#45575f', '#556870', '#677a82'],
    wood: ['#3f3022', '#4d3b29', '#5d4832', '#6e563c', '#806646'],
    water: ['#04202f', '#073247', '#0b455c', '#126078', '#3f9aaa'],
    foam: '#dff2f2', wet: '#3f6f6a',
    kelp: '#2f5f48', algae: '#477a58', moss: '#5f8f68',
    coral: ['#8fb6b0', '#a8c8b8', '#c77d8a'],
    rockTop: '#3f6a5b', rim: '#cfe6e0',
  },
  night: {
    grass: ['#223c49', '#2a4654', '#324f5f', '#3a5869', '#446172'],
    sand: ['#6f8697', '#7a91a2', '#869dae', '#92a9ba', '#9eb5c6'],
    ice: ['#89a8b8', '#96b5c5', '#a3c2d2', '#b0cfdf', '#bddcec'],
    stone: ['#243441', '#2e3f4d', '#394b5a', '#455867', '#526574'],
    wood: ['#30242f', '#3d2e3b', '#4b3a47', '#594753', '#685661'],
    water: ['#03192a', '#062a40', '#0a3d57', '#105a74', '#2f8fa0'],
    foam: '#cfeaf2', wet: '#2f5f6a',
    kelp: '#29504b', algae: '#35675a', moss: '#4b7f68',
    coral: ['#8fd3e8', '#b07cff', '#57d6c4', '#c9a0ff'],
    rockTop: '#324f5f', rim: '#a8d8e8',
  },
  glitch: {
    grass: ['#2c7a66', '#358b76', '#3f9c86', '#49ad96', '#55bea6'],
    sand: ['#89a898', '#95b4a4', '#a1c0b0', '#adccbc', '#b9d8c8'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#2f3f4c', '#3c4c59', '#4a5a67', '#596976', '#687885'],
    wood: ['#2f3d4d', '#3c4a5a', '#4a5868', '#596776', '#687685'],
    water: ['#032a3e', '#064358', '#0a5f74', '#128a9a', '#4fd8cc'],
    foam: '#d9fffa', wet: '#3f9f94',
    kelp: '#2c8f7c', algae: '#4fae8a', moss: '#6fc7a0',
    coral: ['#57d6c4', '#ffe066', '#c77dff', '#ff8f6b'],
    rockTop: '#3f9c86', rim: '#8ff0e0',
  },
  kelp: {
    grass: ['#1d6b52', '#247a5c', '#2c8a66', '#389a72', '#48ab80'],
    sand: ['#9fae7f', '#adbb8a', '#bbc79b', '#c9d3ac', '#d7dfbd'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#1f4a44', '#2a5a52', '#356a60', '#427b70', '#528d80'],
    wood: ['#3f3520', '#4d4228', '#5d5030', '#6e5e38', '#806d44'],
    water: ['#032a2a', '#064442', '#0a5f58', '#128a78', '#3fd6ac'],
    foam: '#e8fffa', wet: '#3f9f8a',
    kelp: '#2fbf7a', algae: '#6ee88a', moss: '#9ff79a',
    coral: ['#ff8f6b', '#ffe066', '#57d6c4', '#c77dff', '#ff6f91'],
    rockTop: '#2c8a66', rim: '#d8ffe8',
    glow: '#e8ffe0', rubble: '#6f9fbf', rock: '#2a5a52',
  },
  town: {
    grass: ['#2f6f5c', '#378063', '#3f8f6e', '#4a9c78', '#58ab88'],
    sand: ['#bcae87', '#c8ba92', '#d4c69d', '#e0d2a8', '#ece0b6'],
    ice: ['#8fb7cb', '#a3c8d8', '#b6dae6', '#c9eaf2', '#ddf7fb'],
    stone: ['#2a4650', '#355560', '#426874', '#527d86', '#68959a'],
    wood: ['#513520', '#664327', '#7d542f', '#94673a', '#ad7f4c'],
    water: ['#04283f', '#073d5c', '#0b5574', '#127692', '#2fb4ad'],
    foam: '#eafff8', wet: '#3f8f8a',
    kelp: '#2f9c6a', algae: '#63c46a', moss: '#7fd88a',
    coral: ['#ff6f91', '#ff9f6f', '#ffd166', '#c77dff', '#57d6c4'],
    rockTop: '#3f8f6e', rim: '#dfffe8',
    glow: '#ffe9f0', rubble: '#6f8fbf', rock: '#355560',
  },
};

/* Marine biomes. Each map's theme picks one, and the biome decides what
   grows on the reef: coral gardens, kelp forests, shell flats, sponge
   drop-offs. The tile painter stays the same; the mix changes. */
export const BIOMES = {
  reef: {
    name: 'Recife de coral',
    density: 0.66, sand: 0.34,
    weights: [3, 3, 2, 2, 2, 1, 1, 1, 2, 2, 1],
  },
  kelp: {
    name: 'Floresta de kelp',
    density: 0.74, sand: 0.26,
    weights: [1, 1, 1, 1, 3, 4, 1, 1, 2, 1, 1],
  },
  sandflat: {
    name: 'Baixio de areia',
    density: 0.34, sand: 0.42,
    weights: [0, 0, 1, 1, 1, 1, 3, 3, 3, 0, 2],
  },
  trench: {
    name: 'Fossa',
    density: 0.52, sand: 0.30,
    weights: [2, 1, 3, 3, 1, 2, 0, 0, 3, 2, 1],
  },
  abyss: {
    name: 'Abismo',
    density: 0.46, sand: 0.24,
    weights: [2, 2, 2, 3, 1, 1, 0, 0, 3, 3, 1],
  },
  grotto: {
    name: 'Gruta',
    density: 0.56, sand: 0.28,
    weights: [3, 2, 2, 1, 1, 1, 1, 1, 3, 3, 1],
  },
  lagoon: {
    name: 'Lagoa',
    density: 0.62, sand: 0.38,
    weights: [3, 3, 2, 2, 2, 1, 1, 2, 2, 2, 1],
  },
};

const THEME_BIOME = {
  pool: 'reef', sun: 'reef', town: 'lagoon',
  ice: 'kelp', storm: 'trench', night: 'abyss',
  dust: 'sandflat', glitch: 'grotto', kelp: 'kelp',
};

export function biomeFor(themeId) {
  return BIOMES[THEME_BIOME[themeId] || 'reef'] || BIOMES.reef;
}

/* Saturated, sunlit reef paint: pull every surface a little further from
   grey and lift it toward the light, once, when the palette is first used. */
function vivid(color, sat = 1.16, lift = 1.05) {
  const [r, g, b] = parse(color);
  const avg = (r + g + b) / 3;
  return hex([r, g, b].map((v) => (avg + (v - avg) * sat) * lift));
}

const VIVID_KEYS = ['grass', 'coral', 'kelp', 'algae', 'moss', 'rim', 'glow', 'sand', 'water'];
const VIVID_AMOUNT = {
  grass: [1.34, 1.14], coral: [1.40, 1.12], kelp: [1.38, 1.16], algae: [1.38, 1.16],
  moss: [1.34, 1.16], rim: [1.20, 1.12], glow: [1.14, 1.12], sand: [1.20, 1.10],
  water: [1.28, 1.12],
};

function brighten(p) {
  for (const key of VIVID_KEYS) {
    const v = p[key];
    if (!v) continue;
    const [sat, lift] = VIVID_AMOUNT[key];
    if (Array.isArray(v)) p[key] = v.map((c) => vivid(c, sat, lift));
    else if (typeof v === 'string' && v.startsWith('#') && v.length === 7) {
      p[key] = vivid(v, sat, lift);
    }
  }
  return p;
}

export function paletteFor(id) {
  const p = PALETTES[id] || PALETTES.pool;
  if (p.__vivid) return p;
  Object.defineProperty(p, '__vivid', { value: true, enumerable: false });
  brighten(p);
  if (!p.wall) p.wall = [p.stone[0], p.stone[1], p.stone[2]];
  // every reef needs the same little vocabulary: coral glow, rubble and rock
  if (!p.glow) p.glow = p.rim;
  if (!p.rubble) p.rubble = p.stone[2];
  if (!p.rock) p.rock = p.stone[1];
  return p;
}

/* ------------------------------------------------------------------ helpers */
function parse(hex) {
  return [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
}

function hex(rgb) {
  return '#' + rgb.map((v) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0')).join('');
}

function shade(hexColor, k) {
  const c = parse(hexColor);
  return hex(c.map((v) => v * (1 - k)));
}

export function pixHash(x, y) {
  const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
  return n - Math.floor(n);
}

/* A crisp, stepped isometric diamond: no anti-aliased vector edges. */
export function pixDiamond(ctx, cx, cy, rx, ry, color) {
  ctx.fillStyle = color;
  for (let dy = -ry; dy <= ry; dy++) {
    const t = 1 - Math.abs(dy) / (ry + 0.5);
    const w = Math.round(rx * Math.sqrt(Math.max(0, t)));
    if (w > 0) ctx.fillRect(cx - w, cy + dy, w * 2, 1);
  }
}

/* Oceanidatic's sea palettes, grown from the surf theme so each island keeps
   its own colours while the shelves and walls stay dark reef rock. */
const SEAS = new Map();
export function seaFor(id) {
  if (SEAS.has(id)) return SEAS.get(id);
  const p = paletteFor(id);
  // Oceanidatic's reef walls are dark teal rock, not black: pull the stone
  // tone toward the water so the shelf face still reads as wet rock.
  const mix = (a, b, k) => hex(parse(a).map((v, i) => v + (parse(b)[i] - v) * k));
  const wallMid = mix(p.stone[1], p.water[1], 0.52);
  const sea = {
    grass: p.grass, sand: p.sand, ice: p.ice, stone: p.stone, wood: p.wood,
    floor: p.grass,
    rim: p.rim,
    wall: [mix(wallMid, p.rim, 0.16), wallMid, shade(wallMid, 0.26)],
    coral: p.coral, kelp: p.kelp, algae: p.algae,
    rock: p.stone[1], rubble: p.stone[2], glow: p.rim, wet: p.wet,
  };
  SEAS.set(id, sea);
  return sea;
}

export function toneAt(x, y) {
  const n = Math.sin(x * 0.31 + 1.7) + Math.cos(y * 0.27 - 0.8)
    + Math.sin((x + y) * 0.19 + 2.1) * 0.7;
  return Math.max(0, Math.min(4, Math.round(((n + 2.4) / 4.8) * 4)));
}

export function diamondPath(ctx, sx, sy, rx = 24, ry = 12) {
  ctx.beginPath();
  ctx.moveTo(sx, sy - ry);
  ctx.lineTo(sx + rx, sy);
  ctx.lineTo(sx, sy + ry);
  ctx.lineTo(sx - rx, sy);
  ctx.closePath();
}

function fillDiamond(ctx, sx, sy, color) {
  diamondPath(ctx, sx, sy);
  ctx.fillStyle = color;
  ctx.fill();
}

export function kindOf(ch) {
  switch (ch) {
    case 'g': return 'grass';
    case 'S': return 'sand';
    case 'I': return 'ice';
    case 'W': case 'w': return 'water';
    case 'D': case 'd': case 'P': case 'f': case 't': return 'wood';
    case 'G': return 'metal';
    case 'r': case 'p': case 'X': return 'stone';
    case 'R': case 'M': return 'stone';
    default: return 'grass';
  }
}

function tonesFor(sea, kind) {
  if (kind === 'sand') return sea.sand;
  if (kind === 'ice') return sea.ice;
  if (kind === 'wood') return sea.wood;
  if (kind === 'stone' || kind === 'metal') return sea.stone;
  return sea.grass;
}

/* the floors of the reef shelves, per surface and tile variant */
function floorColor(sea, kind, v) {
  const tones = tonesFor(sea, kind);
  return tones[v % tones.length];
}

export class TerrainPainter {
  constructor() {
    this.cache = new Map();
    this.patterns = new Map();
  }

  sprite(key, w, h, build) {
    let spr = this.cache.get(key);
    if (spr) return spr;
    const cv = document.createElement('canvas');
    cv.width = w;
    cv.height = h;
    const c = cv.getContext('2d');
    c.imageSmoothingEnabled = false;
    build(c);
    spr = { canvas: cv };
    this.cache.set(key, spr);
    return spr;
  }

  seaPalette(themeId) {
    return seaFor(themeId);
  }

  /* ------------------------------------------------- Oceanidatic shelf body */
  /** stacked diamond floor: blocky body, dithered shade, algae and coral grit */
  drawShelf(c, sea, kind, v, seed) {
    const x = CW / 2, y = 24;
    const rock = kind === 'stone' || kind === 'metal';
    const sand = kind === 'sand';
    const base = floorColor(sea, kind, v);
    // blocky body under the tile, so every shelf reads as stacked pixels
    pixDiamond(c, x, y + 4, 24, 12, sea.wall[1]);
    pixDiamond(c, x, y + 7, 21, 9, sea.wall[2] || sea.wall[1]);
    pixDiamond(c, x, y, 24, 12, base);
    // dither shade along the lower half
    c.fillStyle = sea.wall[0];
    c.globalAlpha = 0.28;
    for (let i = -20; i <= 20; i += 4) {
      const row = 6 + ((i * 7 + v * 5) % 5);
      if (pixHash(v * 3 + i, v * 5) < 0.55) c.fillRect(x + i, y + row, 2, 1);
    }
    c.globalAlpha = 1;
    // sunlit upper shelf + a bright lip on the near edge
    c.globalAlpha = 0.16;
    c.fillStyle = sea.rim;
    for (let dy = -11; dy < -2; dy += 2) {
      const w = 20 - Math.abs(dy + 7) * 2;
      if (w > 0) c.fillRect(x - w, y + dy, w * 2, 1);
    }
    c.globalAlpha = 0.30;
    c.fillRect(x - 18, y + 5, 14, 1);
    c.fillRect(x + 4, y + 5, 14, 1);
    c.globalAlpha = 1;
    // teal / green algae mats creeping over the ground in blocky patches
    if (!rock && seed < 0.45) {
      const n = 2 + Math.floor(seed * 3);
      for (let i = 0; i < n; i++) {
        const ax = x - 16 + Math.floor(pixHash(v + i * 9, v * 2) * 28);
        const ay = y - 7 + Math.floor(pixHash(v * 4, v + i * 7) * 13);
        c.globalAlpha = 0.30;
        c.fillStyle = i % 2 ? sea.algae : sea.kelp;
        c.fillRect(ax, ay, 4, 2);
        c.fillRect(ax + 2, ay - 2, 2, 2);
        c.fillRect(ax + 4, ay + 1, 2, 1);
        c.globalAlpha = 0.3;
        c.fillStyle = sea.rim;
        c.fillRect(ax + 2, ay - 3, 2, 1);
        c.globalAlpha = 1;
      }
    }
    // coral grit on the sandy and grassy shelves
    if (!rock) {
      for (let i = 0; i < 3; i++) {
        const cx = x - 16 + Math.floor(pixHash(v + i, v + i * 3) * 32);
        const cy = y - 5 + Math.floor(pixHash(v + i, v) * 11);
        c.fillStyle = sea.coral[(i + v) % sea.coral.length];
        c.globalAlpha = 0.45;
        c.fillRect(cx, cy, 3, 2);
      }
      c.globalAlpha = 1;
      c.fillStyle = sea.rubble || sea.wall[1];
      c.fillRect(x - 7, y + 3, 3, 1);
      c.fillRect(x + 5, y + 5, 4, 1);
    }
    // blocky rim light on the sunward edges
    c.fillStyle = sea.rim;
    c.globalAlpha = 0.26;
    c.fillRect(x - 15, y - 5, 4, 1);
    c.fillRect(x - 20, y - 1, 3, 1);
    c.fillRect(x + 11, y - 5, 4, 1);
    c.globalAlpha = 1;
    // little coral tufts hanging off the shelf lip, so every ledge is alive
    if (!rock && seed > 0.45) {
      const lx = x - 5 + (v % 3) * 6;
      const lc = sea.coral[(v + 1) % sea.coral.length];
      c.fillStyle = lc;
      c.fillRect(lx, y + 8, 3, 3);
      c.fillRect(lx + 1, y + 5, 2, 3);
      c.fillRect(lx + 3, y + 6, 2, 2);
      c.fillStyle = sea.glow || sea.rim;
      c.fillRect(lx + 1, y + 4, 1, 1);
      c.globalAlpha = 0.5;
      c.fillStyle = sea.algae;
      c.fillRect(lx - 2, y + 9, 2, 2);
      c.globalAlpha = 1;
    }
    // slow caustic dashes, pinned per variant so baked tiles stay still
    c.fillStyle = 'rgba(220,255,244,0.13)';
    const phase = (v * 2) % 6;
    c.fillRect(x - 14 + phase, y - 2, 4, 1);
    c.fillRect(x + 3 + phase, y + 3, 3, 1);
  }

  /** stepped rock face hanging below a seaward shelf */
  drawReefWall(c, sea, depth, seed) {
    const x = CW / 2, y = 24;
    const d = depth * 7 + 12;
    // bright lip where the shelf breaks over into the water
    c.fillStyle = sea.rim;
    c.globalAlpha = 0.35;
    c.fillRect(x - 22, y + 4, 44, 1);
    c.globalAlpha = 1;
    for (let k = 0; k < d; k++) {
      const w = 24 - Math.min(9, Math.floor(k * 0.22));
      const band = k % 11;
      c.fillStyle = k < 2 ? sea.wall[0]
        : band < 2 ? (sea.wall[2] || sea.wall[1])
          : band < 5 ? sea.wall[0] : sea.wall[1];
      c.fillRect(x - w, y + 4 + k, w * 2, 1);
    }
    // green algae crust and little fans on the wall
    for (let i = 0; i < 4; i++) {
      const wx = x - 18 + Math.floor(pixHash(seed + i * 13, seed * 3) * 36);
      const wy = y + 8 + Math.floor(pixHash(seed + i * 7, seed * 5) * Math.max(4, d - 8));
      c.fillStyle = sea.algae;
      c.globalAlpha = 0.55;
      c.fillRect(wx, wy, 2, 3);
      c.fillRect(wx + 2, wy + 1, 2, 2);
      c.globalAlpha = 1;
    }
    if (seed > 0.4) {
      const n = 1 + Math.floor((seed - 0.4) * 5);
      for (let i = 0; i < n; i++) {
        const cx = x - 16 + Math.floor(pixHash(seed + i * 3, seed + 11) * 32);
        const cy = y + 10 + Math.floor(pixHash(seed + i * 5, seed + 3) * Math.max(4, d - 10));
        c.fillStyle = sea.coral[(i + Math.round(seed * 10)) % sea.coral.length];
        c.fillRect(cx, cy, 1, 4);
        c.fillRect(cx - 2, cy, 2, 1);
        c.fillRect(cx + 1, cy + 2, 2, 1);
        c.fillRect(cx - 1, cy - 1, 4, 1);
      }
    }
    // tube sponges and a coralline crust clinging to the drop-off
    for (let i = 0; i < 2; i++) {
      const sx = x - 13 + Math.floor(pixHash(seed + i * 17, seed + 7) * 26);
      const sy = y + 12 + Math.floor(pixHash(seed + i * 5, seed + 19) * Math.max(6, d - 14));
      const sc = sea.coral[(i + 2) % sea.coral.length];
      for (let k = 0; k < 3; k++) {
        c.fillStyle = k === 1 ? sc : sea.coral[(i + 4) % sea.coral.length];
        c.fillRect(sx + k * 2, sy - 2 - k, 2, 3 + k);
        c.fillStyle = 'rgba(0,0,0,0.20)';
        c.fillRect(sx + k * 2 + 1, sy - 1 - k, 1, 1);
      }
      c.fillStyle = sea.glow || sea.rim;
      c.fillRect(sx + 1, sy - 4, 1, 1);
    }
    c.fillStyle = 'rgba(255,150,170,0.16)';
    for (let i = 0; i < 3; i++) {
      const px0 = x - 16 + Math.floor(pixHash(seed + i * 11, seed * 2) * 32);
      const py0 = y + 10 + Math.floor(pixHash(seed + i * 3, seed * 7) * Math.max(4, d - 12));
      c.fillRect(px0, py0, 4 + (i % 2) * 3, 2);
    }
  }

  /* --------------------------------------------- Oceanidatic sea dressing */
  /** coral fan, brain coral, sponges, seagrass, kelp or pebbles on a shelf */
  drawDeco(c, sea, v, seed, kind, biomeId = 'reef') {
    if (kind === 'water') return;
    // Oceanidatic only dresses a minority of tiles: a beach should read as
    // sand, not a wheat field. Pebbles are the only thing on the sand.
    // Every biome dresses the ground at its own density: a coral garden is
    // crowded, a sand flat is mostly open with shells and urchins.
    const biome = BIOMES[biomeId] || BIOMES.reef;
    if (kind === 'sand' || kind === 'wood' || kind === 'metal') {
      if (seed > biome.sand) return;
    } else if (seed > biome.density) return;
    const x = CW / 2 + (v % 2 ? 5 : -5);
    const y = 24 + 4;
    const col = sea.coral[Math.floor(seed * 7) % sea.coral.length];
    const col2 = sea.coral[(Math.floor(seed * 7) + 2) % sea.coral.length];
    const algae = sea.algae || sea.kelp;
    const glow = sea.glow || sea.rim;
    const P = 2;
    const px = (dx, dy, w, h, color) => {
      c.fillStyle = color;
      c.fillRect(x + dx * P, y + dy * P, w * P, h * P);
    };
    c.globalAlpha = 0.22;
    c.fillStyle = '#04202c';
    c.fillRect(x - 10, y + 1, 20, 2);
    c.globalAlpha = 1;

    // Weighted pick from the biome's palette of reef life. Sand can only
    // hold things that sit on sand (starfish, shells, urchins, rubble).
    const sandOnly = [6, 7, 8, 10];
    const pool2 = kind === 'sand' ? sandOnly : null;
    let which = -1;
    if (pool2) {
      which = pool2[Math.floor(seed * 97) % pool2.length];
    } else {
      const w = biome.weights;
      let total = 0;
      for (const n of w) total += n;
      let r = Math.floor(seed * 997) % total;
      for (let i = 0; i < w.length; i++) {
        r -= w[i];
        if (r < 0) { which = i; break; }
      }
      if (which < 0) which = 0;
    }
    if (which === 0) { // forked sea fan
      px(-1, -3, 2, 4, '#1b3b46');
      for (let i = -1; i <= 1; i += 2) {
        for (let k = 0; k < 7; k++) {
          px(i * (k > 4 ? 1 : 0), -4 - k, 1, 1, col);
          if (k % 2 === 0) px(i * 2, -4 - k, 2, 1, col2);
        }
      }
      px(0, -12, 1, 2, glow);
      px(-4, -9, 2, 1, col2);
      px(3, -7, 2, 1, col);
    } else if (which === 1) { // brain coral dome
      for (let row = 0; row < 7; row++) {
        const w = 4 + row * 2;
        px(-Math.floor(w / 2), -row, w, 1, row > 4 ? col2 : col);
      }
      px(-4, -5, 8, 1, 'rgba(0,0,0,0.18)');
      px(-5, -3, 3, 1, 'rgba(0,0,0,0.16)');
      px(2, -6, 2, 1, glow);
    } else if (which === 2) { // tube sponges
      for (let i = 0; i < 3; i++) {
        const h = 5 + i * 2;
        const tx = -6 + i * 5;
        const color = i === 1 ? col2 : col;
        px(tx, -h, 4, h, color);
        px(tx + 1, -h - 1, 3, 1, color);
        px(tx, -h - 1, 1, 1, glow);
        px(tx + 1, -h - 1, 2, 1, '#10262e');
        px(tx + 1, -h + 1, 2, 1, 'rgba(0,0,0,0.22)');
        px(tx, -h + 3, 1, h - 4, 'rgba(0,0,0,0.20)');
        px(tx + 3, -h + 2, 1, h - 3, 'rgba(255,255,255,0.12)');
      }
      px(-9, -2, 3, 2, col2);
    } else if (which === 3) { // anemone
      px(-1, -4, 2, 5, col2);
      for (let i = -5; i <= 5; i++) {
        const h = 3 + (Math.abs(i) % 3) * 2;
        px(i, -5 - h, 1, h + 1, i % 2 ? col : col2);
        px(i, -5 - h, 1, 1, glow);
      }
    } else if (which === 4) { // seagrass
      for (let i = 0; i < 5; i++) {
        const bx = -6 + i * 3;
        const h = 4 + ((i * 5 + v) % 5);
        px(bx, -h, 1, h, i % 2 ? sea.kelp : algae);
        px(bx, -h - 2, 1, 2, sea.rim);
        if (i % 2 === 0) px(bx + 1, -Math.floor(h / 2), 2, 1, algae);
      }
    } else if (which === 6) { // starfish
      for (let i = 0; i < 5; i++) {
        const a = i * (Math.PI * 2 / 5) - Math.PI / 2;
        for (let k = 1; k <= 3; k++) {
          px(Math.round(Math.cos(a) * k), -1 + Math.round(Math.sin(a) * k),
            1, 1, i % 2 ? col : col2);
        }
      }
      px(-1, -2, 2, 2, col2);
      px(-1, -3, 1, 1, glow);
    } else if (which === 7) { // scallop shell
      px(-3, -3, 6, 3, col2);
      px(-4, -2, 8, 2, col);
      for (let i = -3; i <= 3; i += 2) px(i, -2, 1, 2, 'rgba(255,255,255,0.28)');
      px(-1, -1, 2, 1, glow);
    } else if (which === 8) { // pebbles and rubble
      px(-5, -3, 5, 3, sea.rock || sea.wall[0]);
      px(1, -2, 4, 2, sea.wall[0]);
      px(-5, -3, 3, 1, 'rgba(255,255,255,0.18)');
      px(-5, -1, 2, 1, algae);
      px(2, -2, 2, 1, algae);
      px(-2, -4, 2, 1, sea.rubble || sea.wall[1]);
    } else if (which === 9) { // staghorn coral cluster
      for (let b = 0; b < 3; b++) {
        const bx = -5 + b * 4 + (b % 2 ? 1 : 0);
        const h = 6 + ((b * 3 + v) % 4);
        for (let k = 0; k < h; k++) {
          px(bx + Math.round(Math.sin(k * 0.45 + b) * 0.9), -k - 1, 2, 2,
            k > h - 3 ? col2 : col);
        }
        px(bx, -h - 2, 1, 2, glow);
      }
      px(-7, -1, 4, 2, algae);
      px(4, -1, 3, 1, sea.rubble || sea.wall[1]);
    } else { // sea urchin
      px(-3, -2, 6, 3, '#12242e');
      for (let i = 0; i < 12; i++) {
        const a = i * Math.PI / 6;
        for (let k = 2; k <= 4; k++) {
          px(Math.round(Math.cos(a) * k), -1 + Math.round(Math.sin(a) * k),
            1, 1, i % 3 ? col : col2);
        }
      }
      px(-1, -2, 2, 2, glow);
    }
  }

  /* ------------------------------------------------------------ tile sprite */
  tileSprite(themeId, kind, v, depth) {
    const key = `${themeId}|${kind}|${v}|${depth}`;
    const sea = this.seaPalette(themeId);
    const seed = pixHash(v * 3 + 1, v * 7 + 2);
    return this.sprite(key, CW, CH, (c) => {
      if (depth > 0) this.drawReefWall(c, sea, depth, seed);
      this.drawShelf(c, sea, kind, v, seed);
      this.drawDeco(c, sea, v, seed, kind, THEME_BIOME[themeId] || 'reef');
    });
  }

  /** one iso tile; (sx, sy) is the diamond centre */
  drawTile(ctx, themeId, ch, sx, sy, x, y, depth = 0) {
    const kind = kindOf(ch);
    if (kind === 'water') return;
    const v = Math.floor(pixHash(x * 1.7 + 3, y * 2.3 + 1) * 4);
    const spr = this.tileSprite(themeId, kind, v, depth);
    ctx.drawImage(spr.canvas, Math.round(sx) - CW / 2, Math.round(sy) - 24);
  }

  /* flat tile for minigames / menus: (x,y) is the diamond's top-left ---- */
  drawGroundTile(ctx, name, x, y, opts = {}) {
    const kind = name === 'pool' ? 'water'
      : name === 'ice' ? 'ice'
        : name === 'grass' ? 'grass'
          : name === 'cork' || name === 'wood' ? 'wood'
            : name === 'metal' ? 'metal'
              : 'stone';
    const theme = opts.theme || (kind === 'ice' ? 'ice' : 'pool');
    const pal = paletteFor(theme);
    if (kind === 'water') {
      const sx = Math.round(x) + 24;
      const sy = Math.round(y) + 12;
      fillDiamond(ctx, sx, sy, pal.water[2]);
      ctx.globalAlpha = 0.45;
      fillDiamond(ctx, sx, sy - 1, pal.water[3]);
      ctx.globalAlpha = 1;
      return;
    }
    const spr = this.tileSprite(theme, kind, 1, 0);
    ctx.drawImage(spr.canvas, Math.round(x) - 8, Math.round(y) - 12);
  }

  /* --------------------------------------------------- ocean surface sparkle */
  pattern(themeId) {
    let pat = this.patterns.get(themeId);
    if (pat) return pat;
    const pal = paletteFor(themeId);
    const cv = document.createElement('canvas');
    cv.width = 96;
    cv.height = 48;
    const c = cv.getContext('2d');
    // faint caustic ribbons that tile seamlessly
    for (let i = 0; i < 9; i++) {
      const y = 4 + i * 5;
      const x = Math.floor(pixHash(i * 3.1, i * 7.3) * 80);
      c.globalAlpha = 0.16 + (i % 3) * 0.05;
      c.fillStyle = '#dffcff';
      for (let k = 0; k < 4; k++) c.fillRect(x + k * 18, y + (k % 2), 7, 1);
    }
    for (let i = 0; i < 40; i++) {
      const x = Math.floor(pixHash(i * 2.3, i * 5.9) * 96);
      const y = Math.floor(pixHash(i * 4.1, i * 1.7) * 48);
      c.globalAlpha = 0.10 + (i % 3) * 0.04;
      c.fillStyle = pal.foam;
      c.fillRect(x, y, 2, 1);
    }
    c.globalAlpha = 1;
    pat = cv;
    this.patterns.set(themeId, pat);
    return pat;
  }

  /** drifting swell+glitter over the whole sea, one pattern fill per frame */
  drawOcean(ctx, themeId, cam, t) {
    const tex = this.pattern(themeId);
    const pat = ctx.createPattern(tex, 'repeat');
    if (!pat) return;
    // long, slow swells that only the open sea gets to show
    ctx.save();
    ctx.globalAlpha = 0.055;
    ctx.strokeStyle = '#d9fffa';
    ctx.lineWidth = 1;
    for (let i = 0; i < 6; i++) {
      const base = ((i * 83 + t * 9) % (VIEW.H + 80)) - 40;
      ctx.beginPath();
      for (let x = -20; x <= VIEW.W + 20; x += 18) {
        const yy = base + Math.sin(x / 90 + t * 0.5 + i * 1.7) * 4
          + Math.sin(x / 37 - t * 0.3 + i) * 1.5;
        if (x === -20) ctx.moveTo(x, yy); else ctx.lineTo(x, yy);
      }
      ctx.stroke();
    }
    ctx.restore();
    ctx.save();
    ctx.globalAlpha = 0.55;
    ctx.fillStyle = pat;
    const ox = -((cam.x * 0.18 + t * 5) % 96);
    const oy = -((cam.y * 0.18 + t * 2.6) % 48);
    ctx.translate(Math.round(ox), Math.round(oy));
    ctx.fillRect(0, 0, VIEW.W + 96, VIEW.H + 48);
    ctx.restore();
    // a second, slower layer gives the water parallax and depth
    ctx.save();
    ctx.globalAlpha = 0.22;
    ctx.fillStyle = pat;
    ctx.translate(Math.round(-((cam.x * 0.07 - t * 2.4) % 96)), Math.round(-((cam.y * 0.07 + t * 1.4) % 48)));
    ctx.fillRect(0, 0, VIEW.W + 96, VIEW.H + 48);
    ctx.restore();
  }

  /* --------------------------------------------------- offshore boulders */
  /** Oceanidatic's stepped sea rock: boulder silhouette with an algae cap */
  drawRock(ctx, themeId, sx, sy) {
    const sea = this.seaPalette(themeId);
    const seed = pixHash(sx * 0.13 + 1, sy * 0.17 + 2);
    const big = seed > 0.62;
    const rx = big ? 19 : seed > 0.3 ? 14 : 10;
    const ry = big ? 14 : seed > 0.3 ? 11 : 8;
    const x = Math.round(sx), y = Math.round(sy);
    ctx.save();
    ctx.globalAlpha = 0.24;
    ctx.fillStyle = '#08131c';
    ctx.fillRect(x - rx - 3, y + 4, (rx + 3) * 2, 2);
    ctx.fillRect(x - rx + 2, y + 6, (rx - 2) * 2, 2);
    ctx.globalAlpha = 1;
    // stepped boulder silhouette
    for (let row = 0; row < ry; row++) {
      const w = Math.round(rx * Math.sqrt(Math.max(0, 1 - Math.pow((row - ry * 0.45) / ry, 2))));
      ctx.fillStyle = row < 2 ? sea.wall[2] || sea.wall[1]
        : row > ry - 3 ? sea.wall[0] : sea.wall[1];
      ctx.fillRect(x - w, y - row - 1, w * 2, 1);
    }
    for (let row = 0; row < ry - 2; row++) {
      const w = Math.round(rx * 0.66 * Math.sqrt(Math.max(0, 1 - Math.pow((row - ry * 0.5) / (ry * 0.9), 2))));
      ctx.fillStyle = row < 2 ? sea.floor[2] : sea.floor[0];
      ctx.fillRect(x - w - 2, y - row - 2, w * 2, 1);
    }
    // pixel algae cap and speckles
    ctx.fillStyle = sea.algae || sea.kelp;
    for (let i = 0; i < 4; i++) {
      const ax = x - Math.round(rx * 0.5) + i * Math.round(rx * 0.28);
      ctx.fillRect(ax, y - Math.round(ry * 0.55) - (i % 2) * 2, 4, 2);
    }
    ctx.fillStyle = 'rgba(255,255,255,0.16)';
    ctx.fillRect(x - Math.round(rx * 0.55), y - Math.round(ry * 0.9), 4, 1);
    ctx.restore();
  }

  /* ------------------------------------------------------------- palms */
  drawPalm(ctx, x, y, opts = {}) {
    const s = opts.scale ?? 1;
    const flip = opts.flip ? -1 : 1;
    const pal = paletteFor(opts.theme || 'pool');
    const h = Math.round(46 * s);
    const lean = (opts.lean ?? 0.18) * h * flip;
    const px = (dx, dy, w, hh, c) => {
      ctx.fillStyle = c;
      ctx.fillRect(Math.round(x + dx), Math.round(y + dy),
        Math.max(1, Math.round(w)), Math.max(1, Math.round(hh)));
    };
    ctx.save();
    if (opts.alpha !== undefined) ctx.globalAlpha = opts.alpha;
    const steps = Math.max(6, Math.floor(h / 3));
    for (let k = 0; k < steps; k++) {
      const f = k / steps;
      const tx = lean * f * f;
      const w = (k < 2 ? 5 : k > steps - 3 ? 3 : 4) * s;
      px(tx - w / 2, -k * 3 * s, w, 3 * s, k % 4 === 0 ? pal.wood[0] : pal.wood[2]);
      if (k % 5 === 0) px(tx - w / 2, -k * 3 * s, w, 1, pal.wood[4]);
    }
    const crownX = lean;
    const crownY = -steps * 3 * s;
    const fronds = 7;
    for (let i = 0; i < fronds; i++) {
      const a = -Math.PI * 0.95 + (i / (fronds - 1)) * Math.PI * 0.9;
      const len = (16 + (i % 3) * 5) * s;
      const ex = crownX + Math.cos(a) * len * flip;
      const ey = crownY + Math.sin(a) * len * 0.55 - 3 * s;
      const c = i % 2 ? pal.kelp : pal.algae;
      for (let k = 0; k <= 12; k++) {
        const f = k / 12;
        const fx = crownX + (ex - crownX) * f + Math.sin(f * Math.PI) * 2 * flip;
        const fy = crownY + (ey - crownY) * f - Math.sin(f * Math.PI) * 4 * s;
        px(fx - 1, fy, 3, 2, c);
        if (k % 4 === 0) px(fx - 1, fy - 2, 2, 1, pal.rim);
      }
    }
    px(crownX - 3 * s, crownY - 1, 6 * s, 4 * s, pal.wood[0]);
    px(crownX - 2 * s, crownY, 2, 2, pal.wood[3]);
    px(crownX + 1 * s, crownY + 1, 2, 2, pal.wood[2]);
    ctx.restore();
  }

  drawStump(ctx, x, y, opts = {}) {
    const s = opts.scale ?? 1;
    const pal = paletteFor(opts.theme || 'pool');
    ctx.save();
    if (opts.alpha !== undefined) ctx.globalAlpha = opts.alpha;
    fillDiamond(ctx, Math.round(x), Math.round(y), pal.wood[2]);
    diamondPath(ctx, Math.round(x), Math.round(y - 3 * s), 8 * s, 4 * s);
    ctx.fillStyle = pal.wood[4];
    ctx.fill();
    ctx.fillStyle = pal.wood[0];
    ctx.fillRect(Math.round(x - 6 * s), Math.round(y - 3 * s), Math.round(12 * s), Math.max(1, Math.round(3 * s)));
    ctx.fillStyle = pal.wood[3];
    ctx.fillRect(Math.round(x - 4 * s), Math.round(y - 5 * s), Math.round(8 * s), 1);
    ctx.restore();
  }
}
