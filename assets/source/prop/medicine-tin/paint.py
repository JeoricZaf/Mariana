"""Paint the butter-cookie tin Maria keeps Papa's medicine receipts in (bedroom nightstand, Days 2-5).

  python assets/source/prop/medicine-tin/paint.py

Writes textures/tin-color.png, one 2048 px atlas. model.py maps its parts onto the same pixel REGIONS.
The tin and its brand are original; the pharmacy and every receipt are fictional.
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

S = 2048
# Pixel boxes (left, top, right, bottom); model.py uses the same numbers.
REGIONS = {
    "side": (0, 0, 2048, 300), "lid_side": (0, 300, 2048, 380), "lid_top": (0, 384, 1024, 1408),
    "pile": (1024, 384, 1536, 896), "receipts": (1536, 384, 2048, 1408), "blister": (1024, 896, 1536, 1152),
    "bottle": (1024, 1152, 1536, 1408), "rx": (0, 1408, 512, 1920), "inside": (512, 1408, 1024, 1920),
}
BLUE, DEEP, GOLD, CREAM = (30, 62, 140), (18, 36, 86), (206, 168, 82), (244, 234, 206)


def worn_metal(img: Image.Image, seed: int, rust: float = 1.0) -> Image.Image:
    """Scuffs from years of hands, a few rust freckles and a dull sheen."""
    r = random.Random(seed)
    d = ImageDraw.Draw(img)
    w, h = img.size
    for _ in range(int(w * h / 2600)):
        x, y = r.uniform(0, w), r.uniform(0, h)
        a, length = r.uniform(-.4, .4), r.uniform(6, 40)
        c = (205, 205, 210) if r.random() < .7 else (120, 120, 126)
        d.line((x, y, x + length * math.cos(a), y + length * math.sin(a)), fill=c, width=1)
    for _ in range(int(w * h / 26000 * rust)):
        x, y, rad = r.uniform(0, w), r.uniform(0, h), r.uniform(1.5, 5)
        d.ellipse((x - rad, y - rad, x + rad, y + rad), fill=(120, 72, 38))
    arr = np.asarray(img, np.float32)
    rng = np.random.default_rng(seed)
    arr += rng.normal(0, 3.0, arr.shape[:2])[..., None]
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def scroll_border(d, x0, x1, y, col, scale):
    """A repeating gold scroll: a line with little curls, like printed tin piping."""
    d.line((x0, y, x1, y), fill=col, width=max(2, int(scale * .08)))
    step = scale * 1.4
    x = x0
    while x < x1:
        d.arc((x, y - scale * .45, x + scale * .7, y + scale * .25), 200, 340, fill=col, width=max(2, int(scale * .07)))
        d.ellipse((x + scale * .62, y - scale * .12, x + scale * .78, y + scale * .04), fill=col)
        x += step


def hut_scene(w: int, h: int, seed: int) -> Image.Image:
    """A painted nipa hut under a coconut palm by the sea, in the tin's printed-enamel style."""
    img = Image.new("RGB", (w, h), (246, 222, 170))
    d = ImageDraw.Draw(img)
    for y in range(int(h * .62)):
        t = y / (h * .62)
        d.line((0, y, w, y), fill=(int(250 - 40 * t), int(206 - 30 * t), int(150 + 40 * t)))
    d.ellipse((w * .62, h * .18, w * .82, h * .38), fill=(252, 236, 180))
    d.rectangle((0, h * .55, w, h * .72), fill=(52, 104, 156))
    for k in range(6):
        y = h * (.58 + .025 * k)
        d.line((w * (.05 + .1 * k), y, w * (.25 + .1 * k), y), fill=(150, 190, 214), width=3)
    d.polygon([(0, h * .70), (w, h * .66), (w, h), (0, h)], fill=(226, 196, 132))
    hx, hy = w * .18, h * .70
    d.rectangle((hx, hy - h * .17, hx + w * .26, hy), fill=(150, 104, 58))
    d.polygon([(hx - w * .04, hy - h * .16), (hx + w * .13, hy - h * .36), (hx + w * .30, hy - h * .16)], fill=(186, 150, 82))
    for k in range(9):
        d.line((hx - w * .03 + k * w * .036, hy - h * .165, hx + w * .13, hy - h * .35), fill=(160, 124, 62), width=2)
    d.rectangle((hx + w * .09, hy - h * .11, hx + w * .15, hy), fill=(86, 56, 30))
    for k in range(4):
        d.line((hx + w * .02 + k * w * .02, hy, hx + w * .02 + k * w * .02, hy + h * .05), fill=(110, 76, 40), width=3)
    px, py = w * .70, h * .74
    pts = [(px + math.sin(t * 2.2) * w * .04 - t * w * .03, py - t * h * .52) for t in np.linspace(0, 1, 12)]
    d.line(pts, fill=(112, 82, 52), width=max(3, int(w * .018)))
    top = pts[-1]
    for a in range(0, 360, 40):
        rad = math.radians(a)
        tip = (top[0] + math.cos(rad) * w * .17, top[1] + math.sin(rad) * h * .10 + h * .05)
        d.line((top, ((top[0] + tip[0]) / 2, min(top[1], tip[1]) - h * .03), tip), fill=(40, 110, 64), width=max(3, int(w * .014)))
    d.ellipse((top[0] - w * .02, top[1] - h * .005, top[0] + w * .02, top[1] + h * .04), fill=(96, 72, 34))
    return img.filter(ImageFilter.GaussianBlur(.6))


