#!/usr/bin/env python3
"""Run saved agent checks: game-state expectations and fixed screenshots, all local under build/agent-checks/.

Each check is build/agent-checks/checks/<name>.json and runs in its own fresh agent session:

    {"about": "Day 2 at sea starts with its goal",
     "steps": [
       {"do": "goto sea day=2"},                      any agent.py verb and its arguments
       {"do": "step 60"},
       {"expect": {"session.dayNumber": 2,           session.<field> via inspect
                   "state.phase": "PLAYING"}},       state.<dotted.path> from the state reply
       {"expect_ui": "Catch Goal  0 / 10"},          text visible in the HUD
       {"expect_event": {"type": "sound", "name": "sea", "min": 1}},   counts this run's events.jsonl
       {"shot": "day2-sea-start"}                    capture, compared against the approved set
     ]}

A failing check writes a `report` into its run before stopping. Shots are packed into one contact sheet
with tools/inspect_shots.py and diffed against build/agent-checks/approved/; --approve replaces that set.
"""
import argparse
import datetime
import json
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / 'build/agent-checks'
CHECKS = HOME / 'checks'
APPROVED = HOME / 'approved'
WORK = HOME / 'work'


class CheckFailure(Exception):
    pass


def agent(verb, arguments, run=None, jar=None, timeout=90):
    command = [sys.executable, str(ROOT / 'tools/agent.py'), verb, *arguments, '--timeout', str(timeout)]
    if run:
        command += ['--run', str(run)]
    if jar:
        command += ['--jar', str(jar)]
    done = subprocess.run(command, cwd=ROOT, capture_output=True, text=True, timeout=timeout + 30)
    try:
        reply = json.loads(done.stdout.strip().splitlines()[-1])
    except (IndexError, json.JSONDecodeError):
        raise CheckFailure(f'{verb}: no reply ({done.stderr.strip()[-300:]})')
    if not reply.get('ok'):
        raise CheckFailure(f'{verb} {" ".join(arguments)}: {reply.get("error")}')
    return reply


def dotted(value, path):
    for key in path.split('.'):
        if isinstance(value, dict) and key in value:
            value = value[key]
        elif isinstance(value, list) and key.isdigit() and int(key) < len(value):
            value = value[int(key)]
        else:
            raise CheckFailure(f'state has no {path}')
    return value


def events(run):
    path = Path(run) / 'events.jsonl'
    if not path.exists():
        return []
    return [json.loads(line) for line in path.read_text(encoding='utf-8').splitlines() if line.strip()]


def matches(event, want):
    if event.get('type') != want.get('type', event.get('type')):
        return False
    value = event.get('value') if isinstance(event.get('value'), dict) else {}
    return all(value.get(k) == v for k, v in want.items() if k not in ('type', 'min', 'max'))


def run_step(step, run, out, shots):
    if 'do' in step:
        verb, *arguments = step['do'].split()
        agent(verb, arguments, run)
    elif 'expect' in step:
        state = None
        for key, want in step['expect'].items():
            if key.startswith('session.'):
                got = agent('inspect', [key], run).get('inspection')
            elif key.startswith('state.'):
                state = state or agent('state', [], run)
                got = dotted(state, key[6:])
            else:
                raise CheckFailure(f'expect key must start with session. or state.: {key}')
            if got != want:
                raise CheckFailure(f'{key} is {got!r}, expected {want!r}')
    elif 'expect_ui' in step:
        text = agent('state', [], run).get('ui', {}).get('text', [])
        if not any(step['expect_ui'] in line for line in text):
            raise CheckFailure(f'HUD lacks {step["expect_ui"]!r}; shows {text[:12]}')
    elif 'expect_event' in step:
        want = step['expect_event']
        count = sum(matches(e, want) for e in events(run))
        if count < want.get('min', 1) or ('max' in want and count > want['max']):
            raise CheckFailure(f'{count} events match {want}')
    elif 'shot' in step:
        reply = agent('capture', [], run)
        target = out / 'shots' / (step['shot'] + '.png')
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(reply['capture'], target)
        shots.append(target)
    else:
        raise CheckFailure(f'unknown step {step}')


