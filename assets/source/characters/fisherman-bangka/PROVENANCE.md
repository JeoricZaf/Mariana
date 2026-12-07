# Augustin on the bangka

Day 1's walking, working Papa. The shirt sleeves end under the rolled cuffs,
which are fitted to the forearms. The maps are the bind body's. The 15
Actions are Mesh2Motion clips released under
[CC0 1.0 Universal](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/LICENSE-CC0.MD) at commit
`2609e0345371763c4c390f751d79021285da04b1`, retargeted onto the rig.

The originals for `idle-subtle`, `walk`, `turn-right-90`, and `sitting-idle`
are in [the mannequin pool](../mannequin/PROVENANCE.md). The other originals
are stored byte-exact in `originals/`. Augustin stands and talks in
`idle-subtle`, with the same narrow stance used by his standing gestures.
The previous standing source, `idle-listening.glb`, is retained in the pool.

| Original | Used for | License | SHA-256 |
| --- | --- | --- | --- |
| [idle-subtle.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/idle-subtle.glb) | standing and talking | CC0-1.0 | `847e7940489504963800a04c5c25fdf29532b5f92064154c8a8cc87c74bdea30` |
| [idle-listening.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/idle-listening.glb) | previous standing source | CC0-1.0 | `baf99e376c145322be3a4132603df41c9a125ec603df9f116beaca0011d20f81` |
| [turn-left-90.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/turn-left-90.glb) | quarter turn left | CC0-1.0 | `8c1baf789c7905a9d066df5e2f5306125d8fa04d115df62d214c2793b301bdec` |
| [turn-left-180.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/turn-left-180.glb) | turn around | CC0-1.0 | `1e3325cc79b77d4ab5650ae79fba459aed2bbee1a5f95a519d98e4bffb057a93` |
| [farm-plantseed.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/farm-plantseed.glb) | crouch to check the bow | CC0-1.0 | `fc98ddad4cd7aca53828f778d46c2c5ce8e5c53f148ceb40d2274423f37ad226` |
| [fixing-kneeling.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/fixing-kneeling.glb) | kneel at the floorboards | CC0-1.0 | `239d0d15a645572ac1351a3a0444fb7f6b03dd1dea4b5f64debb12d892bc2445` |
| [yes.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/yes.glb) | thumbs up | CC0-1.0 | `a059523bf92320a8a57224dfb1a8aafd558a0032432689bf7682f8035f35f4d1` |
| [head-nod.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/head-nod.glb) | nod | CC0-1.0 | `8a44b309edc5c9371e10afa823caa48bfcb2d2cf4fe1faf98f036b429644a8d3` |
| [reject.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/reject.glb) | easy, wave it off | CC0-1.0 | `27a4ea946e5ee0f85413cdfaf3f6c0347c70d9ce3048293ee0ae803d4ee7784b` |
| [confused.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/confused.glb) | shrug | CC0-1.0 | `20d0ba8de8aea5fbebfc164a508666472b17faed354ad6ae0fd970ec07a6b1de` |
| [clapping.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/clapping.glb) | clap | CC0-1.0 | `4d603cf8b90b109950c82f73f11f00232c438670770a57a4ebb901a153319c5a` |
| [fishing-cast.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/fishing-cast.glb) | show a cast | CC0-1.0 | `99d3fc81ae120378ad79389271504ee244d61bae808e7b3fb775e8251eee8cbe` |
| [fishing-reel.glb](https://raw.githubusercontent.com/Mesh2Motion/mesh2motion-app/2609e0345371763c4c390f751d79021285da04b1/static/assets/human/animations/fishing-reel.glb) | show the reel | CC0-1.0 | `9b516035df60952286556f948a734d15a33d96dddad4f489e210bd4951b9ae8c` |

The pack's `source/characters/check_clips.py --batch --save-actions` retargets
and checks all 15 against the fitted bangka body. Pass `--originals` with
this folder's `originals/` and `--calibration` with `retarget.json`.
`source/characters/assemble_fisherman_bangka.py` assembles the checked
Actions into `fisherman-bangka.blend` and measures standing height,
engine seat, walk speed, and each turn's pelvis yaw in `seat.json`.
Export with the pack's
`character_pipeline.py export fisherman --out-name fisherman-bangka`, passing
the explicit Blender path, then pack the G3DJ with
`tools/asset_pipeline/pack_g3dj.py`.
These pack scripts are not committed in the MARIANA-CHARACTER-PACKS repo
(as of 2026-12-07); the `.blend` here is the source of truth.

The Blender file has the editable skinned body, packed maps and 15 Actions.
