# First-person tools

`tool-motion.g3dj` contains ten geometry-free action clips. `hammer/` retains the original downloaded hammer model and textures; its source and checksums are in `PROVENANCE.json`.

Rebuild the tool models with Blender 5.2:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 4 --python-exit-code 1 --python tools/asset_pipeline/build_viewmodels.py
```

The script reads tool collections from `assets/source/realistic/fishing-assets.blend`, exports them to `src/main/resources/models/realistic/`, and copies the motion clips. The full asset-generation command also invokes this finishing pass. The bucket has a separate body pivot and rods have a crank pivot.

`ViewmodelRenderChecks` exercises and captures tool actions through the GPU. `RealisticAssetRenderChecks` exercises the production renderer without a campaign.
