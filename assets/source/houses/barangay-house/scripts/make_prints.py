"""Paint the house's high-resolution wall prints with Pillow and the repository's OFL fonts.

Run with a Python that has Pillow and NumPy, from the repository root:
  python assets/source/houses/barangay-house/scripts/make_prints.py

Writes `../prints/<name>.png`, one per framed print, at the physical proportions of its frame face:
  calendar-nov.png    Trintsera Harbor wall calendar, November 2026 (Nov 1 is a Sunday)
  katibayan.png       Vincent's Katibayan ng Karangalan certificate
  tide-chart.png      Sogod Bay / Trintsera Harbor tide table, curve and moon phases

make_decals.gen_wall_prints packs these into the `wall-prints` atlas (Blender has no Pillow, so the PNGs are kept
beside the scripts). Fonts: tools/fonts (Lora, Alegreya, Caveat, Kalam, Great Vibes; all SIL OFL 1.1).
"""
from __future__ import annotations

import calendar
import datetime as dt
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[4]
FONTS = ROOT / "tools/fonts"
OUT = HERE.parent / "prints"

# Vincent's family name is not set in CONTEXT.md; change it here and in prop/exam-result/paint.py together.
FAMILY = "Dela Cruz"
LONG = 2048  # pixels on the long side of every print


def font(name: str, size: float, weight: str | None = None) -> ImageFont.FreeTypeFont:
    path = {
        "lora": "lora/Lora[wght].ttf", "caveat": "caveat/Caveat[wght].ttf", "kalam": "kalam/Kalam-Regular.ttf",
        "sc": "alegreya/AlegreyaSC-Bold.ttf", "sans": "alegreya/AlegreyaSans-Regular.ttf",
        "sans-bold": "alegreya/AlegreyaSans-Bold.ttf", "script": "greatvibes/GreatVibes-Regular.ttf",
    }[name]
    f = ImageFont.truetype(str(FONTS / path), int(round(size)))
    if weight:
        f.set_variation_by_name(weight)
    return f


def text(d: ImageDraw.ImageDraw, xy, s: str, f, fill, anchor="mm", spacing: float = 0.0, **kw) -> None:
    """Draw text; `spacing` adds tracking in pixels between letters (centred on the anchor)."""
    if not spacing:
        d.text(xy, s, font=f, fill=fill, anchor=anchor, **kw)
        return
    widths = [d.textlength(ch, font=f) for ch in s]
    total = sum(widths) + spacing * (len(s) - 1)
    x = xy[0] - total / 2 if anchor[0] == "m" else xy[0] - total if anchor[0] == "r" else xy[0]
    for ch, w in zip(s, widths):
        d.text((x, xy[1]), ch, font=f, fill=fill, anchor="l" + anchor[1], **kw)
        x += w + spacing


