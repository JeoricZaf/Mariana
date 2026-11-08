#!/usr/bin/env python3
"""Package the full Fifth Tide developer handover; standard library only.

Run the canonical build/test first when game code has changed:
    python3 tools/build.py --test
    python3 tools/build.py --root
    python3 tools/package_codex.py

The game-only package.py also uses the distribution launcher.
"""
from pathlib import Path
import argparse
import hashlib
import json
import zipfile

ROOT = Path(__file__).resolve().parents[1]
TOP_FILES = [
    "AGENTS.md", ".gitignore", ".graphifyignore",
    "README.md", "THIRD_PARTY_NOTICES.md", "DEPENDENCIES.json",
    "build.gradle", "settings.gradle",
    "play.sh", "play.command", "play.bat",
]
DIRECTORIES = [
    "src", "lib", "tools", "docs", "third-party-licenses",
    "third-party-sources", "previews",
    "assets/source/realistic", "assets/source/viewmodels", "assets/source/fish",
    "assets/source/malitbog",
]
EXCLUDED_DIRS = {"__pycache__", ".git", "node_modules", ".gradle", "tmp"}
EXCLUDED_SUFFIXES = {".pyc", ".class", ".tmp"}
BASELINE_MANIFEST = ROOT / "docs/reference/ORIGINAL_BUILD_MANIFEST.json"


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def collect_files():
    files = []
    for name in TOP_FILES:
        path = ROOT / name
        if not path.is_file():
            raise SystemExit("Missing required package file: " + name)
        files.append(path)
    for name in DIRECTORIES:
        directory = ROOT / name
        if not directory.is_dir():
            raise SystemExit("Missing required package directory: " + name)
        files.extend(
            path for path in directory.rglob("*")
            if path.is_file()
            and not EXCLUDED_DIRS.intersection(path.relative_to(ROOT).parts)
            and path.suffix not in EXCLUDED_SUFFIXES
        )
    for path in files:
        if path.is_symlink() or not path.resolve().is_relative_to(ROOT.resolve()):
            raise SystemExit("Package only regular project files: " + str(path))
    return sorted(set(files))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--output", type=Path,
        default=ROOT.parent / "output/Fifth_Tide_Codex_Kickoff.zip",
        help="Archive destination; defaults to ../output/Fifth_Tide_Codex_Kickoff.zip",
    )
    parser.add_argument("--jar", type=Path, help="Use an isolated built JAR instead of the root distribution JAR")
    args = parser.parse_args()
    archive = args.output.expanduser().resolve()
    files = collect_files()
    jar = (args.jar or ROOT / "fifth-tide.jar").resolve()
    if not jar.is_file() or jar.is_symlink():
        raise SystemExit("Build the distribution JAR first: python tools/build.py --root")
    if archive in {path.resolve() for path in files} | {jar}:
        raise SystemExit("Archive destination cannot overwrite a packaged input.")
    packaged = {path.relative_to(ROOT).as_posix(): path for path in files}
    packaged["fifth-tide.jar"] = jar
    packaged["play.bat"] = ROOT / "tools/distribution/play.bat"
    baseline = json.loads(BASELINE_MANIFEST.read_text(encoding="utf-8"))
    manifest = {
        "title": "Fifth Tide",
        "package_kind": "codex_kickoff",
        "status": "Playable Java/LibGDX class-project prototype with continuation handoff",
        "java_release": 17,
        "libgdx": "1.14.2",
        "lwjgl": "3.3.3",
        "proposal": "docs/reference/Fisherman_Game_Proposal_draft1.pdf",
        "entry_guide": "README.md",
        "developer_handover": "docs/DEVELOPMENT.md",
        "agent_instructions": "AGENTS.md",
        "baseline_manifest": BASELINE_MANIFEST.relative_to(ROOT).as_posix(),
        "baseline_jar_sha256": baseline["jar_sha256"],
        "jar_sha256": sha256(jar),
        "files": {name: sha256(path) for name, path in packaged.items()},
    }
    manifest_bytes = (json.dumps(manifest, indent=2) + "\n").encode("utf-8")
    (ROOT / "BUILD_MANIFEST.json").write_bytes(manifest_bytes)
    archive.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as output:
        for name, path in packaged.items():
            output.write(path, "Fifth_Tide/" + name)
        output.writestr("Fifth_Tide/BUILD_MANIFEST.json", manifest_bytes)
    with zipfile.ZipFile(archive) as result:
        bad = result.testzip()
        if bad:
            raise RuntimeError("ZIP integrity failed: " + bad)
        expected = {"Fifth_Tide/" + name for name in manifest["files"]}
        expected.add("Fifth_Tide/BUILD_MANIFEST.json")
        if set(result.namelist()) != expected or len(result.infolist()) != len(expected):
            raise RuntimeError("ZIP inventory mismatch or duplicate entry")
        for name, digest in manifest["files"].items():
            actual = hashlib.sha256(result.read("Fifth_Tide/" + name)).hexdigest()
            if actual != digest:
                raise RuntimeError("Archived file hash mismatch: " + name)
    print(json.dumps({
        "archive": str(archive),
        "bytes": archive.stat().st_size,
        "files": len(packaged) + 1,
        "jar_sha256": manifest["jar_sha256"],
        "manifest_hashes_verified": len(files),
        "zip_integrity": "passed",
    }, indent=2))


if __name__ == "__main__":
    main()

