"""Checks for the project-local Graphify launcher without network access."""
from pathlib import Path
from unittest import TestCase, mock
import graphify
import os
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[1]
# The same interpreters tools/graphify.cmd looks for, in the same order.
PROJECT_PYTHONS = (ROOT / ".graphify-runtime" / "venv" / "Scripts" / "python.exe",
                   ROOT / ".graphify-venv" / "Scripts" / "python.exe")


class GraphifyLauncherTests(TestCase):
    @unittest.skipUnless(os.name == "nt", "Windows launcher")
    @unittest.skipUnless(any(p.is_file() for p in PROJECT_PYTHONS),
                         "graphify project runtime not set up; run python tools/graphify.py setup")
    def test_windows_launcher_runs_pinned_graphify_without_python_on_path(self):
        root = ROOT
        launcher = root / "tools" / "graphify.cmd"
        self.assertTrue(launcher.is_file(), "Windows Graphify entry point is missing")
        env = os.environ.copy()
        env["PATH"] = os.path.join(os.environ["SystemRoot"], "System32")
        result = subprocess.run([os.environ["COMSPEC"], "/d", "/c", str(launcher), "--version"],
                                cwd=root, env=env, text=True, capture_output=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("graphify 0.9.96", result.stdout)

    @mock.patch("graphify.subprocess.run")
    @mock.patch("graphify.Path.exists", return_value=True)
    @mock.patch("graphify.sys.argv", ["graphify.py", "query", "Boat"])
    def test_wrapper_prefers_self_contained_runtime(self, exists, run):
        run.return_value.returncode = 0
        with self.assertRaises(SystemExit):
            graphify.main()
        command = run.call_args.args[0]
        self.assertIn(".graphify-runtime", command[0])
        self.assertEqual(command[1:], ["-m", "graphify", "query", "Boat"])

    @mock.patch("graphify.subprocess.run")
    @mock.patch("graphify.Path.exists", return_value=False)
    @mock.patch("graphify.sys.argv", ["graphify.py", "query", "Boat"])
    def test_missing_setup_has_helpful_error(self, exists, run):
        with self.assertRaisesRegex(SystemExit, "graphify.py setup"):
            graphify.main()
        run.assert_not_called()

    @mock.patch("graphify.subprocess.run")
    @mock.patch("graphify.Path.exists", return_value=True)
    @mock.patch("graphify.sys.argv", ["graphify.py", "query", "Boat"])
    def test_forwards_arguments_and_exit_code(self, exists, run):
        run.return_value.returncode = 7
        with self.assertRaises(SystemExit) as result:
            graphify.main()
        self.assertEqual(result.exception.code, 7)
        args, kwargs = run.call_args
        self.assertEqual(args[0][-2:], ["query", "Boat"])
        self.assertEqual(kwargs["cwd"], graphify.ROOT)
        self.assertIsInstance(Path(args[0][0]), Path)
