# Engine sound source

## Current runtime loop (CC0)

`originals/G22-06-Engine-Chugging-at-Medium-Speed.wav` and
`originals/G22-07-Steady-Motor-Buzz.wav` are kept byte-exact as downloaded from the
Internet Archive item **GOLD TAPE: 22 Boats** (USC Cinema / Sunset Editorial),
https://archive.org/details/GOLD_TAPE_22_Boats .

| File | Format | SHA-256 |
| --- | --- | --- |
| `G22-06-Engine-Chugging-at-Medium-Speed.wav` | 48 kHz 24-bit mono | `8269c459ad154fffa34cd6cfaa706bb7d7b33d028f253d0a40c9941f8fe54e68` |
| `G22-07-Steady-Motor-Buzz.wav` | 48 kHz 24-bit mono | `7f61792a801a52205f1045b109c84371ef1e9e328eb0caae5d6147631f88f1ea` |

- Licence: CC0 1.0 Universal (https://creativecommons.org/publicdomain/zero/1.0/). No attribution is
  required; credit is kept voluntarily in `third-party-licenses/engine-sound-CC0.txt`, shipped in the JAR
  as `META-INF/licenses/engine-sound-CC0.txt`.
- Runtime: `src/main/resources/assets/ending-engine.wav` is built from **G22-07** by
  `tools/generate_presentation_assets.py`: 3.94 s from 14.25 s, mono 22,050 Hz 16-bit, -17 dBFS RMS,
  80 ms crossfade loop with the loop length chosen for the best in-phase seam.
- Why G22-07: its small-motor buzz (about 173 Hz, about 11 Hz putter) holds a steady level through the
  window. G22-06 chugs at about 77 Hz and 4.8 Hz, which `AudioDirector`'s Ride home pitch (0.758) would drop
  to a muddy 58 Hz. Its level also swells by about 4 dB every 6–7 s, which pumps at a 4 s loop seam.
  G22-06 is kept as an unused alternative.

## Previous loop (no longer shipped)

`WWS_Perkuncombustionengine.ogg` is kept byte-exact as downloaded on 2026-11-29 from
https://commons.wikimedia.org/wiki/File:WWS_Perkuncombustionengine.ogg
(SHA-256 `23c7928de70583bd8c6a82626f455feeda695e6a39c5da03f776c1e94f54d38d`).
Artist: Work With Sounds / Museum of Municipal Engineering. Licence: CC BY 4.0, text in
`third-party-licenses/engine-sound-CC-BY-4.0.txt`. The game no longer uses it.
