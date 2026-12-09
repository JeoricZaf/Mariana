# Flood line on a neighbour's wall

The painted line and lettering are original art made for Mariana; Bagyong Sibyang is a made-up typhoon. No year appears.

`paint.py` paints the RGBA decal `textures/flood-line-color.png` with Pillow and NumPy, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Painted` collection with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `flood-line.blend`:

    python assets/source/prop/flood-line/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/flood-line/model.py

Export `Painted` as `models/prop/flood-line/flood-line-decal.g3db`: the `-decal` name makes the game alpha-test the map. Origin on the wall plane; the paint faces runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
