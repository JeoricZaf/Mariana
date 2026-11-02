#!/usr/bin/env python3
"""Run the project's isolated Graphify installation; use `setup` once per checkout."""
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
ENV = ROOT / ".graphify-venv"
VERSION = "0.9.96"


def main():
    if sys.version_info < (3, 10):
        sys.exit("Graphify requires Python 3.10 or newer.")
    windows = os.name == "nt"
    python = ENV / ("Scripts/python.exe" if windows else "bin/python")
    cli = ENV / ("Scripts/graphify.exe" if windows else "bin/graphify")
    args = sys.argv[1:]
    if args == ["setup"]:
        if not python.exists():
            subprocess.run([sys.executable, "-m", "venv", str(ENV)], check=True)
        subprocess.run([str(python), "-m", "pip", "install", "graphifyy==" + VERSION], check=True)
        subprocess.run([str(cli), "--version"], check=True)
        return
    isolated_python = ROOT / ".graphify-runtime" / "venv" / ("Scripts/python.exe" if windows else "bin/python")
    if isolated_python.exists():
        raise SystemExit(subprocess.run([str(isolated_python), "-m", "graphify", *(args or ["--help"])], cwd=ROOT).returncode)
    if not cli.exists():
        sys.exit("Graphify is not set up in this checkout. Run: python tools/graphify.py setup")
    if not args:
        args = ["--help"]
    raise SystemExit(subprocess.run([str(cli), *args], cwd=ROOT).returncode)


if __name__ == "__main__":
    main()
