# Barangay House Asset Contract

Source folder: `assets/source/houses/barangay-house/`
Runtime output: `src/main/resources/models/houses/barangay-house/`

## Coordinate System & Scale
- Blender source units: metres (`scale_length = 1.0`).
- Origin `(0, 0, 0)`: front-left exterior corner of main house at ground level (`Z = 0.00m`).
- Blender axes: `+X` right (`0.0..6.0m`), `+Y` back/interior (`0.0..5.0m`; porch `Y = -1.5..0.0m`), `+Z` up.
- LibGDX runtime axes (`barangay-house.g3dj` / `.g3db`): `X` right, `Y` up, `-Z` forward (`Blender (x, y, z) -> Runtime (x, z, -y)`).

## Scene Organization (Blender Collections)
- `Exterior_Shell`: concrete slab with weathered plinth lip, entry step, solid 0.15m exterior walls (CHB lower / weathered driftwood-taupe plywood upper with separate exterior vs. interior material faces), exterior/interior wall studs, porch posts on tapered concrete pier footings.
- `Interior_Partitions`: solid 0.08m timber-framed raw plywood partitions (`X = 3.60m` with Bedroom doorway `Y: 1.11..2.11` & CR doorway `Y: 3.64..4.64`; 100% solid `Y = 3.35m` wall with no door between Bedroom and CR).
- `Roof_Structure`: detachable collection with exposed king-post trusses, rafters, purlins, gable bargeboards, overlapping patched solid 3D corrugated *yero* sheets, ridge cap, and roof weights (tires + coastal ballast rocks).
- `Doors_Windows`: recessed jambs with clear 1.0 m by 2.1 m openings, closed plank leaves with iron hardware (`Door_Front`, `Door_CR`, `Door_Bedroom`), propped *tukod* shutters, kitchen *jalousie* window and CR louvered vent. The bedroom and CR leaves export in hinge-local coordinates with node translations for runtime motion.
- `BuiltIns`: concrete *lababo* counter/recessed sink with galvanized wall faucet & drain grate, wooden slatted porch *papag* bench, and Bedroom beds (`Bed_Parents` at `X: 3.94..5.83, Y: 2.13..3.28` and `Bed_Boys` at `X: 3.96..5.83, Y: 0.17..1.07`) with a `1.06m` clear walking path from the Bedroom doorway.
- `Interior_Furniture`: 14 modular lived-in furniture & household prop meshes preserving full first-person walkability across every room:
  - Main Room Kitchen & Dining: `Kitchen_Stove_Cookware` (2-burner gas stove, *kaldero* pot, kettle, under-counter LPG cylinder), `Kitchen_Counter_Props` (*paminggalan* dish rack with plates/mugs, chopping board, soap, under-sink *planggana* basin/bucket/pot), `Kitchen_Wall_Shelves` (spice & pantry shelves with jars/bowls), `Kitchen_Water_Dispenser_Stand` (5-gallon jug + dispenser stand + rice sack), `Furniture_Dining_Set` (table, runner and four chairs. The game places cake, dinner and notebook props on the clear tabletop), `Furniture_Fridge` (cream two-door top-freezer refrigerator beside the dispenser, facing the dining area, with gaskets, chrome handles, condenser grille, magnets and notes, a bread box and a fruit bowl).
  - Main Room *Sala* & Entry: `Furniture_Sala_Bench` (slatted settee with cushion & pillows, side table, *banig* rug), `Furniture_TV_Console` (media cabinet, TV with rabbit-ear antenna, receiver, basket, potted plant; screen glass 5 mm proud of the casing and separately exported `TV_News` and `TV_Weather` feed quads 6 mm proud of the glass), `Furniture_Entry_Console_Altar` (sideboard with home altar crucifix/candles, Sacred Heart print, standing family snapshot, vintage radio, folded linens), `Props_Entry_Fisherman_Corner` (shoe rack with *tsinelas*, tackle basket/rope, leaning bamboo fishing rods, pedestal electric fan), `Props_MainRoom_Walls_Ceiling` (hanging ceiling bulb, framed family portraits, framed seascape, wall calendar, clock, kitchen tide poster, welcome plaque over the front door, peg rail with *buri* hat).
  - Bedroom, CR & Porch: `Furniture_Bedroom_Details` (nightstand with lamp/clock/frame/books, upper linen shelf, doorway curtain rod & gathered curtains clear of the opening, aisle *banig* rug, under-bed chest, towel hooks, wall portrait, hanging ceiling bulb), `Furniture_CR_Fixtures` (ceramic *inidoro* toilet, ribbed coastal-blue water drum with *tabo* dipper, wall faucet & shower riser, *bangkito* bath stool + *planggana* basin, toiletry shelf + towel bar, floor drain), `Props_Porch_LivedIn` (terracotta potted plants, porch *tsinelas*, wooden side stool with mug, *papag* cushions).

