# Editable boat source

`boat.blend` is the project-local editable working copy used for runtime export. It is synchronized from the owner's November 9, 2026 saved `originals/Philippine_Fishing_Boat.blend`, with packed textures and `//originals/textures/` fallback paths. The owner's saved file is preserved without rewriting it.

The current boat contains 158 meshes: the owner shortened the canopy and removed 26 parts from the previous 184-mesh full-rig export. Hull, floor, benches and outrigger geometry are unchanged. Coordinates are metres, +X bow and +Z up. Whole-boat bounds do not establish walkable space.

`originals/` includes the owner's editable file and older supplied exports/scripts. The glTF, preview and statistics there are historical and are not synchronized by saving in Blender. `evidence/source_manifest.json` records the original acquisition snapshot, not current edited-file hashes. Historical scripts can overwrite the owner's edits; do not run them to regenerate the saved model. See `docs/ASSET_PIPELINE.md` and `src/main/resources/models/boat/TEXTURE_SOURCES.md` for the runtime workflow.

The project owner confirmed on November 2, 2026 that this is their original boat asset, created directly on their laptop, with verified authorship. This supersedes the earlier unverified-provenance and redistribution-rights warnings. Visual-reference credit is retained in `originals/README.md`; third-party texture permissions are documented separately in `src/main/resources/models/boat/TEXTURE_SOURCES.md`. No public license is granted by this authorship record.
