# The boys' height board

The board, its painted scale and every mark are original art made for Mariana. Marks carry ages, never years.

`paint.py` paints `textures/board-day1-color.png` and `textures/board-grown-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Day1` and `Grown` collections with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `height-marks.blend`:

    python assets/source/prop/height-marks/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/height-marks/model.py

Export `Day1` as `models/prop/height-marks/height-marks-day1.g3db` and `Grown` as `height-marks-grown.g3db`. Origin on the wall plane at the board's foot; the face points runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
