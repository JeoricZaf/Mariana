# Babylon.js fluid renderer reference

Unmodified reference shaders from Babylon.js commit
`591566c0a5bb43ba3f07bd90019532f8891913e6` (retrieved 2026-11-02).
Source directory: https://github.com/BabylonJS/Babylon.js/tree/591566c0a5bb43ba3f07bd90019532f8891913e6/packages/dev/core/src/Shaders

These five files inform `ScreenSpaceFluid` and `shaders/fluid-*`: particle
sphere front depth, additive chord thickness, projected bilateral depth
smoothing, depth-derived normals, Fresnel and absorption/refraction. The port
uses right-handed OpenGL coordinates, resolved opaque-scene occlusion, per-particle
radius/optical weights and Fifth Tide's existing exposure convention. It does
not include Babylon's engine or simulator. Files are distributed under Apache
2.0; see `NOTICE.md` and `../../third-party-licenses/babylon-fluid-Apache-2.0.txt`.
