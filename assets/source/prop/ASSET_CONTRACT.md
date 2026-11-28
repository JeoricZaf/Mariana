# Static props

Keep the editable Blender source and textures under the prop's slug. Put source
textures in `textures/` and record borrowed material in `PROVENANCE.md`.
Use separate named Blender collections for looks that load independently.

Use metres. Runtime axes are X right, Y up and -Z forward. The static exporter
maps Blender (X, Y, Z) to runtime (Y, Z, X). Use PNG sRGB color maps and a direct
Principled Base Color link. Keep lights, cameras and review props out of
export collections.

Run `tools/asset_pipeline/pipeline.py export` with the explicit Blender path
and one collection per look. Pack the validated model with `pack_g3dj.py`.
Copy the binary and its textures into
`src/main/resources/models/prop/<slug>/`, keeping texture paths intact. Add a
source mapping in `tools/asset_pipeline/asset-recipes.json`.