def side_band() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["side"]
    w, h = x1 - x0, y1 - y0
    img = Image.new("RGB", (w, h), BLUE)
    d = ImageDraw.Draw(img)
    for y in range(h):  # printed-enamel sheen
        t = abs(y / h - .45)
        d.line((0, y, w, y), fill=tuple(int(c * (1.06 - .25 * t)) for c in BLUE))
    scroll_border(d, 0, w, h * .10, GOLD, 34)
    scroll_border(d, 0, w, h * .90, GOLD, 34)
    # Four panels around the tin: the small print, the brand (front), a plate of cookies and the hut picture.
    pw = w / 4
    for k in (1, 2, 3, 0):
        cx = pw * (k + .5)
        d.rounded_rectangle((cx - pw * .44, h * .20, cx + pw * .44, h * .80), radius=24, outline=GOLD, width=5)
        if k == 1:
            mp.text(d, (cx, h * .42), "Casa Leyte", mp.font("script", h * .26), CREAM)
            mp.text(d, (cx, h * .66), "BUTTER COOKIES", mp.font("sc", h * .10), GOLD, spacing=6)
        elif k == 2:
            d.ellipse((cx - pw * .30, h * .30, cx + pw * .30, h * .74), fill=(236, 236, 240), outline=GOLD, width=4)
            for j, (dx, dy) in enumerate(((-.14, -.02), (.0, .05), (.14, -.03), (-.06, .13), (.08, .12))):
                rx = pw * .07
                c = (214, 170, 96) if j % 2 else (196, 142, 70)
                d.ellipse((cx + dx * pw - rx, h * (.50 + dy) - rx * .55, cx + dx * pw + rx, h * (.50 + dy) + rx * .55), fill=c)
                d.ellipse((cx + dx * pw - rx * .45, h * (.50 + dy) - rx * .25, cx + dx * pw + rx * .45, h * (.50 + dy) + rx * .25),
                          outline=(160, 110, 50), width=3)
        elif k == 3:
            scene = hut_scene(int(pw * .82), int(h * .54), 7)
            img.paste(scene, (int(cx - scene.width / 2), int(h * .23)))
        else:
            mp.text(d, (cx, h * .34), "Danish-style butter cookies", mp.font("lora", h * .065, "Medium"), CREAM)
            mp.text(d, (cx, h * .47), "Baked in Tacloban City", mp.font("sans", h * .055), (196, 206, 230))
            mp.text(d, (cx, h * .60), "NET WT. 454 g", mp.font("sans-bold", h * .07), GOLD)
            mp.text(d, (cx, h * .71), "Keep in a cool, dry place.", mp.font("sans", h * .045), (176, 188, 220))
    return worn_metal(img, 3)


