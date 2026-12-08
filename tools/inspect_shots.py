"""0-token screenshot gate and contact-sheet packer for Mariana in-game captures.

Checks luminance, darkness/lit expectations, blank/solid frames, stale leftovers (a shot
much older than the newest one beside it), and optional diffs against a previous capture directory, then packs all screenshots into ONE labeled
contact sheet so agents inspect 1 image instead of N.

Example:
  python tools/inspect_shots.py build/mornings-shots --out build/mornings-sheet.png \
      --expect-lit "*day[1-4]*=40" --expect-dark "*day5*=35" --fail-on-issues
"""
import argparse
import fnmatch
import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageStat


def parse_rule(spec: str) -> tuple[str, float]:
    if "=" not in spec:
        raise argparse.ArgumentTypeError(f"Expected <glob>=<threshold>, got {spec!r}")
    pattern, raw = spec.rsplit("=", 1)
    try:
        return pattern, float(raw)
    except ValueError as exc:
        raise argparse.ArgumentTypeError(f"Invalid threshold in {spec!r}") from exc


def image_metrics(path: Path, prev_dir: Path | None) -> dict:
    with Image.open(path) as img:
        rgb = img.convert("RGB")
        w, h = rgb.size
        gray = rgb.convert("L")
        stat = ImageStat.Stat(gray)
        mean_luma = round(float(stat.mean[0]), 2)
        std_luma = round(float(stat.stddev[0]), 2)
        hist = gray.histogram()
        total = max(1, sum(hist))
        dark_ratio = round(sum(hist[:25]) / total, 4)
        bright_ratio = round(sum(hist[200:]) / total, 4)

        diff_rms = None
        if prev_dir is not None:
            prev_path = prev_dir / path.name
            if prev_path.exists():
                with Image.open(prev_path) as prev_img:
                    prev_rgb = prev_img.convert("RGB").resize((w, h), Image.Resampling.BILINEAR)
                    diff = ImageChops.difference(rgb, prev_rgb)
                    diff_stat = ImageStat.Stat(diff)
                    diff_rms = round(float(sum(diff_stat.rms) / 3.0), 2)

    return {
        "file": path.name,
        "path": str(path),
        "width": w,
        "height": h,
        "mean_luma": mean_luma,
        "std_luma": std_luma,
        "dark_ratio": dark_ratio,
        "bright_ratio": bright_ratio,
        "diff_rms": diff_rms,
    }


