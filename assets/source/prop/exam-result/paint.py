"""Paint the framed Board Exam Results printout Maria hung for Vincent (Day 4 Morning).

  python assets/source/prop/exam-result/paint.py

Writes textures/result-color.png (0.26 x 0.35 m sheet). Shares fonts, paper and the family name with the house's
make_prints.py so the certificate and the result list agree.
"""
from pathlib import Path
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

SHEET_W, SHEET_H = .26, .35  # metres; model.py uses the same
H = 2048
W = round(H * SHEET_W / SHEET_H)

# A page of the alphabetical roll, as printed from the results site. Vincent's row is highlighted and circled.
NAMES = [
    "DE GUZMAN, PATRICIA LORENZO", "DE LA PAZ, JOHN MICHAEL RAMOS", "DE LEON, KRISTINE ANNE SORIANO",
    "DE LOS REYES, MARK ANTHONY CRUZ", "DE VERA, JOSHUA BALDOMERO", "DEL CASTILLO, ARNEL PEDROSA",
    "DEL MUNDO, RICA MAE ESPIRITU", "DEL ROSARIO, JAN PAOLO TAN", "DELA CRUZ, ANGELICA MAGLAYA",
    "DELA CRUZ, JOMAR LIBRE", "DELA CRUZ, VINCENT", "DELA PEÑA, CHRISTIAN JAY OCAMPO",
    "DELA TORRE, KEVIN MARASIGAN", "DELFIN, RHEA CABRERA", "DIAZ, EMMANUEL GATCHALIAN",
    "DIMACULANGAN, JULIUS AQUINO", "DIMAANO, FRANCES LOUISE YAP", "DIONISIO, RENATO JR. MANALO",
    "DIZON, ALYSSA MARIE VELASCO", "DOMINGO, CARL JUSTINE BAUTISTA", "DUMLAO, RAFAEL SISON",
    "DURAN, PRINCESS JOY LIM",
]
VINCENT = f"{mp.FAMILY.upper()}, VINCENT"
NAMES[NAMES.index("DELA CRUZ, VINCENT")] = VINCENT
FIRST_SEQ = 1043


