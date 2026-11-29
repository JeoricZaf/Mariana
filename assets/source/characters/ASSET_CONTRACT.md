# Skeletal characters

The editable body and pinned clip sources live under `assets/source/characters/<slug>/`.
Store upstream files byte-for-byte in `originals/` and record their license and source URLs.

Use `tools/asset_pipeline/animation/` to retarget and verify source clips against the
body rig. Keep retargets, contact sheets and QA reports under `build/`. Use
`tools/asset_pipeline/animation/export_character.py` with explicit Blender to export
the mannequin retargets. For a painted character, use the character pack's
`character_pipeline.py export` with explicit `--blender`, the editable blend and
each Action listed in the recipe. Export to a directory under `build/`, then pass
the G3DJ to `tools/asset_pipeline/pack_g3dj.py`. Ship the generated G3DB and its
maps under `src/main/resources/models/characters/`. Run the animation verifier
and the game model checks for skinned assets. The static bundle validator accepts
static meshes. Run `pipeline.py validate` for source coverage of both kinds.

Runtime characters use metres, X right and Y up. The game stages painted
characters with +Z forward and uses meshes with up to 36 joints per part and
four normalized weights per vertex.

Keep the mannequin as the source for retargeting clips. Use `mannequin.blend` as
the target for mannequin retargets, with the clip's
matching profile in `profiles/`. Use the original GLB unless a same-named
editable clip exists at the top level. The pipeline's default limits describe
an idle pose. The profiles for moving clips allow the feet to lift and travel
during steps and allow the deeper knee flexion expected when sitting or jogging.