def run_check(path, jar, out, shots):
    spec = json.loads(path.read_text(encoding='utf-8'))
    reply = agent('start', [], jar=jar, timeout=180)
    run = Path(reply['runDirectory'])
    try:
        for index, step in enumerate(spec['steps']):
            try:
                run_step(step, run, out, shots)
            except CheckFailure as failure:
                message = f'step {index + 1}: {failure}'
                try:
                    report = agent('report', [f'{path.stem} failed at {message}'[:400]], run)
                    agent('step', ['1'], run)
                    message += f' (report: {report.get("result", "").split(";")[0].removeprefix("Report at ")})'
                except CheckFailure:
                    pass
                return False, message, run
        return True, spec.get('about', ''), run
    finally:
        try:
            agent('stop', [], run, timeout=20)
        except Exception:
            pass


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('names', nargs='*', help='Check names (default: all)')
    parser.add_argument('--jar', type=Path, help='Game JAR (default: build/agent-checks/work/mariana.jar)')
    parser.add_argument('--build', action='store_true', help='Build current source into build/agent-checks/work first')
    parser.add_argument('--approve', action='store_true', help='Make this run\'s shots the approved ones; other approved shots are kept')
    parser.add_argument('--changed-rms', type=float, default=6.0, help='List shots whose RMS difference from the approved set exceeds this')
    args = parser.parse_args(argv)
    jar = args.jar or WORK / 'mariana.jar'
    if args.build:
        if subprocess.run([sys.executable, str(ROOT / 'tools/build.py'), '--output-dir', str(WORK)], cwd=ROOT).returncode:
            return 2
    if not jar.exists():
        print(f'No JAR at {jar}; pass --build or --jar', file=sys.stderr)
        return 2
    paths = sorted(CHECKS.glob('*.json'))
    if args.names:
        paths = [p for p in paths if p.stem in args.names]
        missing = set(args.names) - {p.stem for p in paths}
        if missing:
            print(f'Unknown checks: {", ".join(sorted(missing))}', file=sys.stderr)
            return 2
    if not paths:
        print(f'No checks in {CHECKS}', file=sys.stderr)
        return 2
    out = HOME / 'results' / datetime.datetime.now().strftime('%Y%m%d-%H%M%S')
    out.mkdir(parents=True, exist_ok=True)
    shots, results = [], []
    for path in paths:
        ok, detail, run = run_check(path, jar, out, shots)
        results.append({'check': path.stem, 'ok': ok, 'detail': detail, 'run': str(run)})
        print(f'{"PASS" if ok else "FAIL"} {path.stem}' + ('' if ok else f': {detail}'), flush=True)
    sheet_ok = True
    if shots:
        command = [sys.executable, str(ROOT / 'tools/inspect_shots.py'), str(out / 'shots'),
                   '--out', str(out / 'sheet.png'), '--json', str(out / 'shots.json'), '--fail-on-issues']
        if APPROVED.exists():
            command += ['--prev-dir', str(APPROVED)]
        sheet_ok = subprocess.run(command, cwd=ROOT, capture_output=True).returncode == 0
        report = json.loads((out / 'shots.json').read_text(encoding='utf-8'))
        for name, issues in report.get('issues', {}).items():
            print(f'SHOT {name}: {"; ".join(issues)}')
        for image in report.get('images', []):
            if image.get('diff_rms') is None and APPROVED.exists():
                print(f'NEW  {image["file"]}: no approved shot')
            elif image.get('diff_rms') is not None and image['diff_rms'] > args.changed_rms:
                print(f'DIFF {image["file"]}: rms {image["diff_rms"]} vs approved')
        if args.approve:
            APPROVED.mkdir(parents=True, exist_ok=True)
            for shot in shots:
                shutil.copyfile(shot, APPROVED / shot.name)
            print(f'Approved {len(shots)} shots into {APPROVED}')
    (out / 'summary.json').write_text(json.dumps({'results': results, 'shotsOk': sheet_ok}, indent=2), encoding='utf-8')
    failed = sum(not r['ok'] for r in results)
    print(f'{len(results) - failed} passed; {failed} failed. Results: {out}' + (f'; sheet: {out / "sheet.png"}' if shots else ''))
    return 1 if failed or not sheet_ok else 0


if __name__ == '__main__':
    sys.exit(main())
