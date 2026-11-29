"""Slice the new protagonist spritesheet (husky / snow dog) into the game atlas.

The sheet at spritesheets/protagonist spritesheet.png is drawn on the same
4x4 grid as the old Zel sheet: 224x300 cells, four directions x four frames,
poses allowed to cross the cell seams. The v2 Zel slicer already solves the
overlap problem (alpha islands -> grid slots -> shared torso/waterline anchor
-> uniform frames), so this script reuses that recipe for the new character.

On top of the atlas it bakes natural wolf / snow-dog coats. The old rivals were
recoloured into purple, green and gold; those are cartoon colours, not fur.
The coats below are sampled from real canids:

    husky    black and white sled dog (the sheet's own palette, untouched)
    arctic   Arctic wolf: white coat with cool grey shadows
    timber   timber wolf: warm grey-brown
    silver   silver/grey wolf
    sand     desert wolf: tan and cream
    black    black wolf (moonless night, not a "shadow" clone)
    slate    blue-grey husky
    cream    cream snow dog with warm shadows

Game variant keys are kept as-is (zel, gelo, roxo, verde, dourado, sombra,
azul, rosa) so every chapter, rival and save keeps working; only the pixels
change, and surfer.json points each key at its natural coat.

Outputs
    assets/surfer_atlas.png   16 uniform frames (4x4)
    assets/surfer.json        rects, anchor, animation rows, coat files
    assets/surfer_*.png       natural wolf coat variants
    /tmp/surfer_check.png     calibration sheet with anchors

Run:  python3 tools/slice_surfer.py
"""
import json
from collections import deque

from PIL import Image, ImageDraw, ImageFilter

SRC = "spritesheets/protagonist spritesheet.png"
OUT_ATLAS = "assets/surfer_atlas.png"
OUT_JSON = "assets/surfer.json"

COLS, ROWS = 4, 4
CELL_W, CELL_H = 224, 300
ALPHA_MIN = 24
SOLID = 200
PAD = 16

# coat name -> (shadow, mid, highlight) or None to keep the sheet untouched
COATS = {
    "husky": None,
    "arctic": ("#93a1b0", "#d9e1e8", "#fbfaf6"),
    "timber": ("#453f36", "#8a8072", "#d9d1c2"),
    "silver": ("#494f57", "#90959d", "#e4e7eb"),
    "sand": ("#665239", "#a98f6d", "#e8d9bd"),
    "black": ("#1d1f23", "#3a3d43", "#7b818a"),
    "slate": ("#3d4854", "#6f7f8d", "#ccd6de"),
    "cream": ("#806a5e", "#c9b3a1", "#f4e8da"),
}

# game variant key -> coat, so existing story/save data keeps its ids
VARIANTS = {
    "zel": "husky",
    "gelo": "arctic",
    "roxo": "timber",
    "verde": "silver",
    "dourado": "sand",
    "sombra": "black",
    "azul": "slate",
    "rosa": "cream",
}


def load_pixels(im):
    return im.load()


def find_components(px, w, h, min_size=10):
    """8-connected opaque islands, with their pixel list and bounding box."""
    mask = bytearray(w * h)
    for y in range(h):
        for x in range(w):
            if px[x, y][3] > ALPHA_MIN:
                mask[y * w + x] = 1
    seen = bytearray(w * h)
    comps = []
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
            comps.append({
                "pts": pts,
                "n": len(pts),
                "bbox": (x0, y0, x1 + 1, y1 + 1),
            })
    return comps


def slot_for(bbox):
    """The 4x4 cell that holds most of this island."""
    x0, y0, x1, y1 = bbox
    best, best_area = (0, 0), -1
    for r in range(ROWS):
        for c in range(COLS):
            cx0, cy0 = c * CELL_W, r * CELL_H
            cx1, cy1 = cx0 + CELL_W, cy0 + CELL_H
            area = max(0, min(x1, cx1) - max(x0, cx0)) * max(0, min(y1, cy1) - max(y0, cy0))
            if area > best_area:
                best_area, best = area, (r, c)
    return best


def is_coat(px, x, y):
    """Fur/cream pixels. Board, spray, scarf and eyes are blue-dominant and
    stay out of the torso centroid; near-black outline stays out of the median."""
    r, g, b, a = px[x, y]
    return a > SOLID and not (b > r + 10 and b > 70)


