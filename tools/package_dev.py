#!/usr/bin/env python3
"""Package the Mariana developer source tree and built JAR; standard library only.

Run the canonical build/test first when game code has changed:
    python3 tools/build.py --test
    python3 tools/build.py --root
    python3 tools/package_dev.py

The game-only package.py also uses the distribution launcher.
"""
from pathlib import Path
import argparse
import hashlib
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
    "assets/source/trintsera",
]
EXCLUDED_DIRS = {"__pycache__", ".git", "node_modules", ".gradle", "tmp"}
EXCLUDED_SUFFIXES = {".pyc", ".class", ".tmp"}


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
        default=ROOT.parent / "output/Mariana_Developer.zip",
        help="Archive destination; defaults to ../output/Mariana_Developer.zip",
    )
    parser.add_argument("--jar", type=Path, help="Use an isolated built JAR instead of the root distribution JAR")
    args = parser.parse_args()
    archive = args.output.expanduser().resolve()
    files = collect_files()
    jar = (args.jar or ROOT / "mariana.jar").resolve()
    if not jar.is_file() or jar.is_symlink():
        raise SystemExit("Build the distribution JAR first: python tools/build.py --root")
    if archive in {path.resolve() for path in files} | {jar}:
        raise SystemExit("Archive destination cannot overwrite a packaged input.")
    packaged = {path.relative_to(ROOT).as_posix(): path for path in files}
    packaged["mariana.jar"] = jar
    packaged["play.bat"] = ROOT / "tools/distribution/play.bat"
    digests = {name: sha256(path) for name, path in packaged.items()}
    archive.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as output:
        for name, path in packaged.items():
            output.write(path, "Mariana/" + name)
    with zipfile.ZipFile(archive) as result:
        bad = result.testzip()
        if bad:
            raise RuntimeError("ZIP integrity failed: " + bad)
        expected = {"Mariana/" + name for name in digests}
        if set(result.namelist()) != expected or len(result.infolist()) != len(expected):
            raise RuntimeError("ZIP inventory mismatch or duplicate entry")
        for name, digest in digests.items():
            actual = hashlib.sha256(result.read("Mariana/" + name)).hexdigest()
            if actual != digest:
                raise RuntimeError("Archived file hash mismatch: " + name)
    print(
        "archive=%s bytes=%d files=%d jar_sha256=%s zip_integrity=passed"
        % (archive, archive.stat().st_size, len(packaged), digests["mariana.jar"])
    )


if __name__ == "__main__":
    main()
