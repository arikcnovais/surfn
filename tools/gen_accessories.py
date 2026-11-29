#!/usr/bin/env python3
"""Pre-render the character accessories as 32x32 GBA-style pixel art.

No antialiasing, no checkerboard dithering. Each prop uses a dark one-pixel
outline, two or three solid shading blocks and small highlight clusters, in
the chunky, readable style of early-2000s Habbo / Gutty Kreum pixel art. The
sidecar carries the head anchor, so hats and glasses follow the animation.
"""
import json
import os

from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), '..', 'assets', 'accessories')
N = 32

C = {
    'ink': (38, 30, 42, 255),
    'gold': (235, 180, 52, 255),
    'gold_d': (160, 100, 26, 255),
    'gold_l': (255, 233, 142, 255),
    'purple': (124, 64, 166, 255),
    'purple_d': (64, 30, 96, 255),
    'purple_l': (190, 132, 224, 255),
    'teal': (32, 154, 148, 255),
    'teal_d': (14, 76, 86, 255),
    'teal_l': (116, 230, 208, 255),
    'red': (206, 52, 61, 255),
    'red_d': (122, 26, 39, 255),
    'red_l': (255, 126, 112, 255),
    'pink': (236, 112, 164, 255),
    'pink_d': (160, 48, 102, 255),
    'pink_l': (255, 186, 216, 255),
    'black': (44, 40, 50, 255),
    'grey': (104, 112, 126, 255),
    'white': (246, 249, 252, 255),
    'brown': (126, 74, 44, 255),
    'brown_l': (206, 152, 94, 255),
    'leaf': (58, 154, 80, 255),
    'leaf_d': (30, 92, 54, 255),
    'glass': (154, 74, 40, 255),
    'glass_l': (238, 176, 104, 255),
}


def canvas():
    return Image.new('RGBA', (N, N), (0, 0, 0, 0))


def finish(im, name, label, dx=0.0, dy=0.0, scale=1.0, slot='head'):
    os.makedirs(OUT, exist_ok=True)
    im.save(os.path.join(OUT, name + '.png'))
    return {'file': 'accessories/' + name + '.png', 'name': label,
            'dx': dx, 'dy': dy, 'scale': scale, 'slot': slot}


def glasses(name='glasses', label='ÓCULOS', chain=False):
    im = canvas()
    d = ImageDraw.Draw(im)
    # temples with a single dark line, like a GBA item icon
    d.line((2, 16, 7, 15), fill=C['ink'], width=1)
    d.line((25, 15, 30, 16), fill=C['ink'], width=1)
    for x0 in (7, 18):
        d.rectangle((x0, 13, x0 + 7, 19), fill=C['ink'])
        d.rectangle((x0 + 1, 14, x0 + 6, 18), fill=C['brown'])
        d.rectangle((x0 + 1, 14, x0 + 6, 15), fill=C['glass'])
        d.rectangle((x0 + 2, 16, x0 + 3, 17), fill=C['glass_l'])
        d.point((x0 + 2, 15), C['white'])
    d.line((14, 15, 18, 15), fill=C['ink'], width=2)
    if chain:
        for side, step in ((3, 1), (28, -1)):
            for i in range(3):
                d.point((side + step * (i % 2), 19 + i * 3), C['gold'])
                d.point((side + step * ((i + 1) % 2), 20 + i * 3), C['gold_d'])
    return finish(im, name, label, dy=0.18, slot='eyes')


def witch_hat():
    im = canvas()
    d = ImageDraw.Draw(im)
    # wide stepped brim, dark outline then solid body
    d.ellipse((3, 20, 29, 27), fill=C['ink'])
    d.ellipse((4, 21, 28, 26), fill=C['purple_d'])
    d.ellipse((6, 22, 26, 25), fill=C['purple'])
    d.line((6, 22, 26, 22), fill=C['purple_l'])
    # cone with a slight curl and hard side shading
    cone = [(16, 2), (13, 7), (12, 11), (10, 15), (9, 22), (23, 22),
            (21, 15), (20, 11), (18, 7)]
    d.polygon(cone, fill=C['ink'])
    inner = [(16, 4), (14, 8), (13, 12), (11, 16), (10, 21), (22, 21),
             (20, 16), (19, 12), (18, 8)]
    d.polygon(inner, fill=C['purple'])
    d.polygon([(16, 4), (14, 8), (13, 12), (11, 16), (10, 21), (15, 21),
               (15, 16), (16, 12), (16, 8)], fill=C['purple_l'])
    d.polygon([(18, 8), (19, 12), (20, 16), (22, 21), (18, 21), (17, 16),
               (17, 12)], fill=C['purple_d'])
    # band, buckle
    d.rectangle((8, 19, 24, 23), fill=C['ink'])
    d.rectangle((9, 20, 23, 22), fill=C['gold_d'])
    d.rectangle((9, 20, 23, 20), fill=C['gold'])
    d.rectangle((14, 19, 18, 23), fill=C['ink'])
    d.rectangle((15, 20, 17, 22), fill=C['gold_l'])
    # star, tip, stitched patch
    d.point((16, 9), C['gold_l'])
    d.point((15, 10), C['gold'])
    d.point((17, 10), C['gold'])
    d.point((16, 11), C['gold_d'])
    d.point((17, 3), C['purple_l'])
    d.point((18, 4), C['purple_l'])
    d.rectangle((9, 14, 13, 18), fill=C['purple_l'])
    d.rectangle((10, 15, 12, 17), fill=C['purple_d'])
    return finish(im, 'witch_hat', 'CHAPÉU DE BRUXA', dy=-0.27, slot='hat')


