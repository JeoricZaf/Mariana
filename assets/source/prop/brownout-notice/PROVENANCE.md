# Brownout notice on the power pole

Both notices are original art made for Mariana; the Sogod Bay Electric Cooperative and its seal are fictional. No year appears.

`paint.py` paints `textures/notice-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Posted` collection with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `brownout-notice.blend`:

    python assets/source/prop/brownout-notice/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/brownout-notice/model.py

Export `Posted` as `models/prop/brownout-notice/brownout-notice.g3db`. Origin on the pole's face; the notice faces runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
