#!/usr/bin/env python3
"""Offline Java 17 build. Usage: python3 tools/build.py [--test]."""
from pathlib import Path
import argparse
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
MAIN = "com.mariana.DesktopLauncher"
# Tool checks that need no display. test_agent.py and test_debug_mode.py need OpenGL 4.3; run them by hand.
TOOL_CHECKS = (
    ["-m", "unittest", "discover", "-s", "tools", "-p", "test_graphify.py"],
    ["-m", "unittest", "discover", "-s", "tools", "-p", "test_boat_materials.py"],
    ["-m", "unittest", "discover", "-s", "tools", "-p", "test_build_workflow.py"],
    ["-m", "unittest", "discover", "-s", "tools", "-p", "test_story_brief.py"],
    ["-m", "unittest", "discover", "-s", "tools", "-p", "test_inspect_shots.py"],
    ["-m", "unittest", "discover", "-s", "tools/asset_pipeline", "-p", "test_*.py"],
    ["-m", "unittest", "tools/asset_pipeline/animation/test_animation_pipeline.py"],
    # Audits source coverage and checks exported house meshes for z-fighting.
    ["tools/asset_pipeline/pipeline.py", "validate"],
)

def javac_quote(value):
    text = str(value).replace("\\", "/").replace('"', '\\"')
    return '"' + text + '"'

def compile_java(source_files, target, classpath):
    target.mkdir(parents=True, exist_ok=True)
    compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
    # Pass options and sources via an @argfile so deep worktree paths never exceed
    # Windows CreateProcess's 32,767-character command-line limit (WinError 206).
    arg_lines = ["-encoding", "UTF-8", "--release", "17", "-d", javac_quote(target), "-cp", javac_quote(classpath)]
    arg_lines.extend(javac_quote(p) for p in source_files)
    argfile = None
    try:
        with tempfile.NamedTemporaryFile("w", encoding="utf-8", suffix=".args", dir=target.parent, delete=False) as handle:
            handle.write("\n".join(arg_lines) + "\n")
            argfile = Path(handle.name)
        result = subprocess.run(compiler + ["@" + str(argfile)], cwd=ROOT)
    finally:
        if argfile is not None:
            argfile.unlink(missing_ok=True)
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
    parser.add_argument("--test", action="store_true", help="Run the game model checks and the tool checks CI runs")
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
    # Writing into a running game's JAR succeeds and corrupts that game, so build
    # beside it and swap: Windows refuses the swap while the JAR is held open.
    staged = output / "mariana.jar.tmp"
    with zipfile.ZipFile(staged, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("META-INF/MANIFEST.MF", manifest)
        for path in sorted(classes.rglob("*")):
            if path.is_file():
                archive.write(path, path.relative_to(classes).as_posix())
    try:
        os.replace(staged, jar)
    except PermissionError:
        staged.unlink(missing_ok=True)
        raise SystemExit(str(jar) + " is in use; close the running game and build again")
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
        failed = subprocess.run(command, cwd=ROOT).returncode
        for check in TOOL_CHECKS:
            result = subprocess.run([sys.executable, *check], cwd=ROOT, capture_output=True, text=True)
            print(("PASS " if result.returncode == 0 else "FAIL ") + " ".join(check))
            if result.returncode:
                print(result.stdout + result.stderr)
                failed = failed or result.returncode
        raise SystemExit(failed)

if __name__ == "__main__":
    main()
