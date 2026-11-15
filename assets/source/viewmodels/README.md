# First-person tools

`tool-motion.g3dj` holds ten geometry-free action clips. `hammer/` keeps the original downloaded hammer model and textures; source and checksums are in `PROVENANCE.json`.

Rebuild the tool models (reads tool collections from `assets/source/realistic/fishing-assets.blend`, writes to `src/main/resources/models/realistic/`, copies the motion clips):

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 4 --python-exit-code 1 --python tools/asset_pipeline/build_viewmodels.py
```

The bucket has a separate body pivot; rods have a crank pivot.
