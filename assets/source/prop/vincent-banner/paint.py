"""Paint Vincent's printed congratulations tarpaulin.

Run with a Python that has Pillow and NumPy, after render_portrait.py has written textures/vincent-portrait.png:
  python assets/source/prop/vincent-banner/paint.py

Writes textures/tarp-color.png, the full printed face of the 2.40 x 0.62 m vinyl tarpaulin, used by both the hung
(Finished) and the rolled (Half-painted) collections. Fonts come from tools/fonts (all SIL OFL 1.1).
"""
from pathlib import Path
import math
import random

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
FONTS = ROOT / "tools/fonts"
OUT = HERE / "textures"
WIDTH, HEIGHT = 2.40, .62  # metres; model.py uses the same
SIZE = (4096, round(4096 * HEIGHT / WIDTH))
W, H = SIZE

NAVY_DEEP, NAVY, NAVY_LIGHT = (6, 14, 38), (14, 32, 78), (34, 66, 132)
GOLD_LIGHT, GOLD, GOLD_DEEP = (255, 236, 168), (222, 172, 72), (140, 92, 26)


def font(path, size, weight=None):
    f = ImageFont.truetype(str(FONTS / path), int(size))
    if weight:
        f.set_variation_by_name(weight)
    return f


SCRIPT = "greatvibes/GreatVibes-Regular.ttf"
SERIF = "lora/Lora[wght].ttf"
SC = "alegreya/AlegreyaSC-Bold.ttf"
SANS_BOLD = "alegreya/AlegreyaSans-Bold.ttf"


def gradient(size, stops, vertical=True):
    """A linear gradient image through (position, rgb) stops."""
    w, h = size
    t = np.linspace(0, 1, h if vertical else w)
    pos = [p for p, _ in stops]
    chans = [np.interp(t, pos, [c[k] for _, c in stops]) for k in range(3)]
    line = np.stack(chans, axis=-1).astype(np.float32)
    arr = np.broadcast_to(line[:, None, :], (h, w, 3)) if vertical else np.broadcast_to(line[None, :, :], (h, w, 3))
    return Image.fromarray(np.ascontiguousarray(arr).astype(np.uint8), "RGB")


GOLD_STOPS = [(0, GOLD_LIGHT), (.38, GOLD), (.55, GOLD_DEEP), (.72, GOLD), (1, GOLD_LIGHT)]


