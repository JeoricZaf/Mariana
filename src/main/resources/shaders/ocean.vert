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
uniform float u_time;
uniform float u_roughness;
uniform vec2 u_waterLod;
uniform sampler2D u_wake;

out vec3 v_world;
out vec2 v_lag;
out float v_foam;
out vec3 v_surfaceNormal;
#ifdef USE_SHORE
out float v_shoreWaveHeight;
out vec4 v_shore; // x = still-water depth, y = film thickness, z = ground height, w = swash blend
#endif

const float sizes[4] = float[4](733.0, 157.0, 33.3, 7.1);

#ifdef USE_SHORE
#include coast.glsl
#include owl_surf.glsl
#endif

#include balance-waves.glsl

void main() {
    v_surfaceNormal = vec3(0.0, 1.0, 0.0);
    vec3 d = vec3(0.0);
    float foam = 0.0;
    const float weights[4] = float[4](0.35, 0.45, 0.5, 0.25);
    float distanceV = length(a_position.xz - u_lodPosition.xz);
    float lodBlend = smoothstep(u_waterLod.x, u_waterLod.y, distanceV);
    float spacing = max(a_position.y, 0.01);

#ifdef USE_SHORE
    vec4 terrain = shoreTerrainSample(a_position.xz);
    float depth = u_seaLevel - terrain.r;
    WaterSurf surf = waterSurf(a_position.xz, u_surfTime, u_roughness);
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

    vec3 total = d + vec3(surf.push.x, surf.height, surf.push.y);
    v_shoreWaveHeight = total.y;
    float y = u_seaLevel + total.y;
    float swashBlend = 0.0;

    if (u_shoreEnabled > 0.5 && depth < 0.8 && terrain.a > 0.0) {
        ShoreRunup run = shoreSwashRunup(a_position.xz, shoreFieldSample(a_position.xz), terrain, u_surfTime, u_roughness);
        float front = run.Rt - run.inland;
        float thickness = shoreSwashThickness(front);
        float swashLevel = terrain.r + thickness;
        // Smooth-max the thin swash sheet onto the waves and damp horizontal motion under the sheet.
        float k = 0.04;
        float gentle = 1.0 - smoothstep(0.25, 0.45, length(terrain.gb));
        swashBlend = clamp((swashLevel - y) / k * 0.5 + 0.5, 0.0, 1.0) * gentle * terrain.a;
        y = mix(y, swashLevel, swashBlend) + swashBlend * (1.0 - swashBlend) * k;
        total.xz *= 1.0 - swashBlend;

        // Zero-discard Early-Z dry-vertex push: hide dry land water below village.g3db,
        // while keeping offshore wave troughs above the seabed so they never punch holes.
        if (depth <= 0.02 && front <= 0.0 && thickness <= 0.0) {
            float below = (depth < -3.0) ? min(terrain.r - 2.0, u_seaLevel - 1.0) : (terrain.r - 0.06);
            y = min(y, below);
        } else if (depth > 0.02) {
            y = max(y, terrain.r + 0.03);
        }
    } else if (depth <= 0.02) {
        y = min(y, terrain.r - 0.06);
    } else {
        y = max(y, terrain.r + 0.03);
    }

    v_lag = a_position.xz;
    v_foam = foam;
    v_world = vec3(a_position.x + total.x, y, a_position.z + total.z);
    if (u_wave.y > 0.0) {
        v_world.y += hazard(v_world.xz);
    }
    v_world.y += textureLod(u_wake, clamp(v_world.xz / 204.8 + 0.5, 0.0, 1.0), 0.0).x * smoothstep(0.0, 0.4, posDepth);
    v_shore = vec4(depth, v_world.y - terrain.r, terrain.r, swashBlend);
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
    if (u_wave.y > 0.0) {
        v_world.y += hazard(v_world.xz);
    }
    v_world.y += textureLod(u_wake, clamp(v_world.xz / 204.8 + 0.5, 0.0, 1.0), 0.0).x;
#endif

    gl_Position = u_projectionView * vec4(v_world, 1.0);
}
