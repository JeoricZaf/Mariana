# Provenance

`vincent-child.blend` is the assembled Mariana character from the character pack.
It contains the editable skinned body, packed maps and the Actions listed in `recipe.json`.
Blender file SHA-256 `d426fa35e5f638d77ca2ed6f193f45ac3dd1cd43f8947ccc21ab068eb70e928b`.

Export with the character pack’s `character_pipeline.py export`, passing the Blender path, this blend and each listed Action.
Pack the staged G3DJ with the game’s `tools/asset_pipeline/pack_g3dj.py`.

Base, rig and CC0 system parts come from [MakeHuman MPFB](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431) and the [MakeHuman system asset pack](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html).
The project supplies the skin art and baked face detail.

The stock ground sit was retargeted to Small Vincent with the same game retargeter and no Action edits. Its [CC0 original](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/sit-ground-idle.glb) is preserved in `originals/`. See [CC0 terms](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/LICENSE-CC0.MD) and the measured mat placement in `seat.json`.

The family and Neighbour clip sources are in [Mannequin sources](../mannequin/PROVENANCE.md).

| Asset | Creator | License | Source |
|---|---|---|---|
| elvs_crude_t-shirt_male | Elvaerwyn | CC0 | [Original asset](http://www.makehumancommunity.org/node/1416) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shirts01.html) |
| elvs_male_flip_flop_sandals1 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1453) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shoes02.html) |
| elvs_male_trouser_short_2 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1806) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/pants03.html) |
