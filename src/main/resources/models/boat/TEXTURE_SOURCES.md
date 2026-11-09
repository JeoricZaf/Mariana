# Working bangka material sources and reproduction

## Runtime treatment

`boat.g3dj` keeps all 158 nodes, 11 material IDs, positions, normals, indices,
bounds and identity transforms of the approved edited boat. Only UV slots and
material records change. The unmodified geometry/normal/topology digest is
`fb6895880af0d1c788759101429e281d7149f30a8f8becf5f5d5a4f744fb90ad`.
`materials.json` records the 350 chart rectangles, object names, physical chart
sizes, atlas hash and donor hash. This is a runtime-only finish: the
owner's saved original is preserved; the working copy is synchronized with project-local texture paths.

- Ivory hull, interior rails, benches and painted spars: warm sun-faded paint,
  longitudinal photo grain, small irregular edge losses and faint salt wash.
- Cobalt gunwales, end decks, sheer stripes, seat edging, bulkheads and floats:
  chalked blue with restrained exposed timber; extra float chafe is confined to
  the four existing lashing positions. No invented corrosion or rotten panels.
- Floor/boarding planks: distinct per-member scan phases and colour variation;
  grey traffic polish on the floor, warmer boarding timber and separate end grain.
- Bare bamboo: axial fibres, restrained node rings and pale weathered colour.
- Rope/lashings/open cargo nets: low-contrast helical strand colour; the open
  mesh remains open. Canopy: warm off-white fabric variation and subtle yarn/hem
  detail. Fittings: dull galvanized colour, restrained specular only on hardware.

## Renderer and budget (not PBR)

The current LibGDX DefaultShader path consumes the DIFFUSE atlas and the G3DJ
specular/shininess values. Wood/paint/cloth/rope have zero specular; fittings use
small specular values. There are **no normal, height, roughness or metalness maps**
and no claim of Blender shader parity or physically based micro-surface lighting.
No ocean, light, camera or gameplay changes are needed for the finish.

One shared `textures/working-bangka-albedo.png`, 4096x2048 RGB, is sampled by all
11 materials. The bake packs at 130 px/metre, with minimum 16-pixel cord charts
and 8-pixel extruded gutters. Expected worst-case RGBA storage is about 42.7 MiB
with the full generated mip chain (base level 32 MiB). Only levels 0..3 are sampled
to keep small chart colours out of neighbours. Trilinear minification, linear
magnification and up to 4x supported anisotropy are boat-local. Fine millimetre
fibres are necessarily approximated at this budget, not geometry/displacement.

Hull/canopy keep their surface parameterization, transformed into unique charts;
tube charts retain length/circumference mapping and correct their existing ring
wrap seam. Three planar charts on box members repair collapsed side/end mapping
without changing a single position, normal or triangle. Grain follows the member,
not a common world axis. Per-member crops/phase/slow warp and macro colour break
up repetition; atlas boundaries are padded. Playtest curved hull/tube seams and
close deck grain before calling the result visually approved.

## Included third-party texture

**Wood Planks Grey**, Rob Tuytel, Poly Haven, CC0 1.0:

- Asset: https://polyhaven.com/a/wood_planks_grey
- Author/type metadata: https://api.polyhaven.com/info/wood_planks_grey
- Exact downloaded albedo (2K JPEG):
  https://dl.polyhaven.org/file/ph-assets/Textures/jpg/2k/wood_planks_grey/wood_planks_grey_diff_2k.jpg
- SHA-256: `31bdd475c6f1520fccc34a6823bfab8ba61ce5fd6dd97a3d1d868c21295e1000`
- Original retained in `third-party-sources/boat-materials/wood_planks_grey_diff_2k.jpg`.
- Licence/redistribution statement: https://polyhaven.com/license
- Legal text: https://creativecommons.org/publicdomain/zero/1.0/legalcode.txt
- Licence copies: `third-party-licenses/boat-wood-CC0.txt` and executable JAR
  `META-INF/licenses/boat-wood-CC0.txt`.

