# Butter-cookie tin of medicine and receipts

The tin, its "Casa Leyte" brand, the pharmacy, the hospital prescription and every receipt are original art made for Mariana. No third-party mesh, image or logo was used.

`paint.py` paints `textures/tin-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Tin` collection with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `medicine-tin.blend`:

    python assets/source/prop/medicine-tin/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/medicine-tin/model.py

Export `Tin` as `models/prop/medicine-tin/medicine-tin.g3db`. Origin at the centre of the tin's base; the brand faces runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
