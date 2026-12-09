"""Paint the brownout notice stapled to the village power pole, over the sun-faded one before it (all Days).

  python assets/source/prop/brownout-notice/paint.py

Writes textures/notice-color.png: the current notice (left) and the older, torn notice (right). The electric
cooperative, its seal and the barangays it lists other than Trintsera are fictional; no year appears anywhere.
"""
from pathlib import Path
import sys

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

W, H = 2048, 1464
# Pixel boxes (left, top, right, bottom); model.py uses the same numbers.
REGIONS = {"notice": (0, 0, 1024, 1464), "old": (1030, 0, 2048, 1388)}
NAVY, RED, INK, GREY = (22, 52, 110), (188, 32, 36), (24, 24, 28), (96, 96, 104)


def header(img, d, w, h, scale=1.0):
    seal = mp.seal(int(h * .085 * scale), rim=(22, 52, 110), body=(60, 110, 176), deep=(12, 30, 70))
    img.paste(seal, (int(w * .05), int(h * .025)), seal)
    x = w * .05 + seal.width + 14
    mp.text(d, (x, h * .040), "SOGOD BAY ELECTRIC COOPERATIVE, INC.", mp.font("sans-bold", h * .026 * scale), NAVY, anchor="lm")
    mp.text(d, (x, h * .068), "SOBAYELCO  ·  Sogod, Southern Leyte", mp.font("sans", h * .020 * scale), GREY, anchor="lm")
    mp.text(d, (x, h * .092), "Hotline 0917 555 0186", mp.font("sans", h * .018 * scale), GREY, anchor="lm")
    d.line((w * .05, h * .125, w * .95, h * .125), fill=NAVY, width=6)


def notice() -> Image.Image:
    x0, y0, x1, y1 = REGIONS["notice"]
    w, h = x1 - x0, y1 - y0
    img = mp.paper(w, h, (246, 246, 240), seed=121, fibres=.2)
    d = ImageDraw.Draw(img)
    header(img, d, w, h)
    mp.text(d, (w / 2, h * .170), "PAUNAWA", mp.font("sans-bold", h * .060), RED, spacing=8)
    mp.text(d, (w / 2, h * .222), "SCHEDULED POWER INTERRUPTION", mp.font("sans-bold", h * .030), INK)
    d.rectangle((w * .06, h * .255, w * .94, h * .320), fill=NAVY)
    mp.text(d, (w / 2, h * .2875), "ROTATING BROWNOUT  ·  FEEDER 3", mp.font("sans-bold", h * .030), (255, 255, 255), spacing=2)
    body = mp.font("lora", h * .021)
    y = h * .360
    mp.text(d, (w * .07, y), "Mga apektadong lugar / Affected areas:", mp.font("lora", h * .021, "Bold"), INK, anchor="lm")
    for line in ("Brgy. Trintsera, Brgy. San Roque, Brgy. Looc,", "Brgy. Mahayahay and nearby sitios"):
        y += h * .030
        mp.text(d, (w * .07, y), line, body, INK, anchor="lm")
    y += h * .060
    mp.text(d, (w / 2, y), "Lunes hanggang Biyernes", mp.font("lora", h * .030, "Bold"), INK)
    y += h * .070
    when = mp.font("sans-bold", h * .062)
    mp.text(d, (w / 2, y), "6:00 PM – 10:00 PM", when, RED)
    time_y = y
    y += h * .075
    for line in ("Dahilan: kakulangan ng suplay mula sa planta", "(generation deficiency). Sa lahat ng apektadong",
                 "konsyumer, paumanhin sa abala.", "We apologize for the inconvenience."):
        mp.text(d, (w / 2, y), line, mp.font("lora", h * .020), GREY)
        y += h * .028
    y += h * .030
    mp.text(d, (w * .93, y), "— Pamunuan / Management", mp.font("lora", h * .020, "SemiBold"), INK, anchor="rm")
    # Somebody circled the hours and added the weekend in marker.
    ink = Image.new("RGBA", img.size, (0, 0, 0, 0))
    idr = ImageDraw.Draw(ink)
    mp.hand_ellipse(idr, w / 2, time_y, w * .42, h * .042, (20, 20, 24, 230), 7, seed=17)
    mp.text(idr, (w * .52, h * .905), "PATI SABADO!!", mp.font("kalam", h * .052), (20, 20, 24, 235))
    idr.line((w * .25, h * .935, w * .80, h * .930), fill=(20, 20, 24, 235), width=6)
    img.paste(mp.ink_bleed(ink, .9), (0, 0), mp.ink_bleed(ink, .9))
    # A week of salt air: streaks of grime running down from the staples.
    arr = np.asarray(img, np.float32)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    for sx in (w * .06, w * .94):
        streak = np.exp(-((xx - sx) / (w * .02)) ** 2) * np.clip(1 - yy / (h * .5), 0, 1) * .18
        arr = arr * (1 - streak[..., None]) + np.array([120, 104, 80]) * streak[..., None]
    return mp.age(Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)), 122, .8)


def old() -> Image.Image:
    """The previous notice, bleached by months of sun; model.py tears its top away."""
    x0, y0, x1, y1 = REGIONS["old"]
    w, h = x1 - x0, y1 - y0
    img = mp.paper(w, h, (238, 238, 228), seed=131, fibres=.3)
    d = ImageDraw.Draw(img)
    header(img, d, w, h)
    mp.text(d, (w / 2, h * .200), "PAUNAWA", mp.font("sans-bold", h * .065), RED, spacing=8)
    mp.text(d, (w / 2, h * .260), "SCHEDULED POWER INTERRUPTION", mp.font("sans-bold", h * .032), INK)
    mp.text(d, (w / 2, h * .340), "Line maintenance  ·  Feeder 3", mp.font("lora", h * .030, "Bold"), INK)
    mp.text(d, (w / 2, h * .440), "Sabado", mp.font("lora", h * .040, "Bold"), INK)
    mp.text(d, (w / 2, h * .530), "8:00 AM – 5:00 PM", mp.font("sans-bold", h * .065), RED)
    for k, line in enumerate(("Pagpapalit ng mga lumang poste at kawad.", "Replacement of old poles and lines.",
                              "Salamat sa pag-unawa.")):
        mp.text(d, (w / 2, h * (.63 + .045 * k)), line, mp.font("lora", h * .026), GREY)
    arr = np.asarray(img, np.float32)
    arr = arr * .55 + np.array([214, 226, 232]) * .45  # sun-bleached toward pale blue-grey
    rng = np.random.default_rng(132)
    yy = np.mgrid[0:h, 0:w][0].astype(np.float32)
    water = np.clip((yy - h * .55) / (h * .45), 0, 1) * .22 * (1 + .3 * rng.normal(0, 1, (h, w)))
    arr = arr * (1 - water[..., None]) + np.array([150, 132, 100]) * water[..., None]
    return mp.age(Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)), 133, 1.6)


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    atlas = Image.new("RGB", (W, H), (236, 236, 228))
    for name, art in (("notice", notice()), ("old", old())):
        atlas.paste(art, REGIONS[name][:2])
    atlas.save(out / "notice-color.png", optimize=True)
    print("wrote", out / "notice-color.png")
