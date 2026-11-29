/* =========================================================================
   Maps — compact fy_pool_day-flavoured surf arenas.

   Tiles are isometric 48x24 diamonds from the generated surf atlas.
     X wall        W deep water   w shallow     D/d deck      P wood deck
     G grate       S sand         I ice         R ramp (wood) M ramp (metal)
   ========================================================================= */

export const THEMES = {
  pool: {
    name: 'ENSEADA DO CORAL', sky: ['#2f7fb0', '#b7ecf2'], deep: '#0f4c6e',
    deck: ['deck0', 'deck1'], water: ['water0', 'water1', 'water2', 'water3'],
    shallow: ['shallow0', 'shallow1', 'shallow2', 'shallow3'],
    wall: ['wall0', 'wall1'], ramp: 'ramp_wood', music: 'surfrock',
    sun: '#ffe6b0', ui: '#7fd8d8',
  },
  ice: {
    name: 'GELEIRA DO NORTE', sky: ['#7fa9c9', '#eaf7ff'], deep: '#1a5a7e',
    deck: ['ice'], water: ['water2', 'water3', 'water0', 'water1'],
    shallow: ['shallow2', 'shallow3'], wall: ['wall1', 'wall0'],
    ramp: 'ramp_metal', music: 'radical', sun: '#ffffff', ui: '#cdeeff',
  },
  sun: {
    name: 'LAGOA TURQUESA', sky: ['#4aa8c9', '#ffe9c2'], deep: '#0e6f8c',
    deck: ['wood', 'sand'], water: ['water1', 'water2', 'water3', 'water0'],
    shallow: ['shallow0', 'shallow1', 'shallow2', 'shallow3'],
    wall: ['wall0', 'wall1'], ramp: 'ramp_wood', music: 'sunset',
    sun: '#ffe08a', ui: '#8fe0d0',
  },
  dust: {
    name: 'DUNAS DO POENTE', sky: ['#d9a06a', '#ffe6bb'], deep: '#16657e',
    deck: ['sand', 'wood'], water: ['water0', 'water1', 'water2', 'water3'],
    shallow: ['shallow0', 'shallow1'], wall: ['wall0', 'wall1'],
    ramp: 'ramp_wood', music: 'radical', sun: '#ffd08a', ui: '#ffca7a',
  },
  storm: {
    name: 'COSTA DA TEMPESTADE', sky: ['#2a4358', '#7d95a6'], deep: '#0d3f52',
    deck: ['deck0', 'deck1'], water: ['water0', 'water1', 'water2', 'water3'],
    shallow: ['shallow0', 'shallow1'], wall: ['wall1', 'wall0'],
    ramp: 'ramp_metal', music: 'storm', sun: '#c8d8dc', ui: '#8fb6c4',
  },
  night: {
    name: 'ILHA DA LUA', sky: ['#0c1a33', '#2b4a72'], deep: '#0b2c47',
    deck: ['grate', 'deck1'], water: ['water3', 'water0', 'water1', 'water2'],
    shallow: ['shallow3', 'shallow2'], wall: ['wall1', 'wall0'],
    ramp: 'ramp_metal', music: 'boss', sun: '#dcecff', ui: '#9fc8e0',
  },
  glitch: {
    name: 'ARQUIPÉLAGO SECRETO', sky: ['#1a3f5c', '#6fc9d6'], deep: '#0b4a6a',
    deck: ['grate', 'deck0'], water: ['water2', 'water3', 'water1', 'water0'],
    shallow: ['shallow2', 'shallow1'], wall: ['wall1', 'wall1'],
    ramp: 'ramp_metal', music: 'glitch', sun: '#ffe9a8', ui: '#7fe0d0',
  },
  kelp: {
    name: 'FLORESTA DE KELP', sky: ['#1c7a76', '#b9ffe2'], deep: '#0a4a4a',
    deck: ['grate', 'wood'], water: ['water2', 'water3', 'water1', 'water0'],
    shallow: ['shallow2', 'shallow3'], wall: ['wall1', 'wall0'],
    ramp: 'ramp_wood', music: 'surfrock', sun: '#d8ffe0', ui: '#6fe0a8',
  },
  town: {
    name: 'VILA 2000', sky: ['#3b7ea6', '#ffe0ad'], deep: '#1d5f88',
    deck: ['wood', 'sand'], water: ['water0', 'water1', 'water2', 'water3'],
    shallow: ['shallow0', 'shallow1'], wall: ['wall0', 'wall1'],
    ramp: 'ramp_wood', music: 'garage2000', sun: '#fff3c4', ui: '#ffd24d',
  },
};

class Builder {
  constructor(w, h, fill = 'd') {
    this.w = w;
    this.h = h;
    this.rows = [];
    for (let y = 0; y < h; y++) this.rows.push(new Array(w).fill(fill));
    this.props = [];
    this.gates = [];
    this.relics = [];
    this.spawn = { x: Math.floor(w / 2), y: h - 3 };
  }

  set(x, y, ch) {
    if (x < 0 || y < 0 || x >= this.w || y >= this.h) return;
    this.rows[y][x] = ch;
  }

  at(x, y) {
    if (x < 0 || y < 0 || x >= this.w || y >= this.h) return 'X';
    return this.rows[y][x];
  }

  rect(x0, y0, x1, y1, ch) {
    for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) this.set(x, y, ch);
  }

  ring(x0, y0, x1, y1, ch, t = 1) {
    for (let k = 0; k < t; k++) {
      for (let x = x0 + k; x <= x1 - k; x++) {
        this.set(x, y0 + k, ch);
        this.set(x, y1 - k, ch);
      }
      for (let y = y0 + k; y <= y1 - k; y++) {
        this.set(x0 + k, y, ch);
        this.set(x1 - k, y, ch);
      }
    }
  }

  border(ch = 'X', t = 1) {
    for (let k = 0; k < t; k++) {
      this.rect(k, k, this.w - 1 - k, k, ch);
      this.rect(k, this.h - 1 - k, this.w - 1 - k, this.h - 1 - k, ch);
      this.rect(k, k, k, this.h - 1 - k, ch);
      this.rect(this.w - 1 - k, k, this.w - 1 - k, this.h - 1 - k, ch);
    }
  }

  prop(kind, x, y, opts = {}) {
    this.props.push({ kind, gx: x, gy: y, ...opts });
  }

  gate(x, y) { this.gates.push({ x, y }); }

  relic(x, y, id) { this.relics.push({ x, y, id }); }

  ramp(x, y, metal = false) { this.set(x, y, metal ? 'M' : 'R'); }

  done(meta) {
    return { ...meta, w: this.w, h: this.h, rows: this.rows, props: this.props,
      gates: this.gates, relics: this.relics, spawn: meta.spawn || this.spawn };
  }
}

