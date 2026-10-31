# Fifth Tide — visual overhaul directions

This document records Nathan's decisions for this work. Follow the repository's `AGENTS.md` and the owner's current instructions; ask before overriding an explicit decision here. This is an implementation direction, not a claim that the overhaul is complete or technically verified.

## Intent and visual target

Move the game away from its present low-poly, stylized appearance toward a more realistic, materially convincing world. Use **moderate**, not heavy, weathering: the boat and equipment should look used and exposed to the sea, not abandoned or extensively damaged. Make wood, painted surfaces, metal, rope, fabric, bamboo, fish and natural environments read as their own materials. Concentrate scuffs, chipped paint, discoloration and light corrosion where contact or exposure makes sense; do not uniformly distress everything. Maintain gameplay readability. Realism may require geometry, UVs, textures, materials, lighting and renderer changes, not just decals.

An early mockup was a rough 2D rail paintover and generic tool sketches, not an in-engine render or a fidelity guarantee. The owner approved its general concept but explicitly chose moderate rather than heavy wear and requested a full departure from the existing stylized direction. Do not treat the rail-only depiction as a scope limit. Produce genuine in-context visual references / captures and review results rather than claiming the mockup establishes final quality.

## Included visual assets

- **Boat:** the entire visible model: hull, interior, sides, deck, floorboards, rails, gunwales, supports, beams, outriggers, crossbeams, braces, posts, canopy, fittings, fasteners, ropes, bindings, markings and other actual components. Respect the supplied model's actual construction.
- **Tools:** every visible component of the fishing rod (shaft, handle/grip, reel, guides and bindings), bucket (inside and outside, rim, base, handle and attachment), hammer (head, faces, handle and grip) and spear (shaft, grip/bindings, tip and attachment), as applicable to each actual asset.
- **Fish:** visible bodies, fins, eyes and surface details.
- **Islands:** terrain, rocks, vegetation and other visible features.
- **Sky:** clouds, colors and visual lighting.
- **Ocean and water:** surface, color and visible water effects.
- **Loose objects:** separate visible props on or around the boat. Inventory the existing props; do not invent gameplay objects.

Natural surfaces should look plausible, not uniformly weathered. Avoid treating lighting or environment effects as permission to alter excluded character assets.

## Exclusions and gameplay boundary

- Exclude the player character **and hands**, whether or not a full character exists. Exclude the dog. Preserve their existing assets and behavior; do not replace or redesign them.
- Exclude UI redesign, controls, economy, saves, and unrelated gameplay changes. The owner's explicit exception is adjusting player walkable space and necessary related collision/interaction alignment to fit the supplied narrower boat. Preserve functionality and progression.
- Keep the existing Java 17+/LibGDX game and OOP/domain contracts. No engine rewrite.

## Boat source and spatial integration

Use the owner's existing boat as the starting asset, subject to improvements:

`C:\Users\Nathaniel\Desktop\USC COLLEGE\OOP\3d models\Philippine_Fishing_Boat.blend`

The same directory contains `Philippine_Fishing_Boat.gltf`, its `.bin`, seven texture PNGs, a preview and scripts. The source README reports Blender metres, +X toward the bow, +Z up, about 12.96 m hull length and 7.74 m overall beam including outriggers. Verify dimensions and scale against the actual file and engine before choosing transforms. Inspect original provenance and license/attribution; retain source files and credit appropriately. Work on a project-owned copy; do not overwrite the user's source or its scripts/exports.

The new hull appears narrower than the current boat. Match player walkable boundaries to the actual usable deck/hull rather than the overall outrigger width. Align spawn, camera, interaction targets, hazards and collision as needed, and verify reachable interactions and safe movement at edges; do not assume the apparent width or adjust bounds blindly. Preserve the boat's recognizable identity while improving it.

## Asset pipeline

Build a real, reproducible Blender-based asset workflow, not an approach where all geometry and art exist only as Java code generated at compilation. Blender is installed here at `C:\Program Files\Blender Foundation\Blender 5.2\blender.exe` (version 5.2.1 LTS, verified during scoping). Keep editable source assets, textures, exports and provenance organized; make export/import reproducible and document dependencies, coordinate system, scale and runtime loading. Select formats based on the existing LibGDX runtime and tested support, not assumptions. Provide validation for missing/incorrect assets and a clean build/package path; do not depend on a developer's external `3d models` folder at runtime. Preserve source textures and backups and avoid unlicensed material. Design for other scoped assets as well as the boat.

## Working method and verification

- Use **gpt-6.1-terra** subagents for read-only investigation; orchestrate **gpt-6.1-sol** subagents for modeling, artwork and coding implementation. Give bounded, non-overlapping responsibilities and this file plus `AGENTS.md`; do not claim a subagent used the requested model unless verified. Integrate and independently review their outputs. Avoid overwriting concurrent work; use isolated worktrees or explicit non-overlapping file ownership.
- Inspect relevant existing code, assets, renderer, build/package paths and Blender/source asset first. Follow repository Graphify rules. Record actual technical limitations rather than assuming glTF/PBR support or importing unverified dependencies.
- Use test-driven development for behavior changes: observe an appropriate failing test before implementation, then run relevant tests. Preserve the original external boat source and personal saves; use disposable test saves under `build/`.
- Verify Blender import/export and asset dependencies, Java build/tests, packaging and representative in-game captures. Check scale, orientation, materials, all visible boat parts, player bounds, navigation and interactions, and day/weather variations. Report tests and visual checks actually performed, remaining problems and skipped checks honestly.
- Request review on appearance using genuine screenshots or renders; do not present generic illustrations as completed in-game art. No commits, pushes, destructive cleanup or overwriting running builds without explicit permission.
