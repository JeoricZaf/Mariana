#version 430
// Tidewater WaterSurface adaptation (MIT © 2026 DRG Software Solutions LLC).
#if defined(SHORE_WATER) || (!defined(OPEN_WATER) && !defined(HULL_WATER))
#define USE_SHORE 1
#endif

in vec3 a_position;
uniform mat4 u_projectionView;
uniform sampler2DArray u_displacement;
uniform vec3 u_cameraPosition;
uniform vec3 u_lodPosition;
uniform vec3 u_wave;
uniform float u_time;
uniform float u_roughness;
uniform vec2 u_waterLod;
uniform sampler2D u_wake;

out vec3 v_world;
out vec2 v_lag;
out float v_foam;
out vec3 v_surfaceNormal;
#ifdef USE_SHORE
out vec3 v_shoreN;
out vec4 v_shoreData;  // x = foam, y = face, z = roller, w = seaDepth
out vec3 v_shoreExtra; // x = waveH, y = thick, z = groundH
#endif

const float sizes[4] = float[4](733.0, 157.0, 33.3, 7.1);

#ifdef USE_SHORE
#include coast.glsl
#endif

float hazard(vec2 p) {
    float q = p.x * (u_wave.y < 0.0 ? -1.0 : 1.0) - (9.0 - u_wave.x * 9.0);
    return (exp(-pow((q - 0.15) / 1.8, 2.0)) * 2.3 + exp(-pow((q + 1.0) / 3.4, 2.0)) * 0.45)
         * (0.45 + u_wave.x * 0.85) * (1.0 - smoothstep(9.0, 13.0, abs(p.y + 1.0)))
         * smoothstep(0.0, 0.12, u_wave.x) * u_wave.z;
}

void main() {
    v_surfaceNormal = vec3(0.0, 1.0, 0.0);
    vec3 d = vec3(0.0);
    float foam = 0.0;
    const float weights[4] = float[4](0.35, 0.45, 0.5, 0.25);
    float distanceV = length(a_position.xz - u_lodPosition.xz);
    float lodBlend = smoothstep(u_waterLod.x, u_waterLod.y, distanceV);
    float spacing = max(a_position.y, 0.01);

#ifdef USE_SHORE
    ShoreEval se = shoreEvaluate(a_position.xz, u_time, u_roughness);
    float depth = se.depth;
    float posDepth = max(depth, 0.0);
    for (int c = 0; c < 4; c++) {
        float level = max(log2(spacing / (sizes[c] / 256.0)) + 0.7, 0.0) * lodBlend;
        float att = shoreAttenuate(c, posDepth);
        vec3 uv = vec3(a_position.xz / sizes[c], float(c));
        vec4 s = textureLod(u_displacement, uv, level);
        d += s.xyz * att;
        float fv = (level < 1.5) ? textureLod(u_displacement, uv, 1.5).w : s.w;
        foam += fv * weights[c] * att;
    }

    vec3 total = d + se.disp;
    float y = u_seaLevel + total.y;
    vec3 shoreN = clamp(se.normal, vec3(-1.0), vec3(1.0));
    float shoreFace = se.face;
    float shoreRoller = se.roller;

    if (u_shoreEnabled > 0.5 && depth < 26.0) {
        // Thin run-up swash sheet over the sand: smooth-max onto the wave surface (k = 0.04).
        float k = 0.04;
        float gentle = smoothstep(0.45, 0.25, length(se.terrainNormal));
        float hmx = clamp((se.swashLevel - y) / k * 0.5 + 0.5, 0.0, 1.0) * gentle * se.beachMask;
        y = mix(y, se.swashLevel, hmx) + hmx * (1.0 - hmx) * k;

        // Under the swash sheet, match the terrain normal and remove horizontal wave motion.
        float ny = sqrt(max(1.0 - dot(se.terrainNormal, se.terrainNormal), 0.01));
        vec3 terN = vec3(se.terrainNormal.x, ny, se.terrainNormal.y);
        shoreN = normalize(mix(shoreN, terN, hmx));
        float still = 1.0 - hmx;
        total.xz *= still;
        shoreFace *= still;
        shoreRoller *= still;

        // Zero-discard Early-Z dry-vertex push: hide dry land water below village.g3db,
        // while keeping offshore wave troughs above the seabed so they never punch holes.
        if (depth <= 0.02 && se.swashCovered < 0.01 && se.thick <= 0.0) {
            float below = (depth < -3.0) ? min(se.groundH - 2.0, u_seaLevel - 1.0) : (se.groundH - 0.06);
            y = min(y, below);
        } else if (depth > 0.02) {
            y = max(y, se.groundH + 0.03);
        }
    }

    v_lag = a_position.xz;
    v_foam = foam;
    v_world = vec3(a_position.x + total.x, y, a_position.z + total.z);
    if (u_wave.z > 0.001) {
        v_world.y += hazard(v_world.xz);
    }
    v_world.y += textureLod(u_wake, clamp(v_world.xz / 204.8 + 0.5, 0.0, 1.0), 0.0).x * smoothstep(0.0, 0.4, posDepth);
    v_shoreN = shoreN;
    v_shoreData = vec4(se.foam, shoreFace, shoreRoller, depth);
    v_shoreExtra = vec3(se.waveH, v_world.y - se.groundH, se.groundH);
#else
    for (int c = 0; c < 4; c++) {
        float level = max(log2(spacing / (sizes[c] / 256.0)) + 0.7, 0.0) * lodBlend;
        vec3 uv = vec3(a_position.xz / sizes[c], float(c));
        vec4 s = textureLod(u_displacement, uv, level);
        d += s.xyz;
        float fv = (level < 1.5) ? textureLod(u_displacement, uv, 1.5).w : s.w;
        foam += fv * weights[c];
    }

    v_lag = a_position.xz;
    v_foam = foam;
    v_world = vec3(a_position.x, -0.13, a_position.z) + d;
    if (u_wave.z > 0.001) {
        v_world.y += hazard(v_world.xz);
    }
    v_world.y += textureLod(u_wake, clamp(v_world.xz / 204.8 + 0.5, 0.0, 1.0), 0.0).x;
#endif

    gl_Position = u_projectionView * vec4(v_world, 1.0);
}
