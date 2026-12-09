#!/usr/bin/env python3
"""Live story-flow brief parsed from src/main/resources/story/day*.properties and DayConfig.java.

Usage:
  python tools/story_brief.py                  # Compact 5-day overview
  python tools/story_brief.py --day 2          # Detailed view of one day
  python tools/story_brief.py --day 2 --lines  # Include full dialogue lines
  python tools/story_brief.py --scene radio-found
  python tools/story_brief.py --ashore         # All house spots, neighbours, and banners
  python tools/story_brief.py --triggers       # Trigger -> scene index
  python tools/story_brief.py --json           # Machine-readable JSON output
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
STORY_DIR = ROOT / "src" / "main" / "resources" / "story"
DAY_CONFIG_JAVA = ROOT / "src" / "main" / "java" / "com" / "mariana" / "model" / "DayConfig.java"
ENTRY_POINTS = (
    "src/main/java/com/mariana/model/StoryRunner.java",
    "src/main/java/com/mariana/model/DayConfig.java",
    "src/main/java/com/mariana/model/MorningDirector.java",
    "src/main/java/com/mariana/model/AshoreDirector.java",
    "src/main/java/com/mariana/model/EndingDirector.java",
)

_LOAD_RE = re.compile(
    r"load\(\s*(\d+)\s*,\s*(\d+)\s*,\s*([0-9.]+)f?\s*,\s*([0-9.]+)f?\s*,\s*([0-9.]+)f?\s*,\s*(\d+)\s*\)"
)
_CONST_RE = re.compile(r"static\s+final\s+float\s+(DAY_FIVE_[A-Z_]+)\s*=\s*([0-9.]+)f?\s*;")
_DAY_FILE_RE = re.compile(r"^day(\d+)\.properties$")


def parse_properties(path: Path) -> dict[str, str]:
    props: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or line.startswith("!"):
            continue
        sep = -1
        for i, ch in enumerate(line):
            if ch in ("=", ":") and (i == 0 or line[i - 1] != "\\"):
                sep = i
                break
        if sep < 0:
            continue
        key = line[:sep].strip()
        value = line[sep + 1 :].lstrip()
        props[key] = value
    return props


def _split_csv(value: str) -> list[str]:
    return [item.strip() for item in value.split(",") if item.strip()]


def parse_day_config(path: Path = DAY_CONFIG_JAVA) -> tuple[dict[int, dict], dict[str, float]]:
    if not path.is_file():
        return {}, {}
    text = path.read_text(encoding="utf-8")
    configs: dict[int, dict] = {}
    for match in _LOAD_RE.finditer(text):
        day = int(match.group(1))
        configs[day] = {
            "foodTarget": int(match.group(2)),
            "baseStorm": float(match.group(3)),
            "minEventDelay": float(match.group(4)),
            "maxEventDelay": float(match.group(5)),
            "maxHazards": int(match.group(6)),
        }
    day5_ramp = {m.group(1): float(m.group(2)) for m in _CONST_RE.finditer(text)}
    return configs, day5_ramp


def load_days(story_dir: Path = STORY_DIR, day_config_java: Path = DAY_CONFIG_JAVA) -> tuple[list[dict], dict[str, float]]:
    configs, day5_ramp = parse_day_config(day_config_java)
    day_files: list[tuple[int, Path]] = []
    if story_dir.is_dir():
        for path in story_dir.iterdir():
            match = _DAY_FILE_RE.match(path.name)
            if match and path.is_file():
                day_files.append((int(match.group(1)), path))
    day_files.sort(key=lambda pair: pair[0])

    days: list[dict] = []
    for day_num, path in day_files:
        props = parse_properties(path)
        scenes: list[dict] = []
        for scene_id in _split_csv(props.get("scenes", "")):
            prefix = f"scene.{scene_id}."
            lines: list[dict[str, str]] = []
            speakers: list[str] = []
            idx = 1
            while f"{prefix}line.{idx}" in props:
                raw_line = props[f"{prefix}line.{idx}"]
                parts = raw_line.split("|", 1)
                speaker = parts[0].strip()
                text = parts[1].strip() if len(parts) == 2 else ""
                lines.append({"speaker": speaker, "text": text})
                if speaker and speaker not in speakers:
                    speakers.append(speaker)
                idx += 1
            scenes.append({
                "id": scene_id,
                "kind": props.get(f"{prefix}kind", ""),
                "trigger": props.get(f"{prefix}trigger", ""),
                "speakers": speakers,
                "lines": lines,
            })

        spots: list[dict] = []
        spot_ids = [(spot_id, key == "morning.spots") for key in ("morning.spots", "house.spots")
                    for spot_id in _split_csv(props.get(key, ""))]
        for spot_id, morning in spot_ids:
            parts = [p.strip() for p in props.get(f"spot.{spot_id}", "").split("|")]
            trigger = f"spot-{spot_id}"
            linked = [s for s in scenes if s["trigger"] == trigger]
            required_key = "morning.required" if morning else "house.required"
            configured = _split_csv(props.get(required_key, ""))
            required = spot_id in configured if required_key in props else any(s["kind"] == "CUTSCENE" for s in linked)
            spots.append({
                "id": spot_id,
                "label": parts[0] if parts else spot_id,
                "x": float(parts[1]) if len(parts) > 1 and parts[1] else None,
                "z": float(parts[2]) if len(parts) > 2 and parts[2] else None,
                "trigger": trigger,
                "required": required,
                "morning": morning,
                "scenes": [s["id"] for s in linked],
            })

        neighbours: list[dict] = []
        for nb_id in _split_csv(props.get("shore.neighbours", "")):
            parts = [p.strip() for p in props.get(f"neighbour.{nb_id}", "").split("|")]
            prefix_trig = f"neighbour-{nb_id}"
            linked = [s for s in scenes if s["trigger"] == prefix_trig or s["trigger"].startswith(prefix_trig + "-")]
            neighbours.append({
                "id": nb_id,
                "name": parts[0] if parts else nb_id,
                "x": float(parts[1]) if len(parts) > 1 and parts[1] else None,
                "z": float(parts[2]) if len(parts) > 2 and parts[2] else None,
                "scenes": [s["id"] for s in linked],
            })

        morning = None
        if props.get("morning.spots", "").strip():
            greeter_id = props.get("morning.neighbour", "").strip()
            greeter = None
            if greeter_id:
                parts = [p.strip() for p in props.get(f"neighbour.{greeter_id}", "").split("|")]
                at = [p.strip() for p in props.get("morning.neighbour.at", "").split("|")]
                if len(at) == 2 and at[0] and at[1]:
                    parts = parts[:1] + at  # the Morning mark on the lane
                greeter = {
                    "id": greeter_id,
                    "name": parts[0] if parts else greeter_id,
                    "x": float(parts[1]) if len(parts) > 1 and parts[1] else None,
                    "z": float(parts[2]) if len(parts) > 2 and parts[2] else None,
                    "scenes": [s["id"] for s in scenes if s["trigger"] == "morning-neighbour"],
                }
            shore = any(s["trigger"] == "morning-shore" for s in scenes)
            morning = {
                "home": _split_csv(props.get("morning.home", "maria")),
                "neighbour": greeter,
                "departure": "meet Papa at the shore (morning-shore)" if shore
                    else "click the bangka (morning-launch)",
            }

        card = {k[5:]: v for k, v in props.items() if k.startswith("card.")}
        days.append({
            "day": day_num,
            "file": path.relative_to(ROOT).as_posix() if path.is_relative_to(ROOT) else str(path),
            "name": props.get("day.name", ""),
            "story": props.get("day.story", ""),
            "forecast": props.get("day.forecast", ""),
            "card": card,
            "config": configs.get(day_num),
            "scenes": scenes,
            "spots": spots,
            "neighbours": neighbours,
            "morning": morning,
            "banner": props.get("shore.banner", ""),
        })
    return days, day5_ramp


def _format_config(cfg: dict | None, day_num: int, day5_ramp: dict[str, float]) -> str:
    if not cfg:
        return ""
    text = f"typical catch={cfg['foodTarget']} fish, storm={cfg['baseStorm']:.2f}, maxHazards={cfg['maxHazards']}"
    if day_num == 5 and day5_ramp:
        parts = []
        if "DAY_FIVE_DRIZZLE" in day5_ramp:
            parts.append(f"drizzle@{day5_ramp['DAY_FIVE_DRIZZLE']:g}s")
        if "DAY_FIVE_FIRST_LEAK" in day5_ramp:
            parts.append(f"leak@{day5_ramp['DAY_FIVE_FIRST_LEAK']:g}s")
        if "DAY_FIVE_STORM" in day5_ramp:
            parts.append(f"storm@{day5_ramp['DAY_FIVE_STORM']:g}s")
        if parts:
            text += " (" + ", ".join(parts) + ")"
    return text


def format_overview(days: list[dict], day5_ramp: dict[str, float]) -> str:
    out: list[str] = ["Mariana live story brief (from src/main/resources/story/day*.properties + DayConfig.java):"]
    for d in days:
        cfg_str = _format_config(d["config"], d["day"], day5_ramp)
        header = f"\nDay {d['day']} — {d['name']}" + (f" [{cfg_str}]" if cfg_str else "")
        out.append(header)
        if d["story"]:
            out.append(f"  Story: {d['story']}")
        scene_bits = [
            f"{s['id']} ({s['kind']}, trigger={s['trigger']})"
            for s in d["scenes"]
        ]
        out.append("  Scenes: " + (", ".join(scene_bits) if scene_bits else "(none)"))
        for morning, label in ((True, "Morning"), (False, "Ashore")):
            spot_labels = [
                f"{sp['id']} ({'req' if sp['required'] else 'opt'}: \"{sp['label']}\")"
                for sp in d["spots"] if sp["morning"] == morning
            ]
            bits = ["Spots=" + ", ".join(spot_labels)] if spot_labels else []
            if morning and d["morning"] and d["morning"]["neighbour"]:
                bits.append("neighbour=" + d["morning"]["neighbour"]["name"])
            if not morning and d["neighbours"]:
                bits.append("neighbours=" + ", ".join(nb["name"] for nb in d["neighbours"]))
            if not morning and d["banner"]:
                bits.append(f"banner=\"{d['banner']}\"")
            if bits:
                out.append(f"  {label}: " + " | ".join(bits))

    out.append(
        "\nDrill down: --day N [--lines] | --scene <id> | --ashore | --triggers | --json"
    )
    out.append("Code entry points: " + ", ".join(ENTRY_POINTS))
    return "\n".join(out)


def format_day(d: dict, day5_ramp: dict[str, float], include_lines: bool) -> str:
    cfg_str = _format_config(d["config"], d["day"], day5_ramp)
    out = [f"Day {d['day']} — {d['name']} ({d['file']})"]
    if cfg_str:
        out.append(f"  Config: {cfg_str}")
    if d["story"]:
        out.append(f"  Story: {d['story']}")
    if d["forecast"]:
        out.append(f"  Forecast: {d['forecast']}")
    if d["card"]:
        card_bits = ", ".join(f"{k}={v}" for k, v in d["card"].items())
        out.append(f"  Card: {card_bits}")
    if d["banner"]:
        out.append(f"  Banner: {d['banner']}")
    if d["neighbours"]:
        out.append("  Shore neighbours:")
        for nb in d["neighbours"]:
            pos = f" ({nb['x']}, {nb['z']})" if nb["x"] is not None else ""
            out.append(f"    - {nb['id']}: {nb['name']}{pos} -> {', '.join(nb['scenes']) or '(no scene)'}")
    if d["morning"]:
        m = d["morning"]
        out.append(f"  Morning: home={', '.join(m['home'])}; leaves by: {m['departure']}")
        if m["neighbour"]:
            nb = m["neighbour"]
            pos = f" ({nb['x']}, {nb['z']})" if nb["x"] is not None else ""
            out.append(f"    - greeting Neighbour {nb['id']}: {nb['name']}{pos} -> {', '.join(nb['scenes']) or '(no scene)'}")
    if d["spots"]:
        out.append("  House spots:")
        for sp in d["spots"]:
            pos = f" ({sp['x']}, {sp['z']})" if sp["x"] is not None else ""
            req = ("required before leaving" if sp["morning"] else "required before bed") if sp["required"] else "optional"
            out.append(f"    - {sp['id']} [{req}]: \"{sp['label']}\"{pos} -> {', '.join(sp['scenes']) or '(no scene)'}")
    out.append("  Scenes (in file order):")
    for s in d["scenes"]:
        speakers = ", ".join(s["speakers"])
        out.append(f"    - {s['id']} [{s['kind']}] trigger={s['trigger']} speakers=[{speakers}] ({len(s['lines'])} lines)")
        if include_lines:
            for line in s["lines"]:
                out.append(f"        {line['speaker']}: {line['text']}")
    return "\n".join(out)


def format_scene(days: list[dict], scene_id: str) -> str:
    matches: list[tuple[int, dict]] = []
    for d in days:
        for s in d["scenes"]:
            if s["id"] == scene_id:
                matches.append((d["day"], s))
    if not matches:
        all_ids = [s["id"] for d in days for s in d["scenes"]]
        raise SystemExit(f"Unknown scene '{scene_id}'. Available: {', '.join(all_ids)}")
    out: list[str] = []
    for day_num, s in matches:
        out.append(f"Day {day_num} — {s['id']} [{s['kind']}] trigger={s['trigger']}")
        for line in s["lines"]:
            out.append(f"  {line['speaker']}: {line['text']}")
    return "\n".join(out)


def format_ashore(days: list[dict]) -> str:
    out = ["Morning and Ashore spots and neighbours (from day*.properties):"]
    for d in days:
        if not (d["spots"] or d["neighbours"] or d["banner"]):
            out.append(f"Day {d['day']} ({d['name']}): (no house.spots / shore.neighbours)")
            continue
        out.append(f"Day {d['day']} ({d['name']}):")
        if d["banner"]:
            out.append(f"  banner: {d['banner']}")
        for nb in d["neighbours"]:
            pos = f" ({nb['x']}, {nb['z']})" if nb["x"] is not None else ""
            out.append(f"  neighbour {nb['id']}: {nb['name']}{pos} -> {', '.join(nb['scenes'])}")
        for sp in d["spots"]:
            pos = f" ({sp['x']}, {sp['z']})" if sp["x"] is not None else ""
            req = "required" if sp["required"] else "optional"
            label = "Morning spot" if sp["morning"] else "spot"
            out.append(f"  {label} {sp['id']} [{req}]: \"{sp['label']}\"{pos} -> {', '.join(sp['scenes'])}")
        if d["morning"]:
            m = d["morning"]
            out.append(f"  Morning home: {', '.join(m['home'])}; leaves by: {m['departure']}")
            if m["neighbour"]:
                nb = m["neighbour"]
                pos = f" ({nb['x']}, {nb['z']})" if nb["x"] is not None else ""
                out.append(f"  Morning neighbour {nb['id']}: {nb['name']}{pos} -> {', '.join(nb['scenes'])}")
        if any(sp["morning"] for sp in d["spots"]):
            scenes = [s["id"] for s in d["scenes"] if s["trigger"].startswith(("morning-", "door-"))]
            out.append("  Morning scenes outside Spots: " + ", ".join(scenes))
    return "\n".join(out)


def format_triggers(days: list[dict]) -> str:
    out = ["Scene triggers (in day order):"]
    for d in days:
        for s in d["scenes"]:
            out.append(f"  Day {d['day']} | {s['trigger']:<22} -> {s['id']} ({s['kind']})")
    return "\n".join(out)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Live story-flow brief from Mariana's game files.")
    parser.add_argument("--day", type=int, help="Show details for one day number (e.g. 1..5)")
    parser.add_argument("--scene", help="Show full dialogue lines for one scene ID")
    parser.add_argument("--lines", action="store_true", help="Include dialogue lines (with --day or overview)")
    parser.add_argument("--ashore", action="store_true", help="Show ashore spots, neighbours, and banners")
    parser.add_argument("--triggers", action="store_true", help="Show trigger -> scene index")
    parser.add_argument("--json", action="store_true", help="Emit JSON instead of plain text")
    args = parser.parse_args(argv)

    days, day5_ramp = load_days()
    if not days:
        raise SystemExit(f"No day*.properties found under {STORY_DIR}")

    if args.day is not None:
        selected = [d for d in days if d["day"] == args.day]
        if not selected:
            valid = ", ".join(str(d["day"]) for d in days)
            raise SystemExit(f"Unknown day {args.day}. Available: {valid}")
        if args.json:
            print(json.dumps(selected[0], indent=2, ensure_ascii=False))
        else:
            print(format_day(selected[0], day5_ramp, include_lines=args.lines))
        return 0

    if args.scene:
        if args.json:
            found = [
                {"day": d["day"], **s}
                for d in days
                for s in d["scenes"]
                if s["id"] == args.scene
            ]
            if not found:
                raise SystemExit(f"Unknown scene '{args.scene}'")
            print(json.dumps(found[0] if len(found) == 1 else found, indent=2, ensure_ascii=False))
        else:
            print(format_scene(days, args.scene))
        return 0

    if args.ashore:
        if args.json:
            payload = [
                {
                    "day": d["day"],
                    "name": d["name"],
                    "banner": d["banner"],
                    "neighbours": d["neighbours"],
                    "spots": d["spots"],
                }
                for d in days
            ]
            print(json.dumps(payload, indent=2, ensure_ascii=False))
        else:
            print(format_ashore(days))
        return 0

    if args.triggers:
        if args.json:
            payload = [
                {"day": d["day"], "trigger": s["trigger"], "scene": s["id"], "kind": s["kind"]}
                for d in days
                for s in d["scenes"]
            ]
            print(json.dumps(payload, indent=2, ensure_ascii=False))
        else:
            print(format_triggers(days))
        return 0

    if args.json:
        print(json.dumps({"days": days, "day5Ramp": day5_ramp, "entryPoints": list(ENTRY_POINTS)}, indent=2, ensure_ascii=False))
    elif args.lines:
        print("\n\n".join(format_day(d, day5_ramp, include_lines=True) for d in days))
    else:
        print(format_overview(days, day5_ramp))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
