"""Paint both tarp color maps using the same glyphs and dimensions as EndingActors."""
from pathlib import Path
import math
import random
import re

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
ART = ROOT / "src/main/resources/assets/coastal"
OUT = HERE / "textures"
SIZE = (1800, 220)
WIDTH, HEIGHT = 2.77, .34
PIXELS_PER_METRE = SIZE[0] / WIDTH
FONT_SCALE = .00153 * PIXELS_PER_METRE
ROWS = ("CONGRATULATIONS, VINCENT!", "ENGINEER BOARD EXAM PASSER")


def tarp():
    rng = random.Random(38)
    image = Image.new("RGB", SIZE)
    pixels = image.load()
    for y in range(SIZE[1]):
        for x in range(SIZE[0]):
            edge = min(x, y, SIZE[0] - x - 1, SIZE[1] - y - 1)
            weave = 2.3 * math.sin(x * math.pi / 2) + 1.5 * math.cos(y * math.pi / 2)
            wear = 4 * math.sin(x / 91 + y / 31) + 2 * math.cos(x / 17 - y / 22)
            hem = -10 if edge < 6 else -3 if edge < 12 else 0
            tone = round(weave + wear + hem + rng.uniform(-2.6, 2.6))
            pixels[x, y] = (36 + tone, 76 + tone, 103 + tone)
    draw = ImageDraw.Draw(image)
    for y in (9, SIZE[1] - 10):
        for x in range(10, SIZE[0] - 10, 11):
            draw.line((x, y, x + 6, y), fill=(112, 137, 144))
    for x in (9, SIZE[0] - 10):
        for y in range(10, SIZE[1] - 10, 11):
            draw.line((x, y, x, y + 6), fill=(112, 137, 144))
    return image


def paint_letters(cloth):
    glyphs = {}
    for line in (ART / "heading.fnt").read_text().splitlines():
        if line.startswith("char "):
            fields = {key: int(value) for key, value in re.findall(r"(\w+)=(-?\d+)", line)}
            glyphs[chr(fields["id"])] = fields
    atlas = Image.open(ART / "heading.png").getchannel("A")

    # Match the LibGDX layout origin, cap height adjustment, ink and drop shadow.
    cap_height = glyphs["M"]["height"]
    for row, value in enumerate(ROWS):
        characters = [glyphs[c] for c in value]
        first, last = characters[0], characters[-1]
        layout_width = sum(g["xadvance"] for g in characters[:-1]) + last["width"] + last["xoffset"] - first["xoffset"]
        cursor = SIZE[0] / 2 - (layout_width / 2 + first["xoffset"]) * FONT_SCALE
        top = (HEIGHT / 2 - .07 + row * .103) * PIXELS_PER_METRE
        for i, (char, glyph) in enumerate(zip(value, characters)):
            if char != " " and (row == 0 or i < 3):
                x, y, w, h = (glyph[k] for k in ("x", "y", "width", "height"))
                mask = atlas.crop((x, y, x + w, y + h)).resize(
                    (round(w * FONT_SCALE), round(h * FONT_SCALE)), Image.Resampling.LANCZOS)
                px = round(cursor + glyph["xoffset"] * FONT_SCALE)
                py = round(top + (glyph["yoffset"] - (81 - cap_height)) * FONT_SCALE)
                cloth.paste((35, 27, 24), (px + 1, py + 2), mask)
                cloth.paste((255, 240, 211), (px, py), mask)
            cursor += glyph["xadvance"] * FONT_SCALE


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    cloth = tarp()
    cloth.save(OUT / "tarp-color.png", optimize=True)
    paint_letters(cloth)
    cloth.save(OUT / "tarp-painted-color.png", optimize=True)