/* --------------------------------------------------------------- layouts
   Natural arenas: every map is an island shaped by a noisy coastline, with a
   shallow reef ring and open ocean around it. The old walled boxes, square
   pools and floating neon platforms are gone. */

const LAND = (ch) => ch === 'S' || ch === 'g' || ch === 'I'
  || ch === 'P' || ch === 'R' || ch === 'M';
const DRY = (ch) => ch !== 'X' && ch !== 'W' && ch !== 'w';

function noise2(x, y, seed = 0) {
  return Math.sin(x * 1.31 + seed) * Math.cos(y * 1.07 - seed * 1.7) * 0.6
    + Math.sin((x + y) * 0.57 + seed * 2.3) * 0.4;
}

function fillSea(b) {
  for (let y = 0; y < b.h; y++) for (let x = 0; x < b.w; x++) b.set(x, y, 'W');
}

/* One organic landmass. It only paints its own footprint, so several calls
   can build an archipelago without erasing the previous islets. */
function blob(b, { cx, cy, rx, ry, core = 'g', beach = 'S', seed = 1, wob = 0.12 }) {
  for (let y = 0; y < b.h; y++) {
    for (let x = 0; x < b.w; x++) {
      const a = Math.atan2((y - cy) / ry, (x - cx) / rx);
      const edge = 1 + Math.sin(a * 3 + seed) * wob
        + Math.sin(a * 7 - seed * 1.7) * wob * 0.45
        + noise2(x * 0.23, y * 0.23, seed) * wob * 0.35;
      const d = Math.hypot((x - cx) / rx, (y - cy) / ry) / edge;
      if (d < 0.62) b.set(x, y, core);
      else if (d < 0.85) b.set(x, y, beach);
      else if (d < 0.94) b.set(x, y, 'w');
    }
  }
}

function island(b, opts) { fillSea(b); blob(b, opts); }

/* a natural lagoon / oasis carved into land */
function carvePool(b, { cx, cy, rx, ry, deep = 'W', rim = 'w', sand = 'S', seed = 2 }) {
  for (let y = 0; y < b.h; y++) {
    for (let x = 0; x < b.w; x++) {
      const a = Math.atan2((y - cy) / ry, (x - cx) / rx);
      const edge = 1 + Math.sin(a * 4 + seed) * 0.10
        + noise2(x * 0.4, y * 0.4, seed) * 0.06;
      const d = Math.hypot((x - cx) / rx, (y - cy) / ry) / edge;
      if (d < 0.62) b.set(x, y, deep);
      else if (d < 0.88) b.set(x, y, rim);
      else if (d < 1.0 && LAND(b.at(x, y))) b.set(x, y, sand);
    }
  }
}

function openTile(b, x, y, test) {
  const ok = test || ((ch) => ch !== 'X');
  for (let r = 0; r < Math.max(b.w, b.h); r++) {
    for (let dy = -r; dy <= r; dy++) {
      for (let dx = -r; dx <= r; dx++) {
        if (Math.max(Math.abs(dx), Math.abs(dy)) !== r) continue;
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || ny < 0 || nx >= b.w || ny >= b.h) continue;
        if (ok(b.at(nx, ny))) return { x: nx, y: ny };
      }
    }
  }
  return { x: Math.max(1, Math.min(b.w - 2, x)), y: Math.max(1, Math.min(b.h - 2, y)) };
}

function ringGates(b, n, rx, ry, seed = 0) {
  const cx = (b.w - 1) / 2, cy = (b.h - 1) / 2;
  for (let i = 0; i < n; i++) {
    const a = (i / n) * Math.PI * 2 + seed;
    const p = openTile(b, Math.round(cx + Math.cos(a) * rx),
      Math.round(cy + Math.sin(a) * ry),
      (ch) => ch === 'w' || ch === 'W' || ch === 'S' || ch === 'g' || ch === 'I');
    b.gate(p.x, p.y);
  }
}

function scatterRelics(b, ids, spots) {
  const cx = (b.w - 1) / 2, cy = (b.h - 1) / 2;
  ids.forEach((id, i) => {
    const s = spots[i] || [cx + (i - 1.5) * 4, cy + (i % 2 ? 4 : -4)];
    const p = openTile(b, Math.round(s[0]), Math.round(s[1]),
      (ch) => ch === 'S' || ch === 'g' || ch === 'I');
    b.relic(p.x, p.y, id);
  });
}

function palms(b, spots) {
  for (const [x, y] of spots) {
    const p = openTile(b, x, y, (ch) => ch === 'S' || ch === 'g');
    b.prop('tree_palm', p.x, p.y);
  }
}

function beachProps(b, spots) {
  for (const [x, y] of spots) {
    const p = openTile(b, x, y, (ch) => ch === 'S' || ch === 'g');
    b.prop('umbrella', p.x, p.y);
    b.prop('chair', p.x + 1, p.y);
  }
}

function poolDay() {
  const b = new Builder(32, 32, 'W');
  island(b, { cx: 15.5, cy: 15.5, rx: 12.6, ry: 11.8, core: 'g', beach: 'S', seed: 1.7, wob: 0.12 });
  carvePool(b, { cx: 15.5, cy: 15.5, rx: 5.2, ry: 4.3, seed: 3.1 });
  // wooden pier from the south beach into the lagoon
  b.rect(15, 20, 16, 25, 'P');
  b.ramp(15, 20); b.ramp(16, 20);
  // rocky points framing the cove
  for (const [x, y] of [[9, 7], [10, 7], [22, 6], [23, 6],
    [7, 22], [8, 22], [24, 23], [25, 23]]) {
    if (LAND(b.at(x, y))) b.set(x, y, 'X');
  }
  palms(b, [[5, 12], [27, 13], [7, 24], [25, 25], [12, 6], [20, 6]]);
  beachProps(b, [[6, 18], [26, 18], [12, 26]]);
  b.prop('crate', 13, 27, { solid: true });
  b.prop('barrel', 20, 27, { solid: true });
  b.prop('buoy_red', 13, 14); b.prop('buoy_yel', 18, 16); b.prop('buoy_blu', 17, 13);
  b.prop('ladder', 14, 22); b.prop('swan', 17, 15);
  ringGates(b, 6, 10.5, 9.5, 0.3);
  scatterRelics(b, ['cd', 'cap', 'disk', 'floppy'], [[4, 13], [27, 14], [8, 26], [24, 26]]);
  b.spawn = openTile(b, 16, 27, (ch) => ch === 'S' || ch === 'g');
  return b.done({
    name: 'ENSEADA DO CORAL', tagline: 'Recife de água morna, areia clara e uma laguna no meio da ilha.',
    theme: 'pool', weather: 'sun', ambient: 'beach',
  });
}

