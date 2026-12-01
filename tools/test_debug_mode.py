"""Real isolated-JAR developer-mode acceptance checks (requires OpenGL 4.3)."""
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / 'build/verification/developer-mode'
BUILD = Path(os.environ.get('FIFTH_TIDE_DEBUG_BUILD', str(WORK / 'work')))
JAR = BUILD / 'mariana.jar'


class DebugModeIntegration(unittest.TestCase):
    def test_village_developer_selection(self):
        run = None
        def command(verb, *arguments):
            cmd = [sys.executable, str(ROOT / 'tools/agent.py'), verb, *map(str, arguments),
                   '--jar', str(JAR), '--timeout', '90']
            if run:
                cmd += ['--run', run]
            process = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True, timeout=100)
            reply = json.loads(process.stdout)
            self.assertTrue(reply['ok'], reply)
            return reply

        manifest = json.loads((ROOT / 'src/main/resources/models/trintsera/village.manifest.json').read_text())
        def actual_bounds(group_id):
            entries = [entry for entry in manifest['nodes']
                       if entry.get('group_id') == group_id and 'prototype_id' not in entry]
            entries += [entry for entry in manifest.get('instances', []) if entry['group_id'] == group_id]
            self.assertTrue(entries, group_id)
            return {'min': [min(entry['bounds']['min'][axis] for entry in entries) for axis in range(3)],
                    'max': [max(entry['bounds']['max'][axis] for entry in entries) for axis in range(3)]}

        try:
            run = command('start', 'practice:2')['runDirectory']
            command('goto', 'shop', 'day=2')
            initial = command('state')
            body = initial['playerBoatLocal']
            ordinary_buttons = [button['label'] for button in initial['ui']['buttons']]
            self.assertTrue(ordinary_buttons)
            found = command('targets', 'village:barangay')['result']
            self.assertIn('village:barangay_hall', [target['id'] for target in found])
            command('select', 'village:barangay_hall')
            selected = command('inspect', 'selection')['inspection']
            expected = actual_bounds('barangay_hall')
            for key in ('min', 'max'):
                for actual, wanted in zip(selected['bounds'][key], expected[key]):
                    self.assertAlmostEqual(actual, wanted, places=4)
            self.assertTrue(selected['availableLods'])
            self.assertIn('Static scenery', selected['restriction'])
            command('reset')
            command('select', 'village:barangay_hall')
            self.assertEqual(selected['bounds'], command('inspect', 'selection')['inspection']['bounds'])
            command('freecam', 'on')
            detached = command('state')
            self.assertEqual([], detached['ui']['buttons'], 'Freecam must hide ordinary panels and controls')
            self.assertEqual(initial['phase'], detached['phase'])
            center = selected['position']
            command('camera', 'position', center[0], center[1], expected['max'][2] + 15)
            command('camera', 'look', 0, 0)
            command('select', 'village:barangay_hall')
            visible = command('inspect', 'selection')['inspection']
            self.assertTrue(visible['visible'], visible)
            self.assertGreater(visible['submittedTriangles'], 0)
            command('capture', 'crop=village:barangay_hall', 'zoom=2')
            picked = command('select', 'pick')['result']
            self.assertTrue(picked['id'].startswith('village:'), picked)
            for key in ('min', 'max'):
                for actual, wanted in zip(picked['bounds'][key], actual_bounds(picked['id'][8:])[key]):
                    self.assertAlmostEqual(actual, wanted, places=4)
            self.assertEqual(body, command('state')['playerBoatLocal'])
            command('freecam', 'off')
            restored = command('state')
            self.assertEqual(ordinary_buttons, [button['label'] for button in restored['ui']['buttons']])
            self.assertEqual(initial['phase'], restored['phase'])
        finally:
            if run:
                command('stop')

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
        # LWJGL may cache native libraries in this test-owned home.
        self.assertEqual([self.sentinel], [p for p in self.home.rglob('*')
                                           if p.is_file() and '.lwjgl' not in p.relative_to(self.home).parts])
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
        result = self.run_java('-jar', str(JAR), '--debug', '--debug-script', str(path), '--mute', '--size', '960x540')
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

    def test_packaged_capture_and_repeatability(self):
        path = self.script()
        first, second = self.capture(path), self.capture(path)
        for key in ['seed', 'scenario', 'fixedStepCount', 'timeRemaining', 'floodPercent', 'phase']:
            self.assertEqual(first[key], second[key], key)

    def test_invalid_cli_before_graphics(self):
        for args in [('--debug-script', 'missing'), ('--debug', '--save-dir', str(self.home)),
                     ('--debug', '--screenshots', str(self.home)), ('--debug', '--smoke'), ('--size',)]:
            with self.subTest(args=args):
                result = self.run_java('-jar', str(JAR), *args)
                self.assertNotEqual(0, result.returncode)
                self.assertIn('error', result.stderr.lower())
                self.assertNotIn('MARIANA ready', result.stdout)

    def test_invalid_scripts(self):
        for text in ['{', '{"version":1,"commands":[{"action":"unknown"},{"action":"quit"}]}',
                     '{"version":1,"commands":[{"action":"step","count":0},{"action":"quit"}]}']:
            path = self.base / 'bad.json'
            path.write_text(text)
            result = self.run_java('-jar', str(JAR), '--debug', '--debug-script', str(path))
            self.assertNotEqual(0, result.returncode)
            self.assertIn('error', result.stderr.lower())

    def test_renderer(self):
        cp = os.pathsep.join(map(str, (BUILD / 'build/test-classes', JAR, ROOT / 'lib/*')))
        result = self.run_java('-ea', '-cp', cp, 'com.mariana.render.DebugRenderChecks')
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('PASS', result.stdout)

    def test_normal_smoke(self):
        out = self.base / 'smoke'
        result = self.run_java('-jar', str(JAR), '--smoke', '--mute', '--screenshots', str(out), '--size', '960x540', timeout=300)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('SMOKE PASS', result.stdout)
        self.assertTrue((out / 'smoke-result.txt').read_text().startswith('PASS'))
        self.assertNotIn('DEBUG_RESULT', result.stdout)


if __name__ == '__main__':
    unittest.main()
