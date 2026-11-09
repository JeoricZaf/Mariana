# Blender asset pipeline

## Boundary and supported runtime format

This is an offline, headless Blender-to-LibGDX asset workflow. Export itself does
not install a loader, copy resources or build the game. The game renderer now
loads the full-rig boat from `src/main/resources/models/boat/boat.g3dj` using the
bundled LibGDX G3DJ loader. There is no glTF loader in the current runtime.

The pipeline writes **static G3DJ version 0.1** directly from Blender's evaluated
meshes. The repository's existing `lib/gdx-1.14.2.jar` successfully parses these
exports through `G3dModelLoader.loadModelData`. An optional Java probe checks that
actual loader and decodes every referenced PNG through ImageIO, without an OpenGL
context. This proves CPU format/dependency compatibility, **not** successful GPU
upload, in-game rendering, texture orientation on screen, or visual fidelity.

No glTF, FBX converter, Blender add-on, pip dependency, downloaded binary, GUI
automation, or network access is required to export, validate, test or package.

## Dependencies

- Python **3.12+**, standard library only. Verified with the installed Python 3.14.7.
- Blender; the tested executable is
  `C:/Program Files/Blender Foundation/Blender 5.2/blender.exe`.
  Verified version: **5.2.1 LTS**, build hash `9e2066aef7ef`.
- Only for `probe-libgdx`: an installed JDK 17+ (`java` and `javac`) and the
  repository's existing LibGDX JAR. Compilation targets Java 17 and writes only
  into the explicitly supplied new probe work directory.

Python 3.12+ is required for junction detection (`Path.is_junction`).
Blender's bundled Python provides
the Blender-side dependencies. Other Blender versions and operating systems are
not verified; Blender evaluation changes can change exported bytes.

Implementation: `tools/asset_pipeline/pipeline.py`, `blender_export.py`,
`G3djProbe.java`. Automated contracts: `test_pipeline.py`.

## Source ownership, provenance and license gate

Never run the owner's `build_boat.py`: it rebuilds files beside itself. This
workflow neither invokes it nor saves over an input `.blend`.

The supplied source is
`C:/Users/Nathaniel/Desktop/USC COLLEGE/OOP/3d models/Philippine_Fishing_Boat.blend`.
For investigation/tests, first make a disposable copy of that directory in
external task storage. Keep the original `.blend`, `.blend1`, textures, scripts,
exports and README untouched. Every export also makes its own byte-identical
`source/asset.blend`, copies the source texture directory and optional provenance
README, and opens only that staged copy. Blender starts with factory settings,
script auto-execution disabled and one evaluation thread. Source and retained
blend SHA-256 hashes must agree before publication. Output must be new and
outside the input directory. Failed exports remove their own staging directory;
existing outputs are never overwritten.

The supplied README describes an independent reconstruction based on the
Philippine Fishing Boat reference by **AnshiNoWara**, not the seller's original
mesh/textures. It does **not** supply an explicit redistribution license. Retain
that README with `--readme`; do not infer permission from the reference, purchase
availability, or the fact that Blender can open the file.

Every manifest currently records `license_status: "unverified"`. Packaging fails
by default. `--allow-unverified-license` makes a review-only archive after an
explicit acknowledgment; it does not grant distribution rights. Public or class
distribution still needs owner/license review. `--license-note` adds context,
not a claim of legal clearance. Hashes detect accidental changes, not authenticity
or permission to redistribute.

## Reproducible commands

Examples below use **Git Bash**, native Windows forward-slash paths, and a new
external scratch directory. Run from the repository root. Choose a fresh `WORK`
for each run; the initial copy and all output commands refuse existing targets.
There are deliberately no references to external authoring folders in a runtime
model's dependencies.

