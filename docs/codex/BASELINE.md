# Fifth Tide — handoff provenance and validation

## Original delivered game

This kickoff was assembled from the already delivered game ZIP, not from an
unfiltered development workspace. The original executable, Java source,
resources, bundled libraries, launchers, tests, notices, previews, proposal,
and historical evidence are retained.

- Original filename: Fifth_Tide_Java_Game.zip
- Original archive size: 16,073,364 bytes
- Original archive entries: 141
- Original archive SHA-256:
  d0f738e7011761f6436d2d553860f4dd6e1d1d7e17f09b8f6760ed88c52b7364
- Original JAR SHA-256:
  356f5965eb02bd5e67381d17f259f1177184db91552aa0e03c25994bb52ad1b4
- Original PDF SHA-256:
  e9ca11215d973806d60782188d06c49d3742df7078270128d0e083324f976841
- Original manifest: docs/codex/baseline/ORIGINAL_BUILD_MANIFEST.json

The manifest records 140 original files. Those files were checked against the
source archive when staging this handoff. The root BUILD_MANIFEST.json is
regenerated for the expanded package; the original is retained above.

## Additions for Codex

- START_HERE.md and CODEX_PROMPT.txt.
- AGENTS.md and a developer .gitignore.
- Product/technical handoff, backlog, unperformed playtest checklist,
  session-report template, and this provenance record.
- A searchable text extraction of the original PDF. The PDF itself is unchanged.
- tools/package_codex.py, which retains the new root handoff files and writes
  a configurable archive with an updated manifest.

No game source, assets, binary, runtime dependencies, original launchers, tests,
or original packaging/build scripts were changed to create this kickoff.
An obsolete internal INTEGRATION.md was never part of the source archive and
is not introduced here.

## Checks for this handoff

The handoff validation report is docs/codex/HANDOFF_VALIDATION.json. It checks
baseline-file preservation, required handoff files, proposal identity,
prompt-copy identity, archive CRC/inventory, and manifest hashes from a fresh
extraction. The package is a continuation of the same tested game.

The gameplay test suite was not rerun merely to add documentation. Its prior
results remain in docs/VERIFICATION.md and docs/verification. The 33 model
passes, 18 native-input passes, and rendered campaign are historical evidence.
The receiving Codex session must report its own new checks separately.

## Future modifications

Use tools/package_codex.py after rebuilding and verifying a changed game.
The root manifest should describe the current files. The original manifest
and this record remain a comparison point; future game changes are expected
to differ from it and should be explained in a dated session report.

A rebuilt JAR may have a different hash due to ZIP metadata even when its
source is unchanged. Compare source and resources, report actual changes,
and do not use a differing JAR hash as the only evidence of a functional change.

