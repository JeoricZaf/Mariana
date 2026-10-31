"""Headless, bounded verification of the retained boat sources and editable.
Usage from repo root: python assets/source/boat/workflow/verify_assets.py [--create]
Requires installed Blender, not pip bpy. No installs, GUI, exports or source writes.
All generated evidence stays under assets/source/boat/evidence.
"""
from pathlib import Path
from datetime import datetime, timezone
import argparse
import hashlib
import json
import math
import shutil
import subprocess
import sys

BASE = Path(__file__).resolve().parents[1]
EVIDENCE = BASE / 'evidence'
BLENDER = Path('C:/Program Files/Blender Foundation/Blender 5.2/blender.exe')


def load(name):
    return json.loads((EVIDENCE / name).read_text(encoding='utf-8'))


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def inventory(root):
    return {p.relative_to(root).as_posix(): {'bytes': p.stat().st_size,
            'sha256': sha(p), 'mtime_ns': p.stat().st_mtime_ns}
            for p in sorted(root.rglob('*')) if p.is_file()}


def checked(condition, message):
    if not condition:
        raise RuntimeError(message)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--create', action='store_true', help='Create boat.blend; refuses if already present')
    args = parser.parse_args()
    EVIDENCE.mkdir(exist_ok=True)
    runs = []

    def run(label, script, *script_args):
        cmd = [str(BLENDER), '--background', '--factory-startup', '--disable-autoexec',
               '--python-exit-code', '1', '--python', str(BASE / 'workflow' / script)]
        if script_args:
            cmd += ['--', *map(str, script_args)]
        result = subprocess.run(cmd, capture_output=True, text=True, encoding='utf-8', errors='replace')
        (EVIDENCE / (label + '.log')).write_text(result.stdout + result.stderr, encoding='utf-8')
        runs.append({'label': label, 'command': cmd, 'exit_code': result.returncode,
                     'log': label + '.log'})
        (EVIDENCE / 'blender_runs.json').write_text(json.dumps(runs, indent=2) + '\n', encoding='utf-8')
        print(label, 'exit', result.returncode, flush=True)
        if result.returncode:
            print(result.stdout + result.stderr)
            raise RuntimeError('Blender run failed: ' + label)

    for label, mode, name in [
        ('main', 'blend', 'Philippine_Fishing_Boat.blend'),
        ('backup', 'blend', 'Philippine_Fishing_Boat.blend1'),
        ('gltf', 'gltf', 'Philippine_Fishing_Boat.gltf'),
    ]:
        run('audit_' + label, 'inspect_blender.py', mode, BASE / 'originals' / name,
            EVIDENCE / ('audit_' + label + '.json'))
    main_audit, backup, gltf = [load('audit_' + name + '.json') for name in ('main', 'backup', 'gltf')]
    current = {o['name']: o for o in main_audit['objects']}
    previous = {o['name']: o for o in backup['objects']}
    missing = sorted(previous.keys() - current.keys())
    extra = sorted(current.keys() - previous.keys())
    changed = {n: [k for k in current[n] if current[n][k] != previous[n][k]]
               for n in sorted(current.keys() & previous.keys()) if current[n] != previous[n]}
    checked(main_audit['boat_counts'] == {'MESH': 169}, 'Unexpected supplied main count')
    checked(backup['boat_counts'] == {'MESH': 184}, 'Unexpected backup count')
    checked(len(missing) == 15 and not extra and not changed, 'Unexpected differences; review before creating editable')
    checked(backup['boat_names'] == gltf['boat_names'], 'Backup and glTF boat names differ')
    geometry_diffs = {}
    for name, before in backup['evaluated_boat_meshes'].items():
        after = gltf['evaluated_boat_meshes'][name]
        errors = []
        if before['triangles'] != after['triangles']:
            errors.append('triangle_count')
        if not math.isclose(before['local_triangle_area'], after['local_triangle_area'], rel_tol=1e-5, abs_tol=1e-6):
            errors.append('triangle_area')
        if any(abs(a - b) > 1e-5 for key in ('min', 'max')
               for a, b in zip(before['world_bounds'][key], after['world_bounds'][key])):
            errors.append('world_bounds')
        if errors:
            geometry_diffs[name] = errors
    checked(not geometry_diffs, 'Backup vs glTF evaluated geometry summaries differ: ' + repr(geometry_diffs))
    comparison = {
        'status': 'PASS', 'current_boat_meshes': 169, 'backup_boat_meshes': 184,
        'gltf_imported_boat_meshes': 184, 'only_in_backup': missing,
        'only_in_main': extra, 'common_objects_changed_in_audited_fields': changed,
        'all_shared_object_records_match': True,
        'backup_gltf_name_sets_match': True,
        'backup_gltf_evaluated_geometry_differences': geometry_diffs,
        'geometry_comparison': 'Per-object triangle count, summed local triangle area (1e-5 relative/1e-6 absolute), world AABB (1e-5 m absolute). Not a byte-identical or exhaustive surface equivalence proof.',
        'chosen_source': 'originals/Philippine_Fishing_Boat.blend1',
        'reason': 'Retains the complete editable rigging/pole geometry and matches glTF inventory; supplied main omits 15 meshes. No evidence establishes why those parts are missing.',
        'source_metadata_warning': 'Supplied main scene Boat mesh objects custom property and supplied README/model_stats.json/validation.json still report 184; these are historical claims, not current verification.',
        'boat_bounds_evaluated_m': backup['boat_bounds_evaluated'],
        'units': backup['units'],
    }
    (EVIDENCE / 'comparison.json').write_text(json.dumps(comparison, indent=2) + '\n', encoding='utf-8')
    if args.create:
        run('create_editable', 'create_editable.py')
    checked((BASE / 'boat.blend').is_file(), 'Missing editable boat.blend; use --create once')
    run('audit_editable', 'inspect_blender.py', 'blend', BASE / 'boat.blend', EVIDENCE / 'audit_editable.json')
    editable = load('audit_editable.json')
    for key in ('objects', 'collections', 'boat_counts', 'boat_names', 'units', 'linked_libraries',
                'actions', 'text_blocks', 'materials', 'evaluated_boat_meshes', 'boat_bounds_evaluated'):
        checked(editable[key] == backup[key], 'Editable no longer matches backup in ' + key)
    source_images = {i['name']: i for i in backup['images'] if i['source'] == 'FILE'}
    edited_images = {i['name']: i for i in editable['images'] if i['source'] == 'FILE'}
    checked(source_images.keys() == edited_images.keys() and len(edited_images) == 7, 'Texture inventory mismatch')
    for name, image in edited_images.items():
        checked(image['packed'] == source_images[name]['packed'], 'Packed data changed for ' + name)
        checked(image['filepath'].startswith('//') and Path(image['filepath'][2:]).parts[:2] == ('originals', 'textures'), 'Texture path not project-relative')
        resolved = Path(image['resolved_filepath']).resolve()
        checked(resolved.is_relative_to(BASE / 'originals/textures') and resolved.is_file(), 'Bad project texture reference')
    isolated = EVIDENCE / 'isolated_probe' / 'boat.blend'
    isolated.parent.mkdir(exist_ok=True)
    shutil.copy2(BASE / 'boat.blend', isolated)
    checked(sha(isolated) == sha(BASE / 'boat.blend'), 'Isolated .blend differs from editable')
    run('packed_probe', 'verify_packed.py', isolated, EVIDENCE / 'packed_probe.json')
    probe = load('packed_probe.json')
    for im in probe['images']:
        checked(im['packed_sha256'] == source_images[im['name']]['packed'][0]['sha256'], 'Isolated packed texture changed')
    manifest = load('source_manifest.json')
    external = Path(manifest['external_directory'])
    checked(inventory(external) == manifest['files'], 'External source files changed')
    checked(inventory(BASE / 'originals') == manifest['files'], 'Retained originals changed')
    project = BASE.parents[2]
    checked(inventory(project / 'graphify-out') == manifest['graph_baseline'], 'Graph outputs changed')
    # Structural source glTF dependencies; never execute supplied validation script.
    doc = json.loads((BASE / 'originals/Philippine_Fishing_Boat.gltf').read_text())
    for item in doc.get('buffers', []):
        path = BASE / 'originals' / item['uri']
        checked(path.is_file() and path.stat().st_size == item['byteLength'], 'glTF buffer missing or wrong size')
    for item in doc.get('images', []):
        checked((BASE / 'originals' / item['uri']).is_file(), 'glTF texture missing')
    finite = all(o.get('geometry', {}).get('finite_coordinates', True) for o in editable['objects'])
    checked(finite, 'Non-finite coordinates')
    report = {
        'status': 'PASS', 'verified_at_utc': datetime.now(timezone.utc).isoformat(),
        'editable_path': str(BASE / 'boat.blend'), 'editable_sha256': sha(BASE / 'boat.blend'),
        'chosen_snapshot_sha256': sha(BASE / 'originals/Philippine_Fishing_Boat.blend1'),
        'blender_version': editable['blender_version'], 'build_hash': editable['blender_build_hash'],
        'blender_processes_this_run': len(runs), 'all_blender_exit_codes_zero': True,
        'boat_meshes': editable['boat_counts']['MESH'], 'finite_geometry': finite,
        'backup_objects_geometry_uvs_parenting_modifiers_materials_collections_preserved': True,
        'packed_texture_bytes_preserved': True,
        'packed_textures_decoded_without_resolved_external_pngs': probe['packed_textures_decoded_without_external_files'],
        'retained_source_files': manifest['file_count'],
        'external_source_hashes_sizes_mtimes_unchanged': True,
        'retained_originals_match_external_snapshot': True,
        'graph_output_hashes_sizes_mtimes_unchanged': True,
        'supplied_gltf_dependencies_present': True,
        'source_rigging_kind': 'Static editable mesh poles, stays, bindings and lifelines. No armature or animation present in the audited source; no skeleton was fabricated.',
        'limitations': [
            'No license or redistribution grant established; source credit statement retained without treating it as permission.',
            'No engine integration, Java edits, collision/player-bound changes, game build/test, new runtime export or packaging test.',
            'No appearance overhaul, weathering, visual render review or engineering validation.',
            'No conclusion about why or by whom 15 parts were removed from supplied main .blend.',
            'Original additional default Scene, Cube, Camera and Light and studio setup retained; boat counts use BOAT descendants only.',
            'Blender logs include a non-fatal Blender 6.0 Material.use_nodes deprecation warning.',
            'Graphify update intentionally not run: owner explicitly prohibited graph-output edits.'
        ],
    }
    (EVIDENCE / 'verification.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
