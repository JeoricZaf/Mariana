#!/usr/bin/env python3
"""Bounded, sequential native Vulkan diagnostic using an explicitly supplied CPU driver."""
from pathlib import Path
import argparse
import json
import os
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]


def diagnostic(command, env, output):
    flags = subprocess.BELOW_NORMAL_PRIORITY_CLASS if sys.platform == 'win32' else 0
    with output.open('w', encoding='utf-8') as log:
        try:
            result = subprocess.run(command, cwd=ROOT, env=env, stdout=log, stderr=subprocess.STDOUT, timeout=180, creationflags=flags)
        except subprocess.TimeoutExpired:
            print('Software diagnostic exceeded 180 seconds; see ' + str(output))
            return 1
    print(output.read_text(encoding='utf-8'))
    return result.returncode


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--icd', type=Path, required=True, help='Existing CPU Vulkan ICD manifest; hardware devices are rejected before logical device creation')
    parser.add_argument('--output-dir', type=Path, required=True)
    args = parser.parse_args()
    output = args.output_dir.resolve()
    if not output.is_relative_to(ROOT / 'build'):
        parser.error('Use an isolated output below build/')
    if output.exists():
        parser.error('Use a fresh output directory to preserve prior evidence')
    manifest = args.icd.resolve()
    try:
        data = json.loads(manifest.read_text(encoding='utf-8'))
        library = Path(data['ICD']['library_path'])
    except (OSError, ValueError, KeyError, TypeError) as error:
        parser.error('Invalid CPU driver manifest: ' + str(error))
    library = library if library.is_absolute() else (manifest.parent / library).resolve()
    if not library.is_file():
        parser.error('CPU driver library does not exist')
    data['ICD']['library_path'] = str(library)
    output.mkdir(parents=True)
    resolved = output / 'cpu-driver.json'
    resolved.write_text(json.dumps(data, indent=2), encoding='utf-8')
    build = output / 'slice'
    result = subprocess.run([sys.executable, str(ROOT / 'tools/build.py'), '--test', '--output-dir', str(build)], cwd=ROOT)
    if result.returncode:
        return result.returncode
    libs = [p for p in sorted((ROOT / 'lib').glob('*.jar')) if not p.name.startswith(('lwjgl-opengl', 'gdx-backend-lwjgl3'))]
    cp = os.pathsep.join(map(str, [build / 'build/test-classes', build / 'build/classes', *libs]))
    env = os.environ.copy()
    env.update(VK_DRIVER_FILES=str(resolved), VK_ICD_FILENAMES=str(resolved), VK_LOADER_LAYERS_DISABLE='~implicit~', VK_LAYER_VALIDATE_SYNC='1')
    command = ['java', '-XX:ActiveProcessorCount=2', '-ea', '--enable-native-access=ALL-UNNAMED', '-cp', cp,
               'com.fifthtide.render.vulkan.VulkanSoftwareChecks', str(output / 'captures')]
    if sys.platform == 'darwin':
        command.insert(1, '-XstartOnFirstThread')
    (output / 'command.json').write_text(json.dumps(command, indent=2), encoding='utf-8')
    result = diagnostic(command, env, output / 'software.log')
    if result:
        return result
    # The native coordinator uses LibGDX's files/audio interfaces, never its GL application.
    backend = sorted((ROOT / 'lib').glob('gdx-backend-lwjgl3*.jar'))
    command = command.copy()
    command[command.index('-cp') + 1] = cp + (os.pathsep + os.pathsep.join(map(str, backend)) if backend else '')
    command[-2:] = ['com.fifthtide.render.vulkan.VulkanSoftwareDebugChecks', str(output / 'coordinator')]
    (output / 'debug-command.json').write_text(json.dumps(command, indent=2), encoding='utf-8')
    return diagnostic(command, env, output / 'software-debug.log')


if __name__ == '__main__':
    raise SystemExit(main())
