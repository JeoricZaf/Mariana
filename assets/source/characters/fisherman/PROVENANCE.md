# Augustin's shared body

The bind body was rebuilt from the Mariana character pack recipe. It keeps the
old cuffs, placket, buttons, cargo pocket and swept hairline meshes. The new
78-bone rig and packed maps are saved in `fisherman.blend`. Both animated
variants use this body.

The mesh, shape targets, eyes, short02 hair and eyebrow001 come from
MakeHuman / MPFB2 under CC0 1.0. The Elvaerwyn garments are CC BY 4.0.
See the game's `META-INF/licenses/fisherman-character.txt` for source links.
The pack's local face references are separate from the editable bind body.

The pack's `source/characters/build_from_recipe.py` builds the body.
Its `character_pipeline.py export fisherman --blender <path> --blend <body>`
writes the bind and boat models. Pack them with `tools/asset_pipeline/pack_g3dj.py`.