def paper(w: int, h: int, base=(238, 230, 210), seed: int = 1, fibres: float = 1.0) -> Image.Image:
    """Uncoated paper: low-frequency mottling, fine grain and a few fibres."""
    rng = np.random.default_rng(seed)
    low = rng.normal(0, 1, (h // 64 + 2, w // 64 + 2)).astype(np.float32)
    low = np.asarray(Image.fromarray(low).resize((w, h), Image.BICUBIC), dtype=np.float32)
    grain = rng.normal(0, 1, (h, w)).astype(np.float32)
    tone = low * 4.0 + grain * 2.2
    arr = np.clip(np.array(base, np.float32)[None, None, :] + tone[..., None], 0, 255).astype(np.uint8)
    img = Image.fromarray(arr, "RGB")
    d = ImageDraw.Draw(img)
    r = random.Random(seed)
    for _ in range(int(w * h / 9000 * fibres)):
        x, y = r.uniform(0, w), r.uniform(0, h)
        a, L = r.uniform(0, math.pi), r.uniform(6, 22)
        c = tuple(int(v * r.uniform(.90, .97)) for v in base)
        d.line((x, y, x + L * math.cos(a), y + L * math.sin(a)), fill=c, width=1)
    return img


def age(img: Image.Image, seed: int, strength: float = 1.0) -> Image.Image:
    """Edge yellowing, faint foxing and a soft print-to-paper fade."""
    w, h = img.size
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    edge = np.minimum.reduce([xx, yy, w - 1 - xx, h - 1 - yy]) / (0.08 * min(w, h))
    yellow = np.clip(1 - edge, 0, 1) ** 2 * 0.16 * strength
    arr = np.asarray(img, np.float32)
    arr = arr * (1 - yellow[..., None]) + np.array([196, 168, 112], np.float32) * yellow[..., None]
    rng = np.random.default_rng(seed)
    for _ in range(int(14 * strength)):
        cx, cy, rad = rng.uniform(0, w), rng.uniform(0, h), rng.uniform(4, 18)
        spot = np.exp(-(((xx - cx) ** 2 + (yy - cy) ** 2) / (2 * rad * rad))) * rng.uniform(.04, .10)
        arr = arr * (1 - spot[..., None]) + np.array([150, 112, 64], np.float32) * spot[..., None]
    arr = arr * 0.985 + 255 * 0.012
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def ink_bleed(layer: Image.Image, radius: float = 0.6) -> Image.Image:
    return layer.filter(ImageFilter.GaussianBlur(radius))


def hand_ellipse(d: ImageDraw.ImageDraw, cx, cy, rx, ry, fill, width, seed=3, turns=1.15) -> None:
    """A quick pen loop that overshoots its start, like a real circled date."""
    r = random.Random(seed)
    pts = []
    n = 90
    wob = [r.uniform(-.05, .05) for _ in range(6)]
    for i in range(int(n * turns) + 1):
        t = 2 * math.pi * i / n - 0.6
        k = 1 + sum(wob[j] * math.sin((j + 1) * t + j) for j in range(6)) + 0.04 * i / n
        pts.append((cx + rx * k * math.cos(t), cy + ry * k * math.sin(t) - 0.08 * ry * i / n))
    d.line(pts, fill=fill, width=width, joint="curve")


# ---------------------------------------------------------------------------
# Moon and tide model (shared by the calendar and the tide chart)
# ---------------------------------------------------------------------------
SYNODIC = 29.530588853
NEW_MOON_EPOCH = dt.datetime(2000, 1, 6, 18, 14)
PH_TZ = dt.timedelta(hours=8)


def moon_age(t: dt.datetime) -> float:
    return ((t - PH_TZ - NEW_MOON_EPOCH).total_seconds() / 86400.0) % SYNODIC


def phase_days(year: int, month: int) -> dict[int, str]:
    """Local (UTC+8) date of each principal phase in the month: 'new', 'first', 'full', 'last'."""
    out = {}
    names = ("new", "first", "full", "last")
    for day in range(1, calendar.monthrange(year, month)[1] + 1):
        a0 = moon_age(dt.datetime(year, month, day))
        a1 = moon_age(dt.datetime(year, month, day) + dt.timedelta(days=1))
        for k, name in enumerate(names):
            target = k * SYNODIC / 4
            d0 = (a0 - target + SYNODIC / 2) % SYNODIC - SYNODIC / 2
            d1 = (a1 - target + SYNODIC / 2) % SYNODIC - SYNODIC / 2
            if d0 < 0 <= d1:
                out[day] = name
    return out


def tide(t: dt.datetime) -> float:
    """Sea level in metres above MLLW at Trintsera: a mixed semidiurnal tide with a spring-neap cycle."""
    h = (t - dt.datetime(2026, 1, 1)).total_seconds() / 3600.0
    age = moon_age(t)
    spring = 0.78 + 0.22 * math.cos(4 * math.pi * age / SYNODIC)  # largest near new and full moon
    m2 = 0.46 * math.cos(2 * math.pi * h / 12.4206 - 1.1)
    s2 = 0.16 * math.cos(2 * math.pi * h / 12.0 - 0.6)
    k1 = 0.24 * math.cos(2 * math.pi * h / 23.9345 - 2.0)
    o1 = 0.17 * math.cos(2 * math.pi * h / 25.8193 - 0.3)
    return 0.72 + spring * (m2 + s2) + k1 + o1


def extremes(day: dt.date) -> list[tuple[dt.datetime, float, str]]:
    start = dt.datetime(day.year, day.month, day.day)
    step = dt.timedelta(minutes=6)
    samples = [(start + step * i, tide(start + step * i)) for i in range(-1, 241 + 1)]
    out = []
    for (t0, a), (t1, b), (t2, c) in zip(samples, samples[1:], samples[2:]):
        if t1.date() != day:
            continue
        if b > a and b >= c:
            out.append((t1, b, "H"))
        elif b < a and b <= c:
            out.append((t1, b, "L"))
    return out


def moon_icon(d: ImageDraw.ImageDraw, img: Image.Image, cx, cy, r, phase: str, dark, light, ring) -> None:
    """A crisp phase disc: lit part drawn as a mask on a dark disc."""
    s = 4
    size = int(r * 2 * s) + 4
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    c = size / 2
    R = r * s
    if phase == "full":
        md.ellipse((c - R, c - R, c + R, c + R), fill=255)
    elif phase in ("first", "last"):
        md.ellipse((c - R, c - R, c + R, c + R), fill=255)
        if phase == "first":
            md.rectangle((0, 0, c, size), fill=0)
        else:
            md.rectangle((c, 0, size, size), fill=0)
    mask = mask.resize((int(r * 2) + 1, int(r * 2) + 1), Image.LANCZOS)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=dark, outline=ring, width=max(2, int(r * .08)))
    img.paste(light, (int(round(cx - r)), int(round(cy - r))), mask)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=ring, width=max(2, int(r * .08)))


# ---------------------------------------------------------------------------
# Calendar: Trintsera Harbor Boat & Fishing Supply, November 2026
# ---------------------------------------------------------------------------
CALENDAR_ASPECT = 0.22 / 0.36  # the decal face on the main-room wall (width / height)


