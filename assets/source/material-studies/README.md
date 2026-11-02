# Material studies

`Fifth_Tide_Moderate_Material_Studies.blend` contains editable boat, tool and material studies. These are art studies, not runtime assets or finished game integration. The source is the supplied 169-mesh boat; the runtime boat uses the 184-mesh backup described in `../boat/README.md`.

The blend contains packed original textures and procedural study materials. `build_studies.py` reconstructs the study using the author's original external boat source and overwrites the study blend; do not run it without first protecting the existing file. `render_studies.py` renders previews from the saved blend. Rendered images and generated manifests are ignored rather than committed.

The boat is the project owner's original asset, with authorship confirmed on November 2, 2026; see `../boat/README.md`. Third-party texture permissions remain documented separately.
