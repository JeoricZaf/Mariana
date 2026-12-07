# Augustin ashore

The shirt sleeves and rolled cuffs share the forearm fit of the bangka
variant. The maps are the bind body's.
The 11 Actions were retargeted from the pinned Mesh2Motion CC0 pool in
`../mannequin/` at commit `2609e0345371763c4c390f751d79021285da04b1`.
The source list is in `../mannequin/PROVENANCE.md`. The existing local
`jog.blend`, `hold.blend` and `place.blend` supplied those three motions.

The pack's `source/characters/check_clips.py --save-actions` checks the
retargets. Pass `--calibration` with `retarget.json`. Then
`source/characters/assemble_fisherman_ashore.py` collects the checked Actions
and measures the seating and face axes. Export through the pack's
`character_pipeline.py`, with the explicit Blender path, then pack the G3DJ.
These pack scripts are not committed in the MARIANA-CHARACTER-PACKS repo
(as of 2026-12-07); the `.blend` here is the source of truth.

The Blender file has the editable skinned body, packed maps and 11 Actions.
