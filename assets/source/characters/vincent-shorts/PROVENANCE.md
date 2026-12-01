# Provenance

`vincent-shorts.blend` derives from [Vincent's editable character](../vincent/PROVENANCE.md), which records the upstream assets, creators and licenses. The outfit uses Elvaerwyn's [CC-BY trousers](https://static.makehumancommunity.org/assets/assetpacks/pants02.html), cut to 4.8 cm above the knee joint and finished with lined hems. Vincent's existing skin includes bare legs and feet. The rig, packed maps in use and saved Actions come from `../vincent/vincent.blend`.

Export with the character pack's `character_pipeline.py export vincent --out-name vincent-shorts`, passing the Blender path, this blend and each Action in `recipe.json`. Pack the staged G3DJ with `tools/asset_pipeline/pack_g3dj.py`. The model references Vincent's existing runtime maps.
