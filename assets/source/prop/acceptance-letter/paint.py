"""Paint Carlo's college acceptance letter and its envelope (boys' bedroom wall, Days 2-5).

  python assets/source/prop/acceptance-letter/paint.py

Writes textures/letter-color.png: the letter (left) and the opened envelope (top right). The university, its seal,
the scholarship and every name but the family's are fictional. Dates carry months only, never a year.
"""
from pathlib import Path
import random
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

W, H = 2048, 1584
# Pixel boxes (left, top, right, bottom); model.py uses the same numbers.
REGIONS = {"letter": (0, 0, 1226, 1584), "envelope": (1232, 0, 2048, 356)}
NAVY, INK, GREY, MAROON = (28, 44, 96), (26, 26, 30), (92, 92, 98), (122, 26, 34)


def letter() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["letter"]
    w, h = x1 - x0, y1 - y0
    img = mp.paper(w, h, (244, 241, 230), seed=71, fibres=.25)
    d = ImageDraw.Draw(img)
    m = int(w * .10)
    seal = mp.seal(int(h * .10), rim=(120, 26, 34), body=(170, 54, 56), deep=(84, 14, 20))
    img.paste(seal, (int(w / 2 - seal.width / 2), int(h * .03)), seal)
    mp.text(d, (w / 2, h * .155), "Republic of the Philippines", mp.font("lora", h * .016), INK)
    mp.text(d, (w / 2, h * .182), "LEYTE GULF STATE UNIVERSITY", mp.font("sc", h * .030), MAROON, spacing=3)
    mp.text(d, (w / 2, h * .207), "College of Fisheries and Ocean Sciences  ·  Office of Admissions", mp.font("sans", h * .0155), GREY)
    d.line((m, h * .226, w - m, h * .226), fill=MAROON, width=5)
    d.line((m, h * .232, w - m, h * .232), fill=MAROON, width=2)
    body = mp.font("lora", h * .0165)
    bold = mp.font("lora", h * .0165, "Bold")
    y = h * .265
    mp.text(d, (w - m, y), "14 April", body, INK, anchor="rm")
    y += h * .040
    for line in ("MR. CARLO " + mp.FAMILY.upper(), "Purok 3, Barangay Trintsera", "Sogod, Southern Leyte"):
        mp.text(d, (m, y), line, bold if line.startswith("MR.") else body, INK, anchor="lm")
        y += h * .022
    y += h * .022
    mp.text(d, (m, y), f"Dear Mr. {mp.FAMILY}:", body, INK, anchor="lm")
    y += h * .040
    paragraphs = [
        ["Congratulations! We are pleased to inform you that you passed the University",
         "College Admission Test and are hereby admitted to the"],
        None,
        ["beginning the First Semester. Your rating also qualifies you for a partial tuition",
         "grant under the Fisherfolk Dependents' Scholarship."],
        ["Please confirm your slot in person at the Office of Admissions on or before",
         "30 May. Slots not confirmed by this date will be offered to applicants on",
         "the waiting list."],
        ["We look forward to welcoming you to the University."],
    ]
    deadline = None
    for para in paragraphs:
        if para is None:
            mp.text(d, (w / 2, y + h * .004), "BACHELOR OF SCIENCE IN MARINE BIOLOGY", mp.font("sans-bold", h * .020), NAVY, spacing=2)
            y += h * .036
            continue
        for line in para:
            mp.text(d, (m, y), line, body, INK, anchor="lm")
            if line.startswith("30 May"):
                deadline = (m + d.textlength("30 May", font=body) / 2, y)
            y += h * .024
        y += h * .016
    y += h * .012
    mp.text(d, (m, y), "Very truly yours,", body, INK, anchor="lm")
    sig = Image.new("RGBA", img.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(sig)
    mp.text(sd, (m + w * .04, y + h * .050), "R. Abelgas", mp.font("script", h * .040), (22, 34, 120, 230), anchor="lm")
    img.paste(mp.ink_bleed(sig, .7), (0, 0), mp.ink_bleed(sig, .7))
    y += h * .090
    mp.text(d, (m, y), "ROSARIO M. ABELGAS, PhD", bold, INK, anchor="lm")
    mp.text(d, (m, y + h * .022), "Director, Office of Admissions", body, INK, anchor="lm")
    mp.text(d, (w / 2, h * .955), "Tanauan, Leyte  ·  admissions@lgsu.edu.ph  ·  Not valid without the University dry seal",
            mp.font("sans", h * .012), GREY)
    # The dry seal, pressed and barely visible, and Carlo's pencil loop around the deadline he let pass.
    emb = mp.seal(int(h * .085)).convert("LA").convert("RGBA")
    emb.putalpha(emb.getchannel("A").point(lambda a: int(a * .18)))
    img.paste(emb, (int(w * .66), int(h * .78)), emb)
    pencil = Image.new("RGBA", img.size, (0, 0, 0, 0))
    mp.hand_ellipse(ImageDraw.Draw(pencil), deadline[0], deadline[1], w * .06, h * .016, (90, 90, 96, 190), 4, seed=9)
    img.paste(mp.ink_bleed(pencil, 1.0), (0, 0), mp.ink_bleed(pencil, 1.0))
    # Tri-fold creases, a little darker where the paper wore along them.
    for t in (1 / 3, 2 / 3):
        d.line((0, h * t, w, h * t), fill=(214, 208, 192), width=4)
        d.line((0, h * t + 3, w, h * t + 3), fill=(250, 248, 240), width=2)
    return mp.age(img, 72, 1.1)


def envelope() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["envelope"]
    w, h = x1 - x0, y1 - y0
    img = mp.paper(w, h, (236, 226, 200), seed=73, fibres=.6)
    d = ImageDraw.Draw(img)
    r = random.Random(74)
    # Torn open along the top edge.
    edge = [(x, r.uniform(0, h * .05)) for x in range(0, w + 8, 8)]
    d.polygon([(0, 0), *edge, (w, 0)], fill=(206, 196, 172))
    seal = mp.seal(int(h * .22), rim=(120, 26, 34), body=(170, 54, 56), deep=(84, 14, 20))
    img.paste(seal, (int(w * .03), int(h * .09)), seal)
    mp.text(d, (w * .03 + seal.width + 10, h * .15), "LEYTE GULF STATE UNIVERSITY", mp.font("sc", h * .065), MAROON, anchor="lm")
    mp.text(d, (w * .03 + seal.width + 10, h * .23), "Office of Admissions · Tanauan, Leyte", mp.font("sans", h * .048), GREY, anchor="lm")
    for k, line in enumerate(("MR. CARLO " + mp.FAMILY.upper(), "Purok 3, Barangay Trintsera", "Sogod, Southern Leyte 6606")):
        mp.text(d, (w * .40, h * (.56 + .10 * k)), line, mp.font("lora", h * .060, "SemiBold" if k == 0 else None), INK, anchor="lm")
    mp.text(d, (w * .40, h * .90), "OFFICIAL BUSINESS", mp.font("sans-bold", h * .050), MAROON, anchor="lm", spacing=2)
    sx, sy = int(w * .82), int(h * .10)
    d.rectangle((sx, sy, sx + w * .15, sy + h * .38), fill=(250, 246, 236), outline=(200, 190, 170), width=2)
    d.rectangle((sx + 8, sy + 8, sx + w * .15 - 8, sy + h * .38 - 8), fill=(44, 106, 150))
    d.ellipse((sx + w * .03, sy + h * .12, sx + w * .12, sy + h * .26), fill=(236, 176, 64))
    mp.text(d, (sx + w * .075, sy + h * .32), "PILIPINAS", mp.font("sans-bold", h * .040), (250, 246, 236))
    for k in range(4):  # postmark waves and ring, month only
        d.arc((sx - w * .10 + k * 6, sy + h * .04, sx + w * .02 + k * 6, sy + h * .42), 290, 70, fill=(60, 60, 70), width=3)
    d.ellipse((sx - w * .19, sy + h * .02, sx - w * .05, sy + h * .44), outline=(60, 60, 70), width=4)
    mp.text(d, (sx - w * .12, sy + h * .17), "TANAUAN", mp.font("sans-bold", h * .040), (60, 60, 70))
    mp.text(d, (sx - w * .12, sy + h * .28), "15 APR", mp.font("sans-bold", h * .045), (60, 60, 70))
    return mp.age(img, 75, 1.4)


def make() -> Image.Image:
    atlas = Image.new("RGB", (W, H), (236, 226, 200))
    for name, art in (("letter", letter()), ("envelope", envelope())):
        x0, y0, x1, y1 = REGIONS[name]
        atlas.paste(art, (x0, y0))
    return atlas


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    make().save(out / "letter-color.png", optimize=True)
    print("wrote", out / "letter-color.png")