function iceWorld() {
  const b = new Builder(30, 30, 'W');
  island(b, { cx: 14.5, cy: 14.5, rx: 12, ry: 11.4, core: 'I', beach: 'S', seed: 4.2, wob: 0.10 });
  // winding fjord splitting the ice shelf
  for (let y = 1; y < b.h - 1; y++) {
    const c = Math.round(21 + Math.sin(y * 0.42 + 0.8) * 1.7);
    b.set(c, y, 'W'); b.set(c + 1, y, 'W');
    b.set(c - 1, y, 'w'); b.set(c + 2, y, 'w');
  }
  // ice bridge between the two halves
  b.rect(18, 14, 24, 15, 'P');
  for (const [x, y] of [[7, 8], [8, 8], [8, 7], [23, 7], [24, 7],
    [6, 20], [7, 20], [20, 23], [21, 23], [21, 24]]) {
    if (b.at(x, y) === 'I' || b.at(x, y) === 'S') b.set(x, y, 'X');
  }
  b.ramp(10, 14, true); b.ramp(17, 14, true);
  b.ramp(14, 9, true); b.ramp(14, 21, true);
  b.prop('crate', 9, 5, { solid: true }); b.prop('barrel', 19, 25, { solid: true });
  b.prop('buoy_blu', 20, 10); b.prop('buoy_yel', 6, 14);
  b.prop('floodlight', 4, 4); b.prop('floodlight', 25, 25, { flip: true });
  ringGates(b, 6, 10, 9, 0.9);
  scatterRelics(b, ['tape', 'cd', 'medal', 'mouse'], [[5, 5], [24, 24], [5, 24], [24, 5]]);
  b.spawn = openTile(b, 14, 27, LAND);
  return b.done({
    name: 'GELEIRA DO NORTE', tagline: 'Fiorde azul-gelo, pontes de madeira e neve até onde a vista alcança.',
    theme: 'ice', weather: 'snow', ambient: 'ice',
  });
}

function lagoon() {
  const b = new Builder(34, 34, 'W');
  island(b, { cx: 16.5, cy: 16.5, rx: 13.6, ry: 12.8, core: 'S', beach: 'S', seed: 2.2, wob: 0.13 });
  carvePool(b, { cx: 16.5, cy: 16.5, rx: 6.8, ry: 6.0, seed: 5.1, deep: 'w', rim: 'w', sand: 'S' });
  for (const [x, y] of [[14, 15], [18, 17], [16, 13], [19, 14]]) b.set(x, y, 'W');
  b.rect(16, 22, 17, 26, 'P');
  b.ramp(16, 22); b.ramp(17, 22);
  palms(b, [[4, 12], [29, 12], [6, 24], [28, 25], [11, 6], [23, 6], [12, 29], [23, 28]]);
  beachProps(b, [[6, 18], [28, 18], [14, 28]]);
  b.prop('swan', 15, 16); b.prop('swan', 19, 18, { flip: true });
  b.prop('buoy_red', 13, 17); b.prop('buoy_yel', 20, 15); b.prop('buoy_blu', 17, 20);
  b.prop('crate', 9, 29, { solid: true }); b.prop('barrel', 24, 29, { solid: true });
  ringGates(b, 6, 11.5, 10.5, 1.2);
  scatterRelics(b, ['phone', 'cap', 'cd', 'tape'], [[4, 8], [30, 8], [5, 29], [29, 28]]);
  b.spawn = openTile(b, 17, 29, (ch) => ch === 'S');
  return b.done({
    name: 'LAGOA TURQUESA', tagline: 'Atol de areia branca com uma piscina natural turquesa no centro.',
    theme: 'sun', weather: 'sun', ambient: 'beach',
  });
}

function dust() {
  const b = new Builder(32, 32, 'W');
  island(b, { cx: 15.5, cy: 15.5, rx: 12.4, ry: 11.6, core: 'S', beach: 'S', seed: 6.3, wob: 0.17 });
  // sandstone ridges
  for (const [x, y] of [[10, 9], [11, 9], [10, 10], [21, 8], [22, 8], [21, 9],
    [7, 21], [8, 21], [7, 22], [23, 23], [24, 23], [24, 24], [15, 6], [16, 6]]) {
    if (b.at(x, y) === 'S') b.set(x, y, 'X');
  }
  carvePool(b, { cx: 21.5, cy: 11.5, rx: 2.9, ry: 2.3, seed: 7.7 });
  palms(b, [[20, 9], [24, 14], [8, 12]]);
  b.ramp(9, 14); b.ramp(22, 20); b.ramp(12, 23);
  b.prop('umbrella', 6, 13); b.prop('chair', 7, 13);
  b.prop('umbrella', 25, 18, { flip: true }); b.prop('chair', 24, 18);
  b.prop('crate', 10, 26, { solid: true }); b.prop('barrel', 21, 26, { solid: true });
  b.prop('buoy_red', 16, 15); b.prop('buoy_yel', 18, 20);
  ringGates(b, 6, 10.5, 9.5, 2.1);
  scatterRelics(b, ['disk', 'cd', 'phone', 'floppy'], [[5, 6], [27, 7], [6, 26], [26, 26]]);
  b.spawn = openTile(b, 15, 27, LAND);
  return b.done({
    name: 'DUNAS DO POENTE', tagline: 'Dunas douradas, rocha vermelha e um oásis escondido no meio.',
    theme: 'dust', weather: 'dusk', ambient: 'desert',
  });
}

