# Provenance

`salt-towel.blend` is the assembled Mariana character from the character pack.
It contains the editable skinned body, packed maps and the Actions listed in `recipe.json`.
Blender file SHA-256 `cee1da11a5d038ed14fee15aa03f1e0725ecb489407ad884ba48fb34f88ac91a`.

Export with the character pack’s `character_pipeline.py export`, passing the Blender path, this blend and each listed Action.
Pack the staged G3DJ with the game’s `tools/asset_pipeline/pack_g3dj.py`.

Base, rig and CC0 system parts come from [MakeHuman MPFB](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431) and the [MakeHuman system asset pack](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html).
The project supplies the skin art and baked face detail.
The face shape uses CC0 [MPFB face targets](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431/src/mpfb/data/targets) listed under `face` in `recipe.json`. The pack's `skin_detail.py` paints the `skin_detail` tone, stubble, moustache, age spots and moles onto the project skin art, and its `brow_detail.py` thickens, thins or greys the brow cutout per `brow_detail`.

The family and Neighbour clip sources are in [Mannequin sources](../mannequin/PROVENANCE.md).

| Asset | Creator | License | Source |
|---|---|---|---|
| elvs_male_boho_top1 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1808) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shirts02.html) |
| elvs_male_flip_flop_sandals1 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1453) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shoes02.html) |
| elvs_male_trouser_short_2 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1806) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/pants03.html) |
