# Open Notebook

Source: https://www.innerscene.com/tools/library/3d-parts/open-notes-stationery-b40f246f.
File: https://www.innerscene.com/api/library/open-notes-stationery-b40f246f/download (kept byte-exact at `originals/open-notes-stationery.glb`).
License: CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).
Creator: Innerscene (original model).
Downloaded 2026-11-29.
Modified: Retinted the neutral fabric cover diffuse map to warm worn brown leather matching `notebook-closed`, warmed paper tones to match, simplified materials to static-exporter Principled Base Color PNG maps under `textures/`, centered XY, and aligned bottom flush at runtime `Y = 0` (Blender `Z = 0`).

## Drawn pages

`textures/pages-color.png` replaces the blank paper map. It is original art painted by `paint.py` with Pillow: Carlo's
pencil and ink notes (tamban and tulingan sketches, a catch tally, his father's bangka with its outriggers, the shore,
a tide curve and the moon), using the repository's OFL fonts under `tools/fonts/` (Caveat, Kalam) and the paper
helpers in `houses/barangay-house/scripts/make_prints.py`. `uv_pages.py` lays the two page meshes top-down onto the
left and right halves of that map. Run `paint.py`, then `uv_pages.py` through Blender on `notebook-open.blend`.