## Materials & Textures
Twenty-four named Principled BSDF materials matched to the Trintsera village house palette, backed by 1024×1024 tileable PNG PBR maps (72 PNGs total: `-color.png` sRGB, `-surface.png` linear ORM `[R=roughness, G=metallic, B=AO]`, `-normal.png` linear OpenGL +Y):
- `Mat_Ext_CHB_Weathered` (`ext-chb-weathered`)
- `Mat_Ext_Plywood_Weathered` (`ext-plywood-weathered`)
- `Mat_Ext_Yero_Rusty` (`ext-yero-rusty`)
- `Mat_Int_Terrazzo_Tile` (`int-terrazzo-tile`) ? weathered 40 cm tiles on the interior slab.
- `Mat_Int_Cement_Bare` (`int-cement-bare`)
- `Mat_Int_Plywood_Raw` (`int-plywood-raw`)
- `Mat_Wood_Framing` (`wood-framing`)
- `Mat_Roof_Weights` (`roof-weights`)
- `Mat_Ext_Concrete_Slab` (`ext-concrete-slab`)
- `Mat_Roof_Stone` (`roof-stone`)
- `Mat_Bed_Mattress` (`bed-mattress`)
- `Mat_Bed_Blanket_Parents` (`bed-blanket-parents`)
- `Mat_Bed_Blanket_Boys` (`bed-blanket-boys`)
- `Mat_Bed_Pillow` (`bed-pillow`)
- `Mat_Metal_Hardware` (`metal-hardware`)
- `Mat_Ceramic_Enamel` (`ceramic-enamel`)
- `Mat_Plastic_Coastal_Blue` (`plastic-coastal-blue`)
- `Mat_Terracotta_Accent` (`terracotta-accent`)
- `Mat_Foliage_Coastal` (`foliage-coastal`)
- `Mat_Stainless_Pot` (`stainless-pot`)
- `Mat_Screen_Dark` (`screen-dark`)
- `Mat_Home_Decals` (`home-decals`) — 2048×2048 4×4 print atlas (photos, calendar, clock face, TV news/weather feeds, radio, altar print, jar and rice-sack labels, fridge magnets); faces use exact atlas UVs instead of box projection. Layout in `scripts/make_decals.py`; the family photo, seascape, altar print and TV feeds are built from `originals/` (see `PROVENANCE.md`). Each photo tile is composed at its frame's real proportions, then squeezed into the square tile so the face UVs restore it.
- `Mat_Banig_Weave` (`banig-weave`) — woven *banig* mat on the sala and bedroom rugs.
- `Mat_Wall_Prints` (`wall-prints`) — 2048×2048 2×2 atlas of 1024 px cells for the framed prints read up close: the November 2026 calendar, Vincent's *Katibayan ng Karangalan* and the Trintsera tide chart. `scripts/make_prints.py` paints them with Pillow and the OFL fonts in `tools/fonts/` into `prints/` (run it with a Pillow Python before the Blender build; Blender has no Pillow); `make_decals.gen_wall_prints` packs them. The old 512 px calendar, certificate and tide tiles stay in `home-decals` unused.

## Rebuild & Verify
```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --python-exit-code 1 --python assets/source/houses/barangay-house/scripts/build_barangay_house.py
```
The script generates 24 PBR texture sets (72 PNGs), builds the house + furnished interior, separates every visible same-facing coplanar overlap by 5 mm (`resolve_coplanar_overlaps`; faces pressed against an opposite-facing surface are hidden contacts and stay put), runs all 6 geometry & walkability assertions (including Main Room central walkway and CR step-in clearance), saves `source/barangay-house.blend`, exports `src/main/resources/models/houses/barangay-house/barangay-house.g3dj` + PBR PNGs, and renders 9 verification views to `build/verification/barangay-house/`. Pass `-- --skip-renders` to export without the verification renders. Regenerate `barangay-house.g3db` with `tools/asset_pipeline/G3dbConvert.java` (delete existing `.g3db` first) and run `python assets/source/houses/barangay-house/scripts/validate_barangay_house.py`. The validator checks the generated axes, slab, hinges, closed front leaf and TV nodes, compares the binary against a fresh conversion, and probes both formats with LibGDX.

- The house validator and repository harness scan the exported G3DJ for same-facing triangle overlaps within 0.1 mm. Only the mutually exclusive TV feed nodes are allowlisted.
