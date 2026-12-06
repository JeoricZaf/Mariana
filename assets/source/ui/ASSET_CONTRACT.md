# UI texture asset contract

UI texture sources live in `assets/source/ui/<slug>/originals/`. Supplied or generated originals stay byte-exact in `originals/`; scripts must not rewrite them. Runtime copies live under `src/main/resources/models/ui/<slug>/` and are produced only by the kind-specific exporter.

## Emergency alert icon atlas

Source: `assets/source/ui/emergency-alerts/originals/alert-icons.png`

Runtime: `src/main/resources/models/ui/emergency-alerts/alert-icons.png`

- Preserve the supplied black-on-white PNG byte-exact in `originals/`.
- Export a deterministic 384x256 PNG in 8-bit RGBA. Downsample with Java 17 ImageIO bicubic interpolation, map inverse source luminance to alpha (white becomes transparent), and use ivory RGB `(245, 239, 220)` for every pixel.
- Runtime output must have a valid PNG signature and chunk checksums. `--validate` regenerates the transformed image and compares exact runtime bytes.
- Texture filtering, atlas regions, and display size are runtime concerns.

Export or validate from the repository root:

```powershell
python tools/asset_pipeline/ui_atlas.py --export
python tools/asset_pipeline/ui_atlas.py --validate
```