def seascape(w: int, h: int, seed: int = 11) -> Image.Image:
    """The calendar's printed header picture: dawn over Sogod Bay with a bangka and Leyte's hills."""
    img = Image.new("RGB", (w, h))
    px = np.zeros((h, w, 3), np.float32)
    yy = np.linspace(0, 1, h)[:, None]
    horizon = 0.56
    sky_top, sky_mid, sky_low = np.array([58, 92, 140]), np.array([232, 150, 98]), np.array([252, 214, 150])
    t = np.clip(yy / horizon, 0, 1)
    sky = np.where(t < .6, sky_top + (sky_mid - sky_top) * (t / .6), sky_mid + (sky_low - sky_mid) * ((t - .6) / .4))
    px[:] = sky[:, None, :] if sky.ndim == 2 else sky
    sea_t = np.clip((yy - horizon) / (1 - horizon), 0, 1)
    sea = np.array([214, 150, 108]) * (1 - sea_t) + np.array([28, 70, 98]) * sea_t
    px = np.where((yy > horizon)[..., None], np.broadcast_to(sea[:, None, :], px.shape), px)
    img = Image.fromarray(px.clip(0, 255).astype(np.uint8))
    d = ImageDraw.Draw(img)
    sun = (w * .66, h * horizon)
    d.ellipse((sun[0] - w * .07, sun[1] - w * .07, sun[0] + w * .07, sun[1] + w * .07), fill=(255, 232, 170))
    r = random.Random(seed)
    # Far and near hills (Leyte across the bay)
    for depth, col, amp, base in ((0, (120, 104, 130), .05, horizon - .005), (1, (74, 72, 96), .09, horizon + .002)):
        pts = [(0, h)]
        phase = r.uniform(0, 6)
        for i in range(0, w + 8, 8):
            x = min(i / w, 1.0)
            yv = base - amp * (0.6 + 0.4 * math.sin(x * 5 + phase) * math.sin(x * 2.3 + depth)) * (1 - x) ** (0.4 + depth)
            pts.append((i, yv * h))
        pts.append((w, h))
        d.polygon(pts, fill=col)
    # Sea glitter path under the sun
    for _ in range(420):
        y = r.uniform(horizon + .01, .97) * h
        spread = (y / h - horizon) * w * .55
        x = sun[0] + r.gauss(0, spread * .35)
        L = r.uniform(4, 20) * (y / h)
        d.line((x - L, y, x + L, y), fill=(255, 224, 168), width=max(1, int(2 * y / h)))
    # Sandy shore with coconut palms on the left
    d.polygon([(0, h * .86), (w * .30, h * .90), (w * .46, h), (0, h)], fill=(196, 164, 116))
    d.polygon([(0, h * .90), (w * .26, h * .93), (w * .36, h), (0, h)], fill=(170, 138, 96))
    for bx, top, lean in ((w * .09, h * .28, 0.10), (w * .17, h * .40, -0.04)):
        trunk = [(bx + lean * (h - top) * (1 - k / 20) * k / 20 * 2.2 + 3 * math.sin(k * .7), h * .90 - (h * .90 - top) * k / 20)
                 for k in range(21)]
        d.line(trunk, fill=(64, 46, 34), width=int(w * .016))
        tx, ty = trunk[-1]
        for k in range(9):
            a = -math.pi / 2 + (k - 4) * 0.42 + r.uniform(-.08, .08)
            L = w * r.uniform(.10, .15)
            pts = [(tx, ty)]
            for s in range(1, 9):
                u = s / 8
                pts.append((tx + math.cos(a) * L * u, ty + math.sin(a) * L * u + (L * .55) * u * u))
            d.line(pts, fill=(34, 58, 40), width=int(w * .012))
            for s in range(2, 9):
                u = s / 8
                x0, y0 = tx + math.cos(a) * L * u, ty + math.sin(a) * L * u + (L * .55) * u * u
                d.line((x0, y0, x0 + w * .02 * math.cos(a + 1.2), y0 + w * .02 * math.sin(a + 1.2) + 6), fill=(30, 52, 36), width=3)
    # A bangka with outriggers silhouetted on the glitter
    bx, by, bl = w * .60, h * .74, w * .30
    hull = [(bx - bl / 2, by - 6), (bx + bl / 2, by - 14), (bx + bl * .42, by + 10), (bx - bl * .40, by + 10)]
    d.polygon(hull, fill=(26, 30, 40))
    d.line((bx - bl * .55, by + 18, bx + bl * .55, by + 12), fill=(26, 30, 40), width=5)
    for k in (-.28, .26):
        d.line((bx + bl * k, by - 4, bx + bl * k * 1.25, by + 18), fill=(26, 30, 40), width=4)
    d.line((bx - bl * .05, by - 8, bx - bl * .02, by - h * .16), fill=(26, 30, 40), width=4)
    d.ellipse((bx - bl * .12, by - h * .12, bx - bl * .04, by - h * .06), fill=(26, 30, 40))  # fisherman
    d.polygon([(bx - bl * .13, by - h * .12), (bx - bl * .03, by - h * .12), (bx - bl * .08, by - h * .15)], fill=(26, 30, 40))
    # Gulls
    for gx, gy, gs in ((.30, .18, 1.0), (.38, .24, .7), (.80, .14, .8)):
        x, y, s = gx * w, gy * h, gs * w * .03
        d.line([(x - s, y), (x - s * .4, y - s * .45), (x, y)], fill=(54, 48, 60), width=4, joint="curve")
        d.line([(x, y), (x + s * .4, y - s * .45), (x + s, y)], fill=(54, 48, 60), width=4, joint="curve")
    return img.filter(ImageFilter.GaussianBlur(0.6))


