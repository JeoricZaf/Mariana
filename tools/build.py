#!/usr/bin/env python3
"""Offline Java 17 build. Usage: python3 tools/build.py [--test]."""
from pathlib import Path
import argparse
import os
import re
import shutil
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
MAIN = "com.mariana.DesktopLauncher"

def compile_java(source_files, target, classpath):
    target.mkdir(parents=True, exist_ok=True)
    compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
    args = compiler + ["-encoding", "UTF-8", "--release", "17", "-d", str(target), "-cp", classpath]
    args.extend(str(p) for p in source_files)
    result = subprocess.run(args, cwd=ROOT)
    if result.returncode:
        raise SystemExit(result.returncode)

def manifest_line(name, value):
    text = name + ": " + value
    parts = []
    while len(text.encode("utf-8")) > 70:
        parts.append(text[:70])
        text = " " + text[70:]
    return "\r\n".join(parts + [text]) + "\r\n"

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--test", action="store_true", help="Run deterministic pure-Java game model checks")
    destination = parser.add_mutually_exclusive_group()
    destination.add_argument("--output-dir", type=Path, help="Place classes, tests and JAR below this directory")
    destination.add_argument("--root", action="store_true", help="Explicitly rebuild the root distribution JAR")
    parser.add_argument("--distribution-commit", help="Record the source commit and use a sibling lib directory")
    args = parser.parse_args()
    if args.distribution_commit and (
        not args.output_dir or args.output_dir.resolve() == ROOT
        or not re.fullmatch(r"[0-9a-f]{40}", args.distribution_commit)
    ):
        parser.error("--distribution-commit requires an isolated --output-dir and a full commit SHA")
    libraries = sorted((ROOT / "lib").glob("*.jar"))
    if not libraries:
        raise SystemExit("No dependencies found. Run: python3 tools/fetch-dependencies.py")
    cp = os.pathsep.join(str(p) for p in libraries)
    output = ROOT if args.root else (args.output_dir or ROOT / "build/dev").resolve()
    classes = output / "build" / "classes"
    if classes.exists():
        shutil.rmtree(classes)
    compile_java(sorted((ROOT / "src/main/java").rglob("*.java")), classes, cp)
    resources = ROOT / "src/main/resources"
    if resources.exists():
        shutil.copytree(resources, classes, dirs_exist_ok=True)
    manifest = "Manifest-Version: 1.0\r\n"
    manifest += manifest_line("Main-Class", MAIN)
    if args.distribution_commit:
        manifest += manifest_line("Source-Commit", args.distribution_commit)
        classpath = (p.relative_to(ROOT) for p in libraries)
    else:
        classpath = (Path(os.path.relpath(p, output)) for p in libraries)
    manifest += manifest_line("Class-Path", " ".join(p.as_posix().replace(" ", "%20") for p in classpath))
    manifest += "\r\n"
    jar = output / "mariana.jar"
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("META-INF/MANIFEST.MF", manifest)
        for path in sorted(classes.rglob("*")):
            if path.is_file():
                archive.write(path, path.relative_to(classes).as_posix())
    print("Built " + str(jar))
    if args.test:
        tests = output / "build" / "test-classes"
        if tests.exists():
            shutil.rmtree(tests)
        compile_java(sorted((ROOT / "src/test/java").rglob("*.java")), tests, str(classes) + os.pathsep + cp)
        test_tmp = output / "build" / "test-tmp"
        test_tmp.mkdir(parents=True, exist_ok=True)
        command = ["java", "-Djava.io.tmpdir=" + str(test_tmp), "-ea", "-cp", str(tests) + os.pathsep + str(classes) + os.pathsep + cp,
                   "com.mariana.model.GameSessionTests"]
        raise SystemExit(subprocess.run(command, cwd=ROOT).returncode)

if __name__ == "__main__":
    main()