Poly Haven explicitly permits modification and redistribution, including in a
product; attribution is not required, but is retained here. Five plank interiors
are cropped, rotated to longitudinal U, stripped of photographed seams/nails,
recoloured and layered beneath authored paint/wear. Cloth, rope, bamboo nodes,
macro fading and wear masks are project-authored, not additional downloaded maps.
The original CC0 donor remains public domain; do not claim its original authorship.
The previous seven runtime maps are superseded, not loaded as unused resources;
the supplied originals/attribution are preserved in the source workspace.

## Photographic guidance only (NOT included as textures)

- Vyacheslav Argenberg, *Traditional Philippines fishing boat, bangka, banca,
  El Nido Bay, Palawan* (2009):
  https://commons.wikimedia.org/wiki/File:Traditional_Philippines_fishing_boat,_bangka,_banca,_El_Nido_Bay,_Palawan.jpg
  Maintained pale hull, painted outrigger arms, non-glossy appearance; no need to
  cover intact panels in grunge.
- Daily Tribune working-fishing-boat photograph (reference viewed only):
  https://images.assettype.com/tribune/2025-02-01/h9zahyqk/IMG5967.jpeg?auto=format&w=1000
  Pale bamboo, rope lashings, rail/contact wear and stronger paint loss at working
  edges rather than uniform damage across all panels. No redistribution rights
  are asserted and no pixels from this photo enter the atlas or package.
- Poly Haven *Wood Table Worn* was also evaluated as a candidate, but rejected
  in favour of the stronger longitudinal grain above; it is not included.

## Reproduce after a fresh boat export

Normal game builds need only the committed model/PNG, Java and bundled libraries.
The optional offline authoring script requires NumPy/Pillow already available in
the author's Python; it downloads nothing and is not a build/runtime dependency.

1. Export the approved edited `assets/source/boat/boat.blend` with the existing asset
   pipeline. Keep its original UVs. Do not replace the editable source with a
   material-study variant. Source model authorship is recorded in `PROVENANCE.md`.
2. From the repository root, run:

   ```sh
   python tools/boat_materials.py --input <fresh-export>/runtime/boat.g3dj --output <staging-directory>
   ```

   `tools/boat-material-objects.json` records the existing export's sorted object
   names. The script rejects changed geometry and already-baked inputs. It emits
   compact JSON for the runtime model (avoiding one line per numeric value), plus
   the PNG and `materials.json`; it does not remove any existing files. Compact
   model diffs are not human-readable; review changes using the source model,
   material metadata and automated geometry checks.
3. Review the staging output, copy those three files into this runtime directory,
   and remove only the seven superseded runtime texture files. Keep this notice,
   `PROVENANCE.md`, the source donor and licences.
4. Build into a **new isolated output directory**, not the root JAR:

   ```sh
   python tools/build.py --test --output-dir build/verification/<unique-run>/isolated
   python -m unittest discover -s tools -p 'test_boat_materials.py'
   ```

   Windows GPU/package check (no screenshots, input or saves):

   ```sh
   java -ea -cp 'build/verification/<unique-run>/isolated/build/test-classes;build/verification/<unique-run>/isolated/fifth-tide.jar;lib/*' com.fifthtide.render.BoatMaterialsGpuChecks
   ```

The CPU check uses classpath resources only; the GPU fixture checks the actual
boat loader, shared texture upload/filtering and six DefaultShader submissions.
Neither establishes visual quality or normal-input gameplay. The root JAR stays
unchanged, so run the isolated JAR to playtest this finish. Developer packaging
should be performed in an isolated staging root containing that new JAR, using
`tools/package_codex.py`; do not package the stale root JAR as the new build.

## Model authorship and texture licence

See `PROVENANCE.md` for the project owner's confirmation that the boat is their
original, locally created asset. CC0 here covers the downloaded wood texture;
it does not grant a public licence to the boat model.