def build_contact_sheet(
    paths: list[Path],
    metrics_by_name: dict[str, dict],
    issues_by_name: dict[str, list[str]],
    out_path: Path,
    cols: int,
    tile_width: int,
) -> None:
    if not paths:
        return
    cols = max(1, min(cols, len(paths)))
    rows = math.ceil(len(paths) / cols)
    header_h = 26
    pad = 8

    # Determine uniform tile height from first image aspect ratio
    with Image.open(paths[0]) as first:
        aspect = first.height / max(1, first.width)
    tile_h = max(80, int(round(tile_width * aspect)))

    sheet_w = cols * tile_width + (cols + 1) * pad
    sheet_h = rows * (tile_h + header_h) + (rows + 1) * pad
    sheet = Image.new("RGB", (sheet_w, sheet_h), (24, 26, 30))
    draw = ImageDraw.Draw(sheet)

    for idx, path in enumerate(paths):
        r, c = divmod(idx, cols)
        x = pad + c * (tile_width + pad)
        y = pad + r * (tile_h + header_h + pad)
        m = metrics_by_name[path.name]
        errs = issues_by_name.get(path.name, [])
        bar_color = (150, 36, 36) if errs else (42, 48, 58)
        draw.rectangle([x, y, x + tile_width, y + header_h], fill=bar_color)

        badge = f"{path.stem} | luma={m['mean_luma']:.1f} std={m['std_luma']:.1f}"
        if m["diff_rms"] is not None:
            badge += f" diff={m['diff_rms']:.1f}"
        if errs:
            badge += " [FAIL]"
        draw.text((x + 6, y + 6), badge[:90], fill=(240, 244, 248))

        with Image.open(path) as img:
            tile = img.convert("RGB").resize((tile_width, tile_h), Image.Resampling.LANCZOS)
            sheet.paste(tile, (x, y + header_h))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inputs", nargs="+", type=Path, help="PNG files or directories containing PNGs")
    parser.add_argument("--out", type=Path, help="Output contact sheet PNG path")
    parser.add_argument("--json", type=Path, dest="json_out", help="Output JSON report path")
    parser.add_argument("--prev-dir", type=Path, help="Previous capture directory for RMS diff")
    parser.add_argument("--cols", type=int, default=3, help="Contact sheet columns (default: 3)")
    parser.add_argument("--tile-width", type=int, default=520, help="Tile width in pixels (default: 520)")
    parser.add_argument("--min-std", type=float, default=3.0, help="Fail blank/solid frames below this stddev")
    parser.add_argument("--expect-dark", action="append", default=[], type=parse_rule,
                        help="Assert matching filenames have mean_luma <= threshold (e.g. '*day5*=35')")
    parser.add_argument("--expect-lit", action="append", default=[], type=parse_rule,
                        help="Assert matching filenames have mean_luma >= threshold (e.g. '*day[1-4]*=40')")
    parser.add_argument("--max-age-gap", type=float, default=60.0,
                        help="Flag a shot taken this many minutes before the newest PNG in its folder, "
                             "usually a leftover from an older build (default: 60; 0 disables)")
    parser.add_argument("--fail-on-issues", action="store_true", help="Exit 2 if any check fails")
    args = parser.parse_args()

    pngs: list[Path] = []
    for item in args.inputs:
        if item.is_dir():
            pngs.extend(sorted(p for p in item.glob("*.png") if not p.name.endswith("-sheet.png")))
        elif item.is_file():
            pngs.append(item)
    if not pngs:
        print("No PNG files found.", file=sys.stderr)
        return 1

    metrics = [image_metrics(p, args.prev_dir) for p in pngs]
    newest: dict[Path, float] = {}
    for p in pngs:
        newest[p.parent] = max(newest.get(p.parent, 0.0), p.stat().st_mtime)
    metrics_by_name = {m["file"]: m for m in metrics}
    issues_by_name: dict[str, list[str]] = {}

    for p, m in zip(pngs, metrics):
        name = m["file"]
        errs: list[str] = []
        gap = (newest[p.parent] - p.stat().st_mtime) / 60
        if args.max_age_gap > 0 and gap > args.max_age_gap:
            errs.append(f"stale: taken {gap:.0f} min before the newest shot in {p.parent.name}/; "
                        "delete it or recapture (--max-age-gap 0 if intended)")
        if m["std_luma"] < args.min_std:
            errs.append(f"blank/solid frame (std_luma={m['std_luma']} < {args.min_std})")
        for pat, max_luma in args.expect_dark:
            if fnmatch.fnmatch(name.lower(), pat.lower()) and m["mean_luma"] > max_luma:
                errs.append(f"too bright for {pat} (mean_luma={m['mean_luma']} > {max_luma})")
        for pat, min_luma in args.expect_lit:
            if fnmatch.fnmatch(name.lower(), pat.lower()) and m["mean_luma"] < min_luma:
                errs.append(f"too dark for {pat} (mean_luma={m['mean_luma']} < {min_luma})")
        if errs:
            issues_by_name[name] = errs

    report = {
        "count": len(metrics),
        "issue_count": sum(len(v) for v in issues_by_name.values()),
        "issues": issues_by_name,
        "images": metrics,
        "sheet": str(args.out) if args.out else None,
    }

    if args.out:
        build_contact_sheet(pngs, metrics_by_name, issues_by_name, args.out, args.cols, args.tile_width)

    if args.json_out:
        args.json_out.parent.mkdir(parents=True, exist_ok=True)
        args.json_out.write_text(json.dumps(report, indent=2), encoding="utf-8")

    print(json.dumps({"count": report["count"], "issue_count": report["issue_count"], "issues": report["issues"], "sheet": report["sheet"]}, indent=2))
    if args.fail_on_issues and report["issue_count"] > 0:
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
