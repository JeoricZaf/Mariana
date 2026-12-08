#!/usr/bin/env python3
"""Audit a character's seat metadata, Blender actions, and shipped G3DB."""
import argparse
import json
import math
import re
import subprocess
import sys
from pathlib import Path

if __package__:
    from .asset_pipeline.animation.invariants import bone_name, facial_bone, rigid_violations
    from .asset_pipeline.g3db_animation import read_animation_model
else:
    from asset_pipeline.animation.invariants import bone_name, facial_bone, rigid_violations
    from asset_pipeline.g3db_animation import read_animation_model

ROOT = Path(__file__).resolve().parents[1]
SOURCES = ROOT / "assets/source/characters"
RUNTIME = ROOT / "src/main/resources/models/characters"
SCRIPTS = ROOT / "tools/asset_pipeline/animation"
OUTPUT = ROOT / "build/verify-character"


def finite_number(value):
    return type(value) in (int, float) and math.isfinite(value)


def seat_issues(seat, slug):
    issues = []
    if seat.get("slug", slug) != slug:
        issues.append("slug does not match the character directory")
    if seat.get("units", "m") != "m":
        issues.append("seat units must be metres")
    bind, height, seat_y = (seat.get(key, seat.get(f"{key}_m"))
                            for key in ("bindHeight", "standingHeight", "seatY"))
    if not all(finite_number(value) for value in (bind, height, seat_y)):
        issues.append("bindHeight, standingHeight and seatY must be finite numbers")
    elif not (bind > 0 and 0 <= seat_y < height):
        issues.append("heights must be positive and seatY must be between ground and standing height")

    def check_values(data, field):
        if isinstance(data, dict):
            for key, value in data.items():
                path = f"{field}.{key}" if field else key
                if key in {"range", "seatRangeY_m", "solesRangeY_m"}:
                    if (not isinstance(value, list) or len(value) != 2 or
                            not all(map(finite_number, value)) or value[0] > value[1]):
                        issues.append(f"{path} must contain an ordered pair of finite values")
                    elif "median" in data and finite_number(data["median"]) and not value[0] <= data["median"] <= value[1]:
                        issues.append(f"{field}.median must be inside its range")
                elif key in {"frames", "samples"} and (type(value) is not int or value <= 0):
                    issues.append(f"{path} must be a positive sample count")
                elif (key.endswith("_m") or key in {"EDGE_Z", "median", "pelvisTurnDegrees", "seconds"}) and not isinstance(value, dict):
                    if not finite_number(value):
                        issues.append(f"{path} must be a finite number")
                else:
                    check_values(value, path)
    check_values(seat, "")
    return issues


def model_nodes(nodes):
    for node in nodes:
        yield node["id"], node
        yield from model_nodes(node.get("children", []))


def runtime_audit(model):
    nodes = dict(model_nodes(model["nodes"]))
    animations = model.get("animations", [])
    failures = {}
    for animation in animations:
        for track in animation["bones"]:
            name = track["boneId"]
            errors = {}
            if facial_bone(name):
                errors["facial_track"] = True
            if name not in nodes:
                errors["unknown_bone"] = True
            else:
                node = nodes[name]
                bind = node.get("translation", (0, 0, 0))
                bind_scale = node.get("scale", (1, 1, 1))
                for key in track["keyframes"]:
                    scale = key.get("scale", bind_scale)
                    translation = key.get("translation", bind)
                    offset = [value - base for value, base in zip(translation, bind, strict=True)]
                    for kind, value in rigid_violations(scale, offset, bone_name(name) == "pelvis").items():
                        errors.setdefault(kind, {"keytime_ms": key["keytime"], "value": value})
            if errors:
                failures[f"{animation['id']}/{name}"] = errors
    return {"actions": [action["id"] for action in animations], "failures": failures}


def write_report(path, data):
    path.write_text(json.dumps(data, indent=2, allow_nan=False) + "\n", encoding="utf8")


def run_logged(command, log):
    with log.open("w", encoding="utf8") as stream:
        return subprocess.run(list(map(str, command)), cwd=ROOT, stdout=stream,
                              stderr=subprocess.STDOUT, check=False).returncode