function assault() {
  const b = new Builder(30, 30, 'W');
  island(b, { cx: 14.5, cy: 14.5, rx: 11.8, ry: 11.2, core: 'g', beach: 'S', seed: 7.1, wob: 0.15 });
  // basalt cliffs along the north point
  for (const [x, y] of [[9, 6], [10, 6], [11, 6], [9, 7], [18, 5], [19, 5], [20, 5],
    [20, 6], [6, 15], [6, 16], [6, 17], [23, 18], [23, 19], [24, 19]]) {
    if (LAND(b.at(x, y))) b.set(x, y, 'X');
  }
  // sheltered cove
  carvePool(b, { cx: 21.5, cy: 21.5, rx: 3.6, ry: 3.0, seed: 9.2 });
  b.rect(8, 20, 8, 26, 'P');
  b.ramp(8, 20);
  b.prop('crate', 11, 24, { solid: true }); b.prop('barrel', 18, 25, { solid: true });
  b.prop('rail', 12, 12); b.prop('rail', 17, 17, { flip: true });
  b.prop('tiki', 5, 24);
  b.prop('buoy_red', 12, 21); b.prop('buoy_yel', 16, 23);
  ringGates(b, 6, 9.8, 9.2, 0.6);
  scatterRelics(b, ['mouse', 'cap', 'disk', 'phone'], [[4, 9], [25, 8], [5, 26], [25, 26]]);
  b.spawn = openTile(b, 14, 27, LAND);
  return b.done({
    name: 'COSTA DA TEMPESTADE', tagline: 'Falésias de basalto, maré brava e uma enseada abrigada.',
    theme: 'storm', weather: 'storm', ambient: 'storm',
  });
}

function temple() {
  const b = new Builder(32, 32, 'W');
  island(b, { cx: 15.5, cy: 15.5, rx: 12.6, ry: 12, core: 'g', beach: 'S', seed: 8.4, wob: 0.11 });
  carvePool(b, { cx: 15.5, cy: 15.5, rx: 4.4, ry: 3.8, seed: 10.3 });
  for (const [x, y] of [[10, 8], [11, 8], [10, 9], [21, 8], [22, 8], [22, 9],
    [9, 22], [9, 23], [10, 23], [22, 22], [23, 22], [23, 23]]) {
    if (LAND(b.at(x, y))) b.set(x, y, 'X');
  }
  b.rect(15, 19, 16, 23, 'P');
  b.ramp(15, 19); b.ramp(16, 19);
  palms(b, [[5, 12], [27, 13], [7, 25], [25, 24], [13, 6], [19, 6]]);
  b.prop('tiki', 12, 24); b.prop('tiki', 20, 24);
  b.prop('swan', 14, 16); b.prop('swan', 17, 16, { flip: true });
  b.prop('buoy_red', 12, 14); b.prop('buoy_yel', 19, 17);
  ringGates(b, 6, 10.5, 10, 1.6);
  scatterRelics(b, ['medal', 'tape', 'cd', 'disk'], [[4, 6], [27, 6], [4, 27], [27, 27]]);
  b.spawn = openTile(b, 16, 27, LAND);
  return b.done({
    name: 'ILHA DA LUA', tagline: 'Ilha tranquila sob o luar, com uma lagoa que reflete o céu inteiro.',
    theme: 'night', weather: 'night', ambient: 'temple',
  });
}

function heaven() {
  const b = new Builder(34, 34, 'W');
  fillSea(b);
  const isles = [
    { cx: 8.5, cy: 9.5, rx: 5.6, ry: 5.2, seed: 11.2 },
    { cx: 25.5, cy: 8.5, rx: 5.0, ry: 4.6, seed: 12.7 },
    { cx: 10.5, cy: 25.5, rx: 6.0, ry: 5.4, seed: 13.4 },
    { cx: 25.5, cy: 25.5, rx: 5.4, ry: 5.0, seed: 14.9 },
  ];
  for (const isle of isles) blob(b, { ...isle, core: 'g', beach: 'S', wob: 0.13 });
  // shallow sandbars link the islets into one ridable archipelago
  const bar = (x0, y0, x1, y1) => {
    const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) || 1;
    for (let k = 0; k <= n; k++) {
      const x = Math.round(x0 + ((x1 - x0) * k) / n);
      const y = Math.round(y0 + ((y1 - y0) * k) / n);
      if (b.at(x, y) === 'W') b.set(x, y, 'w');
      if (b.at(x + 1, y) === 'W') b.set(x + 1, y, 'w');
    }
  };
  bar(12, 12, 22, 12);
  bar(12, 13, 12, 22);
  bar(22, 13, 22, 22);
  palms(b, [[3, 8], [6, 4], [29, 7], [26, 4], [6, 29], [10, 29], [29, 29], [26, 26]]);
  beachProps(b, [[8, 6], [25, 5], [8, 28]]);
  b.prop('tiki', 11, 23); b.prop('tiki', 24, 22);
  b.prop('crate', 13, 26, { solid: true }); b.prop('barrel', 24, 28, { solid: true });
  b.prop('buoy_red', 13, 12); b.prop('buoy_yel', 22, 12);
  b.prop('buoy_blu', 12, 22); b.prop('buoy_red', 22, 22);
  for (const [x, y] of [[8, 9], [25, 8], [10, 25], [25, 25], [17, 13], [17, 22]]) {
    const p = openTile(b, x, y, DRY);
    b.gate(p.x, p.y);
  }
  scatterRelics(b, ['floppy', 'cd', 'phone', 'mouse'], [[7, 10], [27, 10], [8, 27], [27, 27]]);
  b.spawn = openTile(b, 10, 29, LAND);
  return b.done({
    name: 'ARQUIPÉLAGO SECRETO', tagline: 'Quatro ilhotas ligadas por bancos de areia, longe de todo mapa.',
    theme: 'glitch', weather: 'dusk', ambient: 'beach',
  });
}

/* --------------------------------------------------------- NON-ISLAND ARENAS
   The later chapters leave the postcard islands behind: a drowned kelp maze,
   a ruined city grid and a canyon cut through the trench wall. Same tiles,
   same gates, completely different shapes to read at speed. */