def golden_helmet():
    im = canvas()
    d = ImageDraw.Draw(im)
    # red crest
    d.polygon([(14, 2), (18, 2), (18, 9), (14, 9)], fill=C['ink'])
    d.polygon([(15, 3), (17, 3), (17, 8), (15, 8)], fill=C['red'])
    d.point((16, 3), C['red_l'])
    d.point((16, 6), C['red_d'])
    # dome: hard outline, solid gold, lit cap and shaded lower rim
    d.ellipse((7, 5, 25, 24), fill=C['ink'])
    d.ellipse((8, 6, 24, 23), fill=C['gold_d'])
    d.ellipse((9, 7, 23, 21), fill=C['gold'])
    d.rectangle((10, 8, 22, 12), fill=C['gold'])
    d.line((11, 8, 21, 8), fill=C['gold_l'])
    d.rectangle((10, 9, 14, 10), fill=C['gold_l'])
    # brow band, shadow under it
    d.rectangle((9, 15, 23, 18), fill=C['ink'])
    d.rectangle((10, 16, 22, 17), fill=C['gold_d'])
    d.line((10, 16, 22, 16), fill=C['gold_l'])
    # cheek guards with hard outline
    d.polygon([(8, 17), (12, 17), (11, 26), (7, 23)], fill=C['ink'])
    d.polygon([(9, 18), (11, 18), (10, 24), (8, 22)], fill=C['gold'])
    d.polygon([(24, 17), (20, 17), (21, 26), (25, 23)], fill=C['ink'])
    d.polygon([(23, 18), (21, 18), (22, 24), (24, 22)], fill=C['gold'])
    # visor slits and rivets
    for x in (12, 16, 20):
        d.rectangle((x, 12, x + 2, 14), fill=C['ink'])
    for x, y in ((11, 8), (21, 8), (16, 6)):
        d.point((x, y), C['gold_l'])
    return finish(im, 'golden_helmet', 'ELMO DOURADO', dy=-0.19, slot='hat')


def lan_cap():
    im = canvas()
    d = ImageDraw.Draw(im)
    # dome
    d.ellipse((9, 7, 24, 22), fill=C['ink'])
    d.ellipse((10, 8, 23, 21), fill=C['teal_d'])
    d.ellipse((11, 9, 22, 20), fill=C['teal'])
    d.rectangle((12, 10, 21, 14), fill=C['teal'])
    d.line((12, 10, 21, 10), fill=C['teal_l'])
    d.rectangle((12, 11, 15, 12), fill=C['teal_l'])
    # right-facing brim
    d.polygon([(9, 16), (22, 16), (29, 20), (19, 22), (8, 20)], fill=C['ink'])
    d.polygon([(10, 17), (22, 17), (27, 20), (19, 20), (9, 19)], fill=C['teal_d'])
    d.line((10, 17, 22, 17), fill=C['teal'])
    # white LAN mouse patch with red lightning
    d.rectangle((13, 11, 21, 17), fill=C['ink'])
    d.rectangle((14, 12, 20, 16), fill=C['white'])
    d.point((15, 11), C['white'])
    d.point((19, 11), C['white'])
    d.polygon([(19, 11), (16, 14), (18, 14), (17, 16), (21, 13), (19, 13)], fill=C['red'])
    d.point((15, 15), C['ink'])
    return finish(im, 'lan_cap', 'BONÉ DA LAN', dy=-0.18, slot='hat')


