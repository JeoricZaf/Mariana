# Board Exam Results printout

The frame, backing board and printed sheet are original geometry and art made for Mariana. No third-party mesh,
image or logo was used; the letterhead seal is an original drawing, not an agency emblem.

`paint.py` paints `textures/result-color.png` with Pillow, using the repository's OFL fonts under `tools/fonts/`
(Lora, Alegreya, Caveat) and the helpers in `houses/barangay-house/scripts/make_prints.py`. The page lists
fictional examinees; Vincent's family name is the `FAMILY` constant in `make_prints.py`.

Run `paint.py`, then `model.py` through Blender to regenerate `exam-result.blend`. Export the `Framed` collection with
`tools/asset_pipeline/pipeline.py export` (explicit Blender path) and pack it with `pack_g3dj.py` as
`models/prop/exam-result/exam-result.g3db`.

The sheet is centred at the origin and faces runtime +Z; the frame's back is 0.017 m behind the origin.
