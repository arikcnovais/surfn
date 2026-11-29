/* =========================================================================
   SURFN 2000 dynamic lighting, adapted from Journey to the Skies: a half-res darkness map with soft holes
   cut out of it for lamps, fires, windows, potions and the player. Also draws
   the warm additive bloom of those lights on top of the scene.
   ========================================================================= */
import { VIEW, clamp } from './core.js';

export class Lighting {
  constructor() {
    this.cw = 320;
    this.ch = 180;
    this.canvas = document.createElement('canvas');
    this.canvas.width = this.cw;
    this.canvas.height = this.ch;
    this.ctx = this.canvas.getContext('2d');
    this.enabled = true;
    this.quality = 'full';       // full | soft | off
    this.t = 0;
    this.sources = [];
  }

  /** darkness 0..0.75, sources [{x,y,r,a,color}] in 640x360 screen space */
  draw(ctx, darkness, sources) {
    this.t += 0.016;
    if (!this.enabled || this.quality === 'off' || darkness <= 0.012) return;
    const c = this.ctx;
    c.setTransform(1, 0, 0, 1, 0, 0);
    c.globalCompositeOperation = 'source-over';
    c.clearRect(0, 0, this.cw, this.ch);
    // a cold blue-black night, colder at the top of the frame
    const g = c.createLinearGradient(0, 0, 0, this.ch);
    g.addColorStop(0, `rgba(6,10,28,${clamp(darkness + 0.08, 0, 0.86)})`);
    g.addColorStop(1, `rgba(11,16,38,${clamp(darkness - 0.04, 0, 0.86)})`);
    c.fillStyle = g;
    c.fillRect(0, 0, this.cw, this.ch);

    const scale = this.cw / VIEW.W;
    c.globalCompositeOperation = 'destination-out';
    for (const s of sources) {
      const x = s.x * scale;
      const y = s.y * scale;
      const r = Math.max(2, s.r * scale);
      if (x < -r || x > this.cw + r || y < -r || y > this.ch + r) continue;
      const flicker = s.flicker ? 0.9 + Math.sin(this.t * 9 + s.seed) * 0.1 : 1;
      const grad = c.createRadialGradient(x, y, r * 0.06, x, y, r * flicker);
      grad.addColorStop(0, `rgba(0,0,0,${clamp(s.a, 0, 1)})`);
      grad.addColorStop(0.52, `rgba(0,0,0,${clamp(s.a * 0.62, 0, 1)})`);
      grad.addColorStop(1, 'rgba(0,0,0,0)');
      c.fillStyle = grad;
      c.beginPath();
      c.arc(x, y, r * flicker, 0, Math.PI * 2);
      c.fill();
    }

    ctx.save();
    ctx.imageSmoothingEnabled = true;
    ctx.drawImage(this.canvas, 0, 0, VIEW.W, VIEW.H);
    ctx.restore();

    // coloured bloom on the scene itself
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    for (const s of sources) {
      if (!s.color) continue;
      const r = s.r * 0.75;
      if (s.x < -r || s.x > VIEW.W + r || s.y < -r || s.y > VIEW.H + r) continue;
      const flicker = s.flicker ? 0.9 + Math.sin(this.t * 8 + s.seed) * 0.1 : 1;
      const grad = ctx.createRadialGradient(s.x, s.y, 0, s.x, s.y, r * flicker);
      grad.addColorStop(0, s.color.replace('ALPHA', String(0.16 * flicker)));
      grad.addColorStop(1, s.color.replace('ALPHA', '0'));
      ctx.fillStyle = grad;
      ctx.beginPath();
      ctx.arc(s.x, s.y, r * flicker, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.restore();
  }
}
