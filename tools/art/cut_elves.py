"""Cuts the painted elves out of their sheets, all at the same scale and standing on the same line.

  python3 tools/art/cut_elves.py <folder with look_classic/, friends_a/ ...> [look or sheet names to redo]
"""
import os, sys
import numpy as np
from PIL import Image
from scipy import ndimage
sys.argv, args = [sys.argv[0], "/nowhere"], sys.argv[1:]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from cut_sheets import key, OUT

LOOKS = "party classic classic_boy cosy cosy_boy snowday snowday_boy reindeer reindeer_boy sleepy showtime royal".split()
CLOTH_HATS = "party classic classic_boy cosy cosy_boy".split()      # only cloth hats change colour
SHEETS = {
    **{"look_" + n: (2, "G", (420, 504), [f"look_{n}_{p}" for p in ("happy", "open", "chew", "back")]) for n in LOOKS},
    "friends_a": (3, "M", (300, 360), ["elf_" + n for n in "jingle twinkle pepper sprout holly frost tinsel silverbell maple".split()]),
    "friends_a_open": (3, "M", (300, 360), ["elf_" + n + "_open" for n in "jingle twinkle pepper sprout holly frost tinsel silverbell maple".split()]),
    "friends_b_open": (3, "M", (300, 360), ["elf_" + n + "_open" for n in "nutmeg buttons gingersnap snowflake bramble poppy pip town1 town2".split()]),
    "friends_a_back": (3, "M", (300, 360), ["elf_" + n + "_back" for n in "jingle twinkle pepper sprout holly frost tinsel silverbell maple".split()]),
    "friends_b_back": (3, "M", (300, 360), ["elf_" + n + "_back" for n in "nutmeg buttons gingersnap snowflake bramble poppy pip town1 town2".split()]),
    "friends_b": (3, "M", (300, 360), ["elf_" + n for n in "nutmeg buttons gingersnap snowflake bramble poppy pip town1 town2".split()]),
}

def biggest(im):
    """Only the elf itself, without crumbs from the cells next door."""
    a = np.asarray(im).copy(); lab, n = ndimage.label(a[..., 3] > 20)
    if n > 1:
        area = np.bincount(lab.ravel()); area[0] = 0
        a[(lab != area.argmax()) & (area[lab] < area.max() * 0.02)] = 0
    return Image.fromarray(a, "RGBA")

def no_green(im):
    """Clears the bits of green background that hair loops close in."""
    a = np.asarray(im).copy(); c = a[..., :3].astype(int); m = (c[..., 1] > c[..., 0] + 26) & (c[..., 1] > c[..., 2] + 26)
    a[ndimage.binary_dilation(m & (c[..., 1] > 70)) & (c[..., 1] > c[..., 0] - 4), 3] = 0
    return Image.fromarray(a, "RGBA")

