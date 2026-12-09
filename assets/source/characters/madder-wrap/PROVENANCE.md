# Provenance

`madder-wrap.blend` is the assembled Mariana character from the character pack.
It contains the editable skinned body, packed maps and the Actions listed in `recipe.json`.
Blender file SHA-256 `55950b6cd73d4b86b0a677c0157375abd53c4cf430a4737c0cfe69f14f5c3e73`.

Export with the character pack’s `character_pipeline.py export`, passing the Blender path, this blend and each listed Action.
Pack the staged G3DJ with the game’s `tools/asset_pipeline/pack_g3dj.py`.

Base, rig and CC0 system parts come from [MakeHuman MPFB](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431) and the [MakeHuman system asset pack](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html).
The project supplies the skin art and baked face detail.
The face shape uses CC0 [MPFB face targets](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431/src/mpfb/data/targets) listed under `face` in `recipe.json`. The pack's `skin_detail.py` paints the `skin_detail` tone, stubble, moustache, age spots and moles onto the project skin art, and its `brow_detail.py` thickens, thins or greys the brow cutout per `brow_detail`.

The family and Neighbour clip sources are in [Mannequin sources](../mannequin/PROVENANCE.md).

| Asset | Creator | License | Source |
|---|---|---|---|
| elvs_male_flip_flop_sandals1 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1453) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shoes02.html) |
| joepal_crude_t-shirt_female | Joel Palmius | CC0 | [Original asset](http://www.makehumancommunity.org/node/894) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shirts01.html) |
| rehmanpolanski_hair_bun_brown | RehmanPolanski | CC0 | [Original asset](http://www.makehumancommunity.org/node/2477) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/hair01.html) |
| toigo_long_full_skirt | MargaretToigo | CC0 | [Original asset](http://www.makehumancommunity.org/node/1727) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/skirts01.html) |
