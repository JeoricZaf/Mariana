# Day 1 Carlo

The editable, skinned Blender file depicts Carlo at age eight for the staged
family photograph. The source file opens in its neutral T-pose with packed
textures. Frame 0 of the unassigned `family-portrait` Action gives Carlo a
standing pose with lowered arms and the jaw and mouth bones at rest.

Rebuild the blend and its maps from the checked-in Vincent source with Blender
5.2 from the repository root:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --python-exit-code 1 --python assets/source/characters/carlo-child/build_carlo_child.py
```

The proportion and face edits, swept hair geometry and maps, shirt stripes,
palette changes, and portrait pose edits are original Mariana work. The mesh,
weights, 78-bone rig, underlying maps, clothing, and standing pose were adapted
from [Vincent's editable source](../vincent-child/vincent-child.blend).
[Vincent's provenance](../vincent-child/PROVENANCE.md) credits the project's
painted skin and face detail and records the inherited source assets and terms.

| Inherited part | Creator and license | Source |
| --- | --- | --- |
| Base mesh, rig, eyes and brows | MakeHuman Community, CC0 | [Pinned MPFB](https://github.com/makehumancommunity/mpfb2/tree/9de0707fdc88438d7c53a1a2ac7937d9221e2431) and [system assets](https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html) |
| Shirt mesh | Elvaerwyn, CC0 | [Crude T-shirt](http://www.makehumancommunity.org/node/1416) |
| Shorts mesh | Elvaerwyn, CC-BY | [Male trouser shorts 2](http://www.makehumancommunity.org/node/1806) |
| Sandal mesh | Elvaerwyn, CC-BY | [Male flip-flop sandals 1](http://www.makehumancommunity.org/node/1453) |
| Source of the standing pose | Mesh2Motion, CC0 | [Mariana mannequin clip provenance](../mannequin/PROVENANCE.md) |