function kelpMaze() {
  const b = new Builder(32, 32, 'w');
  b.border('X', 1);
  // five long kelp walls with one gap each, alternating across the arena
  const bands = [5, 10, 15, 20, 25];
  const gaps = [5, 26, 16, 5, 26];
  bands.forEach((y, i) => {
    for (let x = 2; x < 30; x++) { b.set(x, y, 'X'); b.set(x, y + 1, 'X'); }
    for (let k = -3; k <= 3; k++) { b.set(gaps[i] + k, y, 'w'); b.set(gaps[i] + k, y + 1, 'w'); }
    // ragged kelp growth hanging off each wall
    for (let x = 3; x < 29; x += 4) {
      if (b.at(x, y) === 'X' && (x + y) % 3 === 0) b.set(x, y - 1, 'X');
    }
  });
  // nursery pockets with a little sand and shells
  for (const [x, y] of [[3, 8], [27, 13], [4, 18], [27, 23], [14, 28], [18, 3]]) {
    b.rect(x, y, x + 1, y + 1, 'S');
    b.prop('buoy_yel', x, y);
  }
  b.prop('crate', 4, 29, { solid: true });
  b.prop('barrel', 27, 29, { solid: true });
  b.prop('tiki', 8, 28);
  b.prop('buoy_red', 22, 8); b.prop('buoy_blu', 10, 13);
  b.prop('buoy_yel', 22, 18); b.prop('buoy_red', 10, 23);
  // a slalom line of gates up the only clear lane
  for (const [x, y] of [[16, 29], [5, 27], [26, 22], [16, 17], [5, 12], [26, 7], [16, 2]]) {
    b.gate(x, y);
  }
  scatterRelics(b, ['cd', 'tape', 'floppy', 'cap'], [[3, 4], [28, 6], [3, 24], [28, 26]]);
  b.spawn = openTile(b, 16, 29, (ch) => ch === 'w' || ch === 'S');
  return b.done({
    name: 'LABIRINTO DE KELP', tagline: 'Paredões de kelp, corredores estreitos e uma linha de bóias pra decorar.',
    theme: 'kelp', weather: 'sun', ambient: 'beach',
  });
}

function sunkenCity() {
  const b = new Builder(34, 34, 'w');
  b.border('X', 1);
  // five-by-five blocks of drowned plaza with two-tile water streets
  for (let by = 0; by < 5; by++) {
    for (let bx = 0; bx < 5; bx++) {
      const x0 = 2 + bx * 6, y0 = 2 + by * 6;
      const ruined = (bx * 3 + by * 2) % 4 === 0;
      b.rect(x0, y0, x0 + 3, y0 + 3, ruined ? 'X' : 'S');
      if (ruined) {
        b.rect(x0 + 1, y0 + 1, x0 + 2, y0 + 2, 'S'); // courtyard inside the ruin
        b.prop('floodlight', x0, y0);
      } else if ((bx + by) % 2 === 0) {
        b.rect(x0 + 1, y0 + 1, x0 + 2, y0 + 2, 'P'); // pier platform
        b.prop('crate', x0 + 1, y0 + 1, { solid: true });
      }
      // a temple pillar on every other corner
      if ((bx + by) % 3 === 1) b.set(x0 + 3, y0, 'X');
    }
  }
  // central canal, wider than the streets
  b.rect(0, 15, 33, 18, 'w');
  b.rect(15, 0, 18, 33, 'w');
  // navigational buoys and gates down the canal
  for (const [x, y] of [[16, 31], [16, 25], [16, 19], [10, 16], [24, 16], [16, 11], [16, 4]]) {
    b.gate(x, y);
  }
  b.prop('tiki', 3, 32); b.prop('tiki', 30, 32);
  b.prop('buoy_red', 16, 28); b.prop('buoy_yel', 16, 23);
  b.prop('buoy_blu', 12, 16); b.prop('buoy_red', 21, 16);
  b.prop('rail', 14, 9); b.prop('rail', 19, 9, { flip: true });
  scatterRelics(b, ['disk', 'phone', 'medal', 'mouse'], [[3, 3], [30, 3], [3, 30], [30, 30]]);
  b.spawn = openTile(b, 16, 32, (ch) => ch === 'w' || ch === 'S');
  return b.done({
    name: 'CIDADE AFUNDADA', tagline: 'Quarteirões de pedra alagados, ruínas e um canal que corta o mapa inteiro.',
    theme: 'glitch', weather: 'dusk', ambient: 'temple',
  });
}

function trenchRun() {
  const b = new Builder(38, 26, 'X');
  // a serpentine canyon carved into solid trench wall
  for (let y = 1; y < b.h - 1; y++) {
    const cx = Math.round(18 + Math.sin(y * 0.34 + 0.6) * 8);
    const halfW = 3 + (y % 7 === 0 ? 2 : 0);
    for (let x = cx - halfW; x <= cx + halfW; x++) b.set(x, y, 'w');
    // eroded sand shelf on the inside of every bend
    for (let x = cx + halfW + 1; x <= cx + halfW + 2; x++) {
      if (b.at(x, y) === 'X' && (x + y) % 5 !== 0) b.set(x, y, 'S');
    }
    for (let x = cx - halfW - 1; x >= cx - halfW - 2; x--) {
      if (b.at(x, y) === 'X' && (x * 2 + y) % 7 === 0) b.set(x, y, 'g');
    }
  }
  // vent chimneys in the wall, marked with lights so the canyon reads
  for (const [x, y] of [[8, 5], [29, 9], [9, 14], [28, 19], [18, 23], [18, 2]]) {
    if (b.at(x, y) === 'X') b.prop('floodlight', x, y);
  }
  b.prop('rail', 6, 20); b.prop('rail', 31, 12, { flip: true });
  b.prop('crate', 16, 24, { solid: true });
  b.prop('barrel', 21, 6, { solid: true });
  b.prop('buoy_red', 18, 22); b.prop('buoy_yel', 10, 17);
  b.prop('buoy_blu', 27, 12); b.prop('buoy_red', 18, 7);
  for (const [x, y] of [[18, 24], [11, 17], [26, 13], [18, 8], [18, 3]]) b.gate(x, y);
  scatterRelics(b, ['tape', 'cd', 'disk', 'floppy'], [[18, 25], [6, 18], [31, 10], [18, 2]]);
  b.spawn = openTile(b, 18, 24, (ch) => ch === 'w' || ch === 'S');
  return b.done({
    name: 'CANYON DA FOSSA', tagline: 'Um desfiladeiro em zigue-zague na parede da fossa, com fontes quentes na rocha.',
    theme: 'storm', weather: 'storm', ambient: 'storm',
  });
}

/* ---------------------------------------------------------------- VILA 2000
   The post-game town. 210x210 of roads, beach, plaza and four walk-in
   interiors (bar, hotel, lan house and lighthouse). It is deliberately not in
   MAP_ORDER: it is a sandbox, not a competitive arena. */
