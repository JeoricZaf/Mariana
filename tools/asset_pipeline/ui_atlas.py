#!/usr/bin/env python3
"""Build and validate the clean-alpha emergency alert icon atlas."""
import argparse
import shutil
import struct
import subprocess
import tempfile
import zlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "assets/source/ui/emergency-alerts/originals/alert-icons.png"
RUNTIME = ROOT / "src/main/resources/models/ui/emergency-alerts/alert-icons.png"
WIDTH, HEIGHT = 384, 256
IVORY = (245, 239, 220)
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"

# Java ImageIO is available on every supported Java 17 install. The source-file
# launcher keeps this helper scratch-only; original art remains byte-exact.
JAVA_SOURCE = r'''import java.awt.*;
import java.awt.image.*;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;

class UiAtlasTransform {
  public static void main(String[] args) throws Exception {
    BufferedImage source = ImageIO.read(Path.of(args[0]).toFile());
    if (source == null) throw new IOException("Source is not a decodable image");
    if (source.getWidth() * 2 != source.getHeight() * 3)
      throw new IOException("Source image must have a 3:2 aspect ratio");
    BufferedImage scaled = new BufferedImage(384, 256, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = scaled.createGraphics();
    g.setColor(Color.WHITE);
    g.fillRect(0, 0, 384, 256);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    g.drawImage(source, 0, 0, 384, 256, Color.WHITE, null);
    g.dispose();

    BufferedImage atlas = new BufferedImage(384, 256, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < 256; y++) for (int x = 0; x < 384; x++) {
      int rgb = scaled.getRGB(x, y);
      int r = (rgb >>> 16) & 255, green = (rgb >>> 8) & 255, b = rgb & 255;
      int luminance = (int)Math.round(.2126 * r + .7152 * green + .0722 * b);
      int alpha = 255 - luminance;
      atlas.setRGB(x, y, (alpha << 24) | (245 << 16) | (239 << 8) | 220);
    }
    if (!ImageIO.write(atlas, "png", Path.of(args[1]).toFile()))
      throw new IOException("No PNG writer available");
  }
}'''


class AtlasError(ValueError):
    """Invalid atlas or failed source/runtime comparison."""


def png_info(path: Path) -> tuple[int, int]:
    try:
        data = path.read_bytes()
    except OSError as error:
        raise AtlasError(f"Cannot read {path}: {error}") from error
    if len(data) < 8 or data[:8] != PNG_SIGNATURE:
        raise AtlasError(f"Not a PNG file: {path}")

    offset = 8
    width = height = None
    saw_idat = saw_iend = False
    while offset < len(data):
        if offset + 12 > len(data):
            raise AtlasError(f"Truncated PNG chunk in {path}")
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 12 + length
        if end > len(data):
            raise AtlasError(f"Truncated PNG chunk data in {path}")
        payload = data[offset + 8:offset + 8 + length]
        expected_crc = struct.unpack_from(">I", data, offset + 8 + length)[0]
        if zlib.crc32(kind + payload) & 0xffffffff != expected_crc:
            raise AtlasError(f"PNG chunk checksum failed in {path}")

        if width is None:
            if kind != b"IHDR" or length != 13:
                raise AtlasError(f"PNG must begin with a 13-byte IHDR: {path}")
            width, height, depth, color, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", payload)
            if (width, height) != (WIDTH, HEIGHT):
                raise AtlasError(f"Runtime PNG must be {WIDTH}x{HEIGHT}: {path}")
            if depth != 8 or color != 6:
                raise AtlasError(f"Runtime PNG must use 8-bit RGBA: {path}")
            if compression != 0 or filtering != 0 or interlace not in (0, 1):
                raise AtlasError(f"Unsupported PNG header values: {path}")
        elif kind == b"IHDR":
            raise AtlasError(f"PNG contains more than one IHDR: {path}")

        if kind == b"IDAT":
            saw_idat = True
        if kind == b"IEND":
            if length != 0 or end != len(data):
                raise AtlasError(f"PNG IEND must be empty and final: {path}")
            saw_iend = True
            break
        offset = end

    if width is None or not saw_idat or not saw_iend:
        raise AtlasError(f"PNG is missing IHDR, IDAT, or IEND: {path}")
    return width, height


def generate(output: Path) -> None:
    if not SOURCE.is_file():
        raise AtlasError(f"Missing original PNG: {SOURCE}")
    work_root = ROOT / "build" / "asset-work"
    work_root.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="ui-atlas-", dir=work_root) as temporary:
        temporary = Path(temporary)
        java_file = temporary / "UiAtlasTransform.java"
        java_file.write_text(JAVA_SOURCE, encoding="utf-8")
        rendered = temporary / "alert-icons.png"
        try:
            subprocess.run(["java", "-Djava.awt.headless=true", str(java_file), str(SOURCE), str(rendered)],
                           cwd=ROOT, check=True)
        except (OSError, subprocess.CalledProcessError) as error:
            raise AtlasError(f"Java ImageIO transform failed: {error}") from error
        png_info(rendered)
        output.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(rendered, output)


def validate() -> tuple[int, int]:
    with tempfile.TemporaryDirectory(prefix="ui-atlas-validate-", dir=ROOT / "build") as temporary:
        expected = Path(temporary) / "expected.png"
        generate(expected)
        png_info(RUNTIME)
        if RUNTIME.read_bytes() != expected.read_bytes():
            raise AtlasError("Runtime atlas differs from a fresh deterministic source transform")
    return WIDTH, HEIGHT


def export() -> tuple[int, int]:
    generate(RUNTIME)
    return validate()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--export", action="store_true", help="generate the ivory clean-alpha atlas")
    action.add_argument("--validate", action="store_true", help="regenerate and compare the runtime atlas")
    args = parser.parse_args()
    try:
        width, height = export() if args.export else validate()
    except (AtlasError, OSError) as error:
        parser.error(str(error))
    print(f"UI atlas {'exported' if args.export else 'validated'}: {width}x{height} 8-bit RGBA, ivory clean alpha")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