def sunglasses():
    im = canvas()
    d = ImageDraw.Draw(im)
    d.polygon([(4, 14), (28, 14), (26, 20), (18, 21), (16, 19), (14, 21),
               (6, 20)], fill=C['ink'])
    d.polygon([(6, 15), (26, 15), (25, 19), (18, 20), (16, 18), (14, 20),
               (7, 19)], fill=C['black'])
    for x0 in (7, 17):
        d.rectangle((x0, 16, x0 + 6, 19), fill=C['ink'])
        d.rectangle((x0 + 1, 16, x0 + 5, 18), fill=C['glass'])
        d.point((x0 + 1, 16), C['teal_l'])
        d.point((x0 + 2, 17), C['teal'])
    d.line((14, 16, 17, 16), fill=C['black'])
    d.point((4, 15), C['grey'])
    d.point((28, 15), C['grey'])
    return finish(im, 'sunglasses', 'ÓCULOS ESCUROS', dy=0.17, slot='eyes')


def sun_visor():
    im = canvas()
    d = ImageDraw.Draw(im)
    # head band
    d.rectangle((6, 12, 26, 18), fill=C['ink'])
    d.rectangle((7, 13, 25, 17), fill=C['teal_d'])
    d.rectangle((8, 14, 24, 16), fill=C['teal_l'])
    d.line((8, 14, 24, 14), fill=C['white'])
    # stepped brim
    d.polygon([(5, 17), (27, 17), (29, 20), (26, 23), (8, 23), (4, 20)], fill=C['ink'])
    d.polygon([(6, 18), (26, 18), (27, 20), (25, 21), (9, 21), (5, 20)], fill=C['pink_d'])
    d.rectangle((7, 19, 25, 20), fill=C['pink'])
    d.line((8, 19, 22, 19), fill=C['pink_l'])
    # flower pin
    d.point((16, 12), C['pink_l'])
    d.point((17, 13), C['pink'])
    return finish(im, 'sun_visor', 'VISEIRA SOL', dy=-0.20, slot='eyes')


def headset():
    im = canvas()
    d = ImageDraw.Draw(im)
    # stair-stepped band
    for x in range(8, 24):
        y = 4 + round(3 * (1 - abs(x - 16) / 8))
        d.point((x, y), C['ink'])
        d.point((x, y + 1), C['grey'])
    d.point((10, 4), C['teal_l'])
    for x0 in (5, 23):
        d.rectangle((x0, 13, x0 + 5, 23), fill=C['ink'])
        d.rectangle((x0 + 1, 14, x0 + 4, 22), fill=C['purple_d'])
        d.rectangle((x0 + 1, 15, x0 + 4, 18), fill=C['purple'])
        d.rectangle((x0 + 2, 17, x0 + 3, 19), fill=C['teal_l'])
        d.point((x0 + 2, 20), C['purple_l'])
    # mic boom
    d.line((28, 20, 30, 25, 24, 27), fill=C['ink'], width=1)
    d.point((24, 26), C['teal'])
    d.point((23, 26), C['teal_l'])
    return finish(im, 'headset', 'HEADSET', dy=-0.11, slot='head')


def flower():
    im = canvas()
    d = ImageDraw.Draw(im)
    petals = [(16, 9), (23, 13), (21, 21), (11, 21), (9, 13)]
    for i, (px, py) in enumerate(petals):
        d.ellipse((px - 5, py - 5, px + 5, py + 5), fill=C['ink'])
        d.ellipse((px - 4, py - 4, px + 4, py + 4),
                  fill=C['pink_l'] if i % 2 == 0 else C['pink'])
        d.ellipse((px - 2, py - 3, px + 2, py + 1), fill=C['pink'])
    d.ellipse((12, 12, 20, 20), fill=C['ink'])
    d.ellipse((13, 13, 19, 19), fill=C['gold_d'])
    d.ellipse((14, 14, 18, 18), fill=C['gold'])
    d.point((15, 15), C['gold_l'])
    # leaf with a single highlight
    d.ellipse((23, 21, 30, 27), fill=C['ink'])
    d.ellipse((24, 22, 29, 26), fill=C['leaf_d'])
    d.ellipse((25, 23, 28, 25), fill=C['leaf'])
    return finish(im, 'flower', 'FLOR', dx=0.26, dy=-0.18, scale=0.8, slot='hair')