function village2000() {
  const w = 210, h = 210;
  const b = new Builder(w, h, 'g');
  b.border('X');

  // harbor and beach on the east edge
  b.rect(168, 58, 208, 208, 'W');
  b.rect(160, 58, 167, 208, 'S');
  b.rect(158, 58, 159, 208, 'g');

  // main roads, outer loop and sidewalks
  b.rect(8, 100, 201, 108, 'r');
  b.rect(100, 8, 108, 201, 'r');
  b.rect(28, 78, 181, 86, 'r');
  b.rect(28, 130, 181, 138, 'r');
  b.rect(54, 18, 62, 192, 'r');
  b.rect(146, 18, 154, 192, 'r');
  b.rect(8, 94, 201, 99, 'p');
  b.rect(8, 109, 201, 114, 'p');
  b.rect(94, 8, 99, 201, 'p');
  b.rect(109, 8, 114, 201, 'p');

  // central plaza + fountain
  b.rect(84, 90, 126, 124, 'p');
  b.rect(98, 96, 112, 112, 'p');
  b.rect(101, 100, 109, 108, 'W');
  b.rect(100, 99, 110, 109, 'p');
  b.rect(102, 101, 108, 107, 'W');
  b.rect(96, 94, 114, 96, 'p');
  b.rect(96, 114, 114, 116, 'p');

  // small walled building helper (south-facing two-tile doorway)
  const shell = (x0, y0, x1, y1, floor, doorX) => {
    b.rect(x0, y0, x1, y1, 'X');
    b.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, floor);
    b.set(doorX, y1, floor);
    b.set(doorX + 1, y1, floor);
    b.rect(doorX, y1 + 1, doorX + 1, y1 + 2, 'p');
    // A real frontage: tiled awning, a roof cap and a couple of street props.
    b.prop('awning', doorX + 0.5, y1 + 1, { w: 4, color: floor === 'G' ? '#b07cff' : '#ff9f6b' });
    b.prop('roof', (x0 + x1) / 2, y0, { w: x1 - x0, color: floor === 'G' ? '#4c3b70' : '#6b3f35' });
  };

  // BAR DO NALDO (wood floor, counter, jukebox)
  shell(32, 42, 58, 60, 'f', 43);
  b.rect(36, 50, 50, 51, 'X');
  b.prop('speaker', 54, 46, { solid: true, flip: true });
  for (const [x, y] of [[38, 55], [43, 56], [48, 55], [53, 56]]) b.prop('chair', x, y);
  b.prop('umbrella', 36, 46);
  b.prop('crate', 55, 56, { solid: true });

  // HOTEL 2000 (corridor + four rooms)
  shell(124, 28, 160, 58, 'f', 138);
  b.rect(125, 43, 159, 44, 'X');
  b.set(132, 43, 'f'); b.set(133, 43, 'f');
  b.set(150, 43, 'f'); b.set(151, 43, 'f');
  b.set(132, 44, 'f'); b.set(133, 44, 'f');
  b.set(150, 44, 'f'); b.set(151, 44, 'f');
  for (const x of [130, 143, 156]) {
    b.rect(x, 29, x, 42, 'X');
    b.rect(x, 45, x, 57, 'X');
  }
  for (const [x, y] of [[128, 34], [137, 34], [149, 34], [157, 34],
    [128, 51], [137, 51], [149, 51], [157, 51]]) b.prop('chair', x, y);
  b.prop('speaker', 142, 52, { solid: true });
  b.prop('shade', 127, 40); b.prop('shade', 157, 40);

  // LAN HOUSE (rows of machines, energy station)
  shell(144, 74, 170, 95, 'G', 155);
  for (let row = 0; row < 3; row++) {
    for (let col = 0; col < 4; col++) {
      const x = 148 + col * 5, y = 80 + row * 4;
      b.prop('speaker', x, y, { solid: true, flip: row % 2 === 1 });
      b.prop('chair', x, y + 2);
    }
  }
  b.prop('floodlight', 167, 78, { flip: true });

  // lighthouse: walk-in tower with a rotating beacon
  shell(157, 151, 169, 164, 't', 162);
  b.prop('ladder', 161, 155);
  b.prop('floodlight', 164, 156);
  b.prop('barrel', 166, 161, { solid: true });

  // town hall / arcade / radio station / two houses
  shell(78, 26, 96, 48, 'p', 85);
  shell(66, 56, 86, 72, 'G', 74);
  b.prop('speaker', 80, 60, { solid: true });
  b.prop('chair', 78, 66); b.prop('chair', 82, 66);
  shell(132, 146, 148, 162, 'p', 139);
  b.prop('floodlight', 136, 150);
  shell(70, 152, 82, 164, 'f', 75);
  b.prop('chair', 76, 157);
  shell(116, 148, 128, 160, 'f', 121);
  b.prop('chair', 122, 153);

  // open market, skate park and pier
  b.rect(18, 116, 50, 136, 'd');
  for (const [x, y] of [[23, 120], [30, 120], [38, 120], [45, 120],
    [25, 131], [34, 131], [44, 131]]) {
    b.prop('umbrella', x, y);
    b.prop('crate', x + 1, y + 1, { solid: true });
  }
  b.prop('barrel', 20, 133, { solid: true });
  b.prop('barrel', 48, 133, { solid: true });
  b.rect(18, 150, 54, 184, 'G');
  b.ramp(26, 158); b.ramp(34, 172, true); b.ramp(46, 160);
  b.prop('rail', 22, 168); b.prop('rail', 50, 168);
  b.prop('crate', 44, 154, { solid: true });
  b.prop('hoop', 30, 164); b.prop('hoop', 42, 176);
  b.rect(160, 140, 180, 144, 'P');
  b.rect(180, 140, 182, 144, 'P');
  b.prop('buoy_red', 177, 146); b.prop('buoy_yel', 178, 148);
  b.prop('tiki', 165, 142); b.prop('tiki', 176, 142);

  // beach furniture and palms from the shared natural art
  b.prop('hammock', 164, 84); b.prop('hammock', 165, 188);
  b.prop('tiki', 90, 92); b.prop('tiki', 120, 92);

  // street furniture, trees and lamps
  for (let x = 12; x < 202; x += 14) {
    b.prop('floodlight', x, 101, { flip: x > 105 });
    b.prop('barrel', x + 4, 112, { solid: true });
  }
  for (let y = 12; y < 202; y += 16) {
    b.prop('floodlight', 101, y, { flip: y > 105 });
  }
  const treeSpots = [];
  for (const [x, y] of [[14, 20], [24, 28], [44, 24], [88, 78], [120, 76],
    [180, 24], [190, 42], [196, 72], [188, 92], [194, 120], [184, 132],
    [12, 70], [18, 90], [14, 146], [40, 142], [60, 146], [90, 156],
    [104, 152], [130, 140], [144, 140], [118, 86], [74, 90], [86, 130],
    [122, 130], [136, 100], [166, 100], [12, 188], [90, 188], [140, 188]]) {
    if (b.at(x, y) === 'g') { b.prop('tree_palm', x, y); treeSpots.push([x, y]); }
  }
  for (const [x, y] of [[90, 100], [120, 100], [90, 112], [120, 112]]) b.prop('chair', x, y);
  b.prop('swan', 103, 103);
  b.prop('disco', 104, 106);
  // street-level texture: benches, planters, a cart and arcade cabinets
  for (const [x, y] of [[88, 106], [122, 106], [88, 116], [122, 116]]) b.prop('bench', x, y);
  for (const [x, y] of [[80, 100], [130, 100], [80, 122], [130, 122]]) b.prop('plant', x, y, { solid: true });
  b.prop('cart', 30, 124, { solid: true });
  b.prop('pallet', 160, 132, { solid: true });
  b.prop('ac', 99, 30, { solid: true }); b.prop('ac', 154, 30, { solid: true });
  b.prop('poster', 34, 43); b.prop('poster', 144, 30); b.prop('poster', 80, 57);
  b.prop('roofvent', 87, 27); b.prop('roofvent', 155, 147); b.prop('roofvent', 75, 57);
  b.prop('sign', 84, 101, { text: 'PRAÇA' }); b.prop('sign', 172, 140, { text: 'ORLA' });

  // labels and interactive spots (POIs)
  const pois = [
    { id: 'bar', kind: 'bar', x: 45, y: 52, name: 'BAR DO NALDO' },
    { id: 'hotel', kind: 'hotel', x: 140, y: 35, name: 'HOTEL 2000' },
    { id: 'lan', kind: 'lan', x: 156, y: 87, name: 'LAN HOUSE' },
    { id: 'lighthouse', kind: 'light', x: 163, y: 158, name: 'FAROL' },
    { id: 'market', kind: 'market', x: 35, y: 127, name: 'MERCADO' },
    { id: 'plaza', kind: 'plaza', x: 105, y: 110, name: 'PRAÇA DO MODEM' },
    { id: 'skate', kind: 'skate', x: 36, y: 166, name: 'SKATE PARK' },
    { id: 'pier', kind: 'pier', x: 170, y: 142, name: 'ORLA' },
    { id: 'arcade', kind: 'arcade', x: 76, y: 63, name: 'ARCADE' },
    { id: 'radio', kind: 'radio', x: 140, y: 153, name: 'RÁDIO' },
    { id: 'jobs', kind: 'jobs', x: 88, y: 43, name: 'PREFEITURA · MURAL DE TRABALHO' },
    { id: 'mural', kind: 'mural', x: 114, y: 109, name: 'MURAL DA COMUNIDADE' },
  ];
  const labels = [
    { x: 45, y: 50, text: 'BAR DO NALDO', color: '#ffd24d' },
    { x: 140, y: 32, text: 'HOTEL 2000', color: '#8fd3e8' },
    { x: 156, y: 76, text: 'LAN HOUSE', color: '#8ee58e' },
    { x: 163, y: 148, text: 'FAROL', color: '#ffe066' },
    { x: 105, y: 94, text: 'PRAÇA DO MODEM', color: '#b07cff' },
    { x: 35, y: 113, text: 'MERCADO', color: '#ff9f6b' },
    { x: 36, y: 147, text: 'SKATE PARK', color: '#8fd3e8' },
    { x: 170, y: 136, text: 'ORLA', color: '#8fd3e8' },
    { x: 76, y: 54, text: 'ARCADE', color: '#b07cff' },
    { x: 140, y: 143, text: 'RÁDIO', color: '#8ee58e' },
    { x: 88, y: 38, text: 'TRABALHO', color: '#ffe066' },
    { x: 114, y: 105, text: 'MURAL', color: '#b07cff' },
  ];
  b.spawn = { x: 105, y: 113 };
  b.done = b.done.bind(b);
  const built = b.done({
    name: 'vila2000', theme: 'town', noExpand: true, pois, labels,
    beacon: { x: 163, y: 157 }, dock: { x: 170, y: 142 },
  });
  void treeSpots;
  return built;
}