def cut(sheet):
    n, bg, (W, H), names = SHEETS[sheet]
    f = os.path.join(args[0], sheet, "s.img")
    if not os.path.exists(f): return
    im = key(Image.open(f), bg, brown=True); im = no_green(im) if bg == "G" else im; c = im.width / n
    cells = [biggest(im.crop((round(i % n * c), round(i // n * c), round((i % n + 1) * c), round((i // n + 1) * c)))) for i in range(n * n)]
    boxes = [x.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox() for x in cells]
    k = min(0.985 * H / max(b[3] - b[1] for b in boxes), 0.99 * W / max(b[2] - b[0] for b in boxes))
    for name, x, b in zip(names, cells, boxes):
        body = np.asarray(x)[b[1] + (b[3] - b[1]) * 7 // 10:b[3], :, 3].astype(float).sum(0)     # legs and skirt: the middle of the elf
        mid = (body * np.arange(body.size)).sum() / body.sum()
        p = x.crop(b); p = p.resize((round(p.width * k), round(p.height * k)), Image.LANCZOS)
        left = round(W / 2 - (mid - b[0]) * k); left = min(max(left, 0), W - p.width)
        o = Image.new("RGBA", (W, H)); o.paste(p, (left, H - p.height - 2)); o.save(os.path.join(OUT, name + ".webp"), quality=90, method=3)
    print(sheet, len(names))

# MARK: colour layers for your own elf. Each is the hat, clothes, hair, skin or eyes on its own in grey, so the game can tint
# just that part of the painting (the brush strokes and shading stay).
def layer(img, mask, name):
    f = os.path.join(OUT, name + ".webp")
    mask = ndimage.binary_closing(mask, iterations=2) & (img[..., 3] > 90)
    if mask.sum() < 40:
        if os.path.exists(f): os.remove(f)
        return
    v = np.asarray(Image.fromarray(img[..., :3]).convert("HSV"))[..., 2].astype(float)
    g = np.clip(v / max(1, np.percentile(v[mask], 80)) * 255, 0, 255)
    soft = np.clip(ndimage.gaussian_filter(ndimage.binary_dilation(mask).astype(float), 0.8), 0, 1) * img[..., 3]
    Image.fromarray(np.dstack([g, g, g, soft]).astype("uint8"), "RGBA").save(f, quality=88, method=3)

def parts(mask, keep):
    """The connected pieces of a mask that pass keep(area, middle y 0..1, middle x 0..1)."""
    lab, n = ndimage.label(mask); H, W = mask.shape; out = np.zeros_like(mask)
    for i, sl in enumerate(ndimage.find_objects(lab), 1):
        m = lab[sl] == i; y, x = ndimage.center_of_mass(m)
        if keep(m.sum(), (sl[0].start + y) / H, (sl[1].start + x) / W): out[sl] |= m
    return out

solid = lambda m, k: ndimage.binary_dilation(ndimage.binary_opening(m, iterations=k), iterations=k + 1) & m      # without thin outlines

def colour(look, pose):
    name = f"look_{look}_{pose}"; f = os.path.join(OUT, name + ".webp")
    if not os.path.exists(f): return
    a = np.asarray(Image.open(f).convert("RGBA")); h = np.asarray(Image.fromarray(a[..., :3]).convert("HSV")).astype(int)
    H, W = a.shape[:2]; on = a[..., 3] > 128; y = (np.arange(H) / H)[:, None]; x = (np.arange(W) / W)[None, :]
    hue, sat, val = h[..., 0], h[..., 1], h[..., 2]; back = pose == "back"
    # the eyes are the two holes in the biggest patch of skin (the face)
    peach = on & (hue < 30) & (sat > 25) & (sat < 150) & (val > 212)
    lab, n = ndimage.label(ndimage.binary_opening(peach & (y > 0.2) & (y < 0.62), iterations=2)); eyes = np.zeros_like(on)
    if n and not back:
        area = np.bincount(lab.ravel()); area[0] = 0; face = ndimage.binary_closing(np.pad(lab == area.argmax(), 12), iterations=7)[12:-12, 12:-12]
        fy, fx = np.where(lab == area.argmax()); t, bt, l, r = fy.min(), fy.max(), fx.min(), fx.max()
        eyes = parts(ndimage.binary_fill_holes(face) & ~(lab == area.argmax()), lambda n, cy, cx: n > 250 and cy * H < t + (bt - t) * 0.72 and l + (r - l) * 0.08 < cx * W < r - (r - l) * 0.08)
        eyes = ndimage.binary_dilation(eyes, iterations=2)
    red = on & (np.minimum(hue, 255 - hue) < 10) & (sat > (92 if look.startswith("reindeer") and not back else 118)) & (val > 105)
    if look == "royal": red &= (y > 0.62) | ((np.minimum(hue, 255 - hue) < 6) & (val > 150) & (y > 0.52))      # brown hair in shadow is nearly red
    hat = np.zeros_like(on)
    if look in CLOTH_HATS:
        hat = parts(red, lambda n, cy, cx: n > 700 and cy < 0.36)
        warm = on & ((hue < 20) | (hue > 240)) & (sat > 95) & (val > 105)          # the hat's orange highlights
        hat = ndimage.binary_closing(hat | (warm & ndimage.binary_dilation(hat, iterations=9) & (y < 0.2)), iterations=3)
        holes = ndimage.binary_fill_holes(hat) & ~hat; hat |= parts(holes, lambda n, cy, cx: n < 400)
    layer(a, hat, name + "_hat")
    layer(a, parts(red & ~hat & (y > 0.5), lambda n, cy, cx: n > 200 and 0.53 < cy and not (cy > 0.8 and n < 900) and not (look in STRIPED and cy > 0.79 and 0.33 < cx < 0.67)), name + "_dress")
    top, low = HAIR.get(look, (0.2, 0.8))
    if back: top = BACK_TOP.get(look, top)
    out = NOT_HAIR.get("" if back and look == "royal" else look, lambda x, y: np.zeros_like(on))(abs(x - 0.5), np.minimum(y, 0.5) if back else y)      # no bell on the back
    hair = on & ~out & (hue > 6) & (hue < (21 if look == "royal" else 27)) & (sat > 75) & (val > 88) & (val < 226) & (y > top) & (y < low)
    layer(a, parts(solid(hair, 2) & ~eyes, lambda n, cy, cx: n > 150), name + "_hair")
    skin = solid(on & (hue > 4) & (hue < 24) & (sat > 55) & (sat < 135) & (val > 238) & (y > 0.25), 1)
    layer(a, parts(skin, lambda n, cy, cx: n > 90 and cy < 0.8 and not (cy > 0.56 and 0.3 < cx < 0.66)), name + "_skin")
    if pose in ("happy", "open"):
        iris = on & eyes & (hue > 4) & (hue < 30) & (sat > 85) & (val > 60) & (val < 215)
        layer(a, parts(solid(iris, 1), lambda n, cy, cx: n > 90), name + "_eyes")
STRIPED = "party classic showtime".split()
# from where to where (0 top .. 1 bottom) there's hair, and places in between that are brown or gold but aren't hair (across, down)
HAIR = dict(party=(0.2, 0.66), classic=(0.2, 0.655), classic_boy=(0.2, 0.6), cosy=(0.2, 0.72), cosy_boy=(0.2, 0.58), sleepy=(0, 0.6), snowday=(0, 0.6), snowday_boy=(0, 0.54),
            reindeer=(0.15, 0.6), reindeer_boy=(0.06, 0.56), showtime=(0.2, 0.6), royal=(0.04, 0.74))
BACK_TOP = dict(showtime=0.3, royal=0.09)
NOT_HAIR = dict(royal=lambda x, y: (y < 0.16) & (x < 0.14) & (y > 0), reindeer=lambda x, y: ((y < 0.235) & (x > 0.185)) | ((y > 0.53) & (x < 0.12)), reindeer_boy=lambda x, y: ((y < 0.135) & (x > 0.085)) | ((y > 0.515) & (x < 0.12)))

def job(sheet):
    cut(sheet)
    if sheet.startswith("look_"):
        for pose in ("happy", "open", "chew", "back"): colour(sheet[5:], pose)

if __name__ == "__main__":
    from multiprocessing import Pool
    with Pool() as p: p.map(job, [s for s in SHEETS if len(args) < 2 or s in args[1:] or s[5:] in args[1:]], chunksize=1)
