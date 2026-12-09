# Provenance

`vincent.blend` is the assembled Mariana character from the character pack.
It contains the editable skinned body, packed maps and the Actions listed in `recipe.json`.
Blender file SHA-256 `e75cbeb1908fce2cb807ef8b61fbcf2efa3035f531eacf87b08d815392d32443`.

Export with the character pack’s `character_pipeline.py export`, passing the Blender path, this blend and each listed Action.
Pack the staged G3DJ with the game’s `tools/asset_pipeline/pack_g3dj.py`.

Base, rig and CC0 system parts come from [MakeHuman MPFB](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431) and the [MakeHuman system asset pack](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html).
The project supplies the skin art and baked face detail.

The family and Neighbour clip sources are in [Mannequin sources](../mannequin/PROVENANCE.md).

The `sleeping` Action is a 4.0 s looping side-sleeping pose with subtle ribcage/shoulder breathing authored directly on Vincent's rig (head centered on the pillow, knees softly bent and feet tucked inside the boys' bed, eyelids closed). The original Mesh2Motion reference clip remains archived under `originals/sleeping.glb` ([Mesh2Motion sleeping GLB](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/sleeping.glb), [CC0 1.0](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/LICENSE-CC0.MD), SHA-256 `8da3191f387ca1c8fed4ad75b52555ac4c1a46538b7b2581eebead661c24b5fa`).

| Asset | Creator | License | Source |
|---|---|---|---|
| elvs_male_flip_flop_sandals1 | Elvaerwyn | CC-BY | [Original asset](http://www.makehumancommunity.org/node/1453) / [Pack](https://static.makehumancommunity.org/assets/assetpacks/shoes02.html) |
| elvs_male_trouser | Elvaerwyn | CC-BY | [Pack](https://static.makehumancommunity.org/assets/assetpacks/pants02.html) |
| elvs_short_side_do | Elvaerwyn | CC-BY | [Pack](https://static.makehumancommunity.org/assets/assetpacks/hair02.html) |
| namuhekam_male_polo_shirt | namuhekam | CC0 | [Pack](https://static.makehumancommunity.org/assets/assetpacks/shirts01.html) |

The graduation gown, shirt, tie, mortarboard and tassel in vincent-toga.blend are original geometry made for Mariana by build_toga.py.
