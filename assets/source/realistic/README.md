# Locally authored fishing assets

Original, offline Blender geometry and procedural textures for Fifth Tide. No
downloaded meshes, scanned textures, external texture libraries or paid generation
are used in this set. The earlier Scenario bucket concept is not an input.

The current held tools use a subsequent [viewmodel finishing pass](../viewmodels/README.md)
with a CC0 hammer donor and geometry-free tool motion clips.

`fishing-assets.blend` preserves the earlier eighteen-collection source with
editable mesh geometry, UVs and packed image maps. The active six fish have
separate editable sources and a fish-only export contract at
[`../fish/ASSET_CONTRACT.md`](../fish/ASSET_CONTRACT.md). The old generator below
rewrites the retired fish and crate, so it must not be used for the active roster:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 4 --python-exit-code 1 --python tools/asset_pipeline/generate_realistic_assets.py
```

The new crate removes its baked old fish with
`python tools/asset_pipeline/strip_crate_fish.py`; live catches are placed by the
renderer. Generation uses stock Blender and its bundled NumPy. Keep temporary reviews
and audit results under ignored `build/verification/`.

The authoring script uses the game's metre coordinates: X lateral, Y up, negative
Z forward. Blender stores these as `(X, -Z, Y)`. Export reverses that rotation,
retains smooth normals and UVs, flips UV V for LibGDX, and splits 16-bit mesh
chunks. Rod tips retain `(.10, .65, -1.97)`; the existing CPU flex, tool poses,
cast line and shark-tail pivot remain the animation contracts. Fish selection now
uses explicit species-to-asset mappings.
Each rod separates flexible blank/guide triangles from static grip/reel triangles
so weather collision caches do not rebuild static geometry every frame.

Each material has three seamless PNGs, shared between models at runtime:

| Map | Data |
| --- | --- |
| `*-color.png` | sRGB base color |
| `*-surface.png` | Linear R roughness, G metalness, B occlusion |
| `*-normal.png` | Linear OpenGL tangent normal, positive green |

The asset shader evaluates per-pixel GGX highlights and derivative-based normal
mapping. It approximates broad sky/deck reflections without scene-captured reflections.
The water and existing textured boat retain their own rendering paths.
