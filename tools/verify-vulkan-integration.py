#!/usr/bin/env python3
"""Build and exercise the hidden native Vulkan host + original game coordinator/UI."""
from pathlib import Path
import argparse
import os
import subprocess
import sys
ROOT = Path(__file__).resolve().parents[1]
def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output-dir', type=Path, required=True)
    parser.add_argument('--skip-build', action='store_true')
    args = parser.parse_args()
    out = args.output_dir.resolve()
    if not out.is_relative_to(ROOT / 'build'):
        parser.error('Use an isolated output below build/')
    out.mkdir(parents=True, exist_ok=True)
    build = out / 'slice'
    if not args.skip_build:
        result = subprocess.run([sys.executable, str(ROOT/'tools/build.py'), '--test', '--output-dir', str(build)], cwd=ROOT)
        if result.returncode:
            return result.returncode
    # Reuse desktop Files/Preferences/OpenAL ONLY. No lwjgl-opengl binding exists here.
    libs = [p for p in sorted((ROOT/'lib').glob('*.jar')) if not p.name.startswith('lwjgl-opengl')]
    cp = os.pathsep.join(str(p) for p in [build/'build/test-classes', build/'build/classes', *libs])
    command = ['java', '-ea', '-Djava.awt.headless=true', '--enable-native-access=ALL-UNNAMED', '-cp', cp,
               'com.fifthtide.render.vulkan.VulkanIntegrationTests', '--runtime', str(out/'runtime')]
    if sys.platform == 'darwin':
        command.insert(1, '-XstartOnFirstThread')
    (out/'command.txt').write_text(repr(command), encoding='utf-8')
    result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    (out/'integration-process.log').write_text(result.stdout, encoding='utf-8')
    print(result.stdout)
    return result.returncode
if __name__ == '__main__':
    raise SystemExit(main())