```bash
export PYTHONDONTWRITEBYTECODE=1
WORK='C:/Users/Nathaniel/AppData/Local/hermes/cache/scratch/fifth-tide-assets-review'
BLENDER='C:/Program Files/Blender Foundation/Blender 5.2/blender.exe'
python -c "import shutil; shutil.copytree('C:/Users/Nathaniel/Desktop/USC COLLEGE/OOP/3d models', '$WORK/input')"

python tools/asset_pipeline/pipeline.py export \
  --blender "$BLENDER" \
  --source "$WORK/input/Philippine_Fishing_Boat.blend" \
  --readme "$WORK/input/README.md" \
  --output "$WORK/boat" --asset-id boat \
  --collection '01 Hull' \
  --collection '02 Deck and benches' \
  --collection '03 Outriggers' \
  --collection '04 Canopy and poles' \
  --collection '05 Rigging' \
  --collection '06 Side nets' \
  --collection '07 Boarding plank'

python tools/asset_pipeline/pipeline.py validate "$WORK/boat"
python tools/asset_pipeline/pipeline.py probe-libgdx "$WORK/boat" \
  --jar 'lib/gdx-1.14.2.jar' --work-dir "$WORK/java-probe"

# This first packaging command intentionally fails: no license clearance.
python tools/asset_pipeline/pipeline.py package "$WORK/boat" --output "$WORK/boat-blocked.zip"
# Review-only portable archive, NOT authorization to distribute publicly:
python tools/asset_pipeline/pipeline.py package "$WORK/boat" \
  --output "$WORK/boat-review.zip" --allow-unverified-license
```

`probe-libgdx` also accepts `--java` and `--javac` executable paths when the JDK is
not on PATH. Export/validate commands print their manifest as JSON; probe/package
print their result as JSON. Invalid input or a failing external tool exits with
status 2. Blender has a 300-second subprocess limit. Normal source contents never
execute as Python scripts. Do not treat this as a sandbox for untrusted native
Blender files.

For another scoped static prop, use its own lowercase `--asset-id`, `.blend`,
provenance README and repeated explicit `--collection` allowlist. The ID permits
ASCII letters/digits/hyphens/underscores and excludes Windows device names. There
is no default "export everything" mode. Do not include player, hands, dog, or
presentation collections. Edit only a project-owned source copy, then export to
a **new** bundle directory. Never hand-edit a generated G3DJ or its hash inventory
as a substitute for updating the Blender source.

## Bundle layout and packaging

```text
boat/
  manifest.json                  # schema 1, hashes, source/part/material inventory
  source/
    asset.blend                  # exact editable source bytes, including its studio
    README.md                    # only when supplied with --readme
    textures/...                 # original names and bytes, when used
    originals/textures/...       # alternative project-local source texture paths
  runtime/
    boat.g3dj                    # only selected static boat geometry
    textures/<sha256>.png        # content-addressed, byte-preserved diffuse images
```

The manifest records Blender version/build, exporter implementation hashes,
collection/frame selection, source hash, source and runtime bounds in metres,
each object's source name, runtime node IDs, bounds, triangle count and modifiers,
source material names/Principled roughness/metallic, texture provenance and every
payload file's SHA-256. It contains no build timestamps or absolute machine paths.
The inventory excludes only `manifest.json` itself. Runtime texture filenames are
relative to the G3DJ, not the developer's drive. Copied source textures are also
kept for editing, even if not used by selected geometry.

Export ordering is explicit and stable. Geometry positions/normals use nine
decimal places; UVs snap to a binary **1/4096 grid** (maximum error 1/8192 UV units).
This removes the low-bit nondeterminism observed in Blender bevel UV interpolation
for this source. Repeat exports using the tested Blender build, identical inputs
and identical pipeline implementation have been verified byte-for-byte, including
the manifest. This is not a cross-version/platform determinism guarantee.

The standalone package contains the same bundle files without a containing-folder
prefix. ZIP entries use sorted names, fixed timestamps/permissions and explicit
compression settings. ZIP CRCs, member names and each member's SHA-256 are read
back after creation. Two independent exports and their review ZIPs are tested for
byte equality with the same Python/zlib environment. Unzip into a fresh directory
and validate there to check portability. The archive is **not** the game's
developer/player distribution and does not modify `tools/package_codex.py`, the
build scripts or the game JAR. A future integration owner must explicitly add
chosen runtime assets to the game resources/package and verify the result.

## Geometry and coordinates

- Export only explicit collections in the active scene; recurse into their child
  collections and deduplicate objects shared between selected collections.
