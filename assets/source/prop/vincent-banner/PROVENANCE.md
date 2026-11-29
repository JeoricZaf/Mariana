# Vincent's banner

The tarp, folds, grommets, and ties are original geometry and colors
made for Mariana. No third-party mesh or textile was used. The banner-side
paint can and paintbrush are separate props under `prop/paint-can` and
`prop/paintbrush`.

The painted marks use the existing in-game Lora heading atlas
(`src/main/resources/assets/coastal/heading.fnt` and `heading.png`).
Lora is by Cyreal and is licensed under the SIL Open Font License 1.1.
Source: https://github.com/cyrealtype/Lora-Cyrillic
The font and license are already kept in `tools/fonts/lora/`. The Morning
texture uses painted glyphs from that atlas and contains no font file.

Run `paint.py` with Python and Pillow. Open or regenerate `vincent-banner.blend`
with `model.py` through Blender. Export the `Finished` and `Half-painted` collections with
`tools/asset_pipeline/pipeline.py export`, passing the path to Blender. Pack
the validated G3DJ models with `tools/asset_pipeline/pack_g3dj.py` as
`vincent-banner-finished.g3db` and `vincent-banner-half-painted.g3db` under
`models/prop/vincent-banner/`.

The finished cloth is centered at its origin, with the front facing runtime +Z.
The half-painted cloth sits at local Y = 0 on the table, including the folded
length below the top face. Runtime X follows the letters and runtime -Z is
toward the top of the words. The footprint is 0.96 by 0.34 m, with the jar and
brush on the near side. The same full-size cloth is folded to fit the table.
