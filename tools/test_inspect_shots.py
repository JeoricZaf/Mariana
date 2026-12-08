import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]


def shot(path, age_minutes):
    image = Image.new("RGB", (64, 36), (40, 60, 90))
    ImageDraw.Draw(image).rectangle([8, 8, 40, 28], fill=(220, 200, 120))
    image.save(path)
    stamp = path.stat().st_mtime - age_minutes * 60
    os.utime(path, (stamp, stamp))


class InspectShotsStaleTests(unittest.TestCase):
    def inspect(self, folder, *extra):
        report = Path(folder) / "report.json"
        done = subprocess.run([sys.executable, str(ROOT / "tools/inspect_shots.py"), str(folder),
                               "--json", str(report), "--fail-on-issues", *extra],
                              capture_output=True, text=True)
        return done.returncode, json.loads(report.read_text(encoding="utf-8"))

    def test_leftover_from_an_older_run_fails(self):
        with tempfile.TemporaryDirectory() as folder:
            shot(Path(folder) / "01-fresh.png", 0)
            shot(Path(folder) / "02-fresh.png", 5)
            shot(Path(folder) / "03-leftover.png", 10 * 24 * 60)
            code, report = self.inspect(folder)
            self.assertEqual(code, 2)
            self.assertEqual(list(report["issues"]), ["03-leftover.png"])
            self.assertIn("stale", report["issues"]["03-leftover.png"][0])

    def test_one_run_passes_and_the_check_can_be_disabled(self):
        with tempfile.TemporaryDirectory() as folder:
            shot(Path(folder) / "01-fresh.png", 0)
            shot(Path(folder) / "02-fresh.png", 30)
            self.assertEqual(self.inspect(folder)[0], 0)
            shot(Path(folder) / "03-leftover.png", 600)
            self.assertEqual(self.inspect(folder, "--max-age-gap", "0")[0], 0)


if __name__ == "__main__":
    unittest.main()