def make():
    img = mp.paper(W, H, (246, 245, 240), seed=51, fibres=.15)
    d = ImageDraw.Draw(img)
    ink, grey, navy = (24, 24, 28), (96, 96, 102), (24, 46, 96)
    m = int(W * .07)
    # Letterhead with an original government-style seal
    seal = mp.seal(int(H * .085), rim=(40, 64, 120), body=(70, 104, 170), deep=(18, 32, 74))
    img.paste(seal, (m, int(H * .035)), seal)
    x = m + int(H * .10)
    mp.text(d, (x, H * .050), "Republic of the Philippines", mp.font("lora", H * .019), ink, anchor="lm")
    mp.text(d, (x, H * .078), "PROFESSIONAL REGULATION COMMISSION", mp.font("sans-bold", H * .024), navy, anchor="lm")
    mp.text(d, (x, H * .104), "Manila", mp.font("lora", H * .018), ink, anchor="lm")
    d.line((m, H * .138, W - m, H * .138), fill=navy, width=6)
    d.line((m, H * .146, W - m, H * .146), fill=navy, width=2)
    mp.text(d, (W / 2, H * .180), "CIVIL ENGINEER LICENSURE EXAMINATION", mp.font("sans-bold", H * .025), ink)
    mp.text(d, (W / 2, H * .207), "Held on NOVEMBER 2026", mp.font("lora", H * .019, "SemiBold"), ink)
    body = ("The Professional Regulation Commission (PRC) announces that 4,618 out of 10,254 passed",
            "the Civil Engineer Licensure Examination given by the Board of Civil Engineering",
            "in Manila and all regional testing centers.")
    for i, line in enumerate(body):
        mp.text(d, (W / 2, H * (.243 + .022 * i)), line, mp.font("lora", H * .0155), grey)
    mp.text(d, (W / 2, H * .330), "ROLL OF SUCCESSFUL EXAMINEES", mp.font("sc", H * .026), navy, spacing=3)
    # Table
    tx0, tx1 = m, W - m
    ty = H * .355
    d.rectangle((tx0, ty, tx1, ty + H * .028), fill=(214, 220, 232))
    mp.text(d, (tx0 + 18, ty + H * .014), "Seq. No.", mp.font("sans-bold", H * .016), ink, anchor="lm")
    mp.text(d, (tx0 + W * .19, ty + H * .014), "N a m e", mp.font("sans-bold", H * .016), ink, anchor="lm")
    rh = H * .0222
    ty += H * .028
    row_font, bold = mp.font("sans", H * .0165), mp.font("sans-bold", H * .0165)
    highlight_y = None
    for i, name in enumerate(NAMES):
        y = ty + rh * (i + .5)
        if i % 2:
            d.rectangle((tx0, y - rh / 2, tx1, y + rh / 2), fill=(238, 238, 236))
        if name == VINCENT:
            highlight_y = y
            hl = Image.new("RGBA", img.size, (0, 0, 0, 0))
            ImageDraw.Draw(hl).rectangle((tx0 + W * .17, y - rh * .48, tx0 + W * .17 + d.textlength(name, font=bold) + 30,
                                          y + rh * .52), fill=(255, 236, 60, 150))
            img.paste(hl, (0, 0), hl)
        mp.text(d, (tx0 + 40, y), f"{FIRST_SEQ + i:>5}", row_font, ink, anchor="lm")
        mp.text(d, (tx0 + W * .19, y), name, bold if name == VINCENT else row_font, ink, anchor="lm")
    d.rectangle((tx0, ty - H * .028, tx1, ty + rh * len(NAMES)), outline=(150, 156, 170), width=2)
    end = ty + rh * len(NAMES)
    mp.text(d, (W / 2, end + H * .030), "Page 24 of 87", mp.font("lora", H * .015), grey)
    # Mama's red ballpoint ring and note
    pen = Image.new("RGBA", img.size, (0, 0, 0, 0))
    pd = ImageDraw.Draw(pen)
    red = (196, 26, 32, 235)
    cx = tx0 + W * .19 + d.textlength(VINCENT, font=bold) / 2
    mp.hand_ellipse(pd, cx, highlight_y, d.textlength(VINCENT, font=bold) * .62, rh * 1.05, red, 6, seed=9, turns=1.2)
    note_y = end + H * .072
    mp.text(pd, (W * .50, note_y), "Anak ko 'to!!", mp.font("caveat", H * .056, "Bold"), red)
    hx, hy = W * .80, note_y - H * .004
    pd.polygon([(hx, hy + 34), (hx - 34, hy), (hx - 26, hy - 18), (hx - 10, hy - 20), (hx, hy - 6),
                (hx + 10, hy - 20), (hx + 26, hy - 18), (hx + 34, hy)], fill=red)
    pen = mp.ink_bleed(pen, .7)
    img.paste(pen, (0, 0), pen)
    # Printer banding and a fold crease from the envelope
    r = random.Random(4)
    crease = Image.new("L", img.size, 0)
    ImageDraw.Draw(crease).line((0, H * .52, W, H * .515), fill=60, width=5)
    img.paste((150, 146, 136), (0, 0), crease.filter(ImageFilter.GaussianBlur(4)))
    for _ in range(3):
        y = r.uniform(.2, .9) * H
        band = Image.new("L", img.size, 0)
        ImageDraw.Draw(band).rectangle((0, y, W, y + 3), fill=22)
        img.paste((255, 255, 255), (0, 0), band)
    return mp.age(img, 52, .35)


if __name__ == "__main__":
    (HERE / "textures").mkdir(exist_ok=True)
    make().save(HERE / "textures/result-color.png", optimize=True)
    print("result-color.png", (W, H))
