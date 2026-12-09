# Carlo's college acceptance letter and envelope

The letter, the envelope, the stamp and the university are original art made for Mariana; Leyte Gulf State University and its seal are fictional. Dates carry months only.

`paint.py` paints `textures/letter-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Pinned` collection with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `acceptance-letter.blend`:

    python assets/source/prop/acceptance-letter/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/acceptance-letter/model.py

Export `Pinned` as `models/prop/acceptance-letter/acceptance-letter.g3db`. Origin on the wall plane; the letter faces runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
