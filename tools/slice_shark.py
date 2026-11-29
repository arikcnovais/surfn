#!/usr/bin/env python3
"""Slice the Shark Protagonist v4 sheet into the game's surfing atlas.

The sheet is a 3x3 grid of left-facing poses with the bottom-middle slot empty,
so v4 ships eight poses: no back view and no right view, because the character
is drawn in profile. The game therefore treats it as:

    one facing (left) + a horizontal flip for right,
    five pose sets (cruise/carve/boost/air/wipe) picked by what the board is
    doing, not by a compass direction.

Each pose is isolated as one alpha island, anchored on the torso centre and the
board's waterline, then repacked into identical cells so a pose change never
shifts or clips the rider.

Layers are baked as colourways over the base atlas:

    coats   real sharks, not neon dyes: the grey skin keeps its painted
            shading (dark back, pale belly) while hue/sat are replaced
    hair    transparent overlay, one per hair colour
    shirt   the v4 orange tee is remapped, so any shirt colour can be worn
    pants   the denim shorts are remapped the same way
    board   deck themes (lava, nature)

Every overlay is transparent outside its own layer, so combinations cost one
sheet each instead of a baked sheet per outfit.

Outputs
    assets/shark_atlas.png       8 uniform frames
    assets/shark.json            rects, anchors, pose sets, portrait crop
    assets/shark_<coat>.png      real-shark colourways
    assets/shark_hair_<h>.png    hair-only overlays
    assets/shark_shirt_<s>.png   shirt-only overlays
    assets/shark_pants_<p>.png   shorts-only overlays
    assets/shark_board_<b>.png   deck-only overlays
    /tmp/shark_check.png         calibration sheet (anchors + ids)

Run:  python3 tools/slice_shark.py
"""
import colorsys
import json
import math
import os
import statistics
from collections import deque

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'spritesheets', 'shark protagonist v4 spritesheet.png')
OUT = os.path.join(ROOT, 'assets')

COLS, ROWS = 3, 3
ALPHA_MIN = 24
PAD = 8
SCALE = 0.68         # baked a little under the sheet's own res; the game
                     # draws these at ~104px tall, so this is a crisp balance
                     # between detail and file size
PORTRAIT_HEAD = 0.52  # share of the character's height that belongs to the head

# Real shark colours: (key, skin hue, skin saturation, belly/light multiplier)
COATS = [
    ('branco', 0.58, 0.09, 1.00),   # great white: cool grey back, white belly
    ('tigre', 0.09, 0.26, 0.98),    # tiger shark: warm brown-grey
    ('azul', 0.60, 0.46, 0.86),     # blue shark: deep indigo
    ('martelo', 0.11, 0.14, 0.94),  # hammerhead: grey-tan
    ('limao', 0.14, 0.40, 0.99),    # lemon shark: yellow-olive
    ('lixa', 0.07, 0.36, 0.96),     # nurse shark: sandy brown
    ('baleia', 0.56, 0.24, 0.72),   # whale shark: dark blue-grey
    ('salmao', 0.97, 0.26, 0.97),   # salmon shark: pink-grey
    ('ponta', 0.55, 0.08, 1.18),    # oceanic whitetip: pale silver
]

# Hair: (key, hue, saturation, lightness multiplier). 'verde' is the artwork.
HAIRS = [
    ('verde', None, None, None),
    ('azul', 0.58, 0.62, 1.00),
    ('ciano', 0.50, 0.68, 1.08),
    ('turquesa', 0.44, 0.58, 0.98),
    ('violeta', 0.78, 0.50, 0.98),
    ('magenta', 0.88, 0.62, 1.02),
    ('rosa', 0.92, 0.55, 1.06),
    ('ruivo', 0.03, 0.70, 0.96),
    ('loiro', 0.11, 0.62, 1.30),
    ('castanho', 0.07, 0.48, 0.62),
    ('lima', 0.20, 0.75, 1.06),
    ('prata', 0.58, 0.05, 1.55),
    ('branco', 0.58, 0.04, 1.72),
    ('preto', 0.60, 0.10, 0.34),
]