def make_calendar() -> Image.Image:
    H = LONG
    W = int(round(H * CALENDAR_ASPECT))
    img = paper(W, H, (243, 238, 226), seed=21, fibres=.4)
    d = ImageDraw.Draw(img)
    navy, red, ink, grey = (26, 48, 82), (190, 36, 34), (34, 34, 38), (118, 112, 104)
    m = int(W * .045)
    # Printed header picture
    pic = seascape(W - 2 * m, int(H * .30))
    img.paste(pic, (m, int(H * .045)))
    py1 = int(H * .045) + pic.height
    d.rectangle((m, int(H * .045), W - m, py1), outline=(255, 255, 255), width=6)
    # Hanging eyelet and wire binding along the top
    for i in range(23):
        x = m + (W - 2 * m) * (i + .5) / 23
        d.rounded_rectangle((x - 9, 18, x + 9, 58), radius=8, outline=(120, 120, 126), width=5)
    d.ellipse((W / 2 - 26, 6, W / 2 + 26, 58), fill=(250, 248, 242), outline=(110, 110, 116), width=5)
    # Business name band
    y = py1 + int(H * .012)
    d.rectangle((m, y, W - m, y + int(H * .068)), fill=navy)
    text(d, (W / 2, y + H * .024), "TRINTSERA HARBOR", font("sc", H * .036), (248, 236, 206), spacing=6)
    text(d, (W / 2, y + H * .052), "Boat & Fishing Supply  ·  Sogod Bay, Southern Leyte", font("sans", H * .017), (210, 220, 232))
    y += int(H * .068)
    d.rectangle((m, y, W - m, y + 8), fill=(206, 160, 64))
    # Month title
    y += int(H * .052)
    text(d, (W / 2, y), "NOVEMBER", font("lora", H * .066, "Bold"), red, spacing=10)
    text(d, (W / 2, y + H * .046), "Nobyembre  2026", font("lora", H * .024, "SemiBold"), navy)
    # Weekday header (Filipino)
    gx0, gx1 = m + 6, W - m - 6
    cw = (gx1 - gx0) / 7
    y += int(H * .074)
    d.rectangle((gx0, y, gx1, y + int(H * .034)), fill=navy)
    for i, name in enumerate(("LIN", "LUN", "MAR", "MIY", "HUW", "BIY", "SAB")):
        text(d, (gx0 + cw * (i + .5), y + H * .017), name, font("sans-bold", H * .019),
             (255, 160, 150) if i == 0 else (240, 240, 236))
    y += int(H * .034)
    first_col = (calendar.weekday(2026, 11, 1) + 1) % 7  # Sunday-first columns
    assert first_col == 0, "November 1, 2026 is a Sunday"
    days = calendar.monthrange(2026, 11)[1]
    rows = math.ceil((first_col + days) / 7)
    gy1 = int(H * .925)
    rh = (gy1 - y) / rows
    holidays = {1: "All Saints' Day", 2: "All Souls' Day", 30: "Bonifacio Day"}
    phases = phase_days(2026, 11)
    num = font("lora", rh * .40, "SemiBold")
    small = font("sans-bold", rh * .15)
    for k in range(rows + 1):
        d.line((gx0, y + rh * k, gx1, y + rh * k), fill=(186, 178, 164), width=3)
    for k in range(8):
        d.line((gx0 + cw * k, y, gx0 + cw * k, gy1), fill=(186, 178, 164), width=3)
    for day in range(1, days + 1):
        idx = first_col + day - 1
        r_, c_ = divmod(idx, 7)
        x0, y0 = gx0 + cw * c_, y + rh * r_
        red_day = c_ == 0 or day in holidays
        if day in holidays:
            d.rectangle((x0 + 3, y0 + 3, x0 + cw - 2, y0 + rh - 2), fill=(248, 226, 218))
        text(d, (x0 + cw * .12, y0 + rh * .10), str(day), num, red if red_day else ink, anchor="lt")
        if day in holidays:
            lines = holidays[day].split(" ", 1)
            for j, part in enumerate(lines):
                text(d, (x0 + cw * .5, y0 + rh * (.66 + .17 * j)), part, small, red)
        if day in phases:
            moon_icon(d, img, x0 + cw * .80, y0 + rh * .20, rh * .10, phases[day], (52, 60, 78), (246, 236, 196), (52, 60, 78))
    for c_ in range(first_col + days, rows * 7):
        r_, cc = divmod(c_, 7)
        d.rectangle((gx0 + cw * cc + 3, y + rh * r_ + 3, gx0 + cw * (cc + 1) - 2, y + rh * (r_ + 1) - 2), fill=(232, 226, 212))
    # Handwritten marks in ballpoint: the fiesta circled, the fuel bill noted
    pen = Image.new("RGBA", img.size, (0, 0, 0, 0))
    pd = ImageDraw.Draw(pen)
    blue = (28, 44, 150, 235)
    fx, fy = gx0 + cw * 0.5, y + rh * 2.33  # Nov 15 (Sunday)
    hand_ellipse(pd, fx - cw * .17, fy - rh * .1, cw * .34, rh * .36, blue, 7, seed=5)
    text(pd, (fx + cw * .05, fy + rh * .36), "Pista!", font("caveat", rh * .26, "Bold"), blue)
    bx_, by_ = gx0 + cw * 5.5, y + rh * 1.62  # Nov 13
    text(pd, (bx_, by_), "gasolina", font("caveat", rh * .20, "Bold"), blue)
    pd.line((bx_ - cw * .34, by_ + rh * .12, bx_ + cw * .36, by_ + rh * .10), fill=blue, width=4)
    for k in range(9):  # tally of trips, last week
        xx = gx0 + cw * 3.18 + k * cw * .07 + (cw * .03 if k >= 5 else 0)
        if k == 4:
            pd.line((gx0 + cw * 3.12, y + rh * 3.82, gx0 + cw * 3.50, y + rh * 3.58), fill=blue, width=4)
        elif k < 8:
            pd.line((xx, y + rh * 3.56, xx + 4, y + rh * 3.86), fill=blue, width=4)
    pen = ink_bleed(pen, .7)
    img.paste(pen, (0, 0), pen)
    # Footer
    text(d, (W / 2, H * .948), "Salamat sa inyong pagtangkilik!", font("lora", H * .018, "SemiBold"), navy)
    text(d, (W / 2, H * .970), "Nets · Hooks · Engine oil · Gasolina · Ice    ☎ 0917 555 0142", font("sans", H * .0135), grey)
    return age(img, 22, .7)


# ---------------------------------------------------------------------------
# Katibayan ng Karangalan
# ---------------------------------------------------------------------------
CERT_ASPECT = (0.32 - 2 * 0.026) / (0.25 - 2 * 0.026)


def seal(size: int, rim=(170, 128, 42), body=(214, 172, 74), deep=(126, 88, 22)) -> Image.Image:
    """An original embossed school seal: sunburst rim, laurel ring, a bangka and waves in the centre."""
    s = size * 3
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c = s / 2
    pts = []
    for k in range(96):
        a = 2 * math.pi * k / 96
        R = c * (0.98 if k % 2 == 0 else 0.90)
        pts.append((c + R * math.cos(a), c + R * math.sin(a)))
    d.polygon(pts, fill=rim)
    d.ellipse((c * .12, c * .12, s - c * .12, s - c * .12), fill=body, outline=deep, width=int(s * .012))
    d.ellipse((c * .40, c * .40, s - c * .40, s - c * .40), fill=(236, 206, 128), outline=deep, width=int(s * .010))
    f = font("sc", s * .085)
    words = "MATAAS NA PAARALAN NG TRINTSERA  •  1962  •"
    n = len(words)
    for i, ch in enumerate(words):
        a = -math.pi / 2 + 2 * math.pi * (i / n)
        R = c * .74
        glyph = Image.new("RGBA", (int(s * .12), int(s * .12)), (0, 0, 0, 0))
        ImageDraw.Draw(glyph).text((glyph.width / 2, glyph.height / 2), ch, font=f, fill=deep, anchor="mm")
        glyph = glyph.rotate(-math.degrees(a) - 90, resample=Image.BICUBIC)
        img.alpha_composite(glyph, (int(c + R * math.cos(a) - glyph.width / 2), int(c + R * math.sin(a) - glyph.height / 2)))
    # Centre motif: sun, waves, bangka
    d.pieslice((c - c * .26, c - c * .22, c + c * .26, c + c * .30), 180, 360, fill=(246, 222, 150), outline=deep, width=int(s * .006))
    for k in range(9):
        a = math.pi + math.pi * (k + .5) / 9
        d.line((c + c * .30 * math.cos(a), c + .04 * c + c * .30 * math.sin(a), c + c * .38 * math.cos(a), c + .04 * c + c * .38 * math.sin(a)),
               fill=deep, width=int(s * .008))
    d.polygon([(c - c * .30, c + c * .05), (c + c * .30, c + c * .03), (c + c * .22, c + c * .14), (c - c * .22, c + c * .14)], fill=deep)
    for k in range(3):
        yv = c + c * (.20 + k * .08)
        d.line([(c - c * .38 + j * c * .095, yv + (c * .025 if j % 2 else 0)) for j in range(9)], fill=deep, width=int(s * .010), joint="curve")
    return img.resize((size, size), Image.LANCZOS)


