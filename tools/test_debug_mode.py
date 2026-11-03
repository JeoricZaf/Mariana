"""Isolated-JAR CLI checks; graphics captures require FIFTH_TIDE_GRAPHICS_TESTS=1.

Review docs/VULKAN_BACKEND.md before explicitly enabling hardware graphics.
"""
import hashlib
import json
import os
import sys
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / 'build/verification/developer-mode'


class DebugModeIntegration(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        WORK.mkdir(parents=True, exist_ok=True)
        cls.build = tempfile.TemporaryDirectory(prefix='cli-', dir=WORK)
        cls.addClassCleanup(cls.build.cleanup)
        result = subprocess.run([sys.executable, str(ROOT / 'tools/build.py'), '--output-dir', cls.build.name],
                                cwd=ROOT, capture_output=True, text=True, timeout=180)
        if result.returncode:
            raise AssertionError(result.stdout + result.stderr)
        cls.jar = Path(cls.build.name) / 'fifth-tide.jar'

    def setUp(self):
        WORK.mkdir(parents=True, exist_ok=True)
        self.temp = tempfile.TemporaryDirectory(dir=WORK)
        self.addCleanup(self.temp.cleanup)
        self.base = Path(self.temp.name)
        self.home = self.base / 'home'
        self.home.mkdir()
        self.sentinel = self.home / '.fifth-tide/save.properties'
        self.sentinel.parent.mkdir()
        self.sentinel.write_bytes(b'campaign sentinel: never read or modify')
        self.before = hashlib.sha256(self.sentinel.read_bytes()).hexdigest()

    def run_java(self, *args, timeout=120):
        result = subprocess.run(['java', '-Duser.home=' + str(self.home), *args],
                                cwd=ROOT, capture_output=True, text=True, timeout=timeout)
        self.assertEqual(self.before, hashlib.sha256(self.sentinel.read_bytes()).hexdigest())
        self.assertEqual([self.sentinel], [p for p in self.home.rglob('*') if p.is_file()])
        return result

    def script(self, name='rough', steps=180):
        path = self.base / 'script.json'
        path.write_text(json.dumps({'version': 1, 'commands': [
            {'action': 'scenario', 'name': name},
            {'action': 'overlay', 'name': 'water', 'enabled': True},
            {'action': 'overlay', 'name': 'spatial', 'enabled': True},
            {'action': 'step', 'count': steps}, {'action': 'capture'}, {'action': 'quit'}]}))
        return path

    def capture(self, path):
        result = self.run_java('-jar', str(self.jar), '--debug', '--debug-script', str(path), '--mute', '--size', '960x540')
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        markers = [s[13:] for s in result.stdout.splitlines() if s.startswith('DEBUG_RESULT ')]
        self.assertEqual(1, len(markers), result.stdout)
        data = json.loads(Path(markers[0]).read_text())
        self.assertTrue(data['ok'])
        self.assertEqual(6, len(data['commands']))
        capture = Path(data['captures'][0])
        state = json.loads((capture / 'state.json').read_text())
        png = (capture / 'frame.png').read_bytes()
        self.assertEqual(b'\x89PNG\r\n\x1a\n', png[:8])
        self.assertEqual(tuple(state['backbufferSize']), struct.unpack('>II', png[16:24]))
        self.assertEqual(180, state['fixedStepCount'])
        self.assertEqual('rough', state['scenario'])
        self.assertEqual(72831, state['seed'])
        self.assertEqual(16, len(state['renderer']['matrix']))
        self.assertEqual(5, len(state['renderer']['samples']))
        self.assertEqual(state['captureFrame'], state['renderer']['frame'])
        self.assertEqual(state['renderFrame'], state['renderer']['frame'])
        for number in state['renderer']['matrix'] + [s['height'] for s in state['renderer']['samples']]:
            self.assertTrue(float('-inf') < number < float('inf'))
        self.assertAlmostEqual(state['visualTime'], state['renderer']['time'], places=5)
        self.assertTrue(state['buildIdentity'].startswith('sha256:'))
        return state

    @unittest.skipUnless(os.environ.get("FIFTH_TIDE_GRAPHICS_TESTS") == "1", "Explicit Vulkan graphics opt-in required")
    def test_packaged_capture_and_repeatability(self):
        path = self.script()
        first, second = self.capture(path), self.capture(path)
        for key in ['seed', 'scenario', 'fixedStepCount', 'timeRemaining', 'floodPercent', 'phase']:
            self.assertEqual(first[key], second[key], key)

    def test_invalid_cli_before_graphics(self):
        for args in [('--debug-script', 'missing'), ('--debug', '--save-dir', str(self.home)),
                     ('--debug', '--screenshots', str(self.home)), ('--debug', '--smoke'), ('--size',),
                     ('--renderer=opengl',), ('--renderer=unknown',), ('--renderer=vulkan', '--renderer=vulkan')]:
            with self.subTest(args=args):
                result = self.run_java('-jar', str(self.jar), *args)
                self.assertNotEqual(0, result.returncode)
                self.assertIn('error', result.stderr.lower())
                self.assertNotIn('FIFTH TIDE ready', result.stdout)

    def test_invalid_scripts(self):
        for text in ['{', '{"version":1,"commands":[{"action":"unknown"},{"action":"quit"}]}',
                     '{"version":1,"commands":[{"action":"step","count":0},{"action":"quit"}]}']:
            path = self.base / 'bad.json'
            path.write_text(text)
            result = self.run_java('-jar', str(self.jar), '--debug', '--debug-script', str(path))
            self.assertNotEqual(0, result.returncode)
            self.assertIn('error', result.stderr.lower())

    def test_smoke_rejected_before_graphics(self):
        out = self.base / 'smoke'
        for renderer in [[], ['--renderer=vulkan']]:
            result = self.run_java('-jar', str(self.jar), *renderer, '--smoke', '--mute',
                                   '--screenshots', str(out), '--size', '960x540')
            self.assertNotEqual(0, result.returncode)
            self.assertIn('full-campaign smoke verification remains pending', result.stderr)
            self.assertNotIn('FIFTH TIDE ready', result.stdout)
            self.assertNotIn('SMOKE PASS', result.stdout)
            self.assertFalse((out / 'smoke-result.txt').exists())


if __name__ == '__main__':
    unittest.main()