def gold_fill(canvas, mask, box=None, shadow=10, outline=0, stops=GOLD_STOPS):
    """Composite a gold-foil gradient through `mask` with a soft drop shadow and an optional dark keyline."""
    x0, y0, x1, y1 = box or mask.getbbox() or (0, 0, 1, 1)
    if shadow:
        sh = mask.filter(ImageFilter.GaussianBlur(shadow))
        canvas.paste((0, 0, 0), (shadow // 2, shadow), sh.point(lambda v: int(v * .75)))
    if outline:
        edge = mask.filter(ImageFilter.MaxFilter(outline * 2 + 1))
        canvas.paste(GOLD_DEEP, (0, 0), edge)
    foil = Image.new("RGB", canvas.size)
    foil.paste(gradient((x1 - x0, y1 - y0), stops), (x0, y0))
    canvas.paste(foil, (0, 0), mask)


def text_mask(s, f, xy, anchor="mm", spacing=0):
    mask = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(mask)
    if spacing:
        widths = [d.textlength(ch, font=f) for ch in s]
        total = sum(widths) + spacing * (len(s) - 1)
        x = xy[0] - total / 2
        for ch, w in zip(s, widths):
            d.text((x, xy[1]), ch, font=f, fill=255, anchor="l" + anchor[1])
            x += w + spacing
    else:
        d.text(xy, s, font=f, fill=255, anchor=anchor)
    return mask


def background():
    """Deep navy studio backdrop with sweeping gold silk ribbons, bokeh and sparkles."""
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    # Radial glow behind the portrait and a softer one behind the headline
    g1 = np.exp(-(((xx - W * .80) / (W * .20)) ** 2 + ((yy - H * .45) / (H * .75)) ** 2))
    g2 = np.exp(-(((xx - W * .36) / (W * .40)) ** 2 + ((yy - H * .40) / (H * .80)) ** 2))
    base = np.array(NAVY_DEEP, np.float32)
    arr = base + (np.array(NAVY, np.float32) - base) * np.clip(g2 * 1.1, 0, 1)[..., None]
    arr += (np.array(NAVY_LIGHT, np.float32) - np.array(NAVY, np.float32)) * (g1 * .85)[..., None]
    # Faint diagonal satin pattern
    arr *= (1 + .035 * np.sin((xx + yy * 1.6) / 22.0))[..., None]
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    # Gold silk swooshes (top-left, bottom-right)
    for k, (cy, amp, phase, width, alpha) in enumerate(((.06, .10, .2, 46, 210), (.11, .12, .6, 18, 160), (.16, .09, 1.0, 8, 120),
                                                        (.93, -.09, 2.4, 52, 210), (.88, -.11, 2.0, 20, 160), (.84, -.08, 1.6, 8, 120))):
        mask = Image.new("L", SIZE, 0)
        d = ImageDraw.Draw(mask)
        top = cy < .5
        pts = []
        for i in range(0, 241):
            u = i / 240
            x = W * (u * .62 if top else .38 + u * .62)
            ramp = math.sin(math.pi * u)
            y = H * (cy + amp * math.sin(2.6 * u * math.pi + phase) * ramp)
            pts.append((x, y))
        d.line(pts, fill=alpha, width=width, joint="curve")
        mask = mask.filter(ImageFilter.GaussianBlur(width * .18))
        gold_fill(img, mask, (0, 0, W, H), shadow=0, stops=[(0, GOLD_DEEP), (.5, GOLD_LIGHT), (1, GOLD_DEEP)])
    # Bokeh and sparkles
    r = random.Random(7)
    glow = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(glow)
    for _ in range(140):
        x, y = r.uniform(0, W), r.uniform(0, H)
        if W * .66 < x < W * .95:
            continue
        rad = r.uniform(4, 26)
        d.ellipse((x - rad, y - rad, x + rad, y + rad), fill=r.randint(14, 60))
    glow = glow.filter(ImageFilter.GaussianBlur(5))
    img.paste((255, 222, 150), (0, 0), glow)
    spark = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(spark)
    for _ in range(70):
        x, y, s = r.uniform(0, W), r.uniform(0, H), r.uniform(8, 26)
        d.line((x - s, y, x + s, y), fill=220, width=3)
        d.line((x, y - s, x, y + s), fill=220, width=3)
        d.ellipse((x - 4, y - 4, x + 4, y + 4), fill=255)
    img.paste((255, 240, 200), (0, 0), spark.filter(ImageFilter.GaussianBlur(1.2)))
    return img


def laurel(size, flip=False):
    """One gold laurel branch curving up, leaves alternating along it."""
    w, h = size
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    R = h * .46
    cx, cy = R + w * .12, h * .5
    stem = []
    for i in range(41):
        a = math.radians(245 - i * 3.25)
        stem.append((cx + R * math.cos(a), cy + R * math.sin(a)))
    d.line(stem, fill=255, width=max(4, int(h * .018)), joint="curve")
    for i in range(3, 40, 3):
        a = math.radians(245 - i * 3.25)
        px, py = cx + R * math.cos(a), cy + R * math.sin(a)
        tangent = a + math.pi / 2
        for side in (-1, 1):
            leaf = []
            L, wid = h * .11, h * .035
            ang = tangent + side * .75 + math.pi
            for k in range(21):
                u = k / 20
                along = L * u
                across = wid * math.sin(math.pi * u) * (1 if k < 11 else 1)
                leaf.append((px + along * math.cos(ang) - across * math.sin(ang),
                             py + along * math.sin(ang) + across * math.cos(ang)))
            for k in range(20, -1, -1):
                u = k / 20
                along = L * u
                across = -wid * math.sin(math.pi * u) * .5
                leaf.append((px + along * math.cos(ang) - across * math.sin(ang),
                             py + along * math.sin(ang) + across * math.cos(ang)))
            d.polygon(leaf, fill=255)
    if flip:
        mask = mask.transpose(Image.FLIP_LEFT_RIGHT)
    return mask


def ornate_border(img):
    """Double gold rule with corner flourishes, clear of the grommet corners."""
    m = int(H * .045)
    mask = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(mask)
    d.rectangle((m, m, W - m, H - m), outline=255, width=10)
    d.rectangle((m + 22, m + 22, W - m - 22, H - m - 22), outline=200, width=4)
    for sx, sy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        cx = m + 22 if sx > 0 else W - m - 22
        cy = m + 22 if sy > 0 else H - m - 22
        for k in range(3):
            R = 40 + 34 * k
            start = {(1, 1): 0, (-1, 1): 90, (-1, -1): 180, (1, -1): 270}[(sx, sy)]
            d.arc((cx - R, cy - R, cx + R, cy + R), start, start + 90, fill=255, width=6 - k)
        d.polygon([(cx + sx * 30, cy + sy * 30), (cx + sx * 54, cy + sy * 42), (cx + sx * 42, cy + sy * 54)], fill=255)
    # Small diamonds along the long edges
    for i in range(1, 24):
        x = W * i / 24
        for y in (m + 11, H - m - 11):
            d.polygon([(x, y - 12), (x + 12, y), (x, y + 12), (x - 12, y)], fill=255)
    gold_fill(img, mask, (0, 0, W, H), shadow=4)


def portrait_frame(img):
    """Vincent's studio portrait in an oval gold frame with a navy glow and laurels."""
    cx, cy = W * .805, H * .50
    rx, ry = H * .325, H * .40
    glow = Image.new("L", SIZE, 0)
    ImageDraw.Draw(glow).ellipse((cx - rx * 1.25, cy - ry * 1.15, cx + rx * 1.25, cy + ry * 1.15), fill=150)
    img.paste((70, 120, 210), (0, 0), glow.filter(ImageFilter.GaussianBlur(60)))
    # Laurels hugging the oval
    lw, lh = int(rx * 1.05), int(ry * 2.05)
    left = laurel((lw, lh))
    right = laurel((lw, lh), flip=True)
    for m_, x in ((left, int(cx - rx - lw * .55)), (right, int(cx + rx - lw * .45))):
        mask = Image.new("L", SIZE, 0)
        mask.paste(m_, (x, int(cy - lh * .52)))
        gold_fill(img, mask, (0, 0, W, H), shadow=8)
    # Backdrop inside the oval: studio blue gradient
    inner = Image.new("L", SIZE, 0)
    ImageDraw.Draw(inner).ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=255)
    backdrop = Image.new("RGB", SIZE)
    backdrop.paste(gradient((int(rx * 2), int(ry * 2)), [(0, (52, 92, 160)), (.6, (24, 46, 100)), (1, (12, 24, 60))]),
                   (int(cx - rx), int(cy - ry)))
    img.paste(backdrop, (0, 0), inner)
    # Portrait cut-out, scaled so the face sits in the upper half of the oval
    photo = Image.open(OUT / "vincent-portrait.png").convert("RGBA")
    scale = (ry * 2.25) / photo.height
    photo = photo.resize((int(photo.width * scale), int(photo.height * scale)), Image.LANCZOS)
    layer = Image.new("RGBA", SIZE, (0, 0, 0, 0))
    layer.paste(photo, (int(cx - photo.width / 2), int(cy - ry * .98)))
    alpha = ImageChops.multiply(layer.getchannel("A"), inner)
    img.paste(layer.convert("RGB"), (0, 0), alpha)
    # Gold frame rings
    ring = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(ring)
    d.ellipse((cx - rx - 26, cy - ry - 26, cx + rx + 26, cy + ry + 26), outline=255, width=30)
    d.ellipse((cx - rx - 44, cy - ry - 44, cx + rx + 44, cy + ry + 44), outline=220, width=6)
    for k in range(36):  # beading
        a = 2 * math.pi * k / 36
        bx, by = cx + (rx + 26) * math.cos(a), cy + (ry + 26) * math.sin(a)
        d.ellipse((bx - 9, by - 9, bx + 9, by + 9), fill=255)
    gold_fill(img, ring, (int(cx - rx - 50), int(cy - ry - 50), int(cx + rx + 50), int(cy + ry + 50)), shadow=12)


def headline(img):
    cx = W * .355
    # "Congratulations!" in gold script
    m = text_mask("Congratulations!", font(SCRIPT, H * .30), (cx, H * .245))
    gold_fill(img, m, shadow=14, outline=3)
    # Navy name bar with gold rules
    y0, y1 = H * .405, H * .600
    bar = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(bar)
    d.polygon([(W * .045, y0), (W * .665, y0), (W * .690, (y0 + y1) / 2), (W * .665, y1), (W * .045, y1), (W * .065, (y0 + y1) / 2)], fill=255)
    shadow = bar.filter(ImageFilter.GaussianBlur(14))
    img.paste((0, 0, 0), (8, 14), shadow.point(lambda v: int(v * .7)))
    img.paste(gradient((W, int(y1 - y0)), [(0, (20, 36, 84)), (.5, (8, 18, 48)), (1, (20, 36, 84))]), (0, int(y0)),
              bar.crop((0, int(y0), W, int(y0) + int(y1 - y0))))
    rules = Image.new("L", SIZE, 0)
    d = ImageDraw.Draw(rules)
    for y in (y0 - 14, y1 + 14):
        d.line((W * .05, y, W * .66, y), fill=255, width=9)
    gold_fill(img, rules, shadow=4)
    name = text_mask("ENGR. VINCENT", font(SANS_BOLD, H * .150), (cx, (y0 + y1) / 2 + H * .006), spacing=18)
    img.paste((0, 0, 0), (6, 8), name.filter(ImageFilter.GaussianBlur(6)).point(lambda v: int(v * .7)))
    img.paste((252, 250, 244), (0, 0), name)
    # Subheading flanked by small laurels
    sub = text_mask("BOARD EXAM PASSER", font(SC, H * .105), (cx, H * .705), spacing=14)
    gold_fill(img, sub, shadow=10, outline=2)
    bbox = sub.getbbox()
    for flip, x in ((False, bbox[0] - int(H * .14)), (True, bbox[2] + int(H * .02))):
        mask = Image.new("L", SIZE, 0)
        mask.paste(laurel((int(H * .12), int(H * .15)), flip), (x, int(H * .63)))
        gold_fill(img, mask, shadow=5)
    # Family footer
    foot = text_mask("We are so proud of you!", font(SCRIPT, H * .105), (cx - W * .085, H * .855))
    img.paste((0, 0, 0), (4, 6), foot.filter(ImageFilter.GaussianBlur(5)).point(lambda v: int(v * .7)))
    img.paste((250, 246, 236), (0, 0), foot)
    sig = text_mask("— Mama & Carlo", font(SERIF, H * .062, "SemiBold"), (cx + W * .175, H * .862))
    gold_fill(img, sig, shadow=6)


def vinyl(img):
    """Printed-vinyl finish: halftone-free inkjet grain and a faint weave."""
    arr = np.asarray(img, np.float32)
    rng = np.random.default_rng(38)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    weave = 1.4 * np.sin(xx * math.pi / 3) + 1.0 * np.cos(yy * math.pi / 3)
    arr += (weave + rng.normal(0, 1.6, (H, W)))[..., None]
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    tarp = background()
    ornate_border(tarp)
    portrait_frame(tarp)
    headline(tarp)
    vinyl(tarp).save(OUT / "tarp-color.png", optimize=True)
    print("tarp-color.png", SIZE)