export const MAPS = {
  fy_pool_day: poolDay,
  fy_iceworld: iceWorld,
  surf_lagoon: lagoon,
  de_surf_dust: dust,
  cs_surf_assault: assault,
  pool_temple: temple,
  surf_heaven: heaven,
  surf_kelp: kelpMaze,
  surf_city: sunkenCity,
  surf_trench: trenchRun,
};

export const MAP_ORDER = Object.keys(MAPS);

const cache = new Map();

export function mapInfo(id) {
  return MAPS[id] ? { id, ...themes(MAPS[id]) } : null;
}

function themes(fn) {
  const built = fn();
  return built;
}

/* ------------------------------------------------------------ expansion
   Every arena gets a themed outer ring: the original layout is scaled up and
   its old border opened, so the map roughly triples in area without anyone
   having to redraw seven layouts by hand. */
const MAP_SCALE = 1.55;
const RING = 10;

function clampInt(v, a, b) { return v < a ? a : v > b ? b : v; }

/* Scale the authored island up, then dress the new ocean ring with outer
   islets, sandbars, extra gates and ramps. No walls: the arena stays one
   continuous ocean instead of a boxed arena. */
function expandArena(base) {
  const S = MAP_SCALE, M = RING;
  const coreW = Math.round(base.w * S), coreH = Math.round(base.h * S);
  const w = coreW + M * 2, h = coreH + M * 2;
  const b = new Builder(w, h, 'W');

  for (let y = 0; y < coreH; y++) {
    const sy = clampInt(Math.floor(y / S), 0, base.h - 1);
    for (let x = 0; x < coreW; x++) {
      const sx = clampInt(Math.floor(x / S), 0, base.w - 1);
      b.set(x + M, y + M, base.rows[sy][sx]);
    }
  }

  for (const p of base.props) {
    b.prop(p.kind, M + Math.round(p.gx * S), M + Math.round(p.gy * S),
      p.solid ? { solid: true, flip: p.flip } : { flip: p.flip });
  }

  // Scaling can round a gate onto a cliff or a prop. Keep the original spot
  // when it is open, otherwise use the nearest open tile.
  const gateTaken = new Set();
  const gateSpot = (x, y) => {
    for (let r = 0; r < Math.max(w, h); r++) {
      let best = null;
      for (let dy = -r; dy <= r; dy++) {
        for (let dx = -r; dx <= r; dx++) {
          if (Math.max(Math.abs(dx), Math.abs(dy)) !== r) continue;
          const nx = x + dx, ny = y + dy;
          if (nx < 1 || ny < 1 || nx >= w - 1 || ny >= h - 1) continue;
          if (b.at(nx, ny) === 'X') continue;
          const k = nx + ',' + ny;
          if (gateTaken.has(k)) continue;
          const d = dx * dx + dy * dy;
          if (!best || d < best.d) best = { x: nx, y: ny, d, k };
        }
      }
      if (best) { gateTaken.add(best.k); return best; }
    }
    return { x, y };
  };
  for (const g of base.gates) {
    const p = gateSpot(M + Math.round(g.x * S), M + Math.round(g.y * S));
    b.gate(p.x, p.y);
  }
  for (const r of base.relics) {
    const p = openTile(b, M + Math.round(r.x * S), M + Math.round(r.y * S),
      (ch) => ch === 'S' || ch === 'g' || ch === 'I');
    b.relic(p.x, p.y, r.id);
  }

  // four outer islets in the corners of the ocean ring
  const corners = [
    { x: M / 2, y: M / 2, seed: 31.4 },
    { x: w - M / 2, y: M / 2, seed: 32.7 },
    { x: M / 2, y: h - M / 2, seed: 33.9 },
    { x: w - M / 2, y: h - M / 2, seed: 34.6 },
  ];
  const isleTops = [];
  for (const c of corners) {
    blob(b, { cx: c.x, cy: c.y, rx: 3.6, ry: 3.4, core: 'g', beach: 'S', seed: c.seed, wob: 0.15 });
    const top = openTile(b, Math.round(c.x), Math.round(c.y), (ch) => ch === 'S' || ch === 'g');
    isleTops.push(top);
    b.prop('tree_palm', top.x, top.y);
    const rp = openTile(b, top.x + 1, top.y + 1, (ch) => ch === 'S' || ch === 'g');
    b.ramp(rp.x, rp.y, true);
  }

  // shallow sandbars stitch each islet back toward the main island
  const bar = (x0, y0, x1, y1) => {
    const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) || 1;
    for (let k = 0; k <= n; k++) {
      const x = Math.round(x0 + ((x1 - x0) * k) / n);
      const y = Math.round(y0 + ((y1 - y0) * k) / n);
      if (b.at(x, y) === 'W') b.set(x, y, 'w');
      if (b.at(x + 1, y) === 'W') b.set(x + 1, y, 'w');
    }
  };
  bar(M / 2, M / 2, M + 3, M + 3);
  bar(w - M / 2, M / 2, w - M - 3, M + 3);
  bar(M / 2, h - M / 2, M + 3, h - M - 3);
  bar(w - M / 2, h - M / 2, w - M - 3, h - M - 3);

  // extra buoys out in the ring and one relic per outer islet
  for (const [gx, gy] of [[M / 2, h / 2], [w - M / 2, h / 2],
    [w / 2, M / 2], [w / 2, h - M / 2]]) {
    const p = openTile(b, Math.round(gx), Math.round(gy),
      (ch) => ch === 'w' || ch === 'S' || ch === 'g');
    const k = p.x + ',' + p.y;
    if (!gateTaken.has(k)) { b.gate(p.x, p.y); gateTaken.add(k); }
  }
  b.relic(isleTops[0].x, isleTops[0].y, 'cd');
  b.relic(isleTops[1].x, isleTops[1].y, 'cap');
  b.relic(isleTops[2].x, isleTops[2].y, 'floppy');
  b.relic(isleTops[3].x, isleTops[3].y, 'tape');

  // spawn on the scaled south beach, never in water or inside a cliff
  const spawn = openTile(b,
    M + Math.round(base.spawn.x * S),
    M + Math.round(base.spawn.y * S),
    (ch) => ch === 'S' || ch === 'g' || ch === 'I');

  return b.done({
    ...base, w, h, rows: b.rows, props: b.props, gates: b.gates, relics: b.relics,
    spawn, dock: { x: spawn.x, y: spawn.y - 1 },
    baseSize: { w: base.w, h: base.h },
  });
}