# Shirts: (key, hue, saturation, lightness multiplier). 'laranja' is the art.
SHIRTS = [
    ('laranja', None, None, None),
    ('azul', 0.58, 0.52, 0.92),
    ('verde', 0.34, 0.50, 0.98),
    ('amarelo', 0.13, 0.72, 1.10),
    ('rosa', 0.92, 0.58, 1.04),
    ('roxo', 0.75, 0.48, 0.90),
    ('preto', 0.60, 0.10, 0.38),
    ('branco', 0.56, 0.05, 1.45),
]

# Shorts: (key, hue, saturation, lightness multiplier). 'jeans' is the art.
PANTS = [
    ('jeans', None, None, None),
    ('preto', 0.62, 0.08, 0.40),
    ('branco', 0.58, 0.05, 1.42),
    ('vermelho', 0.99, 0.62, 0.94),
    ('verde', 0.33, 0.48, 0.92),
    ('roxo', 0.76, 0.46, 0.90),
    ('amarelo', 0.13, 0.62, 1.10),
    ('rosa', 0.92, 0.50, 1.06),
]

# Surfboard decks: the painted board keeps its shape and shading, but its blue
# skin is remapped through a theme so a board can read as cooled lava or as
# living greenery. 'onda' is the artwork itself and needs no overlay.
BOARDS = [
    ('onda', None),
    ('lava', ['#1a0b08', '#43130b', '#8f2a0d', '#e05a12', '#ffb347', '#fff0b8']),
    ('natureza', ['#0d1f10', '#1f4420', '#3f7a2c', '#7cae3f', '#c2e678', '#f4ffd6']),
    ('agua', ['#04182c', '#0a3d5c', '#127a9c', '#2fc2c0', '#a8f7ee', '#ffffff']),
    ('areia', ['#3a2a18', '#6b4a28', '#a87a42', '#d8b06a', '#f4dfa8', '#fff8e0']),
    ('ouro', ['#2a1a06', '#6b4a10', '#b8862a', '#e8c24a', '#ffe89a', '#fffbe6']),
    ('neon', ['#160a26', '#3a1060', '#7a2aa8', '#c04ae8', '#ff7ae0', '#ffe0fa']),
    ('gelo', ['#0c2a3a', '#1d5a74', '#4a9cb8', '#9fe0ee', '#e0fbff', '#ffffff']),
]

# v4 pose roles, by the order the slicer numbers the poses (0..7).
ANIMS = {
    'cruise': [3, 3, 2, 3],
    'carve': [4, 0, 5, 0],
    'boost': [2, 1, 2, 4],
    'air': [1, 1, 0, 1],
    'wipe': [6, 6, 6, 6],
}
PORTRAIT_POSE = 3   # upright cruise pose: head and shoulders face the camera


def load_pixels(im):
    return im.load()


def components(px, w, h, min_size=10):
    """8-connected opaque islands with pixel list, area and bbox."""
    mask = bytearray(w * h)
    for y in range(h):
        for x in range(w):
            if px[x, y][3] > ALPHA_MIN:
                mask[y * w + x] = 1
    seen = bytearray(w * h)
    out = []
    for start in range(w * h):
        if not mask[start] or seen[start]:
            continue
        seen[start] = 1
        q = deque([start])
        pts = []
        x0 = x1 = start % w
        y0 = y1 = start // w
        while q:
            i = q.popleft()
            x, y = i % w, i // w
            pts.append((x, y))
            x0 = min(x0, x); x1 = max(x1, x)
            y0 = min(y0, y); y1 = max(y1, y)
            for dy in (-1, 0, 1):
                yy = y + dy
                if yy < 0 or yy >= h:
                    continue
                for dx in (-1, 0, 1):
                    xx = x + dx
                    if xx < 0 or xx >= w:
                        continue
                    j = yy * w + xx
                    if mask[j] and not seen[j]:
                        seen[j] = 1
                        q.append(j)
        if len(pts) >= min_size:
            out.append({'pts': pts, 'n': len(pts), 'bbox': (x0, y0, x1 + 1, y1 + 1)})
    return out


