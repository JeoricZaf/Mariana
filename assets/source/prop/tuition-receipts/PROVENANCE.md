# Vincent's eight tuition receipts under a binder clip

The receipts, the school and the cashier are original art made for Mariana; Eastern Visayas Institute of Technology is fictional. No year appears.

`paint.py` paints `textures/receipts-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Clipped` collection with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `tuition-receipts.blend`:

    python assets/source/prop/tuition-receipts/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/tuition-receipts/model.py

Export `Clipped` as `models/prop/tuition-receipts/tuition-receipts.g3db`. Origin under the stack on the console top; the print reads from runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