export function getMap(id) {
  if (cache.has(id)) return cache.get(id);
  const raw = id === 'vila2000' ? village2000() : (MAPS[id] || MAPS.fy_pool_day)();
  const built = raw.noExpand ? raw : expandArena(raw);
  built.id = id;
  built.themeDef = THEMES[built.theme] || THEMES.pool;
  built.solidProps = built.props
    .filter((p) => p.solid)
    .map((p) => ({ x: p.gx, y: p.gy, r: 0.42 }));
  // movement helpers
  built.at = (x, y) => {
    const ix = Math.floor(x);
    const iy = Math.floor(y);
    if (ix < 0 || iy < 0 || ix >= built.w || iy >= built.h) return 'X';
    return built.rows[iy][ix];
  };
  built.isWall = (x, y) => built.at(x, y) === 'X';
  built.isWater = (x, y) => {
    const t = built.at(x, y);
    return t === 'W' || t === 'w';
  };
  built.isShallow = (x, y) => built.at(x, y) === 'w';
  built.isRamp = (x, y) => built.at(x, y) === 'R' || built.at(x, y) === 'M';
  built.isSolid = (x, y) => {
    if (built.isWall(x, y)) return true;
    for (const p of built.solidProps) {
      if (Math.hypot(p.x + 0.5 - x, p.y + 0.5 - y) < p.r) return true;
    }
    return false;
  };
  cache.set(id, built);
  return built;
}

export const MAP_META = {
  fy_pool_day: { label: 'ENSEADA DO CORAL', note: 'recife', stars: 1 },
  fy_iceworld: { label: 'GELEIRA DO NORTE', note: 'fiorde', stars: 2 },
  surf_lagoon: { label: 'LAGOA TURQUESA', note: 'atol', stars: 2 },
  de_surf_dust: { label: 'DUNAS DO POENTE', note: 'dunas', stars: 3 },
  cs_surf_assault: { label: 'COSTA DA TEMPESTADE', note: 'falésias', stars: 4 },
  pool_temple: { label: 'ILHA DA LUA', note: 'luar', stars: 4 },
  surf_heaven: { label: 'ARQUIPÉLAGO SECRETO', note: 'ilhas', stars: 5 },
  surf_kelp: { label: 'LABIRINTO DE KELP', note: 'labirinto', stars: 3 },
  surf_city: { label: 'CIDADE AFUNDADA', note: 'ruínas', stars: 4 },
  surf_trench: { label: 'CANYON DA FOSSA', note: 'canyon', stars: 5 },
  vila2000: { label: 'VILA 2000', note: 'vila', stars: 5 },
};
