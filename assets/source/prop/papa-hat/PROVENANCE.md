# Papa's buri hat on a nail

The hat, its woven straw, band and mended brim are original procedural art made for Mariana. No third-party mesh or image was used.

`paint.py` paints `textures/hat-color.png` with Pillow and NumPy. `model.py` builds the `Hung` and `Worn` collections with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `papa-hat.blend`:

    python assets/source/prop/papa-hat/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/papa-hat/model.py

Export `Hung` as `models/prop/papa-hat/papa-hat.g3db` (origin on the wall plane at the hat's axis; crown faces runtime +Z) and `Worn` as `models/prop/papa-hat/papa-hat-worn.g3db` (upright, crown along runtime +Y, front +Z, origin at the band base, no nail). Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
