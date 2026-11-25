"""Export the barangay repairs from the signed village blend and its sibling textures."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys

HERE = Path(__file__).resolve().parent
SIGNED_BASE = {
    'store_sari_opaque': ('4ea16db353ac4f00595050b563939e47957839e62a3b1cdea4e32fb4cdee2768', True),
    'barangay_hall_opaque': ('b4e993427b079e9280c5de7a780b7577e5e49c93c1bd3747f21a292f9dcf5e5c', True),
}


def validate(out):
    report = json.loads((out / 'patch_report.json').read_text(encoding='utf-8'))
    bundle = out / 'bundle'
    manifest = json.loads((bundle / 'village.manifest.json').read_text(encoding='utf-8'))
    materials = {x['source_material']: x for x in manifest['materials']}
    for name in ('house_plank_opaque', 'house_masonry_opaque', 'boathouse_opaque', 'utility_pole_opaque'):
        assert materials[name]['double_sided'], name
    for name, (digest, double_sided) in SIGNED_BASE.items():
        material = materials[name]
        assert material['double_sided'] == double_sided, name
        base = bundle / material['textures']['DIFFUSE']
        assert hashlib.sha256(base.read_bytes()).hexdigest() == digest, (name, base.name)

    stubs = report['pole_stubs']
    assert len(stubs) == 3 and all(mesh['removed_components'] == 19 for mesh in stubs.values()), stubs
    assert report['drops'] and all(not line['hits'] for group in ('primaries', 'secondary')
                                  for line in report['wires'][group]), report['wires']
    measure = (out / 'measure.log').read_text(encoding='utf-8', errors='replace').splitlines()
    wires = json.loads(next(line[4:] for line in measure if line.startswith('JSON')))
    # The measurement script lists bracket box edges after the service drop polylines.
    drops = wires['electric_drop_wires'][:len(report['drops'])]
    overhead = wires['overhead_catenary_wires']
    assert len(drops) == len(report['drops']) and overhead, (len(drops), overhead)
    assert not [line for line in drops + overhead if line['cuts']], 'Wire intersects a building'
    footings = report['footings']
    assert sorted(footings) == ['boathouse/LOD1', 'boathouse/LOD2'] and all(
        f['removed'] == f['added'] == 35 for f in footings.values()), footings
    zfight = json.loads((out / 'zfight_report.json').read_text(encoding='utf-8'))
    assert zfight['passes'][-1] == 0, ('z-fight separation did not converge', zfight['passes'])
    print(f"Checked {len(drops)} service drops and {report['wires']['combined_triangles']} wire triangles")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--blender', type=Path, required=True)
    parser.add_argument('--source', type=Path, required=True, help='Signed village_game_tindahan.blend')
    parser.add_argument('--output', type=Path, required=True, help='Fresh staging directory under build/')
    args = parser.parse_args()
    out = args.output.resolve()
    out.mkdir(parents=True)
    scene = out / 'village_game.blend'
    shutil.copyfile(args.source, scene)
    shutil.copytree(args.source.parent / 'textures', out / 'textures')
    blender = str(args.blender.resolve())
    headless = [blender, '-b', '--factory-startup', '--disable-autoexec', '--threads', '1',
                '--python-exit-code', '2', str(scene), '--python']
    for script, log, extra in (
        ('patch_village.py', 'patch.log', ['--', '--save', '--report', str(out / 'patch_report.json')]),
        ('fix_zfight.py', 'zfight.log', ['--', '--save', '--report', str(out / 'zfight_report.json')]),
        ('measure_wires.py', 'measure.log', []),
    ):
        with (out / log).open('wb') as stream:
            subprocess.run(headless + [str(HERE / script)] + extra, stdout=stream,
                           stderr=subprocess.STDOUT, check=True)
    with (out / 'export.log').open('wb') as stream:
        subprocess.run([sys.executable, '-B', str(HERE / 'village_export.py'), '--blender', blender,
                        '--source', str(scene), '--collection', 'GAME_village',
                        '--output', str(out / 'bundle'), '--name', 'village', '--axes', 'sandbox'],
                       stdout=stream, stderr=subprocess.STDOUT, check=True)
    validate(out)


if __name__ == '__main__':
    main()
