"""Cuts Gemini sprite sheets (3x3 objects on flat green or magenta) into app/src/main/assets/art/*.webp.

  python3 tools/art/cut_sheets.py <folder with <sheet>/s.img> [sheet ...]

Each picture is padded to the shape of the old pixel sprite of the same name, so every screen keeps its layout.
"""
import os, sys, json
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
OUT = os.path.join(ROOT, "app/src/main/assets/art")
SHEETS = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "sheets.json")))
BIG = {"tree", "fireplace", "couch", "bed", "bookshelf", "santa", "reindeer", "sleigh", "cake", "basket", "register", "syrup_pot", "fork_noodle", "snowman"}
FLOOR = {"rug", "couch", "bed", "table", "armchair", "sled", "sleigh", "presents", "candles", "lamp"}  # sit on the bottom edge

def grids():
    out, cur = {}, None
    for l in open(os.path.join(ROOT, "app/src/main/assets/sprites.txt")).read().split("\n"):
        if l.startswith("@"): cur = l[1:].strip(); out[cur] = []
        elif l.startswith(("#", "=")) or not l.strip(): cur = None
        elif cur: out[cur].append(l)
    g = {k: (max(map(len, v)), len(v)) for k, v in out.items()}
    g.update(garland=(32, 8), rug=(30, 9), table=(20, 12))     # same as Sprites.grid
    return g

def key(im, bg):
    a = np.asarray(im.convert("RGB")).astype(float)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    k = g - np.maximum(r, b) if bg == "G" else np.minimum(r, b) - g
    # only clear areas that really touch the background colour, so purple grapes stay whole
    lab, _ = ndimage.label(k > 60)
    real = np.unique(lab[k > 200]); inside = np.isin(lab, real[real > 0])
    alpha = np.where(inside, np.clip((175 - k) / 115, 0, 1), 1.0)
    # take the background colour back out of half-see-through edge pixels
    back = np.array([0, 255, 0] if bg == "G" else [255, 0, 255], float)
    safe = np.maximum(alpha, 0.15)[..., None]
    c = np.clip((a - back * (1 - alpha[..., None])) / safe, 0, 255)
    # near the edge no trace of the background colour may stay in the outline
    edge = np.asarray(Image.fromarray(((alpha < 0.98) * 255).astype("uint8")).filter(ImageFilter.MaxFilter(9))) > 0
    if bg == "G":
        most = np.maximum(c[..., 0], c[..., 2]); c[..., 1] = np.where(edge, np.minimum(c[..., 1], most), np.minimum(c[..., 1], most + 45))
    else:
        extra = np.where(edge, np.clip(np.minimum(c[..., 0], c[..., 2]) - c[..., 1], 0, 255) * 0.85, 0); c[..., 0] -= extra; c[..., 2] -= extra
    return Image.fromarray(np.dstack([c, alpha * 255]).astype("uint8"), "RGBA")

def main(src, only):
    os.makedirs(OUT, exist_ok=True); G = grids(); n = 0
    for sheet, (bg, names) in SHEETS.items():
        f = os.path.join(src, sheet, "s.img")
        if (only and sheet not in only) or not os.path.exists(f): continue
        im = key(Image.open(f), bg); w, h = im.size
        for i, name in enumerate(names):
            c = im.crop((i % 3 * w // 3, i // 3 * h // 3, (i % 3 + 1) * w // 3, (i // 3 + 1) * h // 3))
            box = c.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox()
            c = c.crop(box)
            gw, gh = G.get(name, (16, 16)); m = 320 if name in BIG else 240
            W, H = (m, round(m * gh / gw)) if gw >= gh else (round(m * gw / gh), m)
            s = min(W / c.width, H / c.height) * 0.98
            c = c.resize((max(1, round(c.width * s)), max(1, round(c.height * s))), Image.LANCZOS)
            o = Image.new("RGBA", (W, H)); o.paste(c, ((W - c.width) // 2, H - c.height if name in FLOOR else (H - c.height) // 2))
            o.save(os.path.join(OUT, name + ".webp"), quality=88, method=6); n += 1
    print(n, "pictures")

main(sys.argv[1], sys.argv[2:])
