# Last year's kitchen calendar

The calendar, its picture, the store and Papa's notes are original art made for Mariana; Bigasan ni Mang Tonyo is fictional. No year is printed or written.

`paint.py` paints `textures/calendar-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/` and the helpers in `houses/barangay-house/scripts/make_prints.py`. `model.py` builds the `Hanging` collection with `tools/asset_pipeline/prop_kit.py`. Run `paint.py`, then `model.py` through Blender to regenerate `old-calendar.blend`:

    python assets/source/prop/old-calendar/paint.py
    "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/old-calendar/model.py

Export `Hanging` as `models/prop/old-calendar/old-calendar.g3db`. Origin on the wall plane at the calendar's centre; the page faces runtime +Z. Export with `tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack with `pack_g3dj.py`.
The Artifact's bounds in `story/artifacts.properties` must match the model's size; the game refuses to load it otherwise.
