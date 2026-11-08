# Sogod Bay skyline assets

| Asset | Purpose | Triangles | Diffuse textures | Origin |
| --- | --- | ---: | --- | --- |
| Southern Leyte mainland | Malitbog's western shore, Sogod bay head, eastern Libagon ridge and Panaon Strait | 10,406 | None, four shared solid materials | New |
| Panaon Island | Long mountainous southeastern flank, separated from Leyte by a narrow gap | 3,690 | None, four shared solid materials | New |
| Limasawa Island | Low detached island outside the southern opening | 1,134 | None, four shared solid materials | New |
| Total | One far skyline model, three nodes, 12 draw parts | 15,230 | No image dependencies | See [provenance](PROVENANCE.md) |

The game uses the model at one unit per metre. Its origin is the fictional Malitbog shore anchor, with +X east, +Y up and −Z north. The fishing view uses the same model with the far camera anchored at (2,706, 597) in X/Z. The cinematic cuts from the offshore region into the village coordinate system for the X = 73 m approach and X = 19 m docking shot. The camera that renders local geometry retains its 650 m view limit. The sky and skyline are drawn separately.

The uncompressed source geometry in `SOGOD_BAY_LAYOUT.json` is a compact list of authored coastline and ridge controls. Mainland rows follow the shore clockwise from the southwest mouth around the bay head to the eastern peninsula. Each row includes a coastal plain width, ridge distance inland and height. Island rows are west and east bounds sampled in north-to-south order with a ridge position and height. The local shore points come from the [shared Malitbog plan](../../../../src/main/resources/models/malitbog/layout.properties). The western backdrop joins the inland edge of the village for Z = −82…82. A short terrain shelf underlaps the village at both ends and stays inland of the shared shoreline. The visible village ground and water edge use the local geometry. The regional profiles contain no water surface or collision.

## Rebuild and validate

Run from the repository root. Set the Blender path and choose a fresh output folder for each export.

```powershell
$blender = 'D:/Steam/steamapps/common/Blender/blender.exe'
$source = 'assets/source/realistic/sogod-bay'
$bundle = 'build/verification/2026-11-08-homecoming/M4/skyline-export'

& $blender --background --factory-startup --disable-autoexec --threads 1 --python-exit-code 2 --python "$source/make_sogod_bay.py"
python tools/asset_pipeline/pipeline.py export --blender $blender --source "$source/source/asset.blend" --readme "$source/PROVENANCE.md" --asset-id islands-sogod-bay --collection 'Sogod Bay Skyline' --license-note 'Original Fifth Tide skyline shaped from published geographic facts. No third-party digital elevation, traced coastline, imagery, or mesh inputs. Project release review pending.' --output $bundle
python tools/asset_pipeline/pipeline.py validate $bundle
python tools/asset_pipeline/pipeline.py probe-libgdx $bundle --jar 'lib/gdx-1.14.2.jar' --work-dir "$bundle-probe"
```

The bundle's runtime G3DJ is published in `src/main/resources/models/realistic/`. Its manifest is retained here. For hash verification, reconstruct the exact bundle in a fresh folder using this mapping.

| Bundle path | Repository copy |
| --- | --- |
| `manifest.json` | `assets/source/realistic/sogod-bay/manifest.json` |
| `source/asset.blend` | `assets/source/realistic/sogod-bay/source/asset.blend` |
| `source/README.md` | `assets/source/realistic/sogod-bay/PROVENANCE.md` |
| `runtime/islands-sogod-bay.g3dj` | `src/main/resources/models/realistic/islands-sogod-bay.g3dj` |