def halo():
    im = canvas()
    d = ImageDraw.Draw(im)
    d.ellipse((5, 5, 27, 12), outline=C['ink'], width=3)
    d.ellipse((6, 6, 26, 11), outline=C['gold_d'], width=2)
    d.ellipse((7, 6, 25, 10), outline=C['gold'], width=1)
    for x in (9, 13, 19, 23):
        d.point((x, 5), C['gold_l'])
    d.point((16, 4), C['gold_l'])
    d.point((7, 8), C['gold'])
    d.point((25, 8), C['gold'])
    return finish(im, 'halo', 'AURÉOLA', dy=-0.30, scale=0.9, slot='hat')


def bandana():
    im = canvas()
    d = ImageDraw.Draw(im)
    d.rectangle((6, 13, 27, 19), fill=C['ink'])
    d.rectangle((7, 14, 26, 18), fill=C['red_d'])
    d.rectangle((8, 14, 25, 16), fill=C['red'])
    d.line((8, 14, 25, 14), fill=C['red_l'])
    for x in (9, 14, 19, 24):
        d.point((x, 16), C['white'])
    # knot and two tails on the left
    d.rectangle((3, 14, 9, 20), fill=C['ink'])
    d.rectangle((4, 15, 8, 19), fill=C['red_d'])
    d.rectangle((4, 15, 7, 16), fill=C['red'])
    d.polygon([(4, 19), (1, 27), (7, 25), (9, 19)], fill=C['ink'])
    d.polygon([(5, 19), (3, 25), (7, 24), (8, 19)], fill=C['red'])
    d.polygon([(8, 19), (9, 27), (12, 24), (11, 19)], fill=C['ink'])
    d.polygon([(8, 20), (9, 25), (11, 23), (10, 20)], fill=C['red_d'])
    return finish(im, 'bandana', 'BANDANA', dy=-0.20, slot='head')


def pirate_patch():
    im = canvas()
    d = ImageDraw.Draw(im)
    d.line((4, 12, 28, 15), fill=C['ink'], width=2)
    d.rectangle((15, 14, 23, 21), fill=C['ink'])
    d.rectangle((16, 15, 22, 20), fill=C['black'])
    d.rectangle((17, 16, 21, 18), fill=C['grey'])
    # tiny skull, GBA icon shorthand
    d.rectangle((18, 16, 20, 18), fill=C['white'])
    d.point((18, 17), C['ink'])
    d.point((20, 17), C['ink'])
    d.point((19, 19), C['white'])
    d.point((18, 19), C['white'])
    d.point((20, 19), C['white'])
    return finish(im, 'pirate_patch', 'TAPA-OLHO', dx=-0.04, dy=0.16, scale=0.95, slot='eyes')


def snorkel():
    im = canvas()
    d = ImageDraw.Draw(im)
    # mask with glass and two hard glare bars
    d.rectangle((6, 13, 22, 23), fill=C['ink'])
    d.rectangle((7, 14, 21, 22), fill=C['teal_d'])
    d.rectangle((8, 15, 20, 21), fill=C['teal'])
    d.rectangle((9, 16, 19, 19), fill=C['teal_l'])
    d.line((9, 17, 17, 16), fill=C['white'])
    d.line((9, 19, 13, 19), fill=C['white'])
    # strap and tube
    d.line((6, 16, 2, 14), fill=C['teal_d'], width=2)
    d.rectangle((22, 5, 27, 20), fill=C['ink'])
    d.rectangle((23, 6, 26, 19), fill=C['teal_d'])
    d.rectangle((24, 7, 25, 18), fill=C['teal'])
    d.rectangle((21, 3, 28, 7), fill=C['ink'])
    d.rectangle((22, 4, 27, 6), fill=C['teal'])
    d.point((23, 5), C['teal_l'])
    return finish(im, 'snorkel', 'SNORKEL', dx=0.12, dy=-0.03, scale=0.95, slot='eyes')


def main():
    items = {
        'grandpa_glasses': glasses('grandpa_glasses', 'ÓCULOS DO VOVÔ', True),
        'glasses': glasses(),
        'witch_hat': witch_hat(),
        'golden_helmet': golden_helmet(),
        'lan_cap': lan_cap(),
        'sunglasses': sunglasses(),
        'sun_visor': sun_visor(),
        'headset': headset(),
        'flower': flower(),
        'halo': halo(),
        'bandana': bandana(),
        'pirate_patch': pirate_patch(),
        'snorkel': snorkel(),
    }
    with open(os.path.join(OUT, 'accessories.json'), 'w', encoding='utf-8') as fh:
        json.dump({'items': items}, fh, indent=1, ensure_ascii=False)
    print('wrote', len(items), '32x32 GBA-style accessories to', OUT)


if __name__ == '__main__':
    main()
