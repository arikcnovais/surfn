/* =========================================================================
   World — the single terrain painter for the surf arenas.

   Tile painting and the shelf/wall/deco art come straight from Oceanidatic's
   world renderer. Tiles are baked into 4x4 chunk canvases with enough padding
   for the full 64x96 tile sprite, so no shelf or wall is ever clipped, and the
   whole arena is a handful of blits per frame.
   ========================================================================= */
import { isoX, isoY, VIEW } from '../engine/core.js';
import { TerrainPainter, paletteFor, kindOf } from './terrain.js';

const WATER = new Set(['W', 'w']);
const CHUNK = 4;              // tiles per side
const PADX = 104;             // chunk canvas origin (sprite reaches -104..+104)
const PADY = 24;             // sprite reaches +72..+168 from the origin
const CW = 208;               // PADX * 2
const CHH = 168;              // PADY + 6 * 12 + 72

/* How tall the reef shelf is on a seaward tile: beaches stay flat, grass and
   reefs get a shelf, stone gets the tallest stepped wall. */
function shelfDepth(kind, h) {
  if (kind === 'sand' || kind === 'wood' || kind === 'water') return 0;
  if (kind === 'stone' || kind === 'metal') return 2 + Math.floor(h * 2);
  return 1 + Math.floor(h * 1.6);
}

export class WorldRenderer {
  constructor(art) {
    this.art = art;
    this.terrain = new TerrainPainter();
    this.chunks = new Map();
    this._chunkOwner = null;
    this._coast = [];
    this._causticCv = null;
    this._causticPat = null;
  }

  isEdge(map, x, y) {
    return WATER.has(map.at(x + 1, y)) || WATER.has(map.at(x, y + 1))
      || WATER.has(map.at(x - 1, y)) || WATER.has(map.at(x, y - 1));
  }

  /** A tileable caustic net. Drawn additively over the ground so the whole
      reef sits under moving underwater light. */
  causticPattern(ctx) {
    if (!this._causticCv) {
      const cv = document.createElement('canvas');
      cv.width = 128; cv.height = 64;
      const c = cv.getContext('2d');
      c.strokeStyle = 'rgba(190,255,245,0.5)';
      c.lineWidth = 1;
      let seed = 991;
      const rnd = () => { seed = (seed * 9301 + 49297) % 233280; return seed / 233280; };
      for (let i = 0; i < 11; i++) {
        const y = rnd() * 64;
        c.beginPath();
        for (let x = 0; x <= 128; x += 8) {
          const yy = y + Math.sin(x / 18 + i) * 4 + Math.cos(x / 9 - i * 0.7) * 2;
          if (x === 0) c.moveTo(x, yy); else c.lineTo(x, yy);
        }
        c.stroke();
      }
      for (let i = 0; i < 7; i++) {
        c.globalAlpha = 0.55;
        c.beginPath();
        c.ellipse(rnd() * 128, rnd() * 64, 6 + rnd() * 9, 2, 0, 0, Math.PI * 2);
        c.stroke();
        c.globalAlpha = 1;
      }
      this._causticCv = cv;
    }
    if (!this._causticPat) this._causticPat = ctx.createPattern(this._causticCv, 'repeat');
    return this._causticPat;
  }

