"""Checks for the project-local Graphify launcher without network access."""
from pathlib import Path
from unittest import TestCase, mock
import graphify


class GraphifyLauncherTests(TestCase):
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
        self.assertEqual(args[0][1:], ["query", "Boat"])
        self.assertEqual(kwargs["cwd"], graphify.ROOT)
        self.assertIsInstance(Path(args[0][0]), Path)
