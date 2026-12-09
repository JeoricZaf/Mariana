"""Paint Vincent's eight tuition receipts, which Maria clipped together on the entry console (Days 2-5).

  python assets/source/prop/tuition-receipts/paint.py

Writes textures/receipts-color.png: eight official receipts in a 4 x 2 grid, oldest first, plus the binder clip's
printed steel. The school, cashier and amounts are fictional; the receipts carry months and semesters, never a year.
"""
from pathlib import Path
import random
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

CELL_W, CELL_H = 512, 708     # one receipt, 0.105 x 0.145 m; model.py uses the same grid
W, H = CELL_W * 4, CELL_H * 2
INK, RED, GREY = (30, 30, 36), (170, 34, 40), (100, 100, 108)
BLUE_PEN = (26, 40, 140, 235)
# (year level, semester, month paid, amount, balance after) for each partial payment, oldest first.
SEMESTERS = [
    ("1st", "1st", "July", "3,000.00", "4,850.00"), ("1st", "2nd", "December", "2,500.00", "5,300.00"),
    ("2nd", "1st", "August", "3,500.00", "4,600.00"), ("2nd", "2nd", "January", "2,000.00", "6,350.00"),
    ("3rd", "1st", "July", "4,000.00", "4,900.00"), ("3rd", "2nd", "February", "3,000.00", "5,900.00"),
    ("4th", "1st", "August", "4,500.00", "4,700.00"), ("4th", "2nd", "January", "5,000.00", "4,200.00"),
]
TINTS = [(246, 243, 232), (250, 238, 200), (246, 243, 232), (248, 226, 226),
         (246, 243, 232), (250, 238, 200), (242, 244, 236), (246, 243, 232)]


def receipt(k: int) -> Image.Image:
    year, sem, month, amount, balance = SEMESTERS[k]
    w, h = CELL_W, CELL_H
    img = mp.paper(w, h, TINTS[k], seed=200 + k, fibres=.3)
    d = ImageDraw.Draw(img)
    m = 26
    d.rectangle((m - 10, m - 10, w - m + 10, h - m + 10), outline=(150, 140, 120), width=2)
    seal = mp.seal(78, rim=(32, 70, 120), body=(64, 110, 170), deep=(20, 40, 84))
    img.paste(seal, (m, m), seal)
    mp.text(d, (m + 90, m + 20), "EASTERN VISAYAS", mp.font("sc", 26), (32, 60, 110), anchor="lm")
    mp.text(d, (m + 90, m + 48), "INSTITUTE OF TECHNOLOGY", mp.font("sc", 26), (32, 60, 110), anchor="lm")
    mp.text(d, (m + 90, m + 72), "Tacloban City  ·  Cashier's Office", mp.font("sans", 17), GREY, anchor="lm")
    d.line((m, 118, w - m, 118), fill=(32, 60, 110), width=3)
    mp.text(d, (w / 2, 146), "OFFICIAL RECEIPT", mp.font("sans-bold", 30), INK, spacing=2)
    mp.text(d, (w - m, 180), f"No. {48213 + 1371 * k:07d}", mp.font("sans-bold", 22), RED, anchor="rm")
    body = mp.font("sans", 21)
    rows = [("Date", f"{month} {7 + 3 * k}"), ("Received from", f"MARIA {mp.FAMILY.upper()}"),
            ("For", f"Tuition, BS Civil Eng'g"), ("", f"{year} Year, {sem} Semester"), ("Student", "VINCENT " + mp.FAMILY.upper())]
    y = 222
    for label, value in rows:
        if label:
            mp.text(d, (m, y), label + ":", body, GREY, anchor="lm")
        mp.text(d, (m + 150, y), value, mp.font("sans-bold", 21), INK, anchor="lm")
        d.line((m + 146, y + 16, w - m, y + 16), fill=(196, 190, 176), width=1)
        y += 44
    y += 12
    d.rectangle((m, y, w - m, y + 118), outline=(150, 140, 120), width=2)
    mp.text(d, (m + 14, y + 26), "PARTIAL PAYMENT", mp.font("sans-bold", 22), RED, anchor="lm", spacing=1)
    mp.text(d, (m + 14, y + 64), "Amount", body, GREY, anchor="lm")
    mp.text(d, (w - m - 14, y + 64), "PHP " + amount, mp.font("sans-bold", 26), INK, anchor="rm")
    mp.text(d, (m + 14, y + 98), "Balance", body, GREY, anchor="lm")
    mp.text(d, (w - m - 14, y + 98), "PHP " + balance, mp.font("sans", 22), INK, anchor="rm")
    y += 150
    mp.text(d, (w - m - 80, y + 40), "Cashier", mp.font("sans", 18), GREY)
    d.line((w - m - 170, y + 24, w - m + 10, y + 24), fill=GREY, width=1)
    sig = Image.new("RGBA", img.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(sig)
    mp.text(sd, (w - m - 80, y + 4), "M. Sabado", mp.font("script", 34), BLUE_PEN)
    # The cashier's PAID stamp, never quite straight, and Maria's own tally in the corner.
    stamp = Image.new("RGBA", (190, 74), (0, 0, 0, 0))
    st = ImageDraw.Draw(stamp)
    st.rounded_rectangle((3, 3, 186, 70), radius=10, outline=(176, 40, 52, 200), width=5)
    mp.text(st, (95, 38), "PAID", mp.font("sans-bold", 44), (176, 40, 52, 200), spacing=6)
    r = random.Random(300 + k)
    stamp = stamp.rotate(r.uniform(-16, 12), expand=True, resample=Image.BICUBIC)
    img.paste(stamp, (m + 10 + r.randint(0, 30), int(y - 20 + r.randint(-10, 10))), stamp)
    mp.text(sd, (m, 182), f"{year} yr · {sem} sem", mp.font("caveat", 36, "Bold"), BLUE_PEN, anchor="lm")
    img.paste(mp.ink_bleed(sig, .7), (0, 0), mp.ink_bleed(sig, .7))
    mp.text(d, (w / 2, h - 36), "THIS SERVES AS YOUR OFFICIAL RECEIPT. KEEP FOR YOUR RECORDS.", mp.font("sans", 13), GREY)
    # The clip's bite at the top left corner, from being taken out and clipped back many times.
    for j in range(3):
        d.line((m + 4, 6 + j * 5, m + 120, 6 + j * 5), fill=tuple(int(c * .93) for c in TINTS[k]), width=2)
    return mp.age(img, 400 + k, .7 + .07 * (7 - k))


def make() -> Image.Image:
    atlas = Image.new("RGB", (W, H), (240, 236, 226))
    for k in range(8):
        atlas.paste(receipt(k), ((k % 4) * CELL_W, (k // 4) * CELL_H))
    return atlas


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    make().save(out / "receipts-color.png", optimize=True)
    print("wrote", out / "receipts-color.png")