  /** bake one 4x4 block of Oceanidatic tiles, reused while the camera scrolls */
  groundChunk(map, themeId, cx, cy) {
    if (this._chunkOwner !== map) {
      this.chunks.clear();
      this._chunkOwner = map;
    }
    const key = `${cx},${cy}`;
    let cv = this.chunks.get(key);
    if (cv) return cv;
    cv = document.createElement('canvas');
    cv.width = CW;
    cv.height = CHH;
    const c = cv.getContext('2d');
    c.imageSmoothingEnabled = false;
    const x0 = cx * CHUNK, y0 = cy * CHUNK;
    for (let yy = 0; yy < CHUNK; yy++) {
      for (let xx = 0; xx < CHUNK; xx++) {
        const x = x0 + xx, y = y0 + yy;
        const ch = map.at(x, y);
        if (!ch || WATER.has(ch)) continue;
        const lx = PADX + (xx - yy) * 24;
        const ly = PADY + (xx + yy) * 12;
        const kind = kindOf(ch);
        const h = ((x * 73856093) ^ (y * 19349663)) & 255;
        const depth = this.isEdge(map, x, y) ? shelfDepth(kind, h / 255) : 0;
        this.terrain.drawTile(c, themeId, ch, lx, ly, x, y, depth);
      }
    }
    this.chunks.set(key, cv);
    if (this.chunks.size > 160) {
      const first = this.chunks.keys().next().value;
      this.chunks.delete(first);
    }
    return cv;
  }

