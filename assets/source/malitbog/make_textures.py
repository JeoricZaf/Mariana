"""Make the original tileable diffuse maps for the Malitbog set."""
import math
from pathlib import Path
import random
import struct
import zlib

SIZE = 256


def write_png(path, width, height, rows):
    def chunk(kind, body):
        return (struct.pack(">I", len(body)) + kind + body
                + struct.pack(">I", zlib.crc32(kind + body)))

    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(b"".join(b"\x00" + row for row in rows), 9))
    path.write_bytes(data + chunk(b"IEND", b""))


def noise_field(rng, nx, ny):
    lattice = [[rng.random() * 2 - 1 for _ in range(nx)] for _ in range(ny)]
    result = []
    for y in range(SIZE):
        row = []
        iy, fy = divmod(y * ny, SIZE)
        fy /= SIZE
        fy = fy * fy * (3 - 2 * fy)
        for x in range(SIZE):
            ix, fx = divmod(x * nx, SIZE)
            fx /= SIZE
            fx = fx * fx * (3 - 2 * fx)
            a, b = lattice[iy], lattice[(iy + 1) % ny]
            ix2 = (ix + 1) % nx
            row.append((a[ix] + (a[ix2] - a[ix]) * fx) * (1 - fy)
                       + (b[ix] + (b[ix2] - b[ix]) * fx) * fy)
        result.append(row)
    return result


def rgb(base, value):
    return bytes(max(0, min(255, round(channel + value))) for channel in base)


def draw_tiles(folder):
    folder.mkdir(parents=True, exist_ok=True)
    rng = random.Random(6621)
    broad = noise_field(rng, 5, 6)
    mid = noise_field(rng, 18, 20)
    grain = noise_field(rng, 4, 56)
    stones = []
    for _ in range(150):
        stones.append((rng.randrange(SIZE), rng.randrange(SIZE), rng.uniform(2, 8),
                       rng.uniform(1.5, 5), rng.choice([(125, 121, 108), (103, 107, 103),
                       (160, 151, 130), (140, 123, 104), (181, 171, 150)])))
    gravel = {}
    for cx, cy, rx, ry, color in stones:
        for dy in range(-math.ceil(ry), math.ceil(ry) + 1):
            for dx in range(-math.ceil(rx), math.ceil(rx) + 1):
                d = (dx / rx) ** 2 + (dy / ry) ** 2
                if d <= 1:
                    gravel[((cx + dx) % SIZE, (cy + dy) % SIZE)] = rgb(color, -dy * 2 - d * 12)

    colors = {
        "sand": (154, 136, 104), "pebbles": (134, 121, 96), "earth": (89, 103, 63),
        "concrete": (162, 156, 141), "block": (136, 133, 120),
        "wood": (116, 83, 55), "painted-wood": (95, 129, 118), "amakan": (154, 125, 76),
        "roof-zinc": (138, 151, 149), "roof-painted": (137, 81, 68), "nipa": (139, 119, 66),
        "rock": (99, 103, 95)
    }
    rows = {name: [] for name in colors}
    for y in range(SIZE):
        row = {name: bytearray() for name in colors}
        for x in range(SIZE):
            macro, mottled, fibre = broad[y][x], mid[y][x], grain[y][x]
            speck = rng.uniform(-8, 8)
            block_y = y % 64
            block_x = (x + 64 * (y // 64 % 2)) % 128
            block_edge = min(block_y, 64 - block_y, block_x, 128 - block_x)
            mortar = -24 if block_edge < 2 else 7 if block_edge < 4 else 0
            weave_x, weave_y = x % 12, y % 12
            weave = weave_x if (x // 12 + 2 * (y // 12)) % 5 < 2 else weave_y
            corrugation = math.cos(x * math.tau / 16)
            roof_age = min(0, macro + mottled - .4) * 6
            values = {
                "sand": macro * 9 + mottled * 8 + speck,
                "pebbles": macro * 11 + mottled * 13 + speck,
                "earth": macro * 12 + mottled * 11 + speck,
                "concrete": macro * 15 + mottled * 9 + speck * .6,
                "block": macro * 8 + mottled * 8 + mortar + speck,
                "wood": macro * 9 + fibre * 22 + speck * .7,
                "painted-wood": macro * 10 + fibre * 11 + speck * .6,
                "amakan": macro * 12 + 11 * math.sin(weave / 11 * math.pi) - (17 if weave < 2 else 0) + speck * .7,
                "roof-zinc": corrugation * 5 + roof_age + mottled * 8 + speck,
                "roof-painted": corrugation * 5 + roof_age + mottled * 9 + speck,
                "nipa": macro * 10 + fibre * 23 + 10 * math.cos(x * math.tau / 8) + speck,
                "rock": macro * 25 + mottled * 13 + speck
            }
            for name, base in colors.items():
                pixel = rgb(base, values[name])
                if name == "pebbles":
                    pixel = gravel.get((x, y), pixel)
                row[name].extend(pixel)
        for name, pixels in row.items():
            rows[name].append(bytes(pixels))
    for name, pixels in rows.items():
        write_png(folder / (name + ".png"), SIZE, SIZE, pixels)


if __name__ == "__main__":
    draw_tiles(Path(__file__).resolve().parent / "source" / "textures")

