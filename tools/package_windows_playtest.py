#!/usr/bin/env python3
"""Build, test, package and verify a Windows playtest from the checked-out commit."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


ROOT = Path(__file__).resolve().parents[1]
RUNTIME_VERSION = "17.0.21.1+2"
RUNTIME_URL = (
    "https://github.com/adoptium/temurin17-binaries/releases/download/"
    "jdk-17.0.21.1%2B2/OpenJDK17U-jre_x64_windows_hotspot_17.0.21.1_2.zip"
)
RUNTIME_SHA256 = "739d8f2fd286dc2736d55cc8c9260980baefd275ad48cda242335bb0f08e0795"
RUNTIME_ROOT = f"jdk-{RUNTIME_VERSION}-jre/"
RESOURCES = "src/main/resources/"
RAIN_OVERLAY = "assets/rain-splash-overlay.png"
REPRESENTATIVE_ASSETS = (
    "assets/coastal/mariana-logo.png",
    "models/boat/boat.g3db",
    "shaders/ocean.vert",
)
WINDOWS_LAUNCHERS = {
    "Play Mariana.vbs": ROOT / "tools/distribution/play-windows.vbs",
    "play.bat": ROOT / "tools/distribution/play-windows.bat",
}


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, encoding="utf-8")


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def verify_archive(path, expected, jar, commit, libraries, lfs_objects):
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        require(len(names) == len(expected) and set(names) == expected,
                "Playtest ZIP inventory mismatch")
        require(archive.testzip() is None, "Playtest ZIP integrity check failed")
        require(archive.read("Mariana/SOURCE_COMMIT.txt").decode().strip() == commit,
                "Playtest ZIP source commit mismatch")
        with archive.open("Mariana/mariana.jar") as packaged:
            require(hashlib.file_digest(packaged, "sha256").hexdigest() == sha256(jar),
                    "Packaged JAR differs from the fresh build")
        for name, source in WINDOWS_LAUNCHERS.items():
            require(archive.read("Mariana/" + name) == source.read_bytes(),
                    f"Packaged launcher mismatch: {name}")
        require(archive.read("Mariana/" + RAIN_OVERLAY) == (ROOT / RAIN_OVERLAY).read_bytes(),
                "Packaged rain splash overlay mismatch")
    # The embedded JAR matched byte for byte, so inspect the seekable build output.
    with zipfile.ZipFile(jar) as game:
        manifest = game.read("META-INF/MANIFEST.MF").decode().replace("\r\n ", "")
        attributes = dict(line.split(": ", 1) for line in manifest.splitlines() if line)
        require(attributes.get("Source-Commit") == commit, "JAR source commit mismatch")
        require(attributes.get("Main-Class") == "com.mariana.DesktopLauncher", "JAR launch class mismatch")
        require(attributes.get("Class-Path") == " ".join(name.replace(" ", "%20") for name in libraries),
                "JAR classpath does not match packaged libraries")
        require("com/mariana/DesktopLauncher.class" in game.namelist(), "Missing game entry point")
        for asset in REPRESENTATIVE_ASSETS:
            require(game.read(asset) == (ROOT / RESOURCES / asset).read_bytes(),
                    f"Packaged resource mismatch: {asset}")
        for asset, digest in lfs_objects.items():
            with game.open(asset) as stream:
                require(hashlib.file_digest(stream, "sha256").hexdigest() == digest,
                        f"Missing or corrupt Git LFS content in the JAR: {asset}")


def package(work, output, commit, runtime_zip):
    if runtime_zip is None:
        runtime_zip = work / "temurin-jre.zip"
        subprocess.run(["curl", "--fail", "--silent", "--show-error", "--location", "--retry", "3",
                        "--connect-timeout", "30", "--max-time", "120", "--output", str(runtime_zip),
                        RUNTIME_URL], check=True)
    require(sha256(runtime_zip) == RUNTIME_SHA256, "Temurin JRE SHA-256 mismatch")
    print(f"Verified Temurin {RUNTIME_VERSION} SHA-256 {RUNTIME_SHA256}", flush=True)

    lfs_objects = {}
    for line in git("lfs", "ls-files", "--long", f"--include={RESOURCES}**", commit).splitlines():
        digest, _, source = line.split(" ", 2)
        lfs_objects[source.removeprefix(RESOURCES)] = digest

    subprocess.run([sys.executable, "tools/build.py", "--test", "--output-dir", str(work),
                    "--distribution-commit", commit], cwd=ROOT, check=True)
    jar = work / "mariana.jar"
    libraries = sorted(p.relative_to(ROOT).as_posix() for p in (ROOT / "lib").glob("*.jar"))
    notices = git("ls-files", "-z", "--", "third-party-licenses", "third-party-sources").rstrip("\0").split("\0")
    files = {name: ROOT / name for name in
             [*libraries, *notices, "DEPENDENCIES.json", "THIRD_PARTY_NOTICES.md", RAIN_OVERLAY]}
    files.update({"mariana.jar": jar, **WINDOWS_LAUNCHERS})

    staged = work / output.name
    with zipfile.ZipFile(runtime_zip) as runtime, zipfile.ZipFile(staged, "w", zipfile.ZIP_DEFLATED) as archive:
        runtime_files = {}
        for info in runtime.infolist():
            if info.is_dir():
                continue
            require(info.filename.startswith(RUNTIME_ROOT), "Unexpected Temurin runtime directory")
            runtime_files["runtime/" + info.filename.removeprefix(RUNTIME_ROOT)] = info
        for name in ("bin/java.exe", "bin/javaw.exe", "bin/server/jvm.dll", "lib/modules", "legal/java.base/LICENSE",
                     "legal/java.base/ASSEMBLY_EXCEPTION", "release"):
            require("runtime/" + name in runtime_files, f"Missing Temurin file: {name}")
        for name, path in files.items():
            compression = zipfile.ZIP_STORED if path.suffix == ".jar" else zipfile.ZIP_DEFLATED
            archive.write(path, "Mariana/" + name, compress_type=compression)
        for name, info in runtime_files.items():
            with runtime.open(info) as src, archive.open("Mariana/" + name, "w") as dest:
                shutil.copyfileobj(src, dest)
        archive.writestr("Mariana/SOURCE_COMMIT.txt", commit + "\n")
    expected = {"Mariana/" + name for name in [*files, *runtime_files, "SOURCE_COMMIT.txt"]}
    verify_archive(staged, expected, jar, commit, libraries, lfs_objects)

    if os.name == "nt":
        extracted = work / "extracted playtest"
        with zipfile.ZipFile(staged) as archive:
            archive.extractall(extracted)
        player = extracted / "Mariana"
        env = dict(os.environ, PATH=str(Path(os.environ["SystemRoot"]) / "System32"))
        env.pop("JAVA_HOME", None)
        java = subprocess.run([str(player / "runtime/bin/java.exe"), "-version"],
                              env=env, capture_output=True, text=True, check=True, timeout=30)
        require(RUNTIME_VERSION in java.stderr and "64-Bit" in java.stderr,
                f"Unexpected bundled Java version: {java.stderr}")
        subprocess.run(["cmd.exe", "/d", "/c", r".\play.bat", "--agent-help"], cwd=player,
                       env=env, check=True, timeout=30)

    print(f"Verified {len(expected)} ZIP files, JAR SHA-256 {sha256(jar)}")
    os.replace(staged, output)
    print(f"{output} SHA-256 {sha256(output)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--commit", required=True, help="Full SHA of the checked-out commit")
    parser.add_argument("--output-dir", type=Path, default=ROOT / "build/windows-playtest")
    parser.add_argument("--runtime-zip", type=Path, help="Use a local copy of the pinned Temurin ZIP")
    args = parser.parse_args()
    require(re.fullmatch(r"[0-9a-f]{40}", args.commit) and git("rev-parse", "HEAD").strip() == args.commit,
            "The requested source commit does not match checkout HEAD")
    require(not git("status", "--porcelain", "--untracked-files=all", "--", "src", "lib", RAIN_OVERLAY),
            "The game source, resources and libraries must match the checked-out commit")
    output_dir = args.output_dir.resolve()
    output_dir.mkdir(parents=True, exist_ok=True)
    output = output_dir / f"Mariana-Windows-{args.commit[:12]}.zip"
    with tempfile.TemporaryDirectory(prefix="package-", dir=output_dir) as work:
        package(Path(work), output, args.commit, args.runtime_zip)


if __name__ == "__main__":
    main()
