# Realistic fishing assets

Original Blender geometry and procedural textures; no downloaded meshes or scanned textures. Held tools also use the donor and motion clips described in `../viewmodels/README.md`. The six fish have separate sources and the contract in `../fish/ASSET_CONTRACT.md`.

`fishing-assets.blend` is the earlier eighteen-collection source. Its generator rewrites the retired fish and crate, so do not use it for the active fish roster:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 4 --python-exit-code 1 --python tools/asset_pipeline/generate_realistic_assets.py
```

`python tools/asset_pipeline/strip_crate_fish.py` removes the baked fish from the crate. Generation needs stock Blender with its bundled NumPy. Put reviews under `build/verification/`.

- Coordinates: X lateral, Y up, -Z forward (Blender `(X, -Z, Y)`). Export reverses this, keeps smooth normals and UVs, flips UV V, splits 16-bit mesh chunks.
- Rod tips stay at `(.10, .65, -1.97)`. Each rod keeps flexible blank/guide triangles separate from static grip/reel triangles.
- Each material has three seamless PNGs shared at runtime: `*-color.png` (sRGB), `*-surface.png` (linear R roughness, G metalness, B occlusion), `*-normal.png` (linear OpenGL tangent normal, +green).
- Runtime meshes and maps live in `src/main/resources/models/realistic/`.
