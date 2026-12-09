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
            (root / 'mariana.jar').write_bytes(b'original')
            with mock.patch.object(build, 'ROOT', root), \
                 mock.patch.object(build, 'compile_java', side_effect=lambda files, target, cp: target.mkdir(parents=True)), \
                 mock.patch('sys.argv', ['build.py']):
                build.main()
            self.assertEqual((root / 'mariana.jar').read_bytes(), b'original')
            with zipfile.ZipFile(root / 'build/dev/mariana.jar') as jar:
                self.assertIn(b'../../lib/dependency.jar', jar.read('META-INF/MANIFEST.MF'))

    def test_build_refuses_a_jar_held_by_a_running_game(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            (root / 'lib').mkdir()
            (root / 'lib/dependency.jar').touch()
            (root / 'mariana.jar').write_bytes(b'running')
            held = PermissionError('held open')
            with mock.patch.object(build, 'ROOT', root), \
                 mock.patch.object(build, 'compile_java', side_effect=lambda files, target, cp: target.mkdir(parents=True)), \
                 mock.patch.object(build.os, 'replace', side_effect=held), \
                 mock.patch('sys.argv', ['build.py', '--root']):
                with self.assertRaisesRegex(SystemExit, 'close the running game'):
                    build.main()
            self.assertEqual((root / 'mariana.jar').read_bytes(), b'running')
            self.assertFalse((root / 'mariana.jar.tmp').exists())

    def test_playtest_uses_fresh_jar_and_isolated_save(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with mock.patch.object(playtest, 'ROOT', root), \
                 mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=0)) as run:
                self.assertEqual(playtest.main(), 0)
            build_command, game_command = [call.args[0] for call in run.call_args_list]
            self.assertEqual(Path(build_command[-1]) / 'mariana.jar', Path(game_command[game_command.index('-jar') + 1]))
            self.assertIn('-Xmx3G', game_command)
            self.assertIn('--cheats', game_command)
            self.assertEqual(game_command[game_command.index('--save-dir')+1], str(root / 'build/playtest-save'))
            self.assertEqual(game_command[game_command.index('--settings-dir')+1], str(root / 'build/playtest-settings'))

    def test_playtest_forwards_human_options(self):
        with tempfile.TemporaryDirectory() as tmp:
            with mock.patch.object(playtest, 'ROOT', Path(tmp)), \
                 mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=0)) as run:
                self.assertEqual(playtest.main(['--mute', '--size', '960x540']), 0)
            self.assertEqual(run.call_args_list[-1].args[0][-3:], ['--mute', '--size', '960x540'])

    def test_agent_reuses_cli_and_preserves_exit_status(self):
        for arguments in (['start'], ['state'], ['console', 'exec', 'help'], ['stop']):
            with self.subTest(arguments=arguments), \
                 mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=7)) as run:
                self.assertEqual(playtest.main(['agent', *arguments]), 7)
            self.assertEqual(run.call_count, 1)
            self.assertEqual(run.call_args.args[0][2:], [*arguments, '--build'])
            self.assertEqual(Path(run.call_args.args[0][1]).name, 'agent.py')

    def test_explicit_agent_jar_is_respected(self):
        with mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=0)) as run:
            playtest.main(['agent', 'help', '--jar', 'chosen.jar'])
        self.assertNotIn('--build', run.call_args.args[0])

    def test_batch_forwards_all_resolution_branches_without_agent_pause(self):
        batch=(Path(__file__).resolve().parents[1] / 'play.bat').read_text()
        invocations=[line.strip() for line in batch.splitlines() if 'tools\\playtest.py' in line]
        self.assertEqual(3, len(invocations))
        self.assertTrue(all(line.endswith('%*') for line in invocations))
        self.assertIn('if /i "%~1"=="agent" exit /b %play_exit%', batch)

    def test_failed_build_does_not_launch_game(self):
        with tempfile.TemporaryDirectory() as tmp:
            with mock.patch.object(playtest, 'ROOT', Path(tmp)), \
                 mock.patch.object(playtest.subprocess, 'run', return_value=SimpleNamespace(returncode=1)) as run:
                self.assertEqual(playtest.main(), 1)
                self.assertEqual(run.call_count, 1)

    def test_compile_java_uses_argfile_and_cleans_it_up(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            target = root / 'build/classes'
            sources = [root / f'src/File{i}.java' for i in range(5)]
            captured = {}

            def fake_run(cmd, cwd=None):
                captured['cmd'] = cmd
                argfile = Path(cmd[-1][1:])
                captured['argfile'] = argfile
                captured['content'] = argfile.read_text(encoding='utf-8')
                return SimpleNamespace(returncode=0)

            with mock.patch.object(build, 'ROOT', root), \
                 mock.patch.object(build.shutil, 'which', return_value='javac'), \
                 mock.patch.object(build.subprocess, 'run', side_effect=fake_run):
                build.compile_java(sources, target, str(root / 'lib/a.jar'))

            self.assertEqual(len(captured['cmd']), 2)
            self.assertEqual(captured['cmd'][0], 'javac')
            self.assertTrue(captured['cmd'][1].startswith('@'))
            self.assertFalse(captured['argfile'].exists())
            for source in sources:
                self.assertIn(source.as_posix(), captured['content'])
