"""Tests for tools/story_brief.py live story parser and progressive-disclosure CLI."""
from __future__ import annotations

import io
import json
import tempfile
from contextlib import redirect_stdout
from pathlib import Path
from unittest import TestCase

import story_brief


class StoryBriefTests(TestCase):
    def test_loads_live_repo_days_and_day_config(self):
        days, day5_ramp = story_brief.load_days()
        self.assertGreaterEqual(len(days), 5)
        self.assertEqual([d["day"] for d in days[:5]], [1, 2, 3, 4, 5])
        for d in days:
            self.assertTrue(d["name"])
            self.assertTrue(d["story"])
            self.assertTrue(d["scenes"])
            self.assertIsNotNone(d["config"])
        self.assertIn("DAY_FIVE_STORM", day5_ramp)

    def test_dynamically_picks_up_new_props_and_neighbours(self):
        with tempfile.TemporaryDirectory() as tmp:
            story_dir = Path(tmp)
            (story_dir / "day1.properties").write_text(
                "\n".join([
                    "day.name=Test Day",
                    "day.story=A fresh test story.",
                    "scenes=prop-note, talk-kuya",
                    "house.tasks=old-photo",
                    "task.old-photo=Look at old photo | living | 1.5 1.2 -2.0 | .3 .3 .05",
                    "shore.neighbours=kuya",
                    "neighbour.kuya=Kuya | -5.0 | 8.0",
                    "scene.prop-note.kind=MONOLOGUE",
                    "scene.prop-note.trigger=task-old-photo",
                    "scene.prop-note.line.1=Carlo | Still here.",
                    "scene.talk-kuya.kind=CUTSCENE",
                    "scene.talk-kuya.trigger=neighbour-kuya",
                    "scene.talk-kuya.line.1=Kuya | Welcome home.",
                ]),
                encoding="utf-8",
            )
            (story_dir / "artifacts.properties").write_text(
                "\n".join([
                    "artifacts=net, hat",
                    "artifact.net=Look at the net | living | 1 1 -1 | .5 .5 .5",
                    "artifact.net.line=Carlo | Papa's net.",
                    "artifact.hat= | living | 2 1.7 -.2 | .3 .3 .1",
                    "artifact.hat.days=2-5",
                ]),
                encoding="utf-8",
            )
            days, ramp = story_brief.load_days(story_dir=story_dir, day_config_java=story_dir / "missing.java")
            self.assertEqual(len(days), 1)
            self.assertEqual(ramp, {})
            d = days[0]
            self.assertEqual(d["tasks"][0]["id"], "old-photo")
            self.assertEqual(d["tasks"][0]["label"], "Look at old photo")
            self.assertEqual((d["tasks"][0]["place"], d["tasks"][0]["y"]), ("living", 1.2))
            self.assertFalse(d["tasks"][0]["required"])
            self.assertEqual(d["tasks"][0]["scenes"], ["prop-note"])
            self.assertEqual([a["id"] for a in d["artifacts"]], ["net"], "the hat is only there from Day 2")
            self.assertIn({"id": "net", "kind": "MONOLOGUE", "trigger": "artifact-net", "speakers": ["Carlo"],
                           "lines": [{"speaker": "Carlo", "text": "Papa's net."}]}, d["scenes"])
            self.assertEqual(d["neighbours"][0]["name"], "Kuya")
            self.assertEqual(d["neighbours"][0]["scenes"], ["talk-kuya"])

    def test_cli_modes_run_cleanly(self):
        for argv in (
            [],
            ["--day", "2"],
            ["--day", "2", "--lines"],
            ["--scene", "family-picture"],
            ["--ashore"],
            ["--triggers"],
            ["--json"],
            ["--day", "5", "--json"],
        ):
            buf = io.StringIO()
            with redirect_stdout(buf):
                code = story_brief.main(argv)
            self.assertEqual(code, 0, argv)
            output = buf.getvalue()
            self.assertTrue(output.strip(), argv)
            if "--json" in argv:
                json.loads(output)

    def test_unknown_day_or_scene_exits_with_helpful_message(self):
        with self.assertRaisesRegex(SystemExit, "Unknown day 99"):
            story_brief.main(["--day", "99"])
        with self.assertRaisesRegex(SystemExit, "Unknown scene 'no-such-scene'"):
            story_brief.main(["--scene", "no-such-scene"])
