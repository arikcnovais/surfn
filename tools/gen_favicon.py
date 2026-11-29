#!/usr/bin/env python3
"""Recrop the shark's head out of the game atlas and build the browser favicon.

The game has one shark sprite sheet (assets/shark_atlas.png, cut by
tools/slice_shark.py) plus a head-and-shoulders portrait crop baked into
assets/shark.json. This takes that portrait and drops it on a small navy badge
so it still reads at 16x16 in a browser tab.

  python3 tools/gen_favicon.py

Output: assets/favicon.png (256x256) — tools/build_single.py inlines it as a
data URI so the single-file build stays self-contained.
"""
import json
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ATLAS = os.path.join(ROOT, 'assets', 'shark_atlas.png')
JSON = os.path.join(ROOT, 'assets', 'shark.json')
OUT = os.path.join(ROOT, 'assets', 'favicon.png')

SIZE = 256
RADIUS = 52
RING = (98, 214, 232)

TARGET_W = 198           # portrait width inside the 256px badge


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def badge(size=SIZE, radius=RADIUS):
    """Rounded square, vertical navy->teal gradient, supersampled edge."""
    top, bottom = (10, 22, 36), (18, 70, 100)
    grad = Image.new('RGB', (size, size))
    px = grad.load()
    for y in range(size):
        c = lerp(top, bottom, (y / (size - 1)) ** 0.9)
        for x in range(size):
            px[x, y] = c
    ss = 4
    mask = Image.new('L', (size * ss, size * ss), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, size * ss - 1, size * ss - 1), radius=radius * ss, fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.paste(grad, (0, 0), mask)
    return out, mask


def head():
    meta = json.load(open(JSON, encoding='utf-8'))
    p = meta['portrait']
    fr = meta['frames'][p['frame']]
    atlas = Image.open(ATLAS).convert('RGBA')
    # the portrait also frames the tail and a spray of water; a favicon wants
    # the face, so trim to the head and shoulders block
    h = atlas.crop((fr['x'] + p['x'] + round(p['w'] * 0.24),
                    fr['y'] + p['y'],
                    fr['x'] + p['x'] + p['w'] - round(p['w'] * 0.04),
                    fr['y'] + p['y'] + round(p['h'] * 0.92)))
    scale = TARGET_W / h.width
    return h.resize((max(1, round(h.width * scale)), max(1, round(h.height * scale))),
                    Image.LANCZOS)


def build():
    canvas, mask = badge()
    h = head()
    x = (SIZE - h.width) // 2
    y = SIZE - 16 - h.height                      # shoulders sit near the bottom
    layer = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    layer.paste(h, (x, y), h)
    canvas = Image.composite(layer, canvas, Image.composite(layer.split()[3], mask, mask))
    # the head must not spill past the rounded edge: clip it with the badge mask
    clipped = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    clipped.paste(canvas, (0, 0), mask)

    d = ImageDraw.Draw(clipped)
    d.rounded_rectangle((5, 5, SIZE - 6, SIZE - 6), radius=RADIUS - 4,
                        outline=RING + (235,), width=5)

    clipped.save(OUT)
    clipped.resize((32, 32), Image.LANCZOS).save(os.path.join(ROOT, '.tmp', 'favicon32.png'))
    clipped.save(os.path.join(ROOT, '.tmp', 'favicon256.png'))
    print(f'assets/favicon.png: {os.path.getsize(OUT) / 1024:.1f} KB')


if __name__ == '__main__':
    build()