def is_water(r, g, b):
    """Board, denim and spray are the blue family; skin, shirt and hair not."""
    hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    return 0.45 < hh < 0.64 and ss > 0.15 and ll < 0.97


def pose_anchor(px, pose):
    """(torso centre x, board waterline y) in sheet pixels."""
    x0, y0, x1, y1 = pose['bbox']
    body = [(x, y) for (x, y) in pose['pts'] if not is_water(*px[x, y][:3])]
    if not body:
        body = pose['pts']
    by0 = min(y for (_, y) in body)
    by1 = max(y for (_, y) in body)
    band = by0 + (by1 - by0) * 0.60          # head + torso, not the swaying tail
    xs = [x for (x, y) in body if y <= band]
    ax = statistics.median(xs) if len(xs) > 40 else (x0 + x1) / 2
    ay = max(y for (_, y) in pose['pts']) + 1
    return ax, ay


def head_box(px, pose, ax):
    """Head-and-shoulders crop around the torso anchor, used by portraits."""
    x0, y0, x1, y1 = pose['bbox']
    body = [(x, y) for (x, y) in pose['pts'] if not is_water(*px[x, y][:3])]
    if not body:
        body = pose['pts']
    by0 = min(y for (_, y) in body)
    by1 = max(y for (_, y) in body)
    cut = by0 + (by1 - by0) * PORTRAIT_HEAD
    # square crop centred on the torso, so a portrait shows head and shoulders
    # instead of a letterbox strip of both outstretched arms. Square also means
    # the round avatar box never has to crop the chin or the collar away.
    hh = cut - by0
    hx0 = ax - hh * 0.5
    hx1 = ax + hh * 0.5
    return hx0, by0, hx1, int(cut)


# ----------------------------------------------------------------- masks
def mask_from_predicate(im, predicate, close=0, open_=0):
    """Binary mask of the pixels a predicate accepts, optionally closed/opened."""
    w, h = im.size
    px = im.load()
    mask = Image.new('L', im.size, 0)
    mp = mask.load()
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a > 8 and predicate(r, g, b):
                mp[x, y] = a
    if close:
        mask = mask.filter(ImageFilter.MaxFilter(close)).filter(ImageFilter.MinFilter(close - 2))
    if open_:
        mask = mask.filter(ImageFilter.MinFilter(open_)).filter(ImageFilter.MaxFilter(open_))
    return mask


def water_mask(im):
    """Largest connected blue island in a cell: the deck, not the spray."""
    src = im.load()
    probe = Image.new('RGBA', im.size, (0, 0, 0, 0))
    pp = probe.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, g, b, a = src[x, y]
            if a <= 8:
                continue
            hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            if is_water(r, g, b) and ll < 0.90:
                pp[x, y] = (255, 255, 255, 255)
    comps = components(probe.load(), im.size[0], im.size[1], min_size=300)
    if not comps:
        return None
    big = max(comps, key=lambda c: c['n'])
    mask = Image.new('L', im.size, 0)
    mp = mask.load()
    for (x, y) in big['pts']:
        mp[x, y] = src[x, y][3]
    top = min(y for (_, y) in big['pts'])
    return mask, top


def hair_predicate(r, g, b):
    hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    return 0.17 < hh < 0.47 and ss > 0.20 and ll > 0.05


def shirt_predicate(r, g, b):
    """The orange tee, flowers included: warm hue with real saturation."""
    hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    return 0.005 < hh < 0.145 and ss > 0.32 and 0.16 < ll < 0.86


