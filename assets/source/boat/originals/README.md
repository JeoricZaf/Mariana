# Philippine Fishing Boat

Open `Philippine_Fishing_Boat.blend` in Blender. The active scene contains the complete boat, with 158 separately named boat meshes arranged in seven collections after the owner's November 9 edits. All seven finish textures are packed into the Blender file.

- Edit an individual part by selecting it in the Outliner, then pressing Tab.
- Hide `04 Canopy and poles` to reach the benches and floor more easily.
- Move the `BOAT - move this to transform the whole model` empty to move everything together.
- Hull thickness, fabric thickness, and timber edge bevels remain editable modifiers.
- The Studio collection contains only presentation lighting, camera, and ground. It is excluded from the glTF.

`Philippine_Fishing_Boat.gltf` is the older glTF 2.0 export; it, the preview, model statistics and validation results do not reflect the November 9 saved edits. Keep it beside `Philippine_Fishing_Boat.bin` and the `textures` folder. The glTF ZIP bundles these dependencies for moving or sharing. Mesh modifiers are evaluated in this export.

Approximate size: 13 m long, 7.74 m across the outriggers. Blender uses metres, +X points toward the bow, and +Z points up.

The project owner confirmed on November 2, 2026 that this is their original boat asset, created directly on their laptop, with verified authorship. The [Philippine Fishing Boat by AnshiNoWara](https://sketchfab.com/3d-models/philippine-fishing-boat-e940864d97f7466b9c1a61faae86c94e) is retained as a visual-reference credit, not the source of the mesh or textures. Proportions and unseen details are approximate. Engine and rudder are omitted. No animation or engineering validation is included.

Do not run `build_boat.py` to export the edited model: it rebuilds the model in a new scene and overwrites the saved edits. The current game export workflow is in `docs/ASSET_PIPELINE.md`. `validate_boat.py` and its results describe the older generated asset, not validation of these hand edits.
