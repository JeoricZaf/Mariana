"""File-only Mariana agent client. Each invocation emits one JSON reply."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
RUNS = ROOT / 'build/verification/agent'
DEFAULT_JAR = Path(os.environ.get('FIFTH_TIDE_DEBUG_BUILD', str(ROOT / 'build/verification/developer-mode/work'))) / 'mariana.jar'


def locked_run(path):
    path = Path(path).absolute()
    if path.parent != RUNS or path.resolve() != path or not path.is_dir():
        raise ValueError('Run must be a direct directory under build/verification/agent without symlinks')
    return path


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8'))


def read_json_retry(path, deadline):
    while True:
        try:
            return read_json(path)
        except (OSError, json.JSONDecodeError, UnicodeError):
            if time.monotonic() >= deadline:
                return None
            time.sleep(min(.01, max(0, deadline - time.monotonic())))


def write_json_atomic(path, data, deadline):
    temp = path.with_name(path.name + '.tmp')
    while True:
        try:
            temp.write_text(json.dumps(data), encoding='utf-8')
            temp.replace(path)
            return True
        except OSError:
            if time.monotonic() >= deadline:
                return False
            time.sleep(min(.01, max(0, deadline - time.monotonic())))


CORE_DEFAULTS = {'ok': False, 'step': 0, 'screen': 'unavailable', 'skipped': [], 'ui': {}, 'glErrors': 0, 'runDirectory': '', 'recordingErrors': 0}


def compact(data):
    return {key: data.get(key, value) for key, value in CORE_DEFAULTS.items()}


def format_reply(result):
    result.pop('id', None)  # File-transport correlation is not part of the public reply.
    text = json.dumps(result, ensure_ascii=True, allow_nan=False)
    if len(text.encode('utf-8')) + 1 <= 65536:
        return result, text
    directory = Path(result.get('runDirectory') or RUNS).resolve()
    if not directory.is_relative_to(ROOT / 'build/verification') or not directory.is_dir():
        directory = RUNS
    directory.mkdir(parents=True, exist_ok=True)
    full = directory / ('reply-full-' + uuid.uuid4().hex + '.json')
    full.write_text(text, encoding='utf-8')
    summary = compact(result)
    summary.update(ok=False, truncated=True, fullData=str(full), skipped=[], ui={},
                   error={'code': 'reply-too-large', 'message': 'Reply exceeded 65536 bytes including newline; full reply saved', 'hint': 'Read fullData for the complete reply'})
    summary['screen'] = str(summary['screen'])[:128]
    return summary, json.dumps(summary, ensure_ascii=True, allow_nan=False)


def failure(code, message, run=None, deadline=None, client=None):
    data = compact({})
    deadline = time.monotonic() + .1 if deadline is None else deadline
    if run:
        last = run / 'last-state.json'
        if last.exists():
            data['lastState'] = str(last)
            snapshot = read_json_retry(last, deadline)
            if snapshot is not None:
                data.update(compact(snapshot))
        data['runDirectory'] = str(run)
        for key, name in [('crash', 'crash.txt'), ('hang', 'hang.txt'), ('ioErrors', 'io-errors.log')]:
            if (run / name).exists():
                data[key] = str(run / name)
        client = client or read_json_retry(run / 'client.json', deadline) or {}
        if client.get('log'):
            data['logPath'] = client['log']
            try:
                with open(client['log'], 'rb') as stream:
                    stream.seek(0, 2)
                    stream.seek(max(0, stream.tell() - 8192))
                    data['logTail'] = stream.read().decode('utf-8', errors='replace')
            except OSError:
                data['logTail'] = ''
    data.update(ok=False, error={'code': code, 'message': str(message), 'hint': 'Inspect returned evidence paths and logTail; stop an unresponsive session.'})
    return data


def process_state(pid, terminate_birth=None):
    if os.name == 'nt':
        import ctypes
        from ctypes import wintypes
        kernel = ctypes.WinDLL('kernel32', use_last_error=True)
        kernel.OpenProcess.restype = wintypes.HANDLE
        kernel.OpenProcess.argtypes = [wintypes.DWORD, wintypes.BOOL, wintypes.DWORD]
        kernel.CloseHandle.argtypes = [wintypes.HANDLE]
        kernel.GetExitCodeProcess.argtypes = [wintypes.HANDLE, ctypes.POINTER(wintypes.DWORD)]
        kernel.GetProcessTimes.argtypes = [wintypes.HANDLE] + [ctypes.POINTER(wintypes.FILETIME)] * 4
        kernel.TerminateProcess.argtypes = [wintypes.HANDLE, wintypes.UINT]
        handle = kernel.OpenProcess(0x1000 | (1 if terminate_birth else 0), False, pid)
        if not handle:
            return None
        try:
            times = [wintypes.FILETIME() for _ in range(4)]
            code = wintypes.DWORD()
            if not kernel.GetProcessTimes(handle, *(ctypes.byref(t) for t in times)):
                return None
            birth = str((times[0].dwHighDateTime << 32) | times[0].dwLowDateTime)
            if not kernel.GetExitCodeProcess(handle, ctypes.byref(code)) or code.value != 259:
                return None
            if terminate_birth is not None and birth == terminate_birth:
                kernel.TerminateProcess(handle, 1)
            return birth
        finally:
            kernel.CloseHandle(handle)
    try:
        # Linux start ticks distinguish a reused PID from our owned process.
        birth = Path('/proc', str(pid), 'stat').read_text().rsplit(')', 1)[1].split()[19]
        if terminate_birth is not None and birth == terminate_birth:
            import signal
            fd = os.pidfd_open(pid)
            try:
                if process_state(pid) == birth:
                    signal.pidfd_send_signal(fd, signal.SIGKILL)
            finally:
                os.close(fd)
        return birth
    except (FileNotFoundError, ProcessLookupError):
        return None


def alive(pid, birth=None):
    current = process_state(pid)
    return current is not None and (birth is None or current == birth)


def wait_for(path, deadline, run=None, pid=None, request=None, birth=None):
    paths = [path] + ([path.with_name('reply-error.json')] if request is not None else [])
    while time.monotonic() < deadline:
        for candidate in paths:
            if not candidate.exists():
                continue
            try:
                data = read_json(candidate)
            except (OSError, json.JSONDecodeError, UnicodeError):
                continue  # Retry incomplete/locked publications only within this deadline.
            if request is None or data.get('id') == request:
                return data
        if pid is not None and not alive(pid, birth):
            return failure('process-exited', 'Game process exited', run, deadline)
        time.sleep(min(.01, max(0, deadline - time.monotonic())))
    return failure('timeout', 'Game did not reply within the timeout', run, deadline)


def java_runtime(timeout):
    # Oracle's PATH shim spawns another JVM; launch java.home directly so we own it.
    probe = subprocess.run(['java', '-XshowSettings:properties', '-version'], capture_output=True, text=True, timeout=timeout)
    for line in probe.stderr.splitlines():
        key, sep, value = line.strip().partition(' = ')
        if sep and key == 'java.home':
            executable = Path(value) / 'bin' / ('java.exe' if os.name == 'nt' else 'java')
            if executable.is_file():
                return str(executable)
    raise ValueError('Cannot locate the real java.home executable: ' + probe.stderr[-4096:])


def start_refusal(deadline):
    if (RUNS / 'latest.json').exists():
        latest = read_json_retry(RUNS / 'latest.json', deadline)
        if latest is None:
            return failure('timeout', 'Could not read latest session within deadline', deadline=deadline)
        previous = locked_run(latest['run'])
        client = read_json_retry(previous / 'client.json', deadline)
        if client is None:
            return failure('timeout', 'Could not read latest session identity', previous, deadline)
        if alive(client['pid'], client['birth']):
            result = failure('session-live', 'The latest session is still alive', previous, deadline, client)
            result['error']['hint'] = 'Run agent.py stop before starting another session'
            return result
    return None


def execute(args):
    args.deadline = time.monotonic() + args.timeout
    args.live_run = None
    args.client = None
    if args.verb != 'start':
        return execute_action(args)
    RUNS.mkdir(parents=True, exist_ok=True)
    # The OS releases this byte lock on close or process death; the file may persist.
    with (RUNS / 'start.lock').open('a+b') as lock:
        lock.seek(0)
        try:
            if os.name == 'nt':
                import msvcrt
                msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.flock(lock.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            refusal = start_refusal(time.monotonic())
            if refusal is not None and refusal['error']['code'] == 'session-live':
                return refusal
            result = failure('start-busy', 'Another CLI is starting a session', deadline=args.deadline)
            result['error']['hint'] = 'Wait for that start to finish; this caller launched no game'
            return result
        return execute_action(args)  # Keep the lock through latest.json publication and cleanup.


INPUT_ACTIONS = {'press', 'hold', 'release', 'look', 'click', 'scroll'}
DEVELOPER_ACTIONS = {'pause', 'speed', 'freecam', 'camera', 'overlay', 'select', 'scenario', 'reset', 'spawn', 'skip', 'console', 'goto', 'walk_to', 'aim_at', 'wait_until'}
REPLAY_ACTIONS = INPUT_ACTIONS | DEVELOPER_ACTIONS


def session_call(parent, verb, arguments, deadline, run=None):
    remaining = deadline - time.monotonic()
    if remaining <= 0:
        return failure('timeout', 'Action deadline expired', run, deadline)
    child = argparse.Namespace(verb=verb, arguments=arguments, run=run, jar=parent.jar, timeout=remaining)
    return execute(child)


def replay_input(args, script, deadline):
    commands = script.get('commands', [])
    if script.get('version') != 2 or set(script) != {'version', 'commands'} or not commands or commands[0] != {'action': 'title'} or commands[-1] != {'action': 'quit'}:
        raise ValueError('Agent input replay requires version 2, initial title and final quit')
    for index, command in enumerate(commands):
        action = command.get('action')
        fields = {'action', 'argument'} if action in REPLAY_ACTIONS else {'action', 'count'} if action == 'step' else {'action'}
        if set(command) != fields or action not in REPLAY_ACTIONS | {'step', 'capture', 'title', 'quit'}:
            raise ValueError('Invalid agent replay command')
        if action == 'title' and index != 0 or action == 'quit' and index != len(commands)-1:
            raise ValueError('title must be first and quit must be last')
        if action == 'step' and (type(command['count']) is not int or not 1 <= command['count'] <= 600):
            raise ValueError('step count must be integer 1..600')
        if action in REPLAY_ACTIONS and not isinstance(command['argument'], str):
            raise ValueError('input argument must be a string')
    result = session_call(args, 'start', ['title'], deadline)
    if not result['ok']:
        return result
    run = Path(result['runDirectory'])
    captures, states = [], []
    stopped = False
    try:
        for command in commands[1:]:
            action = command['action']
            if action == 'quit':
                snapshot = session_call(args, 'state', [], deadline, run)
                if not snapshot['ok']:
                    return snapshot
                result = session_call(args, 'stop', [], deadline, run)
                stopped = result['ok']
                if not result['ok']:
                    return result
                path = run / 'replay-result.json'
                if not write_json_atomic(path, snapshot, deadline):
                    return failure('timeout', 'Could not save replay result', run, deadline)
                result.update(result=str(path), captures=captures, captureStates=states)
                return result
            arguments = [str(command['count'])] if action == 'step' else [command['argument']] if action in REPLAY_ACTIONS else []
            result = session_call(args, action, arguments, deadline, run)
            if not result['ok']:
                return result
            if action == 'capture':
                captures.append(result['capture']); states.append(result['captureState'])
    finally:
        if not stopped:
            session_call(args, 'stop', [], time.monotonic()+2, run)


def image_evidence(args, deadline):
    from PIL import Image, ImageChops, ImageOps
    if args.verb == 'filmstrip':
        options = dict(part.split('=', 1) for part in args.arguments)
        if set(options) - {'count', 'every'}:
            raise ValueError('filmstrip count=1..16 every=1..600')
        count, every = int(options.get('count', 4)), int(options.get('every', 30))
        if not 1 <= count <= 16 or not 1 <= every <= 600:
            raise ValueError('filmstrip count=1..16 every=1..600')
        paths, states = [], []
        run = args.run
        for index in range(count):
            if index:
                result = session_call(args, 'step', [str(every)], deadline, run)
                if not result['ok']:
                    return result
            result = session_call(args, 'capture', [], deadline, run)
            if not result['ok']:
                return result
            run = Path(result['runDirectory'])
            paths.append(result['capture']); states.append(result['captureState'])
        sheet = Image.new('RGB', (320 * min(4, count), 180 * ((count + 3) // 4)))
        for index, path in enumerate(paths):
            with Image.open(path) as frame:
                thumbnail = ImageOps.contain(frame.convert('RGB'), (320, 180))
                sheet.paste(thumbnail, ((index % 4) * 320 + (320-thumbnail.width)//2,
                                        (index // 4) * 180 + (180-thumbnail.height)//2))
        output = run / ('filmstrip-' + uuid.uuid4().hex + '.png')
        sheet.save(output)
        result.update(filmstrip=str(output), captures=paths, captureStates=states)
        return result
    if len(args.arguments) != 2:
        raise ValueError('compare before.png after.png')
    with Image.open(args.arguments[0]) as a, Image.open(args.arguments[1]) as b:
        if a.size != b.size or a.width * a.height > 16777216:
            raise ValueError('Compare requires equal images up to 16 million pixels')
        difference = ImageChops.difference(a.convert('RGB'), b.convert('RGB'))
        red, green, blue = difference.split()
        mask = ImageChops.lighter(ImageChops.lighter(red, green), blue).point(lambda n: 255 if n else 0)
        percent = 100 * (a.width * a.height - mask.histogram()[0]) / (a.width * a.height)
        output = ROOT / 'build/verification' / ('compare-' + uuid.uuid4().hex + '.png')
        output.parent.mkdir(parents=True, exist_ok=True)
        difference.save(output)
    return dict(CORE_DEFAULTS, ok=True, heatmap=str(output), changedPercent=percent,
                note='Same-machine pixel difference; no gameplay or perceptual correctness claim')


def execute_action(args):
    if args.verb in ('filmstrip', 'compare'):
        return image_evidence(args, time.monotonic() + args.timeout)
    deadline = args.deadline
    if args.verb == 'start':
        refusal = start_refusal(deadline)
        if refusal is not None:
            return refusal
    if getattr(args, 'build', False) and args.verb in ('start', 'replay', 'help'):
        builds = ROOT / 'build/verification/agent-builds'
        builds.mkdir(parents=True, exist_ok=True)
        directory = Path(tempfile.mkdtemp(prefix='run-', dir=builds))
        built = subprocess.run([sys.executable, str(ROOT / 'tools/build.py'), '--output-dir', str(directory)],
                               cwd=ROOT, stdout=sys.stderr, timeout=max(.001, deadline-time.monotonic()))
        if built.returncode:
            raise ValueError('Current-source build failed; inspect stderr. Artifacts: ' + str(directory))
        args.jar = directory / 'mariana.jar'
        args.build = False
    jar = args.jar.resolve()
    java = java_runtime(args.timeout) if args.verb in ('start', 'replay', 'help') else None
    if args.verb == 'help':
        proc = subprocess.run([java, '-jar', str(jar), '--agent-help'], cwd=ROOT, capture_output=True, text=True, timeout=max(.001, deadline - time.monotonic()))
        if proc.returncode:
            raise ValueError(proc.stderr[-8192:])
        return json.loads(proc.stdout)
    RUNS.mkdir(parents=True, exist_ok=True)
    if args.verb in ('start', 'replay'):
        log = RUNS / (uuid.uuid4().hex + '.log')
        cmd = [java, '-jar', str(jar), '--mute', '--size', '960x540']
        if args.verb == 'replay':
            if not args.arguments:
                raise ValueError('replay requires a script path')
            path = Path(args.arguments[0]).resolve()
            if path.stat().st_size > 16777216:
                raise ValueError('Script exceeds 16 MiB')
            script = read_json(path)
            if any(c.get('action') in REPLAY_ACTIONS for c in script.get('commands', [])):
                return replay_input(args, script, deadline)
            cmd += ['--debug', '--debug-script', str(path)]
            with log.open('w', encoding='utf-8') as out:
                proc = subprocess.Popen(cmd, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)
                try:
                    proc.wait(timeout=max(.001, deadline - time.monotonic()))
                except subprocess.TimeoutExpired:
                    proc.kill(); proc.wait()
                    raise ValueError('Replay timed out; owned process stopped: ' + str(log))
            content = log.read_text(encoding='utf-8')
            markers = [line[13:] for line in content.splitlines() if line.startswith('DEBUG_RESULT ')]
            if proc.returncode or not markers:
                raise ValueError(content[-8192:])
            result = read_json(Path(markers[-1]))
            captures = result['captures']
            state = read_json(Path(captures[-1]) / 'state.json') if captures else {}
            if 'screen' not in state and read_json(Path(args.arguments[0]))['commands'][0]['action'] == 'title':
                state['screen'] = 'title'
            return dict(ok=result['ok'], step=result['fixedStepCount'], screen=state.get('screen', state.get('phase', 'title')), skipped=[], ui={}, glErrors=state.get('glErrors', 0), runDirectory=str(Path(markers[-1]).parent), result=markers[-1], captures=captures)
        shortcut = args.arguments[0] if args.arguments else 'title'
        if len(args.arguments)>1 or shortcut not in ['title'] + [f'practice:{n}' for n in range(1,6)]:
            raise ValueError('start accepts title or practice:1..practice:5')
        cmd += ['--agent']
        with log.open('w', encoding='utf-8') as out:
            proc = subprocess.Popen(cmd, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)
        run = None
        game_pid = None
        game_birth = None
        try:
            while time.monotonic() < deadline:
                content = log.read_text(encoding='utf-8')
                markers = [line[10:] for line in content.splitlines() if line.startswith('AGENT_RUN ')]
                if markers:
                    run = locked_run(markers[-1])
                    game_pid = int(next(line[10:] for line in content.splitlines() if line.startswith('AGENT_PID ')))
                    game_birth = process_state(game_pid)
                    break
                if proc.poll() is not None:
                    raise ValueError(content[-8192:])
                time.sleep(.05)
            if run is None:
                raise ValueError('Timed out waiting for AGENT_RUN: ' + str(log))
            args.live_run = run
            args.client = {'pid': game_pid, 'birth': game_birth, 'launcherPid': proc.pid, 'log': str(log), 'jar': str(jar)}
            if not write_json_atomic(run / 'client.json', args.client, deadline):
                raise TimeoutError('Could not publish session identity')
            result = wait_for(run / 'ready.json', deadline, run, game_pid, birth=game_birth)
            if not result['ok']:
                if game_pid and game_birth:
                    process_state(game_pid, terminate_birth=game_birth)
                proc.kill(); proc.wait()
            else:
                if not write_json_atomic(RUNS / 'latest.json', {'run': str(run)}, deadline):
                    raise TimeoutError('Could not publish latest session')
                if shortcut != 'title':
                    for label in ['Practice a day', 'Day '+shortcut[-1]+' /', 'Step onto the deck']:
                        result = session_call(args, 'click', [label], deadline, run)
                        if result['ok']:
                            result = session_call(args, 'step', ['1'], deadline, run)
                        if not result['ok']:
                            raise ValueError(result.get('error'))
            return result
        except BaseException:
            if game_pid and game_birth:
                process_state(game_pid, terminate_birth=game_birth)
            if proc.poll() is None:
                proc.kill(); proc.wait()
            raise
    if not args.run and not (RUNS / 'latest.json').exists():
        return failure('no-session', 'No agent session; run play.bat agent start', deadline=deadline)
    latest = read_json_retry(RUNS / 'latest.json', deadline) if not args.run else None
    if not args.run and latest is None:
        return failure('timeout', 'Could not read session pointer', deadline=deadline)
    run = locked_run(args.run or latest['run'])
    args.live_run = run
    client = read_json_retry(run / 'client.json', deadline)
    if client is None:
        return failure('timeout', 'Could not read session identity', run, deadline)
    args.client = client
    pid, birth = client['pid'], client['birth']
    if not alive(pid, birth):
        return failure('process-exited', 'Game process exited', run, deadline, client)
    lock = run / 'client.lock'
    try:
        with lock.open('x'):
            pass
    except FileExistsError:
        return failure('busy', 'Another client owns this session', run, deadline, client)
    try:
        while (run / 'command.json').exists():
            if time.monotonic() >= deadline:
                return failure('timeout', 'Previous command has not been consumed within deadline', run, deadline, client)
            time.sleep(min(.01, max(0, deadline - time.monotonic())))
        request = uuid.uuid4().hex
        temp = run / 'command.tmp'
        argument = ' '.join(args.arguments)
        if args.verb == 'step':
            argument = argument.removeprefix('count=') or '1'
        if not write_json_atomic(run / 'command.json', {'id': request, 'action': args.verb, 'argument': argument}, deadline):
            return failure('timeout', 'Could not publish command within deadline', run, deadline, client)
        result = wait_for(run / 'reply.json', deadline, run, pid, request, birth)
        if args.verb == 'stop':
            while alive(pid, birth) and time.monotonic() < deadline:
                time.sleep(.05)
            if alive(pid, birth):
                # Compare creation identity and terminate through the same Windows handle.
                process_state(pid, terminate_birth=birth)
        return result
    finally:
        lock.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument('verb')
    parser.add_argument('arguments', nargs='*')
    parser.add_argument('--run', type=Path)
    parser.add_argument('--jar', type=Path, default=DEFAULT_JAR)
    parser.add_argument('--timeout', type=float, default=60)
    parser.add_argument('--build', action='store_true', help='Build current source into a retained unique sandbox artifact for start/replay/help')
    args = None
    try:
        args = parser.parse_args()
        if not 0 < args.timeout <= 600:
            raise ValueError('timeout must be >0 and <=600 seconds')
        result = execute(args)
    except BaseException as exc:
        deadline = getattr(args, 'deadline', None)
        code = 'timeout' if isinstance(exc, (TimeoutError, subprocess.TimeoutExpired)) or (deadline is not None and time.monotonic() >= deadline) else 'client-error'
        result = failure(code, exc, getattr(args, 'live_run', None), deadline, getattr(args, 'client', None))
    try:
        result, text = format_reply(result)
    except (ValueError, TypeError, OSError) as exc:
        result = failure('invalid-reply', str(exc)[:1024])
        text = json.dumps(result)
    sys.stdout.buffer.write(text.encode('utf-8') + b'\n')
    return 0 if result['ok'] else 1


if __name__ == '__main__':
    sys.exit(main())