def pants_predicate(r, g, b):
    hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    # denim sits mid-tone and fairly saturated; the sprayed-on wash is lighter
    # and less saturated, so the window reaches up to the pale highlights but
    # stops before the near-white torn hem
    return 0.45 < hh < 0.66 and ss >= 0.26 and 0.10 < ll < 0.95


def keep_big(mask, min_size=120):
    """Drop stray specks: a garment mask should not pick up spray droplets."""
    probe = Image.new('RGBA', mask.size, (0, 0, 0, 0))
    pp = probe.load()
    mp = mask.load()
    for y in range(mask.size[1]):
        for x in range(mask.size[0]):
            if mp[x, y] > 8:
                pp[x, y] = (255, 255, 255, mp[x, y])
    comps = components(probe.load(), mask.size[0], mask.size[1], min_size=min_size)
    out = Image.new('L', mask.size, 0)
    op = out.load()
    for c in comps:
        for (x, y) in c['pts']:
            op[x, y] = mp[x, y]
    return out


def keep_garment(mask, share=0.02, min_n=200):
    """Drop everything that is not part of the garment itself.

    The orange tee's hue also catches the shark's amber iris and a few specks
    on the cheek, so the shirt mask is filtered down to its real connected
    parts: the eye stays the colour it was drawn in every shirt variant."""
    probe = Image.new('RGBA', mask.size, (0, 0, 0, 0))
    pp = probe.load()
    mp = mask.load()
    for y in range(mask.size[1]):
        for x in range(mask.size[0]):
            if mp[x, y] > 8:
                pp[x, y] = (255, 255, 255, mp[x, y])
    comps = components(probe.load(), mask.size[0], mask.size[1], min_size=min_n)
    if not comps:
        return mask
    biggest = max(c['n'] for c in comps)
    floor = max(min_n, int(biggest * share))
    out = Image.new('L', mask.size, 0)
    op = out.load()
    for c in comps:
        if c['n'] < floor:
            continue
        for (x, y) in c['pts']:
            op[x, y] = mp[x, y]
    return out



def garment_from_shirt(denim, shirt):
    """Denim island that hangs off the shirt hem, never the surfboard.

    The shorts and the deck are the same blue and in some poses they touch,
    so a plain flood from the waist runs down onto the board. Erode the denim
    by a pixel first: that snaps the thin bridge between garment and deck,
    the flood then only fills the shorts, and a matching dilation restores
    the shorts' own edges (clipped back to real denim pixels).
    """
    w, h = denim.size
    sm = shirt.load()
    er = denim.filter(ImageFilter.MinFilter(3))
    ep = er.load()
    seen = bytearray(w * h)
    q = deque()
    for y in range(h):
        for x in range(w):
            if ep[x, y] <= 8:
                continue
            near = False
            for dy in range(-4, 5):
                yy = y + dy
                if yy < 0 or yy >= h:
                    continue
                for dx in range(-4, 5):
                    xx = x + dx
                    if xx < 0 or xx >= w:
                        continue
                    if sm[xx, yy] > 8:
                        near = True
                        break
                if near:
                    break
            if near:
                seen[y * w + x] = 1
                q.append((x, y))
    while q:
        x, y = q.popleft()
        for dy in (-1, 0, 1):
            yy = y + dy
            if yy < 0 or yy >= h:
                continue
            for dx in (-1, 0, 1):
                xx = x + dx
                if xx < 0 or xx >= w:
                    continue
                j = yy * w + xx
                if not seen[j] and ep[xx, yy] > 8:
                    seen[j] = 1
                    q.append((xx, yy))
    grown = Image.new('L', denim.size, 0)
    gp = grown.load()
    dp = denim.load()
    for y in range(h):
        for x in range(w):
            if not seen[y * w + x]:
                continue
            for dy in (-1, 0, 1):
                yy = y + dy
                if yy < 0 or yy >= h:
                    continue
                for dx in (-1, 0, 1):
                    xx = x + dx
                    if xx < 0 or xx >= w:
                        continue
                    if dp[xx, yy] > 8:
                        gp[xx, yy] = dp[xx, yy]
    return grown