def lid_side() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["lid_side"]
    w, h = x1 - x0, y1 - y0
    img = Image.new("RGB", (w, h), DEEP)
    d = ImageDraw.Draw(img)
    d.line((0, h * .18, w, h * .18), fill=GOLD, width=4)
    d.line((0, h * .82, w, h * .82), fill=GOLD, width=4)
    x = 20
    f = mp.font("sc", h * .40)
    while x < w:
        mp.text(d, (x, h * .52), "CASA LEYTE  ·  BUTTER COOKIES  ·  ", f, GOLD, anchor="lm")
        x += d.textlength("CASA LEYTE  ·  BUTTER COOKIES  ·  ", font=f)
    return worn_metal(img, 4, rust=2.5)


def lid_top() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["lid_top"]
    s = x1 - x0
    img = Image.new("RGB", (s, s), BLUE)
    d = ImageDraw.Draw(img)
    c = s / 2
    for r_, col, wdt in ((.49, GOLD, 10), (.455, GOLD, 4), (.40, GOLD, 6)):
        d.ellipse((c - s * r_, c - s * r_, c + s * r_, c + s * r_), outline=col, width=wdt)
    for k in range(48):  # beaded ring
        a = 2 * math.pi * k / 48
        x, y = c + s * .428 * math.cos(a), c + s * .428 * math.sin(a)
        d.ellipse((x - 6, y - 6, x + 6, y + 6), fill=GOLD)
    cameo = int(s * .56)
    scene = hut_scene(cameo, int(cameo * .74), 9)
    mask = Image.new("L", scene.size, 0)
    ImageDraw.Draw(mask).ellipse((0, 0, scene.width - 1, scene.height - 1), fill=255)
    img.paste(scene, (int(c - scene.width / 2), int(s * .20)), mask)
    d.ellipse((c - scene.width / 2, s * .20, c + scene.width / 2, s * .20 + scene.height), outline=GOLD, width=8)
    mp.text(d, (c, s * .70), "Casa Leyte", mp.font("script", s * .12), CREAM)
    mp.text(d, (c, s * .80), "BUTTER COOKIES", mp.font("sc", s * .05), GOLD, spacing=8)
    img = worn_metal(img, 5, rust=.35)
    # Maria's masking tape label, stuck on at an angle once the tin stopped holding biscuits.
    tape = Image.new("RGBA", (int(s * .66), int(s * .10)), (226, 208, 160, 255))
    td = ImageDraw.Draw(tape)
    r = random.Random(6)
    for x in range(0, tape.width, 3):
        if x < 14 or x > tape.width - 14:
            td.line((x, 0, x, r.randint(0, 8)), fill=(0, 0, 0, 0))
            td.line((x, tape.height - r.randint(0, 8), x, tape.height), fill=(0, 0, 0, 0))
    for _ in range(400):
        x, y = r.uniform(0, tape.width), r.uniform(0, tape.height)
        td.point((x, y), fill=(206, 186, 138, 255))
    ink = (24, 34, 120, 255)
    mp.text(td, (tape.width / 2, tape.height * .52), "RESIBO UG TAMBAL — Pa", mp.font("caveat", tape.height * .56, "Bold"), ink)
    tape = tape.rotate(-11, expand=True, resample=Image.BICUBIC)
    img.paste(tape, (int(c - tape.width / 2), int(s * .80 - tape.height / 2)), tape)
    # Everything outside the lid's circle stays tin-blue so edge filtering never shows black.
    return img


