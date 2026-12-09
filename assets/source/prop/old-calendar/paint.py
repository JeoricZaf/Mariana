"""Paint last year's kitchen calendar, still on November (Days 2-5).

  python assets/source/prop/old-calendar/paint.py

Writes textures/calendar-color.png (0.26 x 0.40 m). A rice-and-feeds store's giveaway calendar: a printed picture
above the month pad. Papa kept the boat's days on it in ballpoint until halfway through the month; after that the
squares are empty except for one small pencil cross. No year is printed or written anywhere; the store is fictional.
"""
from pathlib import Path
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

CAL_W, CAL_H = .26, .40   # metres; model.py uses the same
H = 2048
W = round(H * CAL_W / CAL_H)
FIRST_COLUMN = 3          # the 1st falls on a Wednesday; nothing ties the grid to a real year
DAYS = 30
GREEN, RED, INK = (34, 92, 58), (182, 38, 36), (34, 34, 38)
PEN = (24, 40, 150, 235)
PENCIL = (96, 96, 102, 170)
# Papa's notes, ballpoint, day by day; they stop on the 14th.
NOTES = {
    1: ["sementeryo"], 3: ["laot ✓"], 4: ["laot ✓", "8 kilo"], 5: ["gasolina", "300"],
    6: ["laot ✓"], 7: ["laot ✓", "12 kilo!"], 8: ["bayad", "Nong Iyo"], 10: ["check-up", "8am"],
    11: ["laot ✓"], 12: ["pahinga"], 13: ["laot —", "wala"], 14: ["ospital?"],
}
CROSS_DAY = 21


def make() -> Image.Image:
    img = mp.paper(W, H, (242, 238, 226), seed=91, fibres=.4)
    d = ImageDraw.Draw(img)
    m = int(W * .05)
    # Eyelet for the string.
    d.ellipse((W / 2 - 22, 24, W / 2 + 22, 68), fill=(70, 66, 60), outline=(150, 146, 140), width=6)
    # Printed picture: the bay at sunset, boats drawn up on the sand.
    pic = mp.seascape(W - 2 * m, int(H * .33), seed=29)
    img.paste(pic, (m, int(H * .045)))
    py1 = int(H * .045) + pic.height
    d.rectangle((m, int(H * .045), W - m, py1), outline=(255, 255, 255), width=8)
    # The store's band.
    y = py1 + int(H * .010)
    d.rectangle((m, y, W - m, y + int(H * .075)), fill=GREEN)
    mp.text(d, (W / 2, y + H * .026), "BIGASAN NI MANG TONYO", mp.font("sc", H * .032), (250, 240, 200), spacing=4)
    mp.text(d, (W / 2, y + H * .056), "Bigas · Patuka · Gasul · Load   —   Purok 1, Trintsera", mp.font("sans", H * .0165), (214, 232, 214))
    y += int(H * .075)
    d.rectangle((m, y, W - m, y + 8), fill=(214, 172, 60))
    # Month title: no year.
    y += int(H * .048)
    mp.text(d, (W / 2, y), "NOBYEMBRE", mp.font("lora", H * .056, "Bold"), RED, spacing=10)
    mp.text(d, (W / 2, y + H * .036), "November", mp.font("lora", H * .022, "SemiBold"), GREEN)
    gx0, gx1 = m + 6, W - m - 6
    cw = (gx1 - gx0) / 7
    y += int(H * .060)
    d.rectangle((gx0, y, gx1, y + int(H * .030)), fill=GREEN)
    for i, name in enumerate(("LIN", "LUN", "MAR", "MIY", "HUW", "BIY", "SAB")):
        mp.text(d, (gx0 + cw * (i + .5), y + H * .015), name, mp.font("sans-bold", H * .017),
                (255, 170, 160) if i == 0 else (240, 240, 236))
    y += int(H * .030)
    rows = (FIRST_COLUMN + DAYS + 6) // 7
    gy1 = int(H * .930)
    rh = (gy1 - y) / rows
    for k in range(rows + 1):
        d.line((gx0, y + rh * k, gx1, y + rh * k), fill=(186, 178, 164), width=3)
    for k in range(8):
        d.line((gx0 + cw * k, y, gx0 + cw * k, gy1), fill=(186, 178, 164), width=3)
    num = mp.font("lora", rh * .34, "SemiBold")
    holidays = {1: "All Saints", 2: "All Souls", 30: "Bonifacio"}
    cells = {}
    for day in range(1, DAYS + 1):
        r_, c_ = divmod(FIRST_COLUMN + day - 1, 7)
        x0, y0 = gx0 + cw * c_, y + rh * r_
        cells[day] = (x0, y0)
        if day in holidays:
            d.rectangle((x0 + 3, y0 + 3, x0 + cw - 2, y0 + rh - 2), fill=(248, 226, 218))
            mp.text(d, (x0 + cw * .5, y0 + rh * .86), holidays[day], mp.font("sans-bold", rh * .13), RED)
        mp.text(d, (x0 + cw * .10, y0 + rh * .08), str(day), num, RED if c_ == 0 or day in holidays else INK, anchor="lt")
    for idx in list(range(FIRST_COLUMN)) + list(range(FIRST_COLUMN + DAYS, rows * 7)):
        r_, c_ = divmod(idx, 7)
        d.rectangle((gx0 + cw * c_ + 3, y + rh * r_ + 3, gx0 + cw * (c_ + 1) - 2, y + rh * (r_ + 1) - 2), fill=(230, 224, 210))
    # Papa's ballpoint, pressed hard, and Maria's light pencil cross.
    pen = Image.new("RGBA", img.size, (0, 0, 0, 0))
    pd = ImageDraw.Draw(pen)
    hand = mp.font("kalam", rh * .19)
    for day, lines in NOTES.items():
        x0, y0 = cells[day]
        for j, line in enumerate(lines):
            tick = line.endswith(" ✓")
            line = line.removesuffix(" ✓")
            at = (x0 + cw * (.46 if tick else .52), y0 + rh * (.55 + .22 * j))
            mp.text(pd, at, line, hand, PEN)
            if tick:  # his quick check mark after a day at sea
                tx = at[0] + pd.textlength(line, font=hand) / 2 + cw * .05
                pd.line((tx, at[1], tx + cw * .05, at[1] + rh * .07, tx + cw * .15, at[1] - rh * .10), fill=PEN, width=5)
    x0, y0 = cells[10]
    mp.hand_ellipse(pd, x0 + cw * .52, y0 + rh * .66, cw * .46, rh * .26, PEN, 5, seed=12)
    x0, y0 = cells[CROSS_DAY]
    cx, cy = x0 + cw * .55, y0 + rh * .58
    pd.line((cx, cy - rh * .24, cx + 2, cy + rh * .26), fill=PENCIL, width=5)
    pd.line((cx - cw * .17, cy - rh * .07, cx + cw * .18, cy - rh * .09), fill=PENCIL, width=5)
    pen = mp.ink_bleed(pen, .7)
    img.paste(pen, (0, 0), pen)
    mp.text(d, (W / 2, H * .955), "Salamat sa inyong suki!  Maligayang Pasko at Manigong Bagong Taon!",
            mp.font("lora", H * .0145, "SemiBold"), GREEN)
    mp.text(d, (W / 2, H * .975), "Tel. 0918 555 0174", mp.font("sans", H * .013), (110, 110, 104))
    return mp.age(img, 92, 1.25)


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    make().save(out / "calendar-color.png", optimize=True)
    print("wrote", out / "calendar-color.png")
