# Third-party software notices

Fifth Tide uses the following unmodified runtime libraries. `DEPENDENCIES.json`
records the pinned Maven Central coordinates, download URLs, publisher SHA-1
checksums, and independently calculated SHA-256 digests for each artifact.

The game-specific Java source, boat geometry, shaders, and generated sound
effects are separate from these third-party libraries. Any font-specific notice
is retained alongside its font assets or under `third-party-licenses`.

| Component | Included version | Upstream / license |
| --- | --- | --- |
| libGDX core, desktop backend, desktop native helpers | 1.14.2 | https://github.com/libgdx/libgdx/tree/1.14.2 — Apache License 2.0 |
| gdx-jnigen-loader | 2.5.2 | https://github.com/libgdx/gdx-jnigen — Apache License 2.0 |
| LWJGL Java bindings and JNI helpers | 3.3.3 | https://github.com/LWJGL/lwjgl3/tree/3.3.3 — BSD 3-Clause |
| GLFW native window/input library bundled by LWJGL | LWJGL 3.3.3 build | https://github.com/glfw/glfw — zlib/libpng license |
| jemalloc native allocator bundled by LWJGL | LWJGL 3.3.3 build | https://github.com/jemalloc/jemalloc — BSD 2-Clause |
| stb native utilities bundled by LWJGL | LWJGL 3.3.3 build | https://github.com/nothings/stb — dual public-domain / MIT terms |
| OpenAL Soft native audio library bundled by LWJGL | 1.23.1 | https://github.com/kcat/openal-soft/tree/1.23.1 — LGPL terms in its COPYING file |
| JLayer decoder, libGDX distribution | 1.0.1-gdx | https://repo.maven.apache.org/maven2/com/badlogicgames/jlayer/jlayer/1.0.1-gdx/ — LGPL |
| JOrbis decoder | 0.0.17 | http://www.jcraft.com/jorbis/ — LGPL |

License texts are in `third-party-licenses`. The matching JLayer and JOrbis
source JARs and the OpenAL Soft 1.23.1 source archive are in
`third-party-sources`. They are included for source access and are not on the
runtime classpath. Native audio and decoder libraries remain dynamically
loaded, separate files; users can inspect, replace, or rebuild them under their
respective licenses. No restriction is added to reverse engineering the
combined program for debugging modifications to those LGPL libraries.

The downloaded distribution does not contain a Java runtime. Install a
compatible Java 17 or later runtime separately under its distributor's terms.

## Official technical references

- LibGDX 3D API: https://libgdx.com/wiki/graphics/3d/3d-graphics
- Procedural models: https://libgdx.com/wiki/graphics/3d/modelbuilder-meshbuilder-and-meshpartbuilder
- LibGDX materials and lighting: https://libgdx.com/wiki/graphics/3d/material-and-environment
- Java inheritance and polymorphism: https://dev.java/learn/language/oop/inheritance/

These notices identify the software shipped with the project. They do not imply
endorsement by any upstream project.