def thermal_receipt(w: int, h: int, seed: int, lines, total: str, fade: float) -> Image.Image:
    img = mp.paper(w, h, (240, 238, 230), seed=seed, fibres=.1)
    d = ImageDraw.Draw(img)
    ink = tuple(int(60 + 120 * fade) for _ in range(3))
    f = mp.font("sans", h * .045)
    mp.text(d, (w / 2, h * .07), "BOTIKA SAN ROQUE", mp.font("sans-bold", h * .06), ink)
    mp.text(d, (w / 2, h * .13), "Purok 2, Trintsera, So. Leyte", f, ink)
    d.line((w * .06, h * .18, w * .94, h * .18), fill=ink, width=2)
    y = h * .25
    for name, price in lines:
        mp.text(d, (w * .07, y), name, f, ink, anchor="lm")
        mp.text(d, (w * .93, y), price, f, ink, anchor="rm")
        y += h * .075
    d.line((w * .06, y, w * .94, y), fill=ink, width=2)
    mp.text(d, (w * .07, y + h * .06), "TOTAL", mp.font("sans-bold", h * .055), ink, anchor="lm")
    mp.text(d, (w * .93, y + h * .06), total, mp.font("sans-bold", h * .055), ink, anchor="rm")
    mp.text(d, (w / 2, h * .92), "Salamat po! Get well soon.", f, ink)
    return mp.age(img, seed + 1, .9)


RECEIPTS = [
    ([("Losartan 50 mg x30", "390.00"), ("Amlodipine 5 mg x30", "255.00"), ("Furosemide 40 mg x10", "88.00")], "733.00"),
    ([("Metformin 500 mg x60", "312.00"), ("Glucose strips x25", "650.00"), ("Lancets x25", "95.00")], "1,057.00"),
    ([("Clopidogrel 75 mg x30", "540.00"), ("Atorvastatin 20 mg x30", "420.00"), ("Syringe 3cc x10", "70.00")], "1,030.00"),
    ([("Losartan 50 mg x30", "390.00"), ("Paracetamol 500 mg x20", "60.00"), ("Oral rehydration x4", "48.00")], "498.00"),
]


def receipts() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["receipts"]
    w, h = x1 - x0, y1 - y0
    img = Image.new("RGB", (w, h), (238, 236, 228))
    rh = h // 4
    for k, (lines, total) in enumerate(RECEIPTS):
        img.paste(thermal_receipt(w, rh, 30 + k, lines, total, .15 + .2 * k), (0, k * rh))
    return img


def pile() -> Image.Image:
    """Top view of the tin's contents: receipts, a folded prescription and a rubber band."""
    x0, y0, x1, y1 = REGIONS["pile"]
    s = x1 - x0
    img = Image.new("RGB", (s, s), (226, 222, 210))
    r = random.Random(12)
    for k in range(9):
        lines, total = RECEIPTS[k % 4]
        piece = thermal_receipt(220, 300, 60 + k, lines, total, r.uniform(.1, .6)).convert("RGBA")
        piece = piece.rotate(r.uniform(-60, 60), expand=True, resample=Image.BICUBIC)
        img.paste(piece, (r.randint(-60, s - 160), r.randint(-60, s - 200)), piece)
    d = ImageDraw.Draw(img)
    d.ellipse((s * .30, s * .38, s * .72, s * .56), outline=(150, 60, 50), width=9)  # rubber band
    return img.filter(ImageFilter.GaussianBlur(.5))


