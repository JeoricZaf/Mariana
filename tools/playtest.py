#!/usr/bin/env python3
"""Build and launch a disposable game using a separate, persistent playtest save."""
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    scratch = ROOT / "build/playtest-runs"
    scratch.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="run-", dir=scratch) as directory:
        build = subprocess.run([sys.executable, str(ROOT / "tools/build.py"), "--output-dir", directory], cwd=ROOT)
        if build.returncode:
            return build.returncode
        command = ["java"]
        if sys.platform == "darwin":
            command.append("-XstartOnFirstThread")
        command += ["-Xmx1G", "-jar", str(Path(directory) / "fifth-tide.jar"),
                    "--save-dir", str(ROOT / "build/playtest-save"),
                    "--settings-dir", str(ROOT / "build/playtest-settings")]
        return subprocess.run(command, cwd=ROOT).returncode


if __name__ == "__main__":
    sys.exit(main())
