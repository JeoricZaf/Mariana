# Provenance

`indigo-blouse.blend` is the assembled Mariana character from the character pack.
It contains the editable skinned body, packed maps and the Actions listed in `recipe.json`.
Blender file SHA-256 `f3df6557352894370be3966268d3f8975e90087a65c5035b961332800c98fecc`.

Export with the character pack’s `character_pipeline.py export`, passing the Blender path, this blend and each listed Action.
Pack the staged G3DJ with the game’s `tools/asset_pipeline/pack_g3dj.py`.

Base, rig and CC0 system parts come from [MakeHuman MPFB](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431) and the [MakeHuman system asset pack](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html).
The project supplies the skin art and baked face detail.
The face shape uses CC0 [MPFB face targets](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431/src/mpfb/data/targets) listed under `face` in `recipe.json`. The pack's `skin_detail.py` paints the `skin_detail` tone, stubble, moustache, age spots and moles onto the project skin art, and its `brow_detail.py` thickens, thins or greys the brow cutout per `brow_detail`.

The family and Neighbour clip sources are in [Mannequin sources](../mannequin/PROVENANCE.md).

The Bystander Actions use the same pinned [CC0 motion pool](https://github.com/Mesh2Motion/mesh2motion-app/tree/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations).

| Asset | Creator | License | Source |
|---|---|---|---|
| elvs_male_flip_flop_sandals1 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1453) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shoes02.html) |
| elvs_ruffle_sleeve_peasant_blouse_1 | Elvaerwyn | CC-BY | [Pack](https://static.makehumancommunity.org/assets/assetpacks/shirts03.html) |
| rehmanpolanski_hair_bun_brown | RehmanPolanski | CC0 | [Original asset](http://www.makehumancommunity.org/node/2477) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/hair01.html) |
| toigo_long_full_skirt | MargaretToigo | CC0 | [Original asset](http://www.makehumancommunity.org/node/1727) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/skirts01.html) |
| young_asian_female | makehuman_system | CC0 | [Pack](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html) |
