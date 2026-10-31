"""Snapshot owner-supplied files read-only; never execute supplied scripts.
Run with installed system Python. Refuses to overwrite a source snapshot.
"""
from pathlib import Path
from datetime import datetime, timezone
import hashlib
import json
import shutil

BASE = Path(__file__).resolve().parents[1]
EXTERNAL = Path('C:/Users/Nathaniel/Desktop/USC COLLEGE/OOP/3d models')
PROJECT = BASE.parents[2]


def sha(path):
    return hashlib.file_digest(path.open('rb'), 'sha256').hexdigest()


def inventory(root):
    return {p.relative_to(root).as_posix(): {'bytes': p.stat().st_size,
            'sha256': sha(p), 'mtime_ns': p.stat().st_mtime_ns}
            for p in sorted(root.rglob('*')) if p.is_file()}


def main():
    target = BASE / 'originals'
    if target.exists():
        raise RuntimeError('Source snapshot exists; refusing to overwrite it')
    files = inventory(EXTERNAL)
    if any(p.is_symlink() for p in EXTERNAL.rglob('*')):
        raise RuntimeError('Unexpected symlink in supplied directory')
    for name, entry in files.items():
        source, dest = EXTERNAL / name, target / name
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, dest)
        assert sha(dest) == entry['sha256'], name
    assert inventory(EXTERNAL) == files, 'External files changed during snapshot'
    evidence = BASE / 'evidence'
    evidence.mkdir(exist_ok=True)
    graph = PROJECT / 'graphify-out'
    report = {
        'captured_at_utc': datetime.now(timezone.utc).isoformat(),
        'external_directory': str(EXTERNAL),
        'snapshot_directory': str(target),
        'files': files,
        'file_count': len(files),
        'graph_baseline': inventory(graph),
        'provenance': {
            'supplier': 'Project owner supplied this local directory',
            'source_statement': 'See byte-preserved originals/README.md; it describes an independent visual reconstruction from a Sketchfab reference, not the seller original mesh or textures.',
            'reference_as_supplied': 'https://sketchfab.com/3d-models/philippine-fishing-boat-e940864d97f7466b9c1a61faae86c94e',
            'license': None,
            'license_status': 'No explicit license or redistribution permission found in supplied README or scripts. Owner supply is not proof of third-party rights. No license is inferred.'
        },
        'supplied_scripts_executed': False
    }
    (evidence / 'source_manifest.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({'snapshot_files': len(files), 'snapshot_directory': str(target),
                      'manifest': str(evidence / 'source_manifest.json')}, indent=2))


if __name__ == '__main__':
    main()
