"""Cuts the painted elves out of their sheets, all at the same scale and standing on the same line.

  python3 tools/art/cut_elves.py <folder with hero/, friends_a/, friends_b/ ...>
"""
import os, sys
import numpy as np
from PIL import Image
from scipy import ndimage
sys.argv, args = [sys.argv[0], "/nowhere"], sys.argv[1:]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from cut_sheets import key, OUT

SHEETS = {
    "hero": (2, "G", (420, 504), ["hero_happy", "hero_open", "hero_chew", "hero_back"]),
    "friends_a": (3, "M", (300, 360), ["elf_" + n for n in "jingle twinkle pepper sprout holly frost tinsel silverbell maple".split()]),
    "friends_b": (3, "M", (300, 360), ["elf_" + n for n in "nutmeg buttons gingersnap snowflake bramble poppy pip town1 town2".split()]),
}

def biggest(im):
    """Only the elf itself, without crumbs from the cells next door."""
    a = np.asarray(im).copy(); lab, n = ndimage.label(a[..., 3] > 20)
    if n > 1:
        area = np.bincount(lab.ravel()); area[0] = 0
        a[(lab != area.argmax()) & (area[lab] < area.max() * 0.02)] = 0
    return Image.fromarray(a, "RGBA")

for sheet, (n, bg, (W, H), names) in SHEETS.items():
    f = os.path.join(args[0], sheet, "s.img")
    if not os.path.exists(f): continue
    im = key(Image.open(f), bg, brown=True); c = im.width / n
    cells = [biggest(im.crop((round(i % n * c), round(i // n * c), round((i % n + 1) * c), round((i // n + 1) * c)))) for i in range(n * n)]
    boxes = [x.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox() for x in cells]
    k = min(0.985 * H / max(b[3] - b[1] for b in boxes), 0.99 * W / max(b[2] - b[0] for b in boxes))
    for name, x, b in zip(names, cells, boxes):
        body = np.asarray(x)[b[1] + (b[3] - b[1]) * 7 // 10:b[3], :, 3].astype(float).sum(0)     # legs and skirt: the middle of the elf
        mid = (body * np.arange(body.size)).sum() / body.sum()
        p = x.crop(b); p = p.resize((round(p.width * k), round(p.height * k)), Image.LANCZOS)
        left = round(W / 2 - (mid - b[0]) * k); left = min(max(left, 0), W - p.width)
        o = Image.new("RGBA", (W, H)); o.paste(p, (left, H - p.height - 2)); o.save(os.path.join(OUT, name + ".webp"), quality=90, method=6)
    print(sheet, len(names))

SKIN_SAT, SKIN_VAL = 55, 238
# MARK: colour layers for your own elf. Each is the hat, dress, hair or skin on its own in grey, so the game can tint just
# that part of the painting (the brush strokes and shading stay).
def layer(img, mask, name):
    mask = ndimage.binary_closing(mask, iterations=2) & (img[..., 3] > 90)
    v = np.asarray(Image.fromarray(img[..., :3]).convert("HSV"))[..., 2].astype(float)
    g = np.clip(v / max(1, np.percentile(v[mask], 80)) * 255, 0, 255)
    soft = np.clip(ndimage.gaussian_filter(ndimage.binary_dilation(mask).astype(float), 0.8), 0, 1) * img[..., 3]
    Image.fromarray(np.dstack([g, g, g, soft]).astype("uint8"), "RGBA").save(os.path.join(OUT, name + ".webp"), quality=88, method=6)

def parts(mask, keep):
    """The connected pieces of a mask that pass keep(area, middle y 0..1, middle x 0..1)."""
    lab, n = ndimage.label(mask); H, W = mask.shape; out = np.zeros_like(mask)
    for i, sl in enumerate(ndimage.find_objects(lab), 1):
        m = lab[sl] == i; y, x = ndimage.center_of_mass(m)
        if keep(m.sum(), (sl[0].start + y) / H, (sl[1].start + x) / W): out[sl] |= m
    return out

for pose in ("hero_happy", "hero_open", "hero_chew", "hero_back"):
    f = os.path.join(OUT, pose + ".webp")
    if not os.path.exists(f): continue
    a = np.asarray(Image.open(f).convert("RGBA")); h = np.asarray(Image.fromarray(a[..., :3]).convert("HSV")).astype(int)
    on = a[..., 3] > 128; y = (np.arange(a.shape[0]) / a.shape[0])[:, None]
    hue, sat, val = h[..., 0], h[..., 1], h[..., 2]
    red = on & (np.minimum(hue, 255 - hue) < 10) & (sat > 118) & (val > 105)
    back = pose == "hero_back"
    solid = lambda m, k: ndimage.binary_dilation(ndimage.binary_opening(m, iterations=k), iterations=k + 1) & m      # without thin outlines
    hat = parts(red, lambda n, cy, cx: n > 1500 and cy < 0.36)
    warm = on & ((hue < 20) | (hue > 240)) & (sat > 95) & (val > 105)                                                 # the hat's orange highlights
    hat = ndimage.binary_fill_holes(ndimage.binary_closing(hat | (warm & ndimage.binary_dilation(hat, iterations=9) & (y < 0.2)), iterations=3))
    layer(a, hat, pose + "_hat")
    layer(a, parts(red, lambda n, cy, cx: n > 250 and 0.545 < cy < 0.9 and not (0.8 < cy and n < 700)), pose + "_dress")
    hair = on & (hue > 6) & (hue < 27) & (sat > 75) & (val > 88) & (val < 222) & (y > 0.2) & (y < 0.7)
    layer(a, parts(solid(hair, 2), lambda n, cy, cx: n > 150 and not (not back and 0.33 < cy < 0.52 and 0.33 < cx < 0.67 and n < 2500)), pose + "_hair")
    layer(a, parts(solid(on & (hue > 4) & (hue < 24) & (sat > SKIN_SAT) & (sat < 135) & (val > SKIN_VAL) & (y > 0.29), 1), lambda n, cy, cx: n > 90 and cy < 0.78 and not (cy > 0.545 and 0.3 < cx < 0.7)), pose + "_skin")
print("colour layers")
