# Baked static village export

```
python -B tools/asset_pipeline/village_export.py --blender "C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" --source path/asset.blend --collection Export --output path/bundle --name village --axes sandbox --also-json
```

Repeat `--collection` for recursive collection selection (overlaps deduplicate).
Existing output is refused unless `--force`; export completes in a sibling stage
before replacing it. Do not point output at a directory containing unrelated work.
No dependencies beyond Blender and Python's standard library. Existing pipeline
entry points and assets are unchanged. No baking, decimation or LOD generation.

## Geometry and names

`sandbox` maps source world metres `(Bx, By, Bz)` to `(Bx, Bz, -By)`;
`legacy` retains `(By, Bz, Bx)`. Both rotations have determinant +1.
World transforms and scene unit scale are baked into positions. Inverse-transpose
world normals are normalized and rotated. Negative-determinant world transforms
reverse triangle index order. Per-corner evaluated normals preserve sharp edges
and custom split normals. UVMap `(u,v)` becomes `(u,1-v)` for libGDX PNG sampling.
Only POSITION/NORMAL/TEXCOORD0 are emitted; the asset shader derives tangents.

Corners weld by exact float32 position+normal+UV bytes, without lossy snapping.
Hash lookup is O(corners). Each chunk holds at most 65,535 vertices; triangles
are never split. Geometry streams one chunk at a time directly to binary (and
optionally compact JSON); only Blender's evaluated mesh and node metadata persist.
Blender still holds the source scene: total memory scales with source complexity.
Nodes have stable source-object names, identity transforms and parts referencing
globally unique mesh parts across chunks; there is deliberately no `mesh` field
on nodes (libGDX Model resolves node mesh parts globally).
Object/material sorting and first-seen corner order make repeated exports of the
same evaluated input deterministic. No time/path metrics enter the model/manifest.

`<asset>_LOD0[_cutout]` and `<instance>/LOD0[_cutout]` (also 1,2) produce
`lod_level=0` and `group_id=<asset>` or `<instance>`. Opaque/cutout nodes share
one group; retain *all* nodes at the selected level, not just one opaque node.
Other names have `lod_level=null`, `group_id=id` and are always eligible.

## Materials and manifest schema 1

One assigned Principled material per object, direct image Base Color, optional
tangent Normal Map (strength 1) from a Non-Color PNG. Images are external relative
`//textures/*.png`, flat projection, default UV or explicit UVMap. Only one UV map,
named UVMap, is allowed. Realize instances and bake animation/simulation first;
existing static-object validation rejects unsupported dynamic content.
Textures copy unchanged to `textures/<sha256>.png`, deduplicating equal bytes.

Base Color becomes DIFFUSE (sRGB); normal becomes NORMAL (linear). Optional
`mariana_orm="filename.png"` refers to source `textures/filename.png` and becomes
SPECULAR: **R=roughness, G=metalness, B=AO**, all linear. This is Mariana's packing,
not conventional glTF ORM. Missing normal/ORM maps are omitted; a consumer using
the current asset shader must provide neutral normal `(0.5,0.5,1)` and a chosen
roughness/metalness/AO fallback when absent.

`mariana_cutout` is finite 0..1 (0 opaque); positive values require Alpha directly
linked from the Base Color image's Alpha. `mariana_double_sided` is 0 or 1.
Both are stored per material in `<name>.manifest.json` as `cutout_threshold` and
`double_sided`. Opacity is always 1: alpha test does not enable alpha blending.
Material IDs are `material_NNN`, sorted by source-material name.

Manifest `nodes` entries contain id, source_object, triangles, vertices (sum across
chunks, including duplicated chunk-boundary vertices), float32 runtime bounds
`{min:[x,y,z], max:[x,y,z]}`, material_id, lod_level, group_id. When an asset is
instanced, prototype nodes include `prototype_id` and bounds in local runtime space.
Non-instanced nodes have their world-space bounds baked as before. Optional per-node/group
flags include `min_lod` (integer, lowest allowable LOD) and `cull_distance` (float distance
beyond which the group is culled). Optional `mariana_lod0_max` and `mariana_lod1_max`
(floats, metres; `0 < lod0_max < lod1_max`) define explicit camera switch distances,
written as `lod_distances: [lod0_max, lod1_max]`. When present on a group or instance, the
runtime uses these distances instead of projected screen coverage. `materials` contains id,
source_material, textures keyed by DIFFUSE/NORMAL/SPECULAR, and the flags. Totals count all exported mesh LODs.

## Instancing and prototypes

When objects share the same Blender mesh datablock and material (linked duplicates), the
exporter automatically writes that mesh set once as a "prototype" in local runtime space.
The manifest lists `instances`: for each placed copy, its `group_id`, `prototype_id`, a
16-float column-major 4×4 world transform matrix in runtime coordinates (`R_axes @ W @ R_axes_inv`,
with translation scaled by unit scale), and world-space AABB bounds. Negative-determinant /
mirrored transforms are detected and have their prototype triangle loop order reversed so
winding and outward normals remain front-facing under back-face culling. Non-instanced
unique objects remain baked into world space without an `instances` entry.

## Consumer work required

Load .g3db and its adjacent textures using UBJsonReader; associate flags by
material ID. Set per-material AlphaTest FloatAttribute and CullFace IntAttribute
(GL_NONE double-sided, GL_BACK otherwise). The current custom asset.frag does
not discard alpha: implement that shader behavior too; attributes alone cannot
make it work. Preserve texture cache ownership.

For non-instanced groups, choose a LOD level per group, enable matching node parts,
and cull by bounds. For instanced groups, test frustum visibility on each instance's
world bounds, choose its LOD from screen coverage (bounding-sphere radius / distance),
and submit the prototype's active LOD node parts using `Renderable.worldTransform` set to
the instance's world transform matrix. Reusable `Renderable` pools prevent per-frame allocation.

## Verification

`VillageProbe.java` uses the real CPU loader, decodes PNGs, validates unsigned
indices/attributes/references, prints node bounds and texture usages, and compares
every indexed triangle's winding with all three normals. No GL context is needed.
`village_fixture.py` builds a disposable small fixture, or a 502,002-triangle grid
with `--stress`. Run `python -B -m unittest discover -s tools/asset_pipeline -v`;
set ASSET_PIPELINE_BLENDER and ASSET_PIPELINE_TEST_TMP for headless integration
and controlled scratch storage. Export logs print wall time, export time and on
Windows Blender process peak working set/private commit, including source scene.
