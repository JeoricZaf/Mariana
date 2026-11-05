# Editable boat source

`boat.blend` is the project-local editable working copy used for the runtime boat export. It was derived from `originals/Philippine_Fishing_Boat.blend1` (SHA-256 `98e3e59ca772069f0263a467573fc7a553b2383a11c861518831a4711ab468d6`). The working copy has packed textures and project-local fallback paths. Preserve it and the supplied original files when editing the boat.

The supplied `.blend` contains 169 boat meshes; the `.blend1` and supplied glTF contain 184. The backup was selected because it includes 15 additional rigging meshes. Coordinates are metres, +X bow and +Z up. Whole-boat bounds do not establish walkable space.

`originals/` retains the supplied files. `evidence/source_manifest.json` records their provenance and hashes. Historical source scripts in `originals/` can overwrite files and are not the current export workflow. See `docs/ASSET_PIPELINE.md` and `src/main/resources/models/boat/TEXTURE_SOURCES.md` for runtime export and material instructions.

The project owner confirmed on November 2, 2026 that this is their original boat asset, created directly on their laptop, with verified authorship. This supersedes the earlier unverified-provenance and redistribution-rights warnings. Visual-reference credit is retained in `originals/README.md`; third-party texture permissions are documented separately in `src/main/resources/models/boat/TEXTURE_SOURCES.md`. No public license is granted by this authorship record.
