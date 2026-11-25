# Skeletal characters

The editable body and pinned clip sources live under `assets/source/characters/<slug>/`.
Store upstream files byte-for-byte in `originals/` and record their license and source URLs.

Use `tools/asset_pipeline/animation/` to retarget and verify source clips against the
body rig. Keep retargets, contact sheets and QA reports under `build/`. Use
`tools/asset_pipeline/animation/export_character.py` with explicit Blender to export
the verified results as one skinned G3DJ under `src/main/resources/models/characters/`.
The animation verifier is the validation command for this kind. The static bundle
validator does not accept meshes with skinning or animation.

Runtime characters use metres, X right, Y up and -Z forward. Mesh parts use up to
12 joints for the flat-colour shader and up to four normalized weights per vertex.
The mannequin uses an untextured material so the renderer can tint it per person.

For the mannequin, use `mannequin.blend` as the target and use the clip's
matching profile in `profiles/`. Use the original GLB unless a same-named
editable clip exists at the top level. The pipeline's default limits describe
an idle pose. The profiles for moving clips allow the feet to lift and travel
during steps and allow the deeper knee flexion expected when sitting or jogging.