def blister() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["blister"]
    w, h = x1 - x0, y1 - y0
    img = Image.new("RGB", (w, h), (196, 198, 204))
    d = ImageDraw.Draw(img)
    for y in range(0, h, 2):
        d.line((0, y, w, y), fill=(186 + (y * 7) % 18, 188 + (y * 7) % 18, 194 + (y * 7) % 18))
    f = mp.font("sans-bold", h * .085)
    for row in range(4):
        mp.text(d, (w / 2, h * (.13 + .245 * row)), "AMLODIPINE 5 mg  ·  AMLODIPINE 5 mg", f, (40, 70, 140))
    for i in range(5):
        for j in range(2):
            cx, cy = w * (.12 + .19 * i), h * (.32 + .40 * j)
            popped = (i, j) in {(0, 0), (1, 0), (0, 1), (2, 0)}
            if popped:
                d.ellipse((cx - 34, cy - 34, cx + 34, cy + 34), fill=(150, 150, 156))
                d.line((cx - 28, cy - 6, cx + 26, cy + 8), fill=(236, 236, 240), width=4)
            else:
                d.ellipse((cx - 34, cy - 34, cx + 34, cy + 34), outline=(150, 152, 160), width=4)
    return img


def bottle() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["bottle"]
    w, h = x1 - x0, y1 - y0
    img = Image.new("RGB", (w, h), (120, 62, 18))
    d = ImageDraw.Draw(img)
    d.rectangle((w * .05, h * .16, w * .62, h * .84), fill=(246, 244, 236))
    ink = (28, 28, 34)
    mp.text(d, (w * .08, h * .27), "Rx  ISOSORBIDE 10 mg", mp.font("sans-bold", h * .11), ink, anchor="lm")
    mp.text(d, (w * .08, h * .45), "1 tab 3x a day", mp.font("sans", h * .10), ink, anchor="lm")
    mp.text(d, (w * .08, h * .62), "Augustin", mp.font("caveat", h * .16, "Bold"), (30, 40, 140), anchor="lm")
    mp.text(d, (w * .08, h * .77), "Botika San Roque", mp.font("sans", h * .08), (90, 90, 96), anchor="lm")
    return img


def rx() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["rx"]
    s = x1 - x0
    img = mp.paper(s, s, (236, 238, 232), seed=41, fibres=.3)
    d = ImageDraw.Draw(img)
    navy = (34, 52, 110)
    mp.text(d, (s / 2, s * .08), "SOUTHERN LEYTE PROVINCIAL HOSPITAL", mp.font("sans-bold", s * .040), navy)
    mp.text(d, (s / 2, s * .14), "Out-Patient Department", mp.font("sans", s * .035), navy)
    d.line((s * .06, s * .19, s * .94, s * .19), fill=navy, width=3)
    mp.text(d, (s * .08, s * .30), "Rx", mp.font("lora", s * .12, "Bold"), navy, anchor="lm")
    scrawl = Image.new("RGBA", img.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(scrawl)
    pen = (22, 30, 110, 235)
    for k, line in enumerate(("Clopidogrel 75 #30", "1 tab OD", "Atorvastatin 20 #30", "1 tab HS", "follow-up 2 wks")):
        mp.text(sd, (s * .22, s * (.30 + .11 * k)), line, mp.font("kalam", s * .065), pen, anchor="lm")
    img.paste(mp.ink_bleed(scrawl, .8), (0, 0), mp.ink_bleed(scrawl, .8))
    return mp.age(img, 42, 1.2)


def inside() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["inside"]
    s = x1 - x0
    img = Image.new("RGB", (s, s), (184, 186, 182))
    return worn_metal(img, 8, rust=4)


def make() -> Image.Image:
    atlas = Image.new("RGB", (S, S), BLUE)
    for name, art in (("side", side_band()), ("lid_side", lid_side()), ("lid_top", lid_top()), ("pile", pile()),
                      ("receipts", receipts()), ("blister", blister()), ("bottle", bottle()), ("rx", rx()),
                      ("inside", inside())):
        x0, y0, x1, y1 = REGIONS[name]
        atlas.paste(art.resize((x1 - x0, y1 - y0)), (x0, y0))
    return atlas


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    make().save(out / "tin-color.png", optimize=True)
    print("wrote", out / "tin-color.png")
