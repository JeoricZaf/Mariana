# Village assets

Keep the editable scene in `assets/source/villages/<slug>/` with its provenance.
Trintsera uses `trintsera/village_game.blend` and its `Export` collection. The blend
links to the content-addressed PNGs in the tracked Trintsera runtime bundle.
Keep those PNGs available when editing the scene or exporting to a staging folder.

From the repository root, export into a fresh directory under `build/`:

```powershell
python tools/asset_pipeline/village_export.py --blender 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --source assets/source/villages/trintsera/village_game.blend --collection Export --texture-source src/main/resources/models/trintsera/textures --output build/trintsera-export --name village
```

Use the verification steps in `tools/asset_pipeline/VILLAGE_EXPORT.md` for staged
bundles. Check material IDs before promoting a bundle. VillageScene uses specific
material IDs for the beach and terrain. Use `pipeline.py validate` for the source
coverage audit.
