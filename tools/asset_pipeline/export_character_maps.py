#!/usr/bin/env python3
"""Export losslessly packed PNGs from editable character blends."""
import argparse
from io import BytesIO
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory


def extract(sources, output):
    import bpy

    for source in sources:
        bpy.ops.wm.open_mainfile(filepath=str(source), load_ui=False, use_scripts=False)
        for image in bpy.data.images:
            name = Path(image.filepath.replace("\\", "/")).name
            if image.packed_file and name.startswith(source.stem + "-") and name.endswith(".png"):
                (output / name).write_bytes(image.packed_file.data)


def repack(source):
    from PIL import Image

    with Image.open(source) as image:
        if image.format != "PNG" or image.mode not in ("RGB", "RGBA"):
            raise ValueError(f"Expected an RGB or RGBA PNG: {source}")
        if image.mode == "RGBA" and image.getchannel("A").getextrema() == (255, 255):
            image = image.convert("RGB")
        image.info = {key: image.info[key] for key in ("transparency",) if key in image.info}
        buffer = BytesIO()
        image.save(buffer, format="PNG", optimize=True)
    packed = buffer.getvalue()
    return packed if len(packed) < source.stat().st_size else source.read_bytes()


def main():
    if "--" in sys.argv:
        output, *sources = (Path(arg) for arg in sys.argv[sys.argv.index("--") + 1:])
        extract(sources, output)
        return

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--blender", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("sources", type=Path, nargs="+")
    args = parser.parse_args()
    if args.output.exists():
        parser.error("--output must be a new staging directory")

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="character-maps-", dir=args.output.parent) as work:
        raw = Path(work).resolve()
        subprocess.run([str(args.blender.resolve()), "-b", "--factory-startup", "--disable-autoexec",
                        "--python-exit-code", "2", "--python", str(Path(__file__).resolve()), "--", str(raw),
                        *(str(source.resolve()) for source in args.sources)], check=True)
        paths = sorted(raw.glob("*.png"))
        for source in args.sources:
            if not any(path.name.startswith(source.stem + "-") for path in paths):
                raise ValueError(f"No packed character PNGs found in {source}")
        for path in paths:
            path.write_bytes(repack(path))
        raw.rename(args.output.resolve())


if __name__ == "__main__":
    main()
