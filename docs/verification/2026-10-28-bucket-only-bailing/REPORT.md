# Remove the mounted pump

28 October 2026.

Removed the entire procedural deck pump (base, barrel, handle and hose), its collision footprint, and its station-specific bailing range. The player equips the bucket and holds left click or E at a rail to bail water. Current forecasts, prompts and guides no longer direct players to a pump/bucket station. The bucket/repair upgrade and historical PUMP save identifier remain compatible; the legacy BilgePump class holds those upgrade statistics and represents no mounted object.

Verification: canonical Java build succeeded; Git whitespace check passed. PumpRemovalCheck calls actual production collision/interaction methods and the bucket domain action. All four focused checks passed: the former pump footprint is walkable, the inner-deck former station range offers no special bailing action, the equipped bucket still offers bailing at a rail, and bucket bailing reduces floodwater. No new native-input or graphical playtest is claimed.