#!/usr/bin/env python3
"""Bake extra shirt/shorts colours from the existing overlay sheets.

The atlas already ships painted shading; we keep each pixel's value/alpha and
replace hue/saturation, so folds and highlights survive. Run from repo root.
"""
import colorsys
import json
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..')
ASSETS = os.path.join(ROOT, 'assets')

# key, label, css, source layer
COLORS = [
    ('turquesa', 'TURQUESA', '#40e0d0'),
    ('vermelho', 'VERMELHO', '#d62828'),
    ('vermelho_debian', 'VERMELHO DEBIAN', '#d70a53'),
    ('ciano', 'CIANO', '#00e5ff'),
    ('laranja_ubuntu', 'LARANJA UBUNTU', '#e95420'),
    ('azul_celeste', 'AZUL CELESTE', '#87ceeb'),
    ('verde_manjaro', 'VERDE MANJARO', '#35bf5c'),
]


def recolor(src, target):
    tr, tg, tb = (int(target[i:i + 2], 16) / 255.0 for i in (1, 3, 5))
    th, ts, tv = colorsys.rgb_to_hsv(tr, tg, tb)
    out = Image.new('RGBA', src.size, (0, 0, 0, 0))
    sp, op = src.load(), out.load()
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = sp[x, y]
            if a < 8:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
            # keep the painted value range; pull saturation toward the target
            ns = max(ts * 0.72, min(1.0, ts * 0.8 + s * 0.2))
            nv = max(0.0, min(1.0, v * (0.55 + tv * 0.45)))
            nr, ng, nb = colorsys.hsv_to_rgb(th, ns, nv)
            op[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    return out


def main():
    for kind, src_name in (('shirt', 'shark_shirt_azul.png'),
                           ('pants', 'shark_pants_vermelho.png')):
        src = Image.open(os.path.join(ASSETS, src_name)).convert('RGBA')
        for key, label, css in COLORS:
            out = recolor(src, css)
            path = os.path.join(ASSETS, f'shark_{kind}_{key}.png')
            out.save(path)
            print(f'{kind:5} {key:16} {label:18} {out.size}')

    jpath = os.path.join(ASSETS, 'shark.json')
    data = json.load(open(jpath, encoding='utf-8'))
    for kind, layer in (('shirts', 'shirt'), ('pants', 'pants')):
        data[kind].update({k: f'shark_{layer}_{k}.png' for k, _l, _c in COLORS})
    json.dump(data, open(jpath, 'w', encoding='utf-8'), indent=1)
    print('updated', jpath)


if __name__ == '__main__':
    main()
