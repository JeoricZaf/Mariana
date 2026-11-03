"""CPU-only safety checks; all external processes are mocked."""
from pathlib import Path
from types import SimpleNamespace
from unittest import TestCase, mock
import importlib.util
import json
import tempfile

spec = importlib.util.spec_from_file_location('verify_vulkan_software', Path(__file__).with_name('verify-vulkan-software.py'))
runner = importlib.util.module_from_spec(spec)
spec.loader.exec_module(runner)


class VulkanSoftwareRunnerTests(TestCase):
    def test_driver_override_preserves_source_and_excludes_gl(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            driver = root / 'driver.json'
            original = json.dumps({'file_format_version': '1.0.0', 'ICD': {'library_path': 'cpu.dll', 'api_version': '1.0.0'}})
            driver.write_text(original, encoding='utf-8')
            (root / 'cpu.dll').touch()
            (root / 'lib').mkdir()
            for name in ('lwjgl-vulkan.jar', 'lwjgl-opengl.jar', 'gdx-backend-lwjgl3.jar'):
                (root / 'lib' / name).touch()
            output = root / 'build' / 'software'
            argv = ['verify-vulkan-software.py', '--icd', str(driver), '--output-dir', str(output)]
            with mock.patch.object(runner, 'ROOT', root), mock.patch('sys.argv', argv), \
                 mock.patch.object(runner.subprocess, 'run', return_value=SimpleNamespace(returncode=0)) as run:
                self.assertEqual(runner.main(), 0)
                child = run.call_args_list[1]
                env = child.kwargs['env']
                self.assertEqual(env['VK_DRIVER_FILES'], str(output / 'cpu-driver.json'))
                self.assertEqual(env['VK_ICD_FILENAMES'], env['VK_DRIVER_FILES'])
                self.assertEqual(env['VK_LOADER_LAYERS_DISABLE'], '~implicit~')
                self.assertEqual(env['VK_LAYER_VALIDATE_SYNC'], '1')
                self.assertEqual(child.kwargs['timeout'], 180)
                command = child.args[0]
                classpath = command[command.index('-cp') + 1]
                self.assertIn('lwjgl-vulkan.jar', classpath)
                self.assertNotIn('lwjgl-opengl', classpath)
                self.assertNotIn('gdx-backend-lwjgl3', classpath)
                self.assertIn('com.fifthtide.render.vulkan.VulkanSoftwareChecks', command)
                coordinator = run.call_args_list[2]
                command = coordinator.args[0]
                classpath = command[command.index('-cp') + 1]
                self.assertNotIn('lwjgl-opengl', classpath)
                self.assertIn('gdx-backend-lwjgl3', classpath)
                self.assertIn('com.fifthtide.render.vulkan.VulkanSoftwareDebugChecks', command)
                self.assertEqual(coordinator.kwargs['env'], env)
                self.assertEqual(coordinator.kwargs['timeout'], 180)
                self.assertEqual(driver.read_text(encoding='utf-8'), original)
                self.assertEqual(Path(json.loads((output / 'cpu-driver.json').read_text())['ICD']['library_path']), root / 'cpu.dll')
                run.reset_mock()
                with self.assertRaises(SystemExit):
                    runner.main()
                run.assert_not_called()

    def test_outside_output_never_builds_or_launches(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            with mock.patch.object(runner, 'ROOT', root), \
                 mock.patch('sys.argv', ['verify-vulkan-software.py', '--icd', 'absent.json', '--output-dir', str(root / 'outside')]), \
                 mock.patch.object(runner.subprocess, 'run') as run:
                with self.assertRaises(SystemExit):
                    runner.main()
                run.assert_not_called()
