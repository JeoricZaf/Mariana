"""Read-only Blender step: blender -b terrain.blend --python sample_terrain.py -- --output grid.csv.

Samples runtime (X,Y,Z)=(Blender X,Z,-Y), excluding paths, props and water.
Use --object for the terrain mesh in a final exported scene. Never saves a blend.
"""
import argparse
import csv
import hashlib
import math
from pathlib import Path
import sys

import bpy
from mathutils import Vector
from mathutils.bvhtree import BVHTree


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--object', default='terrain_shore')
    args = parser.parse_args(sys.argv[sys.argv.index('--') + 1:])
    obj = bpy.data.objects[args.object]
    evaluated = obj.evaluated_get(bpy.context.evaluated_depsgraph_get())
    mesh = evaluated.to_mesh()
    try:
        bvh = BVHTree.FromPolygons([obj.matrix_world @ v.co for v in mesh.vertices],
                                  [p.vertices[:] for p in mesh.polygons])
        rows = []
        for j in range(265):
            row = []
            for i in range(113):
                hit = bvh.ray_cast(Vector((-52 + i * .5, 66 - j * .5, 500)), Vector((0, 0, -1)))[0]
                if hit is None or not math.isfinite(hit.z):
                    raise ValueError(f'Terrain missing at runtime {-52+i*.5},{-66+j*.5}')
                row.append(f'{hit.z:.6f}')
            rows.append(row)
    finally:
        evaluated.to_mesh_clear()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open('w', newline='', encoding='utf-8') as out:
        writer = csv.writer(out, lineterminator='\n')
        writer.writerow([-52, -66, .5, 113, 265])
        writer.writerows(rows)
    source = Path(bpy.data.filepath)
    print(f'SAMPLED {args.object}: {source}; SHA256 {hashlib.sha256(source.read_bytes()).hexdigest()}')
    print(f'GRID {args.output}: 113x265, 0.5 m, runtime X -52..4, Z -66..66')


if __name__ == '__main__':
    main()
