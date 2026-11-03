"""Safety checks for the developer build and playtest entry points."""
from pathlib import Path
from types import SimpleNamespace
from unittest import TestCase, mock
import tempfile
import zipfile

import build
import playtest


class BuildWorkflowTests(TestCase):
    def test_default_build_preserves_root_jar(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            (root / 'lib').mkdir()
            (root / 'lib/dependency.jar').touch()
            (root / 'lib/lwjgl-opengl-3.3.3.jar').touch()
            (root / 'fifth-tide.jar').write_bytes(b'original')
            with mock.patch.object(build, 'ROOT', root), \
                 mock.patch.object(build, 'compile_java', side_effect=lambda files, target, cp: target.mkdir(parents=True)), \
                 mock.patch('sys.argv', ['build.py']):
                build.main()
            self.assertEqual((root / 'fifth-tide.jar').read_bytes(), b'original')
            with zipfile.ZipFile(root / 'build/dev/fifth-tide.jar') as jar:
                self.assertIn(b'../../lib/dependency.jar', jar.read('META-INF/MANIFEST.MF'))
                self.assertNotIn(b'lwjgl-opengl', jar.read('META-INF/MANIFEST.MF'))

    def test_playtest_uses_fresh_jar_and_isolated_save(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with mock.patch.object(playtest, 'ROOT', root), \
                 mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=0)) as run:
                self.assertEqual(playtest.main(), 0)
            build_command, game_command = [call.args[0] for call in run.call_args_list]
            self.assertEqual(Path(build_command[-1]) / 'fifth-tide.jar', Path(game_command[game_command.index('-jar') + 1]))
            self.assertEqual(game_command[game_command.index('--save-dir')+1], str(root / 'build/playtest-save'))
            self.assertEqual(game_command[game_command.index('--settings-dir')+1], str(root / 'build/playtest-settings'))

    def test_failed_build_does_not_launch_game(self):
        with tempfile.TemporaryDirectory() as tmp:
            with mock.patch.object(playtest, 'ROOT', Path(tmp)), \
                 mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=1)) as run:
                self.assertEqual(playtest.main(), 1)
                self.assertEqual(run.call_count, 1)
