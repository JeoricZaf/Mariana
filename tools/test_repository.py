"""Repository hygiene checks; run: python -m unittest discover -s tools -p 'test_*.py'."""
from pathlib import Path
import unittest

import package_codex

ROOT = Path(__file__).resolve().parents[1]


class RepositoryHygieneTests(unittest.TestCase):
    def test_package_uses_canonical_agent_entrypoint(self):
        legacy = {"CLAUDE.md", "HANDOVER.md", "START_HERE.md", "AGENT_PROMPT.txt", "CODEX_PROMPT.txt"}
        self.assertFalse(legacy.intersection(package_codex.TOP_FILES))
        self.assertTrue({"AGENTS.md", "README.md", ".graphifyignore"}.issubset(package_codex.TOP_FILES))

    def test_legacy_entrypoints_do_not_return(self):
        for name in ("CLAUDE.md", "HANDOVER.md", "START_HERE.md", "AGENT_PROMPT.txt", "CODEX_PROMPT.txt", "docs/codex", "docs/handover", "docs/verification"):
            with self.subTest(path=name):
                self.assertFalse((ROOT / name).exists(), name)

    def test_agent_instructions_stay_small(self):
        text = (ROOT / "AGENTS.md").read_text(encoding="utf-8")
        self.assertLessEqual(len(text), 6000, "Move task history out of agent instructions")
        self.assertLessEqual(len(text.splitlines()), 100)

    def test_distribution_inputs_exist_without_generated_graph(self):
        self.assertTrue(all((ROOT / name).is_file() for name in package_codex.TOP_FILES), "Required distribution inputs are missing")
        files = package_codex.collect_files()
        self.assertTrue(package_codex.BASELINE_MANIFEST.is_file())
        self.assertEqual(package_codex.BASELINE_MANIFEST.relative_to(ROOT).as_posix(), "docs/reference/ORIGINAL_BUILD_MANIFEST.json")
        self.assertFalse(any("graphify-out" in path.relative_to(ROOT).parts or "build" in path.relative_to(ROOT).parts for path in files))
        self.assertNotIn(ROOT / "fifth-tide.jar", files)


if __name__ == "__main__":
    unittest.main()