- Evaluate the current viewport modifier stack at `--frame` (default 1). Objects
  must be visible and renderable, with matching viewport/render modifier toggles.
  Render-only subdivision levels are not used: this is viewport evaluation.
- Bake all object/parent world transforms and scene `scale_length` into positions.
  No recentering, guessed deck offset, automatic rescaling or unit-size assumption.
- Map Blender `(x, y, z)` to runtime `(y, z, x)` after converting to metres.
  Thus source +X bow becomes runtime +Z bow, and source +Z up becomes +Y up.
  This is a proper rotation. Mirrored world transforms also reverse triangle
  winding; normals use the inverse-transpose world transform then normalization.
- Triangulate the evaluated geometry, preserving loop/corner normals, active UV
  seams, face materials, individual part identity and all selected mesh objects.
- UV mapping is `(u, 1-v)` for the LibGDX image convention; no visible GPU check is
  claimed. Texture pixels are never flipped, recompressed or regenerated.
- Emit deindexed corners with sequential indices and split each object's mesh at
  **65,535 vertices**. Material parts remain separate. The Java probe tests indices
  above 32,767 as unsigned shorts and a synthetic 65,538-vertex mesh split in two.
- Runtime node IDs are stable generated identifiers. Use `manifest.objects` to
  resolve original source names to node IDs; do not infer object names from IDs.

Whole-boat bounds include outriggers, plank and fittings. They are **not** walkable
bounds. The individual hull/floorboard bounds help a later integration owner
measure usable deck space, but this workflow exports no collision mesh, navigation
region, spawn/camera offset or interaction targets. No gameplay scale/orientation
alignment has been tested.

## Material policy and validation

Supported: opaque, direct Principled BSDF to Material Output; constant Base Color
or one direct PNG Image Texture Color link to Base Color, flat projection,
repeat wrapping and linear sampling. Images must have source-relative
`//textures/...` or `//originals/textures/...` paths; default active UVs or an explicit UV Map matching the
mesh's active layer are accepted. Packed and external copies must agree. Packed
images are extracted without changing their bytes. Output is a **diffuse-only
approximation**. Constant material colors and texture references are retained;
Principled roughness and metallic are recorded in the manifest, not misrepresented
as supported PBR. Tangents, normal maps, PBR lighting and shader parity are absent.

Reject rather than silently skip: missing/empty collections, non-mesh asset
geometry except structural empties, hidden/excluded objects, instances, animation,
drivers, constraints, shape keys, singular transforms, particle/armature/geometry
nodes/simulation modifiers, missing face materials, missing active UVs, unsupported
shader graphs, transparency, emission, displacement, transmission, coat, sheen,
subsurface effects, non-PNG images, absolute/escaping image paths and missing or
conflicting textures. Convert/bake unsupported art deliberately in the editable
copy before re-exporting; this tool does not automatically bake procedural shaders.

Standalone validation checks JSON duplicate keys/non-finite values, version,
vertex layout, unit normals, 16-bit budgets, integer/range-correct triangle
indices, non-degenerate triangles, unique IDs, mesh/part/material/node references,
unused data, whole-model/per-object statistics and bounds, coordinate consistency,
PNG framing/CRCs/dimensions, exact original/export texture hashes, every payload
hash, missing/extra files, path traversal and symlink/junction dependencies. The
Java probe independently parses the actual G3DJ and decodes the PNG pixels. Hash
checks do not prove artistic correctness or supply a license.

## Automated tests and TDD

Fast tests, no Blender dependency (real-export tests explicitly report skips):

```bash
PYTHONDONTWRITEBYTECODE=1 python -m unittest discover -s tools/asset_pipeline -p 'test_*.py' -v
```

Complete tests against a **disposable** source copy, including the installed
LibGDX parser and synthetic Blender fixtures:

```bash
PYTHONDONTWRITEBYTECODE=1 \
ASSET_PIPELINE_BLENDER="$BLENDER" \
ASSET_PIPELINE_SOURCE="$WORK/input/Philippine_Fishing_Boat.blend" \
ASSET_PIPELINE_GDX_JAR="$(pwd -W)/lib/gdx-1.14.2.jar" \
ASSET_PIPELINE_TEST_TMP="$WORK/tests" \
python -m unittest discover -s tools/asset_pipeline -p 'test_*.py' -v
```

