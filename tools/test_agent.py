"""Headless agent client contract checks; all files are isolated under build/."""
import json
import os
import time
import uuid
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
from tools import agent


class AgentClientChecks(unittest.TestCase):
    def test_current_source_build_is_retained_and_stdout_is_json_only(self):
        import argparse
        args = argparse.Namespace(verb='help', arguments=[], timeout=60, deadline=time.monotonic()+60,
                                  jar=Path('unused'), build=True)
        with tempfile.TemporaryDirectory(dir=agent.ROOT/'build') as directory:
            root=Path(directory)
            def completed(command, **kwargs):
                if '--output-dir' in command:
                    output=Path(command[command.index('--output-dir')+1])
                    (output/'mariana.jar').touch()
                    self.assertIs(kwargs['stdout'], sys.stderr)
                    return subprocess.CompletedProcess(command, 0)
                return subprocess.CompletedProcess(command, 0, json.dumps(dict(agent.CORE_DEFAULTS, ok=True)), '')
            with patch.object(agent, 'ROOT', root), patch.object(agent, 'java_runtime', return_value='java'), \
                 patch.object(agent.subprocess, 'run', side_effect=completed):
                self.assertTrue(agent.execute_action(args)['ok'])
            self.assertTrue(args.jar.exists(), 'Agent start returns while the game still needs its JAR')
            self.assertTrue(args.jar.parent.is_relative_to(root/'build/verification/agent-builds'))

    def test_live_start_refuses_before_build(self):
        import argparse
        args=argparse.Namespace(verb='start', arguments=[], timeout=1, deadline=time.monotonic()+1,
                                jar=Path('unused'), build=True)
        refusal=dict(agent.CORE_DEFAULTS, error={'code':'session-live'})
        with patch.object(agent, 'start_refusal', return_value=refusal), \
             patch.object(agent.subprocess, 'run', side_effect=AssertionError('must not rebuild live session')):
            self.assertEqual(refusal, agent.execute_action(args))

    def test_no_session_fails_without_build_or_wait(self):
        import argparse
        args=argparse.Namespace(verb='state', arguments=[], timeout=1, deadline=time.monotonic()+1,
                                jar=Path('unused'), run=None, build=True)
        with tempfile.TemporaryDirectory(dir=agent.ROOT/'build') as directory, \
             patch.object(agent, 'RUNS', Path(directory)), \
             patch.object(agent.subprocess, 'run', side_effect=AssertionError('state must not rebuild')):
            self.assertEqual('no-session', agent.execute_action(args)['error']['code'])

    def test_compare_counts_small_channel_changes(self):
        import argparse
        from PIL import Image
        work = agent.ROOT / 'build/verification/compare-tests'
        work.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=work) as directory:
            a, b = Path(directory)/'a.png', Path(directory)/'b.png'
            Image.new('RGB', (1, 1), (0, 0, 0)).save(a)
            Image.new('RGB', (1, 1), (1, 0, 0)).save(b)
            args = argparse.Namespace(verb='compare', arguments=[str(a), str(b)])
            result = agent.image_evidence(args, time.monotonic()+5)
            self.assertEqual(100, result['changedPercent'])
            Path(result['heatmap']).unlink()
            args.arguments = [str(a), str(a)]
            result = agent.image_evidence(args, time.monotonic()+5)
            self.assertEqual(0, result['changedPercent'])
            Path(result['heatmap']).unlink()

    @unittest.skipUnless(os.name == 'nt', 'Windows delete-sharing regression')
    def test_windows_publication_locks(self):
        import ctypes
        from ctypes import wintypes
        kernel = ctypes.WinDLL('kernel32', use_last_error=True)
        kernel.CreateFileW.restype = wintypes.HANDLE
        kernel.CreateFileW.argtypes = [wintypes.LPCWSTR, wintypes.DWORD, wintypes.DWORD, ctypes.c_void_p, wintypes.DWORD, wintypes.DWORD, wintypes.HANDLE]
        kernel.CloseHandle.argtypes = [wintypes.HANDLE]
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            run = Path(directory)
            classes = Path(os.environ.get('FIFTH_TIDE_DEBUG_TEST_CLASSES', str(agent.DEFAULT_JAR.parent / 'build/test-classes')))
            cp = os.pathsep.join(map(str, [classes, agent.DEFAULT_JAR, agent.ROOT / 'lib/*']))
            log = run / 'jvm.log'
            with log.open('w') as stream:
                proc = subprocess.Popen([agent.java_runtime(5), '-cp', cp, 'com.mariana.debug.AgentPublicationChecks', str(run)], cwd=agent.ROOT, stdout=stream, stderr=subprocess.STDOUT)
            (run / 'client.json').write_text(json.dumps({'pid': proc.pid, 'log': str(log)}))
            results = []
            try:
                ready = agent.wait_for(run / 'ready.json', time.monotonic()+10, run, proc.pid)
                self.assertTrue(ready['ok'], ready)
                def command():
                    request = uuid.uuid4().hex
                    self.assertTrue(agent.write_json_atomic(run / 'command.json', {'id': request, 'action': 'status', 'argument': ''}, time.monotonic()+2))
                    return agent.wait_for(run / 'reply.json', time.monotonic()+5, run, proc.pid, request)
                self.assertTrue(command()['ok'])
                for target in ['last-state.json', 'reply.json']:
                    handle = kernel.CreateFileW(str(run / target), 0x80000000, 3, None, 3, 128, None)
                    self.assertNotEqual(ctypes.c_void_p(-1).value, handle, ctypes.get_last_error())
                    try:
                        reply = command()
                        self.assertIsNone(proc.poll(), log.read_text())
                        if target == 'reply.json':
                            self.assertFalse(reply['ok'])
                            self.assertEqual('publication', reply['error']['code'])
                        else:
                            self.assertTrue(reply['ok'], reply)
                            self.assertGreater(reply['recordingErrors'], 0)
                        results.append({'locked': target, 'reply': reply, 'alive': True})
                    finally:
                        kernel.CloseHandle(handle)
                    self.assertTrue(command()['ok'])
                evidence = agent.ROOT / 'build/verification/2026-11-09-agent-toolkit/phase1-commit1/stop1c'
                evidence.mkdir(parents=True, exist_ok=True)
                (evidence / 'windows-locks.json').write_text(json.dumps({'cases': results, 'ioErrors': (run / 'io-errors.log').read_text()}, indent=2))
            finally:
                (run / 'finish').touch()
                try:
                    proc.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    proc.kill(); proc.wait()
                if proc.returncode:
                    evidence = agent.ROOT / 'build/verification/2026-11-09-agent-toolkit/phase1-commit1/stop1c'
                    evidence.mkdir(parents=True, exist_ok=True)
                    (evidence / 'windows-lock-failed-jvm.log').write_text(log.read_text())

    def test_run_lock(self):
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            run = Path(directory)
            self.assertEqual(run, agent.locked_run(run))
            with self.assertRaises(ValueError):
                agent.locked_run(agent.ROOT)

    def test_java_home_bypasses_launcher_shim(self):
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            executable = Path(directory) / "bin" / ("java.exe" if agent.os.name == "nt" else "java")
            executable.parent.mkdir()
            executable.touch()
            probe = subprocess.CompletedProcess([], 0, "", "    java.home = " + directory + "\n")
            with patch.object(agent.subprocess, "run", return_value=probe):
                self.assertEqual(str(executable), agent.java_runtime(1))

    def test_reused_pid_is_not_owned(self):
        with patch.object(agent, "process_state", return_value="new-process"):
            self.assertFalse(agent.alive(123, "old-process"))

    def test_transient_reply_read_lock_retries_within_deadline(self):
        reply = dict(agent.CORE_DEFAULTS, ok=True)
        with patch.object(Path, 'exists', return_value=True), patch.object(agent, 'read_json', side_effect=[PermissionError('publishing'), reply]), patch.object(agent.time, 'monotonic', return_value=0), patch.object(agent.time, 'sleep'):
            self.assertEqual(reply, agent.wait_for(Path('reply.json'), 1))

    def test_timeout_is_bounded(self):
        with patch.object(agent.time, 'monotonic', side_effect=[0, 0, 2]), patch.object(agent.time, 'sleep'):
            data = agent.wait_for(agent.ROOT / 'build/nonexistent-agent-reply', 1)
        self.assertFalse(data['ok'])
        self.assertEqual('timeout', data['error']['code'])

    def test_pending_command_waits_then_times_out_with_context(self):
        import argparse
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            run = Path(directory)
            (run / 'client.json').write_text(json.dumps({'pid': 123, 'birth': 'owned', 'log': str(run / 'jvm.log')}))
            (run / 'jvm.log').write_text('test log')
            (run / 'command.json').write_text('{"previous":true}')
            args = argparse.Namespace(verb='status', arguments=[], run=run, timeout=.01, jar=Path('unused'))
            with patch.object(agent, 'alive', return_value=True):
                result = agent.execute(args)
            self.assertEqual('timeout', result['error']['code'])
            self.assertEqual(str(run), result['runDirectory'])
            self.assertEqual('{"previous":true}', (run / 'command.json').read_text())
            self.assertFalse((run / 'client.lock').exists())

    def test_overlapping_starts_launch_only_once(self):
        import argparse
        import threading
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            entered = threading.Event()
            second_entered = threading.Event()
            finished = threading.Event()
            release = threading.Event()
            launches = []
            results = []
            errors = []
            def launch(timeout):
                launches.append(threading.get_ident())
                (entered if len(launches) == 1 else second_entered).set()
                release.wait(5)
                raise RuntimeError('test stops before spawning a JVM')
            def start(second=False):
                args = argparse.Namespace(verb='start', arguments=[], run=None, timeout=5, jar=Path('unused'))
                try:
                    results.append(agent.execute(args))
                except RuntimeError as error:
                    errors.append(str(error))
                finally:
                    if second:
                        finished.set()
            threads = [threading.Thread(target=start), threading.Thread(target=start, args=(True,))]
            with patch.object(agent, 'RUNS', Path(directory)), patch.object(agent, 'java_runtime', side_effect=launch):
                try:
                    threads[0].start()
                    self.assertTrue(entered.wait(3), 'first caller never entered startup')
                    threads[1].start()
                    deadline = time.monotonic() + 3
                    while not finished.is_set() and not second_entered.is_set() and time.monotonic() < deadline:
                        time.sleep(.005)
                    self.assertEqual(1, len(launches), 'overlapping caller entered Java launch path')
                    self.assertTrue(finished.is_set(), 'loser did not return promptly')
                    self.assertEqual('start-busy', results[0]['error']['code'])
                finally:
                    release.set()
                    for thread in threads:
                        if thread.ident is not None:
                            thread.join(5)
                self.assertTrue(all(not t.is_alive() for t in threads))
                # The first caller raised: its OS lock must nevertheless have been released.
                args = argparse.Namespace(verb='start', arguments=[], run=None, timeout=5, jar=Path('unused'))
                with self.assertRaisesRegex(RuntimeError, 'test stops before spawning'):
                    agent.execute(args)
                self.assertEqual(2, len(launches))
                self.assertEqual(['test stops before spawning a JVM'], errors)

    def test_start_refuses_live_latest_before_launching_java(self):
        import argparse
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            base = Path(directory)
            run = base / 'run-test'
            run.mkdir()
            (run / 'client.json').write_text(json.dumps({'pid': 123, 'birth': 'owned', 'log': str(run / 'jvm.log')}))
            (run / 'jvm.log').write_text('test')
            (base / 'latest.json').write_text(json.dumps({'run': str(run)}))
            args = argparse.Namespace(verb='start', arguments=[], run=None, timeout=1, jar=Path('unused'))
            with patch.object(agent, 'RUNS', base), patch.object(agent, 'alive', return_value=True), patch.object(agent, 'java_runtime', side_effect=AssertionError('must not launch')):
                result = agent.execute(args)
            self.assertEqual('session-live', result['error']['code'])
            self.assertEqual(str(run), result['runDirectory'])
            self.assertEqual(str(run), agent.read_json(base / 'latest.json')['run'])

    def test_input_replay_propagates_state_failure_and_stops_owned_session(self):
        import argparse
        calls = []
        def action(parent, verb, arguments, deadline, run=None):
            calls.append(verb)
            if verb == 'state':
                return dict(agent.CORE_DEFAULTS, error={'code': 'timeout', 'message': 'test', 'hint': 'test'})
            return dict(agent.CORE_DEFAULTS, ok=True, runDirectory=str(agent.RUNS / 'test-owned'))
        script = {'version': 2, 'commands': [{'action': 'title'}, {'action': 'press', 'argument': 'W'}, {'action': 'step', 'count': 1}, {'action': 'quit'}]}
        with patch.object(agent, 'session_call', side_effect=action):
            result = agent.replay_input(argparse.Namespace(jar=Path('unused')), script, time.monotonic()+1)
        self.assertFalse(result['ok'])
        self.assertEqual('timeout', result['error']['code'])
        self.assertEqual(['start', 'press', 'step', 'state', 'stop'], calls)

    def test_input_replay_rejects_malformed_commands_before_start(self):
        import argparse
        args = argparse.Namespace(jar=Path('unused'))
        scripts = [
            {'version': 2, 'commands': [{'action': 'title'}, {'action': 'step', 'count': True}, {'action': 'quit'}]},
            {'version': 2, 'commands': [{'action': 'title'}, {'action': 'quit'}, {'action': 'press', 'argument': 'W'}, {'action': 'quit'}]},
            {'version': 2, 'commands': [{'action': 'title'}, {'action': 'look', 'argument': 5}, {'action': 'quit'}]},
        ]
        with patch.object(agent, 'session_call', side_effect=AssertionError('must validate before startup')):
            for script in scripts:
                with self.assertRaises(ValueError):
                    agent.replay_input(args, script, time.monotonic()+1)

    def test_decode_race_retries_and_timeout_retains_paths(self):
        reply = dict(agent.CORE_DEFAULTS, ok=True)
        with patch.object(Path, 'exists', return_value=True), patch.object(agent, 'read_json', side_effect=[json.JSONDecodeError('partial', '', 0), reply]), patch.object(agent.time, 'monotonic', return_value=0), patch.object(agent.time, 'sleep'):
            self.assertEqual(reply, agent.wait_for(Path('reply.json'), 1))
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            run = Path(directory)
            (run / 'last-state.json').write_text('{')
            (run / 'client.json').write_text('{')
            (run / 'crash.txt').write_text('test')
            data = agent.failure('timeout', 'deadline', run, deadline=0)
            self.assertEqual('timeout', data['error']['code'])
            self.assertEqual(str(run), data['runDirectory'])
            self.assertEqual(str(run / 'last-state.json'), data['lastState'])
            self.assertEqual(str(run / 'crash.txt'), data['crash'])

    def test_dead_process_evidence(self):
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            run = Path(directory)
            (run / 'last-state.json').write_text(json.dumps({'step': 9, 'screen': 'title', 'renderer': {'secret': 'full state'}, 'frameTimesMs': [1, 2]}))
            (run / 'crash.txt').write_text('test crash')
            (run / 'game.log').write_text('x' * 10000)
            (run / 'client.json').write_text(json.dumps({'log': str(run / 'game.log')}))
            data = agent.failure('process-exited', 'exited', run)
            self.assertEqual(9, data['step'])
            self.assertNotIn('renderer', data)
            self.assertNotIn('frameTimesMs', data)
            self.assertEqual(str(run / 'last-state.json'), data['lastState'])
            self.assertEqual(str(run / 'crash.txt'), data['crash'])
            self.assertEqual(8192, len(data['logTail']))
            self.assertFalse(data['ok'])

    def test_oversized_reply_is_saved_and_valid_json(self):
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            original = dict(agent.CORE_DEFAULTS, ok=True, runDirectory=directory, ui={'text': '?' * 20000}, payload='x' * 70000)
            summary, text = agent.format_reply(original.copy())
            self.assertLessEqual(len(text.encode('utf-8')) + 1, 65536)
            self.assertEqual(summary, json.loads(text))
            self.assertTrue(summary['truncated'])
            self.assertFalse(summary['ok'])
            self.assertEqual('reply-too-large', summary['error']['code'])
            self.assertEqual(original, agent.read_json(Path(summary['fullData'])))
            self.assertEqual({}, summary['ui'])

    def test_reply_boundary_counts_newline_and_strips_transport_id(self):
        agent.RUNS.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=agent.RUNS) as directory:
            data = dict(agent.CORE_DEFAULTS, ok=True, runDirectory=directory, id='transport-only', payload='')
            _, empty = agent.format_reply(data.copy())
            data['payload'] = 'x' * (65535 - len(empty))
            result, text = agent.format_reply(data.copy())
            self.assertEqual(65536, len(text.encode('utf-8')) + 1)
            self.assertNotIn('id', result)
            self.assertTrue(result['ok'])
            data['payload'] += 'x'
            result, _ = agent.format_reply(data)
            self.assertTrue(result['truncated'])

    def test_stdout_uses_one_byte_newline(self):
        proc = subprocess.run([sys.executable, str(agent.ROOT / 'tools/agent.py'), 'status', '--timeout', '0'], capture_output=True, timeout=5)
        self.assertTrue(proc.stdout.endswith(b'\n'))
        self.assertFalse(proc.stdout.endswith(b'\r\n'))
        self.assertEqual(1, proc.stdout.count(b'\n'))
        self.assertFalse(json.loads(proc.stdout)['ok'])

    def test_invalid_timeout_has_one_json_reply(self):
        proc = subprocess.run([sys.executable, str(agent.ROOT / 'tools/agent.py'), 'status', '--timeout', '0'], capture_output=True, text=True, timeout=5)
        self.assertNotEqual(0, proc.returncode)
        data = json.loads(proc.stdout)
        self.assertEqual({'code', 'message', 'hint'}, set(data['error']))
        for field in ['ok', 'step', 'screen', 'skipped', 'ui']:
            self.assertIn(field, data)


if __name__ == '__main__':
    unittest.main()
