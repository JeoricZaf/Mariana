#!/usr/bin/env python3
"""Build/run the explicit hidden, no-OpenGL real Vulkan GPU contract fixture."""
from pathlib import Path
import argparse
import os
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
DEFAULT = ROOT / "build/verification/vulkan"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-dir", type=Path, default=DEFAULT)
    parser.add_argument("--skip-build", action="store_true")
    args = parser.parse_args()
    output = args.output_dir.resolve()
    if not output.is_relative_to(ROOT / "build"):
        parser.error("GPU verification output must be below the repository's build/ directory")
    output.mkdir(parents=True, exist_ok=True)
    build = output / "slice"
    if not args.skip_build:
        result = subprocess.run([sys.executable, str(ROOT / "tools/build.py"), "--test", "--output-dir", str(build)], cwd=ROOT)
        if result.returncode:
            return result.returncode
    # Deliberately OMIT the OpenGL module and LibGDX application backend: this
    # fixture cannot create a GL context or quietly use the existing renderer.
    libraries = [p for p in sorted((ROOT / "lib").glob("*.jar"))
                 if not p.name.startswith(("lwjgl-opengl", "gdx-backend-lwjgl3"))]
    classes = [build / "build/test-classes", build / "build/classes"]
    cp = os.pathsep.join(str(p) for p in classes + libraries)
    command = ["java", "-ea", "-Djava.awt.headless=true", "--enable-native-access=ALL-UNNAMED",
               "-cp", cp, "com.fifthtide.render.vulkan.VulkanGpuTests", str(output / "gpu")]
    if sys.platform == "darwin":
        command.insert(1, "-XstartOnFirstThread")
    result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    (output / "gpu-process.log").write_text(result.stdout, encoding="utf-8")
    print(result.stdout)
    return result.returncode


if __name__ == "__main__":
    raise SystemExit(main())