def ribbon_seal(size: int) -> Image.Image:
    s = size
    img = Image.new("RGBA", (s, int(s * 1.45)), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for dx, col in ((-.16, (150, 26, 30)), (.16, (176, 34, 38))):
        cx = s / 2 + dx * s
        d.polygon([(cx - s * .12, s * .5), (cx + s * .12, s * .5), (cx + s * .13 + dx * s * .3, s * 1.42),
                   (cx + dx * s * .15, s * 1.30), (cx - s * .13 + dx * s * .3, s * 1.42)], fill=col)
    img.alpha_composite(seal(s), (0, 0))
    return img


def flourish(d: ImageDraw.ImageDraw, cx, cy, w, col, width, flip=1) -> None:
    """A symmetrical engraved scroll under a heading."""
    for side in (-1, 1):
        pts = []
        for k in range(60):
            u = k / 59
            x = cx + side * w * u
            y = cy + flip * math.sin(u * math.pi * 2.2) * w * .035 * (1 - u)
            pts.append((x, y))
        d.line(pts, fill=col, width=width, joint="curve")
        ex, ey = pts[-1]
        d.ellipse((ex - width * 2, ey - width * 2, ex + width * 2, ey + width * 2), fill=col)
    d.polygon([(cx, cy - width * 4), (cx + width * 4, cy), (cx, cy + width * 4), (cx - width * 4, cy)], fill=col)


def guilloche_border(img: Image.Image, box, col, seed=0) -> None:
    d = ImageDraw.Draw(img)
    x0, y0, x1, y1 = box
    for k in range(4):
        pts = []
        per = 2 * ((x1 - x0) + (y1 - y0))
        for i in range(0, int(per), 3):
            t = i
            if t < x1 - x0:
                px_, py_, nx, ny = x0 + t, y0, 0, -1
            elif t < (x1 - x0) + (y1 - y0):
                px_, py_, nx, ny = x1, y0 + t - (x1 - x0), 1, 0
            elif t < 2 * (x1 - x0) + (y1 - y0):
                px_, py_, nx, ny = x1 - (t - (x1 - x0) - (y1 - y0)), y1, 0, 1
            else:
                px_, py_, nx, ny = x0, y1 - (t - 2 * (x1 - x0) - (y1 - y0)), -1, 0
            off = 10 * math.sin(t / 22 + k * math.pi / 2) + 4 * math.sin(t / 7 + k)
            pts.append((px_ + nx * off, py_ + ny * off))
        d.line(pts + pts[:1], fill=col, width=2)


def make_certificate() -> Image.Image:
    W = LONG
    H = int(round(W / CERT_ASPECT))
    img = paper(W, H, (246, 240, 222), seed=31, fibres=.25)
    d = ImageDraw.Draw(img)
    navy, gold, deep_gold, ink, red = (22, 40, 78), (184, 140, 50), (138, 98, 26), (40, 36, 32), (150, 30, 32)
    m = int(H * .035)
    d.rectangle((m, m, W - m, H - m), outline=navy, width=int(H * .016))
    d.rectangle((m + H * .026, m + H * .026, W - m - H * .026, H - m - H * .026), outline=gold, width=6)
    guilloche_border(img, (int(m + H * .045), int(m + H * .045), int(W - m - H * .045), int(H - m - H * .045)), (196, 170, 110))
    d.rectangle((m + H * .062, m + H * .062, W - m - H * .062, H - m - H * .062), outline=gold, width=3)
    # Corner ornaments
    for sx, sy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        cx = m + H * .062 if sx > 0 else W - m - H * .062
        cy = m + H * .062 if sy > 0 else H - m - H * .062
        for k in range(3):
            R = H * (.05 + .025 * k)
            box = (cx - R, cy - R, cx + R, cy + R)
            start = {(1, 1): 0, (-1, 1): 90, (-1, -1): 180, (1, -1): 270}[(sx, sy)]
            d.arc(box, start, start + 90, fill=gold, width=4)
        d.ellipse((cx + sx * H * .025 - 12, cy + sy * H * .025 - 12, cx + sx * H * .025 + 12, cy + sy * H * .025 + 12), fill=navy)
    # Header with seal
    sz = int(H * .16)
    st = seal(sz)
    img.paste(st, (int(W / 2 - sz / 2), int(H * .068)), st)
    text(d, (W / 2, H * .262), "Republika ng Pilipinas", font("lora", H * .026, "SemiBold"), ink)
    text(d, (W / 2, H * .294), "MATAAS NA PAARALANG PAMBANSA NG TRINTSERA", font("sc", H * .028), navy, spacing=2)
    text(d, (W / 2, H * .322), "Malitbog, Timog Leyte", font("lora", H * .022), ink)
    text(d, (W / 2, H * .405), "Katibayan ng Karangalan", font("script", H * .105), deep_gold)
    flourish(d, W / 2, H * .462, W * .22, gold, 5)
    text(d, (W / 2, H * .505), "ay iginagawad kay", font("lora", H * .026), ink)
    text(d, (W / 2, H * .562), f"VINCENT {FAMILY.upper()}", font("sc", H * .062), navy, spacing=4)
    d.line((W * .27, H * .598, W * .73, H * .598), fill=gold, width=4)
    body = ("bilang pagkilala sa kanyang natatanging kahusayan sa Matematika at Agham,",
            "at sa kanyang pagtatapos na May Mataas na Karangalan (With High Honors)",
            "sa Taong Panuruan 2019–2020.")
    for i, line in enumerate(body):
        text(d, (W / 2, H * (.632 + .034 * i)), line, font("lora", H * .025), ink)
    text(d, (W / 2, H * .745), "Ibinigay ngayong ika-15 ng Hulyo, 2020, sa Trintsera, Malitbog, Timog Leyte.",
         font("lora", H * .021), (88, 80, 70))
    # Signatures
    for cx, name, role, sig in ((W * .30, "GNG. ROSARIO B. ABELLA", "Tagapayo", "R. Abella"),
                                (W * .70, "G. ERNESTO M. VILLANUEVA", "Punong-guro", "E. Villanueva")):
        d.line((cx - W * .13, H * .835, cx + W * .13, H * .835), fill=ink, width=3)
        text(d, (cx, H * .855), name, font("sans-bold", H * .021), ink)
        text(d, (cx, H * .877), role, font("lora", H * .019), (90, 84, 76))
        pen = Image.new("RGBA", img.size, (0, 0, 0, 0))
        text(ImageDraw.Draw(pen), (cx + W * .01, H * .812), sig, font("script", H * .062), (24, 36, 120, 230))
        img.paste(ink_bleed(pen, .6), (0, 0), ink_bleed(pen, .6))
    rs = ribbon_seal(int(H * .13))
    img.paste(rs, (int(W * .085), int(H * .655)), rs)
    return age(img, 32, .6)


# ---------------------------------------------------------------------------
# Tide chart
# ---------------------------------------------------------------------------
def make_tide_chart() -> Image.Image:
    W = H = LONG
    img = paper(W, H, (238, 232, 214), seed=41, fibres=.6)
    d = ImageDraw.Draw(img)
    navy, teal, ink, grey, red, sand = (20, 46, 76), (32, 112, 132), (30, 32, 36), (112, 108, 100), (178, 52, 40), (214, 190, 140)
    m = int(W * .035)
    d.rectangle((m, m, W - m, H - m), outline=navy, width=14)
    # Header band
    d.rectangle((m, m, W - m, m + H * .118), fill=navy)
    text(d, (W * .44, m + H * .046), "TRINTSERA TIDES", font("sc", H * .058), (246, 236, 210), spacing=8)
    text(d, (W * .44, m + H * .093), "Talaan ng Taog at Hunas  ·  Sogod Bay · Trintsera Harbor  ·  Nobyembre 2026",
         font("sans", H * .021), (186, 210, 224))
    # Compass rose
    cx, cy, R = W - m - H * .072, m + H * .059, H * .045
    d.ellipse((cx - R, cy - R, cx + R, cy + R), outline=(222, 188, 108), width=5)
    for k in range(8):
        a = k * math.pi / 4 - math.pi / 2
        L = R * (1.0 if k % 2 == 0 else .6)
        d.polygon([(cx + L * math.cos(a), cy + L * math.sin(a)), (cx + R * .16 * math.cos(a + math.pi / 2), cy + R * .16 * math.sin(a + math.pi / 2)),
                   (cx, cy), (cx + R * .16 * math.cos(a - math.pi / 2), cy + R * .16 * math.sin(a - math.pi / 2))],
                  fill=(222, 188, 108) if k % 2 == 0 else (160, 178, 196))
    text(d, (cx, cy - R - H * .012), "N", font("sans-bold", H * .018), (222, 188, 108))
    # Tide curve: three days around the full moon of the month
    phases = phase_days(2026, 11)
    full = next(day for day, p in phases.items() if p == "full")
    start = dt.datetime(2026, 11, full - 1)
    px0, px1, py0, py1 = m + W * .09, W - m - W * .03, m + H * .165, m + H * .40
    lo_h, hi_h = -0.3, 1.8
    def to_xy(t, hgt):
        return (px0 + (px1 - px0) * (t - start).total_seconds() / (72 * 3600), py1 - (py1 - py0) * (hgt - lo_h) / (hi_h - lo_h))
    d.rectangle((px0, py0, px1, py1), fill=(244, 240, 228))
    for hv in np.arange(-0.2, 1.81, 0.2):
        y = to_xy(start, hv)[1]
        d.line((px0, y, px1, y), fill=(206, 200, 186) if abs(hv * 5 % 1) > .01 else (186, 180, 166), width=2)
        if abs(round(hv * 5) - hv * 5) < 1e-6 and round(hv * 5) % 2 == 0:
            text(d, (px0 - 12, y), f"{hv:+.1f}", font("sans", H * .017), grey, anchor="rm")
    text(d, (px0 - W * .055, (py0 + py1) / 2), "m", font("sans-bold", H * .02), grey)
    for hr in range(0, 73, 3):
        x = to_xy(start + dt.timedelta(hours=hr), 0)[0]
        d.line((x, py0, x, py1), fill=(216, 210, 196) if hr % 12 else (170, 164, 150), width=2 if hr % 12 else 3)
        if hr % 6 == 0:
            text(d, (x, py1 + 18), f"{hr % 24:02d}", font("sans", H * .016), grey)
    for k in range(3):
        day = start + dt.timedelta(days=k)
        x = to_xy(day + dt.timedelta(hours=12), 0)[0]
        text(d, (x, py1 + H * .035), day.strftime("%a %d Nob").replace("Sun", "Lin").replace("Mon", "Lun").replace("Tue", "Mar")
             .replace("Wed", "Miy").replace("Thu", "Huw").replace("Fri", "Biy").replace("Sat", "Sab"), font("sans-bold", H * .018), navy)
    curve = [to_xy(start + dt.timedelta(minutes=10 * i), tide(start + dt.timedelta(minutes=10 * i))) for i in range(72 * 6 + 1)]
    d.polygon(curve + [(px1, py1), (px0, py1)], fill=(170, 210, 216))
    d.line(curve, fill=teal, width=6, joint="curve")
    zero = to_xy(start, 0)[1]
    d.line((px0, zero, px1, zero), fill=(90, 110, 120), width=3)
    for k in range(3):
        for t, hv, kind in extremes((start + dt.timedelta(days=k)).date()):
            x, y = to_xy(t, hv)
            d.ellipse((x - 9, y - 9, x + 9, y + 9), fill=red if kind == "H" else navy)
            text(d, (x, y + (-34 if kind == "H" else 34)), f"{t:%H:%M}  {hv:.2f}", font("sans-bold", H * .015),
                 red if kind == "H" else navy)
    d.rectangle((px0, py0, px1, py1), outline=navy, width=4)
    text(d, (px0, py0 - 22), f"Kurba ng taog — kabilugan ng buwan, {full} Nobyembre", font("lora", H * .019, "SemiBold"), navy, anchor="lb")
    # Tide table
    ty0 = m + H * .455
    cols = ("PETSA", "TAOG", "HUNAS", "TAOG", "HUNAS", "BUWAN")
    cx_ = [m + W * f for f in (.03, .18, .34, .50, .66, .82)]
    d.rectangle((m + W * .02, ty0, W - m - W * .02, ty0 + H * .036), fill=teal)
    for x, name in zip(cx_, cols):
        text(d, (x, ty0 + H * .018), name, font("sans-bold", H * .019), (244, 244, 238), anchor="lm")
    rows = range(1, 11)
    rh = H * .026
    body = font("sans", H * .019)
    bold = font("sans-bold", H * .019)
    for i, day in enumerate(rows):
        y = ty0 + H * .036 + rh * (i + .5)
        date = dt.date(2026, 11, day)
        if i % 2 == 0:
            d.rectangle((m + W * .02, y - rh / 2, W - m - W * .02, y + rh / 2), fill=(228, 220, 198))
        wd = ("Lun", "Mar", "Miy", "Huw", "Biy", "Sab", "Lin")[date.weekday()]
        text(d, (cx_[0], y), f"{day:>2}  {wd}", bold, red if date.weekday() == 6 else ink, anchor="lm")
        ex = extremes(date)
        highs = [e for e in ex if e[2] == "H"]
        lows = [e for e in ex if e[2] == "L"]
        for col, e in ((1, highs[0] if highs else None), (2, lows[0] if lows else None),
                       (3, highs[1] if len(highs) > 1 else None), (4, lows[1] if len(lows) > 1 else None)):
            text(d, (cx_[col], y), f"{e[0]:%H:%M}  {e[1]:.2f} m" if e else "—", body, ink, anchor="lm")
        if day in phases:
            moon_icon(d, img, cx_[5] + W * .045, y, rh * .36, phases[day], (40, 48, 64), (246, 236, 196), (40, 48, 64))
    ty1 = ty0 + H * .036 + rh * len(rows)
    d.rectangle((m + W * .02, ty0, W - m - W * .02, ty1), outline=teal, width=3)
    # Moon phase legend
    ly = ty1 + H * .042
    text(d, (W / 2, ly - H * .018), "MGA YUGTO NG BUWAN", font("sc", H * .024), navy, spacing=4)
    order = ("new", "first", "full", "last")
    labels = {"new": "Bagong Buwan", "first": "Unang Kwarter", "full": "Kabilugan", "last": "Huling Kwarter"}
    when = {p: dday for dday, p in phases.items()}
    for k, p in enumerate(order):
        x = W * (.18 + .213 * k)
        moon_icon(d, img, x, ly + H * .030, H * .026, p, (36, 44, 62), (246, 236, 196), (36, 44, 62))
        text(d, (x, ly + H * .072), labels[p], font("sans-bold", H * .018), ink)
        text(d, (x, ly + H * .091), f"{when[p]} Nob" if p in when else "—", font("sans", H * .017), grey)
    text(d, (W / 2, H - m - H * .014), "Ang oras ay PST (UTC+8) · taas mula sa pinakamababang hunas · Ingat sa dagat!",
         font("lora", H * .017), grey)
    # Tack pins
    for px_, py_ in ((m + 26, m + 26), (W - m - 26, m + 26), (m + 26, H - m - 26), (W - m - 26, H - m - 26)):
        d.ellipse((px_ - 16, py_ - 16, px_ + 16, py_ + 16), fill=(176, 50, 40), outline=(96, 24, 20), width=3)
        d.ellipse((px_ - 6, py_ - 9, px_ + 2, py_ - 2), fill=(236, 150, 136))
    return age(img, 42, 1.0)


PRINTS = {"calendar-nov": make_calendar, "katibayan": make_certificate, "tide-chart": make_tide_chart}


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    for name, make in PRINTS.items():
        img = make()
        img.save(OUT / f"{name}.png", optimize=True)
        print(name, img.size)
