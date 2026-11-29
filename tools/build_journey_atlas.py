#!/usr/bin/env python3
"""Slice the natural terrain frames out of Journey to the Skies' atlas.

SurfN only needs the neutral world art (ground, water, cliffs, trees, rocks).
Character sheets from that project are deliberately not copied.
"""
import json
import math
import os
import sys
from PIL import Image

SRC = "/home/float/Documentos/Projetos/Journey to the Skies/assets"
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "assets")

FRAMES = [
    "grass0", "grass1", "grass2", "grass3",
    "sand0", "sand1", "sand2", "sand3",
    "water0", "water1", "water2",
    "stone0", "stone1",
    "cliff0", "cliff1", "cliff_tip",
    "soil", "soil_wet",
    "tree", "tree_palm", "tree_birch", "tree_pine",
    "rock_big", "rock_mid", "rock_small", "stump",
]


def main():
    src_json = json.load(open(os.path.join(SRC, "atlas.json"), encoding="utf-8"))
    src_img = Image.open(os.path.join(SRC, "atlas.png")).convert("RGBA")
    src_frames = src_json["frames"]

    missing = [n for n in FRAMES if n not in src_frames]
    if missing:
        sys.exit("missing frames: " + ", ".join(missing))

    pad = 2
    widths = [src_frames[n][2] for n in FRAMES]
    heights = [src_frames[n][3] for n in FRAMES]
    cell_w = max(widths) + pad
    cell_h = max(heights) + pad
    cols = 8
    rows = math.ceil(len(FRAMES) / cols)
    sheet = Image.new("RGBA", (cols * cell_w, rows * cell_h), (0, 0, 0, 0))

    out_frames = {}
    for i, name in enumerate(FRAMES):
        x, y, w, h = src_frames[name]
        crop = src_img.crop((x, y, x + w, y + h))
        ox = (i % cols) * cell_w + pad // 2
        oy = (i // cols) * cell_h + pad // 2
        sheet.alpha_composite(crop, (ox, oy))
        out_frames[name] = [ox, oy, w, h]

    sheet.save(os.path.join(OUT, "journey.png"))
    with open(os.path.join(OUT, "journey.json"), "w", encoding="utf-8") as fh:
        json.dump({"image": "journey.png", "frames": out_frames}, fh, separators=(",", ":"))
    print(f"journey.png {sheet.width}x{sheet.height}, {len(out_frames)} frames")


if __name__ == "__main__":
    main()