def audit_character(slug, model_path, args):
    output = OUTPUT / slug
    output.mkdir(parents=True, exist_ok=True)
    report = {"slug": slug, "runtime": str(model_path), "issues": []}
    issues = report["issues"]
    try:
        report["g3db"] = runtime_audit(read_animation_model(model_path))
        if report["g3db"]["failures"]:
            issues.append("G3DB contains invalid animation tracks")
    except (OSError, ValueError, TypeError, KeyError) as error:
        issues.append(f"G3DB audit: {error}")

    if not args.all_g3db:
        source = SOURCES / slug
        seat_path = source / "seat.json"
        try:
            seat = json.loads(seat_path.read_text(encoding="utf-8-sig"))
            issues.extend(f"seat.json: {issue}" for issue in seat_issues(seat, slug))
        except (OSError, ValueError, TypeError, AttributeError) as error:
            issues.append(f"seat.json: {error}")
        blend = source / f"{slug}.blend"
        blender = [args.blender, "--background", "--factory-startup", "--python-exit-code", "1", "--python"]
        blend_report = output / "blend_audit.json"
        if not blend.is_file():
            issues.append(f"Missing editable source: {blend}")
        elif run_logged([*blender, SCRIPTS / "audit_blend.py", "--", "--input", blend,
                         "--report", blend_report], output / "blend_audit.log"):
            issues.append("Blender audit failed. See blend_audit.log")
        else:
            report["blend"] = json.loads(blend_report.read_text(encoding="utf8"))
            if report["blend"]["failures"]:
                issues.append("Blender actions contain invalid animation tracks")
        if args.input:
            qa_report = output / "qa_report.json"
            qa_report.unlink(missing_ok=True)
            verify_args = ["--input", args.input, "--profile", args.profile, "--report", qa_report]
            if args.stance_reference:
                verify_args.extend(("--stance-reference", args.stance_reference))
            if args.garment_penetration_m is not None:
                verify_args.extend(("--garment-penetration-m", args.garment_penetration_m))
            if run_logged([*blender, SCRIPTS / "verify.py", "--", *verify_args], output / "verify.log"):
                issues.append("Clip verification failed. See qa_report.json or verify.log")
            if args.render and qa_report.is_file():
                contact = output / "contact_sheet.png"
                if run_logged([*blender, SCRIPTS / "render_contact_sheet.py", "--",
                               "--input", args.input, "--qa", qa_report, "--out", contact,
                               "--image-python", sys.executable], output / "render.log"):
                    issues.append("Contact sheet render failed. See render.log")
                elif run_logged([sys.executable, ROOT / "tools/inspect_shots.py",
                                 contact.with_name(f"{contact.stem}_panels"), "--fail-on-issues",
                                 "--out", output / "checked_sheet.png", "--json", output / "shots.json"],
                                output / "inspect_shots.log"):
                    issues.append("Screenshot checks failed. See inspect_shots.log")
            elif args.render:
                issues.append("Contact sheet requires a QA report")

    report["status"] = "FAIL" if issues else "PASS"
    destination = output / "audit.json"
    write_report(destination, report)
    print(f"{report['status']} {slug} ({destination.relative_to(ROOT)})")
    return bool(issues)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    target = parser.add_mutually_exclusive_group(required=True)
    target.add_argument("--slug", help="Directory name under assets/source/characters")
    target.add_argument("--all-g3db", action="store_true", help="Audit every shipped character G3DB without Blender")
    parser.add_argument("--blender", type=Path, help="Path to the Blender executable")
    parser.add_argument("--input", type=Path, help="Optional retargeted GLB to verify")
    parser.add_argument("--profile", type=Path, help="Rig profile for --input")
    parser.add_argument("--render", action="store_true", help="Render the verified GLB and inspect its PNG panels")
    parser.add_argument("--stance-reference", type=Path, help="Primary STAND clip GLB for --input")
    parser.add_argument("--garment-penetration-m", type=float, help="Enable the optional skin vs garment check")
    args = parser.parse_args(argv)
    if args.slug and not re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)*", args.slug):
        parser.error("--slug must contain lowercase letters, digits or hyphens")
    if args.slug and (not args.blender or not args.blender.is_file()):
        parser.error("--slug requires an existing --blender path")
    if bool(args.input) != bool(args.profile):
        parser.error("--input and --profile must be used together")
    if not args.input and (args.render or args.stance_reference or args.garment_penetration_m is not None):
        parser.error("Render, stance and garment checks require --input and --profile")
    if args.all_g3db and (args.blender or args.input):
        parser.error("--all-g3db only audits runtime G3DB files")
    for name in ("blender", "input", "profile", "stance_reference"):
        if path := getattr(args, name):
            setattr(args, name, path.resolve())
    if args.all_g3db:
        paths = sorted(RUNTIME.glob("*.g3db"))
        if not paths:
            parser.error("No shipped character G3DB files found")
    else:
        paths = [RUNTIME / f"{args.slug}.g3db"]
    failures = [audit_character(path.stem, path, args) for path in paths]
    return 2 if any(failures) else 0


if __name__ == "__main__":
    raise SystemExit(main())