def layer_masks(cell):
    """Shirt, shorts and hair masks for one pose cell."""
    board = water_mask(cell)
    board_mask, board_top = (board if board else (None, 10 ** 9))
    bm = board_mask.load() if board_mask else None

    shirt = mask_from_predicate(cell, shirt_predicate, close=7, open_=3)
    shirt = keep_garment(shirt)

    def pants_ok(r, g, b):
        return pants_predicate(r, g, b)

    # Shorts share the deck's denim blue and even touch it in some poses, so
    # neither a colour test nor a cut at the board's top edge works: the old
    # cut erased half the shorts and the colour test painted the board. Grow
    # the shorts out of the shirt hem instead. The fill can only travel
    # through denim, and the board is separated from the waist by the shark's
    # body and its outline, so the deck never gets painted.
    # no closing here: it would fatten the one-pixel bridge to the deck
    denim = mask_from_predicate(cell, pants_ok)
    # seed from the un-dilated shirt: the closed mask reaches across the
    # outlines and would seed the deck wherever the board passes the waist
    shirt_seed = mask_from_predicate(cell, shirt_predicate)
    pants = garment_from_shirt(denim, shirt_seed)
    pants = keep_big(pants)

    hair = mask_from_predicate(cell, hair_predicate, close=3)
    return shirt, pants, hair


# ----------------------------------------------------------------- painting
def paint_overlay(im, mask, hue, sat, light_mul):
    """Transparent sheet with one layer recoloured, keeping its shading."""
    src = im.load()
    mp = mask.load()
    w, h = im.size
    out = Image.new('RGBA', im.size, (0, 0, 0, 0))
    op = out.load()
    for y in range(h):
        for x in range(w):
            a = mp[x, y]
            if a <= 8:
                continue
            r, g, b, oa = src[x, y]
            _hh, ll, _ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            nl = min(0.97, ll * light_mul)
            nr, ng, nb = colorsys.hls_to_rgb(hue, nl, sat)
            op[x, y] = (int(nr * 255), int(ng * 255), int(nb * 255), min(a, oa + 40))
    return out


def ramp(stops, value):
    """Sample a colour ramp (list of #rrggbb) at 0..1."""
    cols = [tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) for s in stops]
    v = max(0.0, min(1.0, value)) * (len(cols) - 1)
    i = min(len(cols) - 2, int(v))
    f = v - i
    a, b = cols[i], cols[i + 1]
    return tuple(int(a[k] + (b[k] - a[k]) * f) for k in range(3))


def paint_board(cell, mask, key, stops):
    src = cell.load()
    mp = mask.load()
    w, h = cell.size
    out = Image.new('RGBA', cell.size, (0, 0, 0, 0))
    op = out.load()
    for y in range(h):
        for x in range(w):
            a = mp[x, y]
            if a <= 8:
                continue
            r, g, b, oa = src[x, y]
            _hh, ll, _ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            lv = ll
            if key == 'lava':
                n = math.sin(x * 0.55 + y * 0.31) + math.sin(x * 0.13 - y * 0.71)
                if n > 1.25:
                    lv *= 0.42
                elif n < -1.35:
                    lv = min(1.0, lv * 1.28 + 0.06)
                lv = min(1.0, lv ** 0.86)
            elif key == 'natureza':
                n = math.sin(x * 0.41 + y * 0.19) + math.cos(x * 0.11 - y * 0.37)
                if n > 1.28:
                    lv *= 0.62
                if (x * 7 + y * 13) % 89 < 9:
                    lv = min(1.0, lv * 1.18 + 0.03)
                lv = min(1.0, lv ** 1.04)
            nr, ng, nb = ramp(stops, lv)
            op[x, y] = (nr, ng, nb, oa)
    return out