  /** main terrain pass: sea surface, coast, baked ground */
  drawTerrain(ctx, map, theme, cam, t, opts = {}) {
    const vis = opts.vis || { x0: 0, x1: map.w, y0: 0, y1: map.h };
    const T = this.terrain;
    const themeId = map.theme || 'pool';
    const pal = paletteFor(themeId);
    const sxOf = (x, y) => isoX(x, y) - cam.x + VIEW.W / 2 + cam.ox;
    const syOf = (x, y) => isoY(x, y) - cam.y + VIEW.H / 2 + cam.oy;

    // open sea: one drifting caustic pattern over the backdrop
    T.drawOcean(ctx, themeId, cam, t);

    // coast first: soft shallows and a foam line that the shelves then sit on
    const coast = this._coast;
    coast.length = 0;
    ctx.save();
    ctx.lineJoin = 'round';
    ctx.lineCap = 'round';
    ctx.beginPath();
    for (let y = vis.y0; y < vis.y1; y++) {
      const row = map.rows[y];
      for (let x = vis.x0; x < vis.x1; x++) {
        const ch = row[x];
        if (WATER.has(ch) || ch === 'X') continue;
        const south = WATER.has(map.at(x, y + 1));
        const east = WATER.has(map.at(x + 1, y));
        const west = WATER.has(map.at(x - 1, y));
        const north = WATER.has(map.at(x, y - 1));
        if (!south && !east && !west && !north) continue;
        const sx = sxOf(x, y);
        const sy = syOf(x, y);
        if (sx < -60 || sx > VIEW.W + 60 || sy < -70 || sy > VIEW.H + 70) continue;
        coast.push({ sx, sy, south, east, west, north, x, y });
        if (south) { ctx.moveTo(sx - 24, sy); ctx.lineTo(sx, sy + 12); ctx.lineTo(sx + 24, sy); }
        if (east) { ctx.moveTo(sx + 24, sy); ctx.lineTo(sx, sy - 12); ctx.lineTo(sx, sy + 12); }
        if (west) { ctx.moveTo(sx - 24, sy); ctx.lineTo(sx, sy - 12); ctx.lineTo(sx, sy + 12); }
        if (north) { ctx.moveTo(sx - 24, sy); ctx.lineTo(sx, sy - 12); ctx.lineTo(sx + 24, sy); }
      }
    }
    if (coast.length) {
      ctx.strokeStyle = pal.water[4];
      ctx.globalAlpha = 0.10; ctx.lineWidth = 34; ctx.stroke();
      ctx.globalAlpha = 0.14; ctx.lineWidth = 18; ctx.stroke();
      ctx.globalAlpha = 0.18; ctx.lineWidth = 8; ctx.stroke();
    }
    ctx.restore();

    // ground: a blit per baked chunk instead of a blit per tile
    const cx0 = Math.floor(vis.x0 / CHUNK);
    const cx1 = Math.ceil(vis.x1 / CHUNK);
    const cy0 = Math.floor(vis.y0 / CHUNK);
    const cy1 = Math.ceil(vis.y1 / CHUNK);
    for (let cy = cy0; cy <= cy1; cy++) {
      for (let cx = cx0; cx <= cx1; cx++) {
        const ox = sxOf(cx * CHUNK, cy * CHUNK) - PADX;
        const oy = syOf(cx * CHUNK, cy * CHUNK) - PADY;
        if (ox > VIEW.W + 40 || oy > VIEW.H + 40 || ox < -240 || oy < -200) continue;
        const cv = this.groundChunk(map, themeId, cx, cy);
        ctx.drawImage(cv, Math.round(ox), Math.round(oy));
      }
    }

    // Oceanidatic's water edge: little foam ticks lapping at the shore
    if (coast.length) {
      ctx.save();
      ctx.fillStyle = pal.foam;
      for (const c of coast) {
        const a = t * 1.6 + c.x * 0.9 + c.y * 0.7;
        ctx.globalAlpha = 0.26 + Math.sin(a) * 0.1;
        if (c.south) ctx.fillRect(Math.round(c.sx - 12 + (Math.sin(a) + 1) * 9), Math.round(c.sy + 3), 3, 1);
        if (c.east) ctx.fillRect(Math.round(c.sx + 12 + (Math.sin(a) + 1) * 5), Math.round(c.sy + (Math.sin(a * 0.7) + 1) * 4), 2, 1);
        if (c.west) ctx.fillRect(Math.round(c.sx - 16 - (Math.sin(a) + 1) * 5), Math.round(c.sy + (Math.sin(a * 0.8) + 1) * 4), 2, 1);
        if (c.north) ctx.fillRect(Math.round(c.sx + 4 + (Math.sin(a) + 1) * 8), Math.round(c.sy - 13), 2, 1);
      }
      ctx.globalAlpha = 1;
      ctx.restore();
    }

    // Underwater light net: caustics crawl over reef, sand and water alike.
    // This is the cheapest, strongest read that the camera is below the
    // surface, so it goes on after the ground and before props/riders.
    const pat = this.causticPattern(ctx);
    if (pat) {
      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      ctx.globalAlpha = 0.055;
      ctx.translate(-((t * 6 + cam.x * 0.18) % 128), -((t * 3 + cam.y * 0.18) % 64));
      ctx.fillStyle = pat;
      ctx.fillRect(0, 0, VIEW.W + 128, VIEW.H + 128);
      ctx.restore();
    }

    // A few reef vents breathe bubbles up from the drop-off; this is the one
    // bit of reef life that has to move, so it is drawn live, not baked.
    if (coast.length) {
      ctx.save();
      ctx.fillStyle = pal.foam;
      for (let i = 0; i < coast.length; i++) {
        if ((i * 7919) % 13 !== 0) continue;
        const c = coast[i];
        for (let k = 0; k < 3; k++) {
          const life = (t * 0.34 + k * 0.34 + i * 0.19) % 1;
          const bx = Math.round(c.sx + Math.sin((life * 6 + k) * 1.9) * 4);
          const by = Math.round(c.sy + 9 - life * 44);
          ctx.globalAlpha = 0.42 * (1 - life) + 0.10;
          ctx.fillRect(bx, by, 1, 1);
          if (life > 0.3) ctx.fillRect(bx + 1, by + 1, 1, 1);
        }
      }
      ctx.globalAlpha = 1;
      ctx.restore();
    }
  }

  /** low offshore boulders for 'X' tiles */
  drawCliff(ctx, theme, sx, sy, x, y, map) {
    const themeId = map && map.theme ? map.theme : 'pool';
    this.terrain.drawRock(ctx, themeId, sx, sy);
  }

  /** wooden / metal kicker, painted here so map tiles have one home */
  drawRamp(ctx, theme, sx, sy, metal = false, flip = false) {
    this.art.drawSurf(ctx, metal ? 'ramp_metal' : theme.ramp, sx, sy + 8,
      { anchor: 'bottom', scale: 0.92, flip });
  }
}
