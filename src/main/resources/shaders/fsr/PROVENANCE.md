# AMD FidelityFX Super Resolution 1

`ffx_a.h` and `ffx_fsr1.h` are **unchanged** from GPUOpen-Effects/FidelityFX-FSR
v1.0.2, commit `a21ffb8f6c13233ba336352bdff293894c706575`:
https://github.com/GPUOpen-Effects/FidelityFX-FSR/tree/a21ffb8f6c13233ba336352bdff293894c706575/ffx-fsr

| File | SHA-256 |
| --- | --- |
| ffx_a.h | f60e2722fcd13989523b9164d776ab382b3692791767f3bf8bb19967f763f3fb |
| ffx_fsr1.h | 93c3922362ea7fc99cbcc698ca30c98de4f8c246d1fbb0b09e015ddef38ce3a5 |

The headers retain AMD's 2021 MIT notice and the portability header's Michal
Drobot 2014 MIT notice. The complete texts are also distributed in
`META-INF/licenses/amd-fsr1-MIT.txt` and `third-party-licenses/amd-fsr1-MIT.txt`.

Fifth Tide's independent `easu.glsl`/`rcas.glsl` callbacks and `WorldTarget`
assemble the reference FP32 algorithms for GLSL 4.30, with clamped edge sampling,
actual target sizes, and fixed RCAS sharpness 0.2 stops. No reference header was
translated or modified. No Project Zomboid Optimizer code or shaders are included.