def tint_coat(im, hue, sat, light_mul):
    """Recolour the grey shark skin, keep the painted shading and the clothes."""
    out = im.copy()
    op = out.load()
    for y in range(out.size[1]):
        for x in range(out.size[0]):
            r, g, b, a = op[x, y]
            if a == 0:
                continue
            hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            if ss > 0.18 or ll <= 0.20 or ll >= 0.88:
                continue
            if is_water(r, g, b):
                continue
            if 0.17 < hh < 0.47 and ss > 0.18:
                continue
            nl = min(0.97, ll * light_mul)
            nr, ng, nb = colorsys.hls_to_rgb(hue, nl, sat)
            op[x, y] = (int(nr * 255), int(ng * 255), int(nb * 255), a)
    return out


def build():
    sheet = Image.open(SRC).convert('RGBA')
    px = load_pixels(sheet)
    comps = [c for c in components(px, *sheet.size) if c['n'] > 4000]
    if not (COLS * ROWS - 1 <= len(comps) <= COLS * ROWS):
        raise SystemExit(f'expected up to {COLS * ROWS} poses, found {len(comps)}')

    frames = []
    for comp in comps:
        x0, y0, x1, y1 = comp['bbox']
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        col = min(COLS - 1, int(cx / (sheet.width / COLS)))
        row = min(ROWS - 1, int(cy / (sheet.height / ROWS)))
        ax, ay = pose_anchor(px, comp)
        hb = head_box(px, comp, ax)
        frames.append({'slot': (row, col), 'comp': comp, 'ax': ax, 'ay': ay, 'head': hb})
    frames.sort(key=lambda f: (f['slot'][0], f['slot'][1]))
    # v4 leaves the bottom-middle slot empty; number the poses without a hole
    for i, f in enumerate(frames):
        f['id'] = i

    left = max(f['ax'] - f['comp']['bbox'][0] for f in frames)
    right = max(f['comp']['bbox'][2] - f['ax'] for f in frames)
    top = max(f['ay'] - f['comp']['bbox'][1] for f in frames)
    bottom = max(f['comp']['bbox'][3] - f['ay'] for f in frames)
    cw = int(round((left + right) * SCALE)) + PAD * 2
    ch = int(round((top + bottom) * SCALE)) + PAD * 2
    ax_px = int(round(left * SCALE)) + PAD
    ay_px = int(round(top * SCALE)) + PAD

    atlas = Image.new('RGBA', (cw * COLS, ch * ROWS), (0, 0, 0, 0))
    out_frames = []
    portraits = []
    for f in frames:
        r, c = f['slot']
        bx0, by0, bx1, by1 = f['comp']['bbox']
        local = sheet.crop((bx0, by0, bx1, by1))
        # this pose only: a pose's spray droplets are its own, not a neighbour's
        mask = Image.new('L', local.size, 0)
        mp = mask.load()
        for (x, y) in f['comp']['pts']:
            mp[x - bx0, y - by0] = 255
        local.putalpha(Image.composite(local.getchannel('A'),
                                       Image.new('L', local.size, 0), mask))
        if SCALE != 1:
            local = local.resize((max(1, round(local.width * SCALE)),
                                  max(1, round(local.height * SCALE))), Image.LANCZOS)
        dx = c * cw + ax_px - int(round((f['ax'] - bx0) * SCALE))
        dy = r * ch + ay_px - int(round((f['ay'] - by0) * SCALE))
        atlas.alpha_composite(local, (dx, dy))
        out_frames.append({
            'x': c * cw, 'y': r * ch, 'w': cw, 'h': ch, 'ax': ax_px, 'ay': ay_px,
        })
        hx0, hy0, hx1, hy1 = f['head']
        px0 = dx - c * cw + int(round((hx0 - bx0) * SCALE))
        py0 = dy - r * ch + int(round((hy0 - by0) * SCALE))
        pw = int(round((hx1 - hx0) * SCALE))
        ph = int(round((hy1 - hy0) * SCALE))
        # clamp the crop to the cell so a portrait never samples the neighbour
        px0 = max(0, min(cw - 1, px0))
        py0 = max(0, min(ch - 1, py0))
        pw = max(8, min(cw - px0, pw))
        ph = max(8, min(ch - py0, ph))
        portraits.append({
            'frame': f['id'], 'x': px0, 'y': py0, 'w': pw, 'h': ph,
        })

    atlas.save(os.path.join(OUT, 'shark_atlas.png'))
    print('atlas', atlas.size, 'cell', cw, ch, 'anchor', ax_px, ay_px)

    data = {
        'image': 'shark_atlas.png',
        'cellW': cw, 'cellH': ch,
        'frames': out_frames,
        # The sheet is drawn facing left; the game flips it for right. Poses are
        # grouped by what the board is doing, never by compass direction.
        'facing': 'left',
        'drawScale': round(0.34 * 307 / ch, 4),
        'anims': {key: ids for key, ids in ANIMS.items() if all(i < len(out_frames) for i in ids)},
        'portrait': portraits[PORTRAIT_POSE],
        'skins': {key: f'shark_{key}.png' for (key, *_r) in COATS},
        # the painted art is the default in every layer, so it needs no overlay
        'hairs': {key: f'shark_hair_{key}.png' for (key, *_r) in HAIRS[1:]},
        'shirts': {key: f'shark_shirt_{key}.png' for (key, *_r) in SHIRTS[1:]},
        'pants': {key: f'shark_pants_{key}.png' for (key, *_r) in PANTS[1:]},
        'boards': {key: f'shark_board_{key}.png' for (key, stops) in BOARDS if stops},
    }
    with open(os.path.join(OUT, 'shark.json'), 'w', encoding='utf-8') as fh:
        json.dump(data, fh, indent=1)

    for key, hue, sat, lmul in COATS:
        tint_coat(atlas, hue, sat, lmul).save(os.path.join(OUT, f'shark_{key}.png'))
        print(f'shark_{key}.png {os.path.getsize(os.path.join(OUT, f"shark_{key}.png")) // 1024} KB')

    # Per-layer masks are computed per cell, so a layer never leaks into the
    # next pose. They are reused for every colour of that layer.
    cell_masks = {}
    for r in range(ROWS):
        for c in range(COLS):
            box = (c * cw, r * ch, c * cw + cw, r * ch + ch)
            cell = atlas.crop(box)
            if cell.getbbox() is None:
                continue
            shirt, pants, hair = layer_masks(cell)
            board = water_mask(cell)
            cell_masks[(r, c)] = (box, shirt, pants, hair, board)

    # union the masks back into atlas-space sheets
    def mask_sheet(index):
        mask = Image.new('L', atlas.size, 0)
        for (box, *rest) in cell_masks.values():
            m = rest[index]
            if m is None:
                continue
            mask.paste(m, box[:2])
        return mask

    shirt_sheet = mask_sheet(0)
    pants_sheet = mask_sheet(1)
    hair_sheet = mask_sheet(2)

    def save_mask_layers(kind, entries, mask):
        for key, hue, sat, lmul in entries:
            if hue is None:
                continue
            out_im = paint_overlay(atlas, mask, hue, sat, lmul)
            out_im.save(os.path.join(OUT, f'shark_{kind}_{key}.png'))
            print(f'shark_{kind}_{key}.png {os.path.getsize(os.path.join(OUT, f"shark_{kind}_{key}.png")) // 1024} KB')

    save_mask_layers('hair', HAIRS[1:], hair_sheet)
    save_mask_layers('shirt', SHIRTS[1:], shirt_sheet)
    save_mask_layers('pants', PANTS[1:], pants_sheet)

    for key, stops in BOARDS:
        if not stops:
            continue
        out_im = Image.new('RGBA', atlas.size, (0, 0, 0, 0))
        for (box, _shirt, pants, _hair, board) in cell_masks.values():
            if not board:
                continue
            bmask, _top = board
            # the deck's blue mask also catches the shorts that touch it in
            # some poses; knock the garment out so a lava deck stays lava
            clean = bmask.copy()
            cp = clean.load()
            pm = pants.load()
            for yy in range(clean.size[1]):
                for xx in range(clean.size[0]):
                    if pm[xx, yy] > 8:
                        cp[xx, yy] = 0
            out_im.alpha_composite(paint_board(atlas.crop(box), clean, key, stops), box[:2])
        out_im.save(os.path.join(OUT, f'shark_board_{key}.png'))
        print(f'shark_board_{key}.png {os.path.getsize(os.path.join(OUT, f"shark_board_{key}.png")) // 1024} KB')

    # ---------------------------------------------------------- calibration
    check = Image.new('RGBA', atlas.size, (22, 34, 54, 255))
    check.alpha_composite(atlas)
    d = ImageDraw.Draw(check)
    for i, fr in enumerate(out_frames):
        ax, ay = fr['x'] + fr['ax'], fr['y'] + fr['ay']
        d.line([(ax - 6, ay), (ax + 6, ay)], fill=(255, 70, 70, 255))
        d.line([(ax, ay - 6), (ax, ay + 6)], fill=(255, 70, 70, 255))
        d.text((fr['x'] + 4, fr['y'] + 3), str(i), fill=(240, 246, 255, 255))
    p = data['portrait']
    fr = out_frames[p['frame']]
    d.rectangle((p['x'] + fr['x'], p['y'] + fr['y'],
                 p['x'] + p['w'] + fr['x'], p['y'] + p['h'] + fr['y']),
                outline=(255, 210, 100, 255))
    check.save('/tmp/shark_check.png')

    # contact sheet: every layer combination on one pose, for eyeballing masks
    preview = Image.new('RGBA', (cw * 2 * 4, ch * 2 * 3), (22, 34, 54, 255))
    base = Image.open(os.path.join(OUT, 'shark_branco.png')).convert('RGBA')
    variants = [('base', None, None, None)]
    for key, *_r in SHIRTS[1:4]:
        variants.append(('shirt', key, None, None))
    for key, *_r in PANTS[1:4]:
        variants.append(('pants', None, key, None))
    for key, *_r in HAIRS[1:4]:
        variants.append(('hair', None, None, key))
    for i, (kind, key, pkey, hkey) in enumerate(variants[:12]):
        tile = base.crop((0, 0, cw * 2, ch * 2)).copy()
        for name, k in (('shirt', key), ('pants', pkey), ('hair', hkey)):
            if not k:
                continue
            layer = Image.open(os.path.join(OUT, f'shark_{name}_{k}.png')).convert('RGBA')
            tile.alpha_composite(layer.crop((0, 0, cw * 2, ch * 2)))
        preview.alpha_composite(tile, ((i % 4) * cw * 2, (i // 4) * ch * 2))
    preview.save('/tmp/shark_layers.png')

    boards = Image.new('RGBA', (cw * 2 * 2, ch * 2), (22, 34, 54, 255))
    for i, (key, stops) in enumerate(BOARDS[1:]):
        bimg = Image.open(os.path.join(OUT, f'shark_board_{key}.png')).convert('RGBA')
        tile = base.crop((0, 0, cw * 2, ch * 2)).copy()
        tile.alpha_composite(bimg.crop((0, 0, cw * 2, ch * 2)))
        boards.alpha_composite(tile, (i * cw * 2, 0))
    boards.save('/tmp/shark_boards.png')
    print('wrote /tmp/shark_check.png, /tmp/shark_layers.png and /tmp/shark_boards.png')


if __name__ == '__main__':
    build()
