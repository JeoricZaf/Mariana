"""Paint the spread of Carlo's open notebook: pencil and ink sketches of the catch, the bangka and the shore.

  python assets/source/prop/notebook-open/paint.py

Writes textures/pages-color.png: the left page on the left half, the right page on the right half. Each page is
0.137 x 0.202 m; uv_pages.py lays the two page meshes onto those halves. Shares fonts and paper with the house's
make_prints.py.
"""
from pathlib import Path
import math
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

PAGE_W, PAGE_H = .137, .202  # metres; uv_pages.py measures the meshes and checks this aspect
PH = 1536
PW = round(PH * PAGE_W / PAGE_H)
W, H = PW * 2, PH

GRAPHITE = (62, 62, 68)
INK = (26, 34, 70)
RED = (168, 44, 40)


class Pen:
    """Strokes into an opacity mask, so pencil grain and ink bleed are applied once per layer."""

    def __init__(self, seed: int):
        self.mask = Image.new("L", (W, H), 0)
        self.d = ImageDraw.Draw(self.mask)
        self.r = random.Random(seed)

    def line(self, pts, width=3, alpha=200, jitter=1.2, passes=1):
        for p in range(passes):
            j = jitter * (1 + p * .6)
            q = [(x + self.r.uniform(-j, j), y + self.r.uniform(-j, j)) for x, y in pts]
            self.d.line(q, fill=alpha if p == 0 else int(alpha * .55), width=width, joint="curve")

    def curve(self, f, t0, t1, n=40, **kw):
        self.line([f(t0 + (t1 - t0) * i / n) for i in range(n + 1)], **kw)

    def text(self, xy, s, size, alpha=230, face="caveat", weight="Regular", anchor="la", rot=0.0):
        f = mp.font(face, size, weight if face == "caveat" else None)
        if not rot:
            self.d.text(xy, s, font=f, fill=alpha, anchor=anchor)
            return
        box = self.d.textbbox((0, 0), s, font=f, anchor="la")
        tile = Image.new("L", (box[2] + 20, box[3] + 20), 0)
        ImageDraw.Draw(tile).text((10, 10), s, font=f, fill=alpha, anchor="la")
        tile = tile.rotate(rot, resample=Image.BICUBIC, expand=True)
        self._max(tile, xy)

    def _max(self, tile, xy):
        x, y = int(xy[0]), int(xy[1])
        region = self.mask.crop((x, y, x + tile.width, y + tile.height))
        self.mask.paste(Image.fromarray(np.maximum(np.asarray(region), np.asarray(tile))), (x, y))

    def hatch(self, poly_test, box, step=9, angle=35, alpha=110, width=2):
        """Shading strokes clipped to a region given as a point test."""
        x0, y0, x1, y1 = box
        ca, sa = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        span = int(math.hypot(x1 - x0, y1 - y0))
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        for k in range(-span // 2, span // 2, step):
            seg = []
            for s in range(-span // 2, span // 2, 3):
                x, y = cx + ca * s - sa * k, cy + sa * s + ca * k
                if poly_test(x, y):
                    seg.append((x, y))
                elif len(seg) > 1:
                    self.line(seg, width=width, alpha=int(alpha * self.r.uniform(.7, 1)), jitter=.6)
                    seg = []
                else:
                    seg = []
            if len(seg) > 1:
                self.line(seg, width=width, alpha=int(alpha * self.r.uniform(.7, 1)), jitter=.6)


def fish(pen: Pen, x, y, length, depth, tail="fork", fins=1.0, scales=True, stripes=0, alpha=210, width=3):
    """A side-view fish facing left; (x, y) is the snout."""
    L, D = length, depth
    top = lambda t: (x + L * t, y - D * (math.sin(math.pi * min(t / .82, 1)) ** .75) * (1 - .25 * t) + D * .05)
    bot = lambda t: (x + L * t, y + D * .78 * (math.sin(math.pi * min(t / .82, 1)) ** .85) + D * .05)
    pen.curve(top, 0, .86, alpha=alpha, width=width, passes=2)
    pen.curve(bot, 0, .86, alpha=alpha, width=width, passes=2)
    tx, ty = x + L * .86, y + D * .05
    fork = D * (1.1 if tail == "fork" else .7)
    tip = L * (.2 if tail == "fork" else .14)
    pen.line([(tx, ty - D * .07), (tx + tip, ty - fork), (tx + tip * .55, ty), (tx + tip, ty + fork),
              (tx, ty + D * .09)], alpha=alpha, width=width, passes=2)
    pen.line([(x + L * .13, y + D * .05), (x + L * .015, y + D * .12)], alpha=alpha, width=width)  # mouth
    ex, ey = x + L * .08, y - D * .12
    pen.d.ellipse((ex - D * .1, ey - D * .1, ex + D * .1, ey + D * .1), outline=alpha, width=width)
    pen.d.ellipse((ex - D * .035, ey - D * .035, ex + D * .035, ey + D * .035), fill=alpha)
    pen.curve(lambda t: (x + L * (.2 + .03 * math.sin(math.pi * t)), y - D * .55 + D * 1.15 * t), 0, 1,
              alpha=alpha, width=width)  # gill
    if fins:
        def fin(p0, p1, apex, rays=4):
            pen.line([p0, apex, p1], alpha=alpha, width=width - 1)
            for i in range(1, rays):  # fin rays from the base towards the edge
                k = i / rays
                bxk, byk = p0[0] + (p1[0] - p0[0]) * k, p0[1] + (p1[1] - p0[1]) * k
                tx_, ty_ = apex[0] + (p1[0] - apex[0]) * k, apex[1] + (p1[1] - apex[1]) * k
                pen.line([(bxk, byk), ((bxk + tx_) / 2 + (apex[0] - bxk) * .2, (byk + ty_) / 2 + (apex[1] - byk) * .3)],
                         alpha=alpha // 2, width=2, jitter=.5)
        p0, p1 = top(.36), top(.56)
        fin(p0, p1, (top(.4)[0], top(.4)[1] - D * .45 * fins))
        p0, p1 = bot(.56), bot(.7)
        fin(p0, p1, (bot(.62)[0] + L * .02, bot(.62)[1] + D * .3 * fins), 3)
        fin(bot(.3), bot(.38), (bot(.36)[0] + L * .03, bot(.36)[1] + D * .28 * fins), 3)
        px_, py_ = x + L * .24, y + D * .2
        pen.line([(px_, py_), (px_ + L * .12, py_ + D * .1), (px_ + L * .1, py_ - D * .05), (px_, py_)],
                 alpha=alpha, width=width - 1)  # pectoral fin on the flank
    if scales:
        for i in range(5, 15):
            for j in range(-2, 3):
                sx, sy = x + L * i * .05, y + D * j * .22 + (i % 2) * D * .11
                if bot(i * .05)[1] - 6 > sy > top(i * .05)[1] + 6:
                    pen.d.arc((sx - D * .1, sy - D * .1, sx + D * .1, sy + D * .1), 270, 90, fill=alpha // 3, width=2)
    for s in range(stripes):
        yy = y - D * (.45 - s * .14)
        pen.curve(lambda t: (x + L * (.3 + .5 * t), yy + D * .08 * math.sin(math.pi * t * 2)), 0, 1,
                  alpha=alpha // 2, width=2)
    inside = lambda px, py: x + L * .25 < px < x + L * .84 and top((px - x) / L)[1] + 4 < py < y - D * .2
    pen.hatch(inside, (x, y - D, x + L, y), step=8, angle=-30, alpha=95)


def bangka(pen: Pen, x, y, L, alpha=215):
    """A bangka side-on with its bamboo outriggers; (x, y) is the bow tip, L the hull length."""
    def sheer_y(t):
        lift = .09 * max(0, 1 - t / .16) ** 2 + .07 * max(0, (t - .86) / .14) ** 2
        return y + L * (.02 - lift)
    def keel_y(t):
        return y + L * (.17 * math.sin(math.pi * min(max((t - .02) / .95, 0), 1)) ** .45 - .015)
    sheer = lambda t: (x + L * t, sheer_y(t))
    keel = lambda t: (x + L * t, keel_y(t))
    pen.curve(sheer, 0, 1, n=60, alpha=alpha, width=3, passes=2)
    pen.curve(keel, .02, .97, n=60, alpha=alpha, width=3, passes=2)
    pen.line([sheer(0), keel(.02)], alpha=alpha, width=3)
    pen.line([sheer(1), keel(.97)], alpha=alpha, width=3)
    pen.curve(lambda t: (x + L * t, sheer_y(t) + L * .022), .08, .93, n=50, alpha=alpha // 2, width=2)  # gunwale
    inside = lambda px, py: (x + 6 < px < x + L - 6 and sheer_y((px - x) / L) + L * .03 < py
                             < keel_y((px - x) / L) - 4)
    pen.hatch(inside, (x, y - L * .1, x + L, y + L * .15), step=8, angle=65, alpha=105)
    # Outrigger floats (katig): the far one shows above the hull, the near one below it.
    far, near = y - L * .09, y + L * .2
    pen.curve(lambda t: (x + L * (.06 + .86 * t), far + L * .006 * math.sin(math.pi * t)), 0, 1,
              alpha=alpha * 2 // 3, width=2, passes=2)
    pen.curve(lambda t: (x + L * (.04 + .9 * t), near - L * .012 * math.sin(math.pi * t)), 0, 1,
              alpha=alpha, width=3, passes=2)
    pen.curve(lambda t: (x + L * (.04 + .9 * t), near + L * .014 * math.sin(math.pi * t)), 0, 1,
              alpha=alpha, width=3, passes=2)
    for k in (.3, .66):  # curved bamboo booms over the hull to both floats
        bx = x + L * k
        pen.curve(lambda t: (bx + L * .05 * (1 - t) - L * .05 * t,
                             far + (near - far) * t - L * .07 * math.sin(math.pi * t)), 0, 1, n=30,
                  alpha=alpha, width=3, passes=2)
    ex, ey = x + L * .8, sheer_y(.8)
    pen.d.rectangle((ex - L * .03, ey - L * .06, ex + L * .04, ey), outline=alpha, width=3)  # the engine box
    pen.line([(ex + L * .04, ey - L * .02), (x + L * 1.1, y + L * .12)], alpha=alpha, width=3)  # long-tail shaft
    pen.line([(x + L * 1.1, y + L * .1), (x + L * 1.12, y + L * .15)], alpha=alpha, width=4)


def waves(pen: Pen, x0, x1, y, amp, period, alpha=150, width=2, phase=0.0):
    pen.curve(lambda t: (x0 + (x1 - x0) * t, y + amp * math.sin((x1 - x0) * t / period * 2 * math.pi + phase)),
              0, 1, n=int((x1 - x0) / 6), alpha=alpha, width=width)


def tally(pen: Pen, x, y, n, h=34, alpha=220):
    for g in range(0, n, 5):
        k = min(5, n - g)
        gx = x + g // 5 * 64
        for i in range(min(k, 4)):
            pen.line([(gx + i * 11, y), (gx + i * 11 + 2, y + h)], alpha=alpha, width=3)
        if k == 5:
            pen.line([(gx - 6, y + h * .75), (gx + 44, y + h * .2)], alpha=alpha, width=3)


def smudge(mask: Image.Image, seed: int, spots):
    """Graphite rubbed by the side of a hand."""
    layer = Image.new("L", mask.size, 0)
    d = ImageDraw.Draw(layer)
    r = random.Random(seed)
    for cx, cy, rx, ry, a in spots:
        for _ in range(6):
            ox, oy = r.uniform(-rx * .3, rx * .3), r.uniform(-ry * .3, ry * .3)
            d.ellipse((cx + ox - rx, cy + oy - ry, cx + ox + rx, cy + oy + ry), fill=int(a * r.uniform(.4, .8)))
    layer = layer.filter(ImageFilter.GaussianBlur(28))
    return Image.fromarray(np.maximum(np.asarray(mask), np.asarray(layer)))


def ruled(img: Image.Image, x0: int, seed: int, margin_left: bool):
    d = ImageDraw.Draw(img, "RGBA")
    for k in range(8, 40):
        y = int(k * PH / 40)
        d.line((x0 + 20, y, x0 + PW - 20, y), fill=(120, 150, 190, 70), width=2)
    mx = x0 + (150 if margin_left else PW - 150)
    d.line((mx, 0, mx, PH), fill=(200, 90, 90, 80), width=2)


def composite(img: Image.Image, mask: Image.Image, colour, grain: float, seed: int) -> Image.Image:
    rng = np.random.default_rng(seed)
    m = np.asarray(mask, np.float32) / 255
    if grain:
        tooth = rng.uniform(1 - grain, 1, m.shape).astype(np.float32)
        tooth = np.asarray(Image.fromarray((tooth * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(.6)),
                           np.float32) / 255
        m = m * tooth
    arr = np.asarray(img, np.float32)
    arr = arr * (1 - m[..., None]) + np.array(colour, np.float32) * m[..., None]
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def make_spread() -> Image.Image:
    img = mp.paper(W, H, base=(236, 226, 200), seed=41, fibres=.7)
    ruled(img, 0, 1, True)
    ruled(img, PW, 2, False)
    gutter = np.ones((H, W), np.float32)
    xx = np.arange(W, dtype=np.float32)
    gutter *= (1 - .22 * np.exp(-((xx - PW) / 60) ** 2))[None, :]  # shadow down the spine
    img = Image.fromarray(np.clip(np.asarray(img, np.float32) * gutter[..., None], 0, 255).astype(np.uint8))

    pencil, ink, red = Pen(5), Pen(6), Pen(7)

    # Left page: the catch.
    lx = 0
    ink.text((lx + 170, 95), "Nob 3 — huli", 68, face="caveat", weight="Bold")
    ink.line([(lx + 170, 172), (lx + 520, 168)], width=3, alpha=200)
    fish(pencil, lx + 190, 330, 520, 82, stripes=0)
    ink.text((lx + 200, 420), "tamban (sardinas) ~16 cm", 46)
    pencil.line([(lx + 715, 300), (lx + 790, 260)], width=2, alpha=170)
    pencil.text((lx + 790, 215), "kaliskis\nmadali\nmatanggal", 34, alpha=190, face="kalam")
    fish(pencil, lx + 180, 660, 640, 150, fins=1.3, scales=False, stripes=3)
    ink.curve(lambda t: (lx + 180 + 640 * (.25 + .55 * t), 660 + 150 * (.15 + .08 * math.sin(math.pi * t))), 0, 1,
              width=3, alpha=170)
    ink.text((lx + 200, 830), "tulingan — bilog, matigas ang laman", 46)
    ink.text((lx + 230, 885), "pang-paksiw ni Nanay", 40, alpha=190)
    tally_y = 1010
    ink.text((lx + 170, tally_y - 10), "tamban", 46)
    tally(ink, lx + 360, tally_y, 17)
    ink.text((lx + 170, tally_y + 70), "tulingan", 46)
    tally(ink, lx + 360, tally_y + 80, 6)
    ink.text((lx + 170, tally_y + 150), "galunggong", 46)
    tally(ink, lx + 410, tally_y + 160, 9)
    ink.line([(lx + 170, tally_y + 238), (lx + 720, tally_y + 234)], width=2, alpha=180)
    ink.text((lx + 170, tally_y + 250), "32 lahat — P1,450 kay Aling Lina", 46)
    red.text((lx + 560, tally_y + 330), "hindi masama!", 52, alpha=210, weight="Bold", rot=6)
    pencil.text((lx + 170, 1420), "~ ilaw ng lampara 4:30 am, kalmado", 36, alpha=150, face="kalam")
    pencil.mask = smudge(pencil.mask, 11, [(lx + 560, 720, 170, 46, 70), (lx + 260, 1330, 120, 30, 40)])
    pencil.d = ImageDraw.Draw(pencil.mask)

    # Right page: the bangka, the shore and the tide.
    rx = PW
    ink.text((rx + 110, 95), "Ang bangka ni Tatay", 64, face="caveat", weight="Bold")
    bangka(pencil, rx + 120, 350, 600)
    waves(pencil, rx + 90, rx + PW - 160, 500, 9, 70, alpha=150)
    waves(pencil, rx + 120, rx + PW - 200, 532, 6, 55, alpha=110, phase=1.3)
    ink.text((rx + 140, 560), "katig (outrigger) — sira ang tali sa kanan", 40)
    pencil.line([(rx + 360, 565), (rx + 300, 490)], width=2, alpha=160)
    ink.text((rx + 110, 640), "13 hp, gasolina 4 L / biyahe", 42)

    # The shore from the beach: a headland, the waterline and wave crests.
    sy = 830
    pencil.curve(lambda t: (rx + 100 + 640 * t, sy + 40 - 90 * math.exp(-((t - .72) / .16) ** 2) - 20 * t), 0, 1,
                 width=3, alpha=200, passes=2)
    for k, (amp, alpha) in enumerate(((10, 170), (7, 140), (5, 110))):
        waves(pencil, rx + 100, rx + 740, sy + 85 + k * 32, amp, 48 + k * 10, alpha=alpha, phase=k * .9)
    pencil.curve(lambda t: (rx + 100 + 640 * t, sy + 200 + 12 * math.sin(t * 9)), 0, 1, width=3, alpha=180)
    for i in range(14):  # wet sand stipple
        px, py = rx + 130 + i * 44, sy + 225 + (i * 37 % 23)
        pencil.d.ellipse((px, py, px + 4, py + 4), fill=140)
    shore = lambda px, py: (rx + 560 < px < rx + 760 and
                            sy + 40 - 90 * math.exp(-((((px - rx - 100) / 640) - .72) / .16) ** 2) + 4 < py < sy + 60)
    pencil.hatch(shore, (rx + 540, sy - 60, rx + 760, sy + 60), step=7, angle=-50, alpha=130)
    ink.text((rx + 120, sy + 265), "taob 11:40 — lumabas bago kumati", 40)

    # A rough tide curve with the moon.
    ty = 1250
    ink.curve(lambda t: (rx + 120 + 600 * t, ty - 70 * math.sin(t * 2 * math.pi * 1.4 + .6)), 0, 1, width=3,
              alpha=190)
    ink.line([(rx + 120, ty), (rx + 730, ty)], width=2, alpha=110)
    for t, label in ((.07, "6a"), (.43, "12"), (.79, "6p")):
        ink.text((rx + 120 + 600 * t, ty + 28), label, 34, alpha=170, anchor="ma")
    mx, my = rx + 760, ty - 95
    pencil.d.ellipse((mx - 34, my - 34, mx + 34, my + 34), outline=200, width=3)
    pencil.d.chord((mx - 34, my - 34, mx + 34, my + 34), 90, 270, fill=150)
    ink.text((rx + 120, ty + 85), "kabilugan sa 24 — malakas ang agos", 40)
    mp.hand_ellipse(red.d, rx + 640, 1440, 130, 40, 190, 4, seed=8)
    red.text((rx + 535, 1412), "ulan?", 46, alpha=200, weight="Bold")
    pencil.mask = smudge(pencil.mask, 12, [(rx + 420, 470, 190, 50, 60), (rx + 640, sy + 20, 110, 40, 55),
                                           (rx + 330, 1180, 80, 24, 35)])

    img = composite(img, pencil.mask, GRAPHITE, .45, 21)
    img = composite(img, ink.mask.filter(ImageFilter.GaussianBlur(.7)), INK, .08, 22)
    img = composite(img, red.mask.filter(ImageFilter.GaussianBlur(.7)), RED, .08, 23)
    return mp.age(img, 31, .8)


if __name__ == "__main__":
    out = HERE / "textures/pages-color.png"
    make_spread().save(out, optimize=True)
    print(out, W, H)