def pose_anchor(px, pose):
    """(torso centre x, board waterline y) for one pose."""
    x0, y0, x1, y1 = pose["bbox"]
    h = y1 - y0
    band = y0 + int(h * 0.52)
    xs = [x for (x, y) in pose["pts"] if y <= band and is_coat(px, x, y)]
    if len(xs) > 40:
        xs.sort()
        ax = xs[len(xs) // 2]
    else:
        ax = (x0 + x1) / 2
    ay = max(y for (_, y) in pose["pts"]) + 1
    return ax, ay


def keep_largest_island(im):
    """Drop any detached sliver (a neighbour's board nose can survive the cell
    crop); a pose must be one solid silhouette."""
    w, h = im.size
    px = im.load()
    raw = Image.new("L", im.size, 0)
    rp = raw.load()
    for y in range(h):
        for x in range(w):
            if px[x, y][3] > 24:
                rp[x, y] = 255
    solid = raw.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.MaxFilter(3))
    mask = bytearray(w * h)
    sp = solid.load()
    for y in range(h):
        for x in range(w):
            if sp[x, y] > 24:
                mask[y * w + x] = 1
    seen = bytearray(w * h)
    best = []
    for start in range(w * h):
        if not mask[start] or seen[start]:
            continue
        seen[start] = 1
        q = deque([start])
        pts = []
        while q:
            i = q.popleft()
            pts.append((i % w, i // w))
            x, y = i % w, i // w
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < w and 0 <= yy < h:
                        j = yy * w + xx
                        if mask[j] and not seen[j]:
                            seen[j] = 1
                            q.append(j)
        if len(pts) > len(best):
            best = pts
    keep = Image.new("L", im.size, 0)
    kp = keep.load()
    for (x, y) in best:
        kp[x, y] = 255
    keep = keep.filter(ImageFilter.MaxFilter(3))
    kept_alpha = Image.composite(im.getchannel("A"), Image.new("L", im.size, 0), keep)
    out = im.copy()
    out.putalpha(kept_alpha)
    return out


def hex_rgb(value):
    value = value.lstrip("#")
    return [int(value[i:i + 2], 16) for i in (0, 2, 4)]


def recolour(atlas, stops, blend=0.9):
    """Map the low-saturation fur and cream onto a natural coat ramp.

    Saturated pixels (teal board, blue scarf, yellow scarf stripe, blue eyes)
    keep the artist's colours, and the black outline below the ramp stays.
    """
    xs = [0.18, 0.55, 0.96]
    cols = [hex_rgb(c) for c in stops]
    src = atlas.convert("RGBA")
    out = []
    for r, g, b, a in src.getdata():
        if a <= ALPHA_MIN:
            out.append((r, g, b, a))
            continue
        mx = max(r, g, b)
        mn = min(r, g, b)
        sat = (mx - mn) / mx if mx else 0.0
        val = mx / 255.0
        if sat >= 0.34 or val <= 0.17:
            out.append((r, g, b, a))
            continue
        lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        if lum <= xs[0]:
            target = cols[0]
        elif lum >= xs[-1]:
            target = cols[-1]
        else:
            for k in range(len(xs) - 1):
                if xs[k] <= lum <= xs[k + 1]:
                    f = (lum - xs[k]) / (xs[k + 1] - xs[k])
                    lo, hi = cols[k], cols[k + 1]
                    target = [lo[i] + (hi[i] - lo[i]) * f for i in range(3)]
                    break
            else:
                target = cols[-1]
        out.append((
            int(min(255, max(0, r * (1 - blend) + target[0] * blend))),
            int(min(255, max(0, g * (1 - blend) + target[1] * blend))),
            int(min(255, max(0, b * (1 - blend) + target[2] * blend))),
            a,
        ))
    img = Image.new("RGBA", src.size)
    img.putdata(out)
    return img


def build():
    sheet = Image.open(SRC).convert("RGBA")
    if (sheet.width % COLS, sheet.height % ROWS) != (0, 0):
        raise SystemExit(f"{SRC} is not a {COLS}x{ROWS} grid: {sheet.size}")
    w, h = sheet.size
    px = load_pixels(sheet)
    comps = find_components(px, w, h)

    comps.sort(key=lambda c: -c["n"])
    big = comps[:16]
    if len(big) < 16:
        raise SystemExit(f"only found {len(big)} poses in the sheet")

    slots = {}
    for comp in big:
        slot = slot_for(comp["bbox"])
        while slot in slots:  # safety: never drop a pose
            slot = ((slot[0] + 1) % ROWS, (slot[1] + 1) % COLS)
        slots[slot] = {"big": comp, "extra": []}

    # per-pose mask + anchor, then normalise the anchor into a uniform frame
    frames = []
    for slot in sorted(slots):
        pose = slots[slot]
        pts = list(pose["big"]["pts"])
        xs = [p[0] for p in pts]
        ys = [p[1] for p in pts]
        box = (min(xs), min(ys), max(xs) + 1, max(ys) + 1)
        ax, ay = pose_anchor(px, {"pts": pts, "bbox": box})
        frames.append({"slot": slot, "box": box, "ax": ax, "ay": ay, "pts": pts,
                       "all": [pose["big"]]})

    # every pose must fit: the frame extends to the FURTHEST content on each
    # side of the shared anchor
    left = max(f["ax"] - f["box"][0] for f in frames)
    right = max(f["box"][2] - f["ax"] for f in frames)
    top = max(f["ay"] - f["box"][1] for f in frames)
    bottom = max(f["box"][3] - f["ay"] for f in frames)
    fw = int(round(left + right)) + PAD * 2
    fh = int(round(top + bottom)) + PAD * 2
    anchor_x = int(round(left)) + PAD
    anchor_y = int(round(top)) + PAD

    atlas = Image.new("RGBA", (fw * COLS, fh * ROWS), (0, 0, 0, 0))
    decoded = [None] * 16
    for f in frames:
        r, c = f["slot"]
        bx0, by0, bx1, by1 = f["box"]
        local = sheet.crop((bx0, by0, bx1, by1))
        mask = Image.new("L", local.size, 0)
        mp = mask.load()
        for comp in f["all"]:
            for (x, y) in comp["pts"]:
                mp[x - bx0, y - by0] = 255
        local.putalpha(Image.composite(local.getchannel("A"), Image.new("L", local.size, 0), mask))
        local = keep_largest_island(local)

        dst_x = c * fw + anchor_x - (f["ax"] - bx0)
        dst_y = r * fh + anchor_y - (f["ay"] - by0)
        atlas.alpha_composite(local, (int(round(dst_x)), int(round(dst_y))))
        decoded[r * COLS + c] = {
            "x": c * fw, "y": r * fh, "w": fw, "h": fh,
            "ax": anchor_x, "ay": anchor_y,
        }

    # one last sliver sweep per finished cell
    for i, fr in enumerate(decoded):
        cell = atlas.crop((fr["x"], fr["y"], fr["x"] + fr["w"], fr["y"] + fr["h"]))
        cleaned = keep_largest_island(cell)
        atlas.paste(cleaned, (fr["x"], fr["y"]))

    atlas.save(OUT_ATLAS)

    variants = {}
    for coat, stops in COATS.items():
        fname = f"surfer_{coat}.png"
        out = atlas if stops is None else recolour(atlas, stops)
        out.save(f"assets/{fname}")
        variants[coat] = fname

    def anim(row):
        return list(range(row * COLS, row * COLS + COLS))

    data = {
        "image": "surfer_atlas.png",
        "cellW": fw, "cellH": fh,
        "frames": decoded,
        "anims": {
            "up": anim(0),
            "down": anim(1),
            "left": anim(2),
            "right": anim(3),
        },
        # keep the story/save variant ids, point them at natural coats
        "variants": {key: variants[coat] for key, coat in VARIANTS.items()},
        "coats": variants,
    }
    with open(OUT_JSON, "w", encoding="utf-8") as handle:
        json.dump(data, handle, indent=1)
    print("atlas", atlas.size, "frame", fw, fh, "anchor", anchor_x, anchor_y)

    # calibration sheet: roomy gutters so nothing looks clipped
    check = Image.new("RGBA", (fw * 4, fh * 4), (22, 34, 54, 255))
    check.alpha_composite(atlas)
    d = ImageDraw.Draw(check)
    for i, fr in enumerate(decoded):
        ax = fr["x"] + fr["ax"]
        ay = fr["y"] + fr["ay"]
        d.line([(ax - 6, ay), (ax + 6, ay)], fill=(255, 70, 70, 255))
        d.line([(ax, ay - 6), (ax, ay + 6)], fill=(255, 70, 70, 255))
        d.text((fr["x"] + 4, fr["y"] + 3), str(i), fill=(240, 246, 255, 255))
    check.save("/tmp/surfer_check.png")

    # coat lineup, same down-facing pose side by side
    base = decoded[4]
    line = Image.new("RGBA", (fw * len(COATS), fh), (22, 34, 54, 255))
    for i, (coat, stops) in enumerate(COATS.items()):
        img = Image.open(f"assets/{variants[coat]}").convert("RGBA")
        line.alpha_composite(img.crop((base["x"], base["y"],
                                       base["x"] + fw, base["y"] + fh)), (i * fw, 0))
    line.save("/tmp/surfer_coats.png")
    print("wrote /tmp/surfer_check.png and /tmp/surfer_coats.png")


if __name__ == "__main__":
    build()
