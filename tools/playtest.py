#!/usr/bin/env python3
"""Build and launch a disposable game using a separate, persistent playtest save."""
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main(arguments=()):
    arguments = list(arguments)
    if arguments[:1] == ['agent']:
        forwarded = arguments[1:]
        build = [] if any(arg == '--jar' or arg.startswith('--jar=') for arg in forwarded) else ['--build']
        return subprocess.run([sys.executable, str(ROOT / 'tools/agent.py'), *forwarded, *build], cwd=ROOT).returncode
    scratch = ROOT / "build/playtest-runs"
    scratch.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="run-", dir=scratch) as directory:
        build = subprocess.run([sys.executable, str(ROOT / "tools/build.py"), "--output-dir", directory], cwd=ROOT)
        if build.returncode:
            return build.returncode
        command = ["java"]
        if sys.platform == "darwin":
            command.append("-XstartOnFirstThread")
        command += ["-Xmx3G", "-jar", str(Path(directory) / "mariana.jar"),
                    "--cheats",
                    "--save-dir", str(ROOT / "build/playtest-save"),
                    "--settings-dir", str(ROOT / "build/playtest-settings"), *arguments]
        return subprocess.run(command, cwd=ROOT).returncode


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