`ASSET_PIPELINE_TEST_TMP` is optional; by default test files live under the user's
Hermes scratch directory, never the repository or system temp directory. Tests
copy the supplied test input again before Blender opens it, compare all copied
source file hashes, verify the 169-mesh/seven-texture inventory, check axis/scale
bounds, rerun the full export for byte reproducibility, package/unpack/revalidate,
exercise malformed/corrupted/missing dependencies, and check actual loader parsing.
Generated fixtures separately check analytic mirrored/parent/nonuniform transforms,
metres, normals, winding, UV flipping, modifier evaluation, 16-bit chunking, and
unsupported content rejection without partial publication. No image/render tests
or personal campaign saves are involved.

For changes, add the failing contract first and observe its failure, implement
only the required behavior, then rerun the affected and complete suites. The
initial implementation was preceded by missing-implementation failures; later
red/green cycles covered boolean opacity rejection, UV canonicalization,
malformed metadata errors and per-object bounds. Do not interpret skipped Blender
or Java tests as a full workflow pass.

## Measured source discrepancy and integration handoff

The supplied README claims 184 mesh parts. Direct inspection of the supplied
blend finds **170 scene meshes: 169 boat meshes and one studio ground**. The
seven selected boat collections contain 9, 40, 18, 19, 44, 4 and 35 meshes,
respectively; no boat parts were removed to match that count. The original README
is preserved unchanged, and tests assert the actual file inventory, not its stale
claim.

The tested export has 79,792 triangles, 239,376 exported corner vertices, 169
meshes/nodes, 11 materials and seven PNG images. Overall source bounds in metres
are approximately **13.027115 X × 7.740000 Y × 2.833329 Z**, including all selected
parts. Runtime bounds are the corresponding **7.740000 X × 2.833329 Y × 13.027115 Z**.
These are evaluated full-asset bounds, not a replacement for the README's
approximate hull-only length. The readable, deindexed G3DJ is relatively large;
there is no mesh optimization, draw-call reduction or GPU/performance acceptance
claim.

The current `assets/source/boat/boat.blend` is synchronized from the owner's
November 9, 2026 saved `originals/Philippine_Fishing_Boat.blend`, with packed
textures and project-local fallback paths. It exports 158 meshes, 77,572 triangles,
11 materials and seven PNG textures. The previous 184-mesh working copy came from
the supplied `.blend1`; the owner removed 26 parts and shortened the canopy.
The counts above describing the original acquisition are historical.

Use the seven-collection export command above with this working source and a new
output directory under `build/verification/<date>-<topic>/`. Validate the bundle
and run `probe-libgdx`, then follow `TEXTURE_SOURCES.md` to rebake the runtime atlas
and copy the three resulting files into `src/main/resources/models/boat/`.
Saving Blender alone does not update game resources. Never run the original
procedural builder to export hand edits. Material geometry hashes and sorted
object names intentionally pin the approved mesh; review them when geometry changes.

The renderer rotates +Z bow to -Z. `BoatDeck` holds measured walkable space and
conservative canopy shade (local Z .22..3.95); weather contacts use actual runtime
triangles. The hull/floor/floats remain unchanged. Geometry checks pin the revised
hull, rail and float mesh indices and verify shade against canopy triangles.
Current authorship is recorded in `PROVENANCE.md`; the original acquisition hash
manifest and old glTF/preview/statistics are historical evidence, not current
export dependencies. Graphical checks do not establish normal-input playability.

### Primary implementation references

- LibGDX's loader implementation for the existing dependency:
  <https://github.com/libgdx/libgdx/blob/1.14.2/gdx/src/com/badlogic/gdx/graphics/g3d/loader/G3dModelLoader.java>
- Blender's object evaluation/temporary-mesh API:
  <https://docs.blender.org/api/current/bpy.types.Object.html>

The installed executables/JAR and the automated checks above are the compatibility
evidence. Documentation URLs are references, not a substitute for those checks.
