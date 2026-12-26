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
    g.update(garland=(32, 8), rug=(30, 9), table=(24, 15), couch=(30, 19), bed=(30, 22), fireplace=(28, 23), armchair=(18, 17),
             sled=(20, 12), presents=(20, 17), candles=(15, 13), sleigh=(26, 20), lamp=(11, 23))     # same as Sprites.grid
    return g

def key(im, bg, brown=False):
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
        most = np.maximum(c[..., 0], c[..., 2]); cap = np.minimum(most, (c[..., 0] + c[..., 2]) / 2 + 6) if brown else most     # brown: keeps brown outlines from going olive
        c[..., 1] = np.where(edge, np.minimum(c[..., 1], cap), np.minimum(c[..., 1], most + 45))
    else:
        extra = np.where(edge, np.clip(np.minimum(c[..., 0], c[..., 2]) - c[..., 1], 0, 255) * 0.85, 0); c[..., 0] -= extra; c[..., 2] -= extra
    return Image.fromarray(np.dstack([c, alpha * 255]).astype("uint8"), "RGBA")

def shelves(f):
    """The painted shop shelf in four colours: its mint paint is turned pink, blue, peach and mint."""
    im = key(Image.open(f), "M"); im = im.crop(im.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox())
    a = np.asarray(im.resize((720, round(im.height * 720 / im.width)), Image.LANCZOS)).copy()
    hsv = np.asarray(Image.fromarray(a[..., :3]).convert("HSV")).astype(float)
    mint = np.clip(1 - np.abs(hsv[..., 0] - 114) / 14, 0, 1) * (hsv[..., 1] > 14) * (hsv[..., 1] < 130)   # hue 0..255
    for name, hue, sat in (("sweets", 244, 1.5), ("frozen", 145, 1.45), ("hot", 18, 1.7), ("drinks", 114, 1.0)):
        h = hsv.copy(); h[..., 0] = hue; h[..., 1] = np.clip(h[..., 1] * sat, 0, 255)
        rgb = np.asarray(Image.fromarray(h.astype("uint8"), "HSV").convert("RGB")).astype(float)
        out = a.copy(); m = (mint > 0.05)[..., None]; out[..., :3] = np.where(m, rgb, a[..., :3])
        Image.fromarray(out, "RGBA").save(os.path.join(OUT, f"shelf_{name}.webp"), quality=86, method=3)

def main(src, only):
    os.makedirs(OUT, exist_ok=True); G = grids(); n = 0
    for sheet, (bg, names) in SHEETS.items():
        f = os.path.join(src, sheet, "s.img")
        if (only and sheet not in only) or not os.path.exists(f): continue
        im = key(Image.open(f), bg); w, h = im.size
        for i, name in enumerate(names):
            c = im.crop((i % 3 * w // 3, i // 3 * h // 3, (i % 3 + 1) * w // 3, (i // 3 + 1) * h // 3))
            # drop slivers of a neighbour that poke in over the cell's edge
            a = np.asarray(c).copy(); lab, cnt = ndimage.label(a[..., 3] > 20)
            if cnt > 1:
                area = np.bincount(lab.ravel()); area[0] = 0
                rim = set(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))
                for k in rim - {0, int(area.argmax())}: a[lab == k] = 0
                c = Image.fromarray(a, "RGBA")
            box = c.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox()
            c = c.crop(box)
            if name == "sleigh": c = c.transpose(Image.FLIP_LEFT_RIGHT)     # it flies to the right
            gw, gh = G.get(name, (16, 16)); m = 320 if name in BIG else 240
            W, H = (m, round(m * gh / gw)) if gw >= gh else (round(m * gw / gh), m)
            s = min(W / c.width, H / c.height) * 0.98
            c = c.resize((max(1, round(c.width * s)), max(1, round(c.height * s))), Image.LANCZOS)
            o = Image.new("RGBA", (W, H)); o.paste(c, ((W - c.width) // 2, H - c.height if name in FLOOR else (H - c.height) // 2))
            if sheet in ("U", "Y"): o = o.crop(o.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox())   # drawn to exact sizes, so no margins
            o.save(os.path.join(OUT, name + ".webp"), quality=88, method=3); n += 1
    for bg in ("bg_home", "bg_kitchen", "bg_market", "bg_park", "bg_night", "bg_bank", "bg_cinema", "bg_restaurant", "bg_dance", "bg_rink", "bg_hill", "bg_sky", "bg_stable", "mv_day", "mv_night", "mv_room"):
        f = os.path.join(src, bg, "s.img")
        if os.path.exists(f) and (not only or bg in only):
            i = Image.open(f).convert("RGB"); i.thumbnail((760, 1360)); i.save(os.path.join(OUT, bg + ".webp"), quality=80, method=3); n += 1
    f = os.path.join(src, "house_roof", "s.img")
    if os.path.exists(f) and (not only or "house_roof" in only):
        im = key(Image.open(f), "G", brown=True); im = im.crop(im.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox())
        im.thumbnail((900, 900)); im.save(os.path.join(OUT, "house_roof.webp"), quality=86, method=3); n += 1
    f = os.path.join(src, "shelf", "s.img")
    if os.path.exists(f) and (not only or "shelf" in only): shelves(f); n += 4
    print(n, "pictures")

if __name__ == "__main__": main(sys.argv[1], sys.argv[2:])
