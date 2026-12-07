#version 430
// Tidewater WaterMaterial / WaterSurface adaptation (MIT Ã‚Â© 2026 DRG Software Solutions LLC).
#if defined(SHORE_WATER) || (!defined(OPEN_WATER) && !defined(HULL_WATER))
#define USE_SHORE 1
#endif
#if defined(SHORE_HULL_MASK) || defined(HULL_MASK) || (!defined(OPEN_WATER) && !defined(SHORE_WATER) && !defined(HULL_WATER))
#define USE_HULL_MASK 1
#endif

uniform vec3 u_cameraPosition, u_sunDirection;
uniform float u_time, u_storm, u_dayProgress, u_lightning, u_heat, u_fogAmount;
uniform float u_roughness, u_windSpeed, u_travelWake;
uniform vec3 u_skyIrradiance; // sky light on the water, from the sky at this time of day (SkyLight)
uniform sampler2DArray u_derivatives;
uniform sampler2D u_sceneColor, u_sceneDepth, u_foamPattern;
uniform mat4 u_invProjectionView, u_projectionView;
uniform mat4 u_hullTransform, u_inverseHullTransform;
uniform float u_capsize;
uniform int u_hull;
uniform vec2 u_resolution;
uniform int u_flowCount;
uniform vec4 u_flowImpacts[8];
uniform sampler2D u_wake;
uniform sampler2DArray u_caustics;
uniform int u_reflectionSteps, u_causticsEnabled;
uniform int u_retro;
uniform int u_fishingSplashCount;
uniform vec4 u_fishingSplashes[8];
// High-tier sun shadow on the surface; x = 0 means lit (see SunShadow).
uniform vec4 u_shadowParams;
uniform mat4 u_shadowMatrix;
uniform sampler2DShadow u_shadowMap;
in vec3 v_world;
in vec2 v_lag;
in float v_foam;
in vec3 v_surfaceNormal;
#ifdef USE_SHORE
in float v_shoreWaveHeight;
in vec4 v_shore; // x = still-water depth, y = film thickness, z = ground height, w = swash blend
#endif

out vec4 fragColor;

const float PI = 3.14159265359;
const float sizes[4] = float[4](733.0, 157.0, 33.3, 7.1);

#ifdef USE_SHORE
#include coast.glsl
#include owl_surf.glsl
#endif

float sat(float x) { return clamp(x, 0.0, 1.0); }

float waterShadow(vec3 p) {
    if (u_shadowParams.x < 2.5) return 1.0;
    vec4 q = u_shadowMatrix * vec4(p + vec3(0.0, u_shadowParams.z, 0.0), 1.0);
    if (q.x <= 0.0 || q.x >= 1.0 || q.y <= 0.0 || q.y >= 1.0 || q.z >= 1.0) return 1.0;
    float t = u_shadowParams.y, sum = 0.0;
    for (int x = -1; x <= 1; x++)
        for (int y = -1; y <= 1; y++)
            sum += texture(u_shadowMap, q.xyz + vec3(float(x) * t, float(y) * t, 0.0));
    return sum / 9.0;
}

#include balance-waves.glsl

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float v = noise(p) * 0.55;
    p = p * 2.03 + 17.4; v += noise(p) * 0.26;
    p = p * 2.01 - 8.2;  v += noise(p) * 0.13;
    p = p * 2.04 + 13.1; return v + noise(p) * 0.06;
}

float fishingFoam(vec2 position) {
    float result = 0.0;
    for (int i = 0; i < u_fishingSplashCount; i++) {
        vec4 mark = u_fishingSplashes[i];
        float age = u_time - mark.z;
        if (age < 0.0 || age >= 0.7) continue;
        vec2 offset = position - mark.xy;
        float radius = 0.08 + age * (0.68 + mark.w * 0.38);
        if (dot(offset, offset) > pow(radius + 0.18, 2.0)) continue;
        float broken = noise(position * 21.0 + mark.xy * 2.0);
        float band = abs(length(offset) - radius - (broken - 0.5) * 0.065);
        float ring = 1.0 - smoothstep(0.018, 0.075, band);
        float flecks = smoothstep(0.40, 0.75, noise(position * 53.0 - mark.xy * 3.0));
        result = max(result, ring * flecks * mark.w * (1.0 - smoothstep(0.05, 0.7, age)));
    }
    return result;
}

float fresnel(float c, float eta) {
    c = sat(c);
    float g2 = eta * eta - 1.0 + c * c;
    if (g2 < 0.0) return 1.0;
    float g = sqrt(g2), a = (g - c) / (g + c), b = (c * (g + c) - 1.0) / (c * (g - c) + 1.0);
    return 0.5 * a * a * (b * b + 1.0);
}

#include atmosphere.glsl
#ifdef UNDERWATER
#include underwater.glsl
uniform float u_eyeDepth; // metres the eye is below the surface above it; negative when above
#endif

vec3 sky(vec3 rd) {
    return pow(max(atmosphere(rd), vec3(0.0)), vec3(2.2)) * 1.6;
}

vec3 worldAt(vec2 uv, float depth) {
    vec4 p = u_invProjectionView * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec2 screenAt(vec3 p) {
    vec4 q = u_projectionView * vec4(p, 1.0);
    return q.xy / q.w * 0.5 + 0.5;
}

vec3 tone(vec3 c) {
    c *= 0.6;
    return pow(clamp(c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14), 0.0, 1.0), vec3(1.0 / 2.2));
}

#ifdef USE_HULL_MASK
// Main hull mesh 0103, measured horizontal sections in asset coordinates.
// The asset is rotated 180 degrees relative to the shared boat transform.
// Keep the cut slightly inside the shell so surrounding water is not removed.
bool insideMainHull(vec3 world) {
    vec3 p = (u_inverseHullTransform * vec4(world, 1.0)).xyz;
    float z = -p.z;
    if (p.y < 0.68 || z < -6.0 || z > 6.0) return false;
    const float low[13]  = float[13](0.077, 0.317, 0.477, 0.581, 0.641, 0.666, 0.665, 0.642, 0.595, 0.517, 0.401, 0.221, 0.0);
    const float mid[13]  = float[13](0.175, 0.427, 0.595, 0.708, 0.777, 0.811, 0.815, 0.793, 0.743, 0.661, 0.539, 0.366, 0.112);
    const float high[13] = float[13](0.235, 0.511, 0.690, 0.805, 0.870, 0.930, 0.938, 0.916, 0.863, 0.775, 0.644, 0.461, 0.190);
    float section = z + 6.0;
    int i = min(int(floor(section)), 11);
    float t = section - float(i);
    float a = mix(low[i], low[i + 1], t), b = mix(mid[i], mid[i + 1], t), c = mix(high[i], high[i + 1], t);
    float width = p.y < 1.0 ? mix(a, b, clamp((p.y - 0.7) / 0.3, 0.0, 1.0)) : mix(b, c, clamp((p.y - 1.0) / 0.3, 0.0, 1.0));
    return abs(p.x) < max(width - 0.015, 0.0);
}
#endif

void main() {
#ifdef USE_HULL_MASK
    if (u_hull == 0 && insideMainHull(v_world)) discard;
#endif
    bool retro = u_retro != 0 && u_hull == 0;
    vec3 V = normalize(u_cameraPosition - v_world), L = u_sunDirection;
    float footprint = max(length(fwidth(v_lag)), 0.0001);
#ifdef USE_SHORE
    // capped: on the compressed bore front a triangle spans crest to toe, and its (per-triangle) slope
    // would feather sand through the middle of the water in flat facets
    float thickDeriv = min(fwidth(v_shore.y), 0.008);
#endif

    vec2 wind = vec2(0.9063, 0.4226), p = v_lag - wind * u_time * u_windSpeed * 0.7;
    float gust = sat((fbm(p / 155.0) * 0.62 + fbm(p / 46.0 + u_time * 0.0009) * 0.38 - 0.5) * 2.4 + 0.5);
    float across = dot(v_lag, vec2(-wind.y, wind.x)) + (noise(p / 50.0) - 0.5) * 26.0;
    float slick = smoothstep(0.64, 0.76, noise(vec2(dot(v_lag, wind) / 275.0, across / 17.5))) * (1.0 - gust * 0.8) * (1.0 - u_storm);
    float streak = smoothstep(0.68, 0.82, noise(vec2(dot(v_lag, wind) / 95.0, across / 2.75))) * u_storm * 0.3;
    float rough = mix(0.5, 1.5, gust) * (1.0 - slick * 0.8) * (1.0 - streak * 1.5);

#ifdef USE_SHORE
    bool shoreActive = (u_hull == 0 && u_shoreEnabled > 0.5);
    float seaDepth = shoreActive ? v_shore.x : 500.0;
    float shoreWeight = shoreSurfEndWeight(v_lag);
    WaterSurf surf = waterSurf(v_lag, u_surfTime, u_roughness);

    ShoreSwashEdge swash;
    swash.thickness = v_shore.y;
    swash.frontD = 1e3;
    swash.tau = 0.0;
    swash.runup = 0.0;
    swash.lipW = 0.0;
    swash.meniscusTilt = vec2(0.0);
    swash.skyRim = 0.0;
    swash.edgeAA = 1.0;
    swash.contactShadow = 0.0;
    if (shoreActive && seaDepth < 0.45) {
        swash = shoreSwashEdge(v_world.xz, v_world.y, v_shore.y, seaDepth, u_surfTime, u_roughness, thickDeriv);
    }
#else
    float seaDepth = 500.0;
#endif

    vec4 d = vec4(0.0);
    for (int c = 0; c < 4; c++) {
        float att = (u_hull == 1) ? 0.035 :
#ifdef USE_SHORE
            (shoreActive ? shoreAttenuate(c, max(seaDepth, 0.0)) : 1.0);
#else
            1.0;
#endif
        d += texture(u_derivatives, vec3(v_lag / sizes[c], float(c)))
           * (c >= 2 ? rough : (c == 1 ? mix(1.0, rough, 0.4) : 1.0)) * att;
    }
    vec2 slopes = d.xy / max(d.zw + 1.0, vec2(0.2));
    float nearV = (1.0 - smoothstep(0.01, 0.04, footprint)) * rough;
    if (nearV > 0.002) {
        const float texel1 = 7.1 / 7.3 / 256.0;
        const float texel2 = 7.1 / 3.1 / 256.0;
        mat2 r1 = mat2(0.808, 0.589, -0.589, 0.808), r2 = mat2(-0.539, 0.843, -0.843, -0.539);
        vec2 g1 = textureLod(u_derivatives, vec3(r1 * v_lag * 7.3 / 7.1, 3.0), max(log2(footprint / texel1), 0.0)).xy;
        vec2 g2 = textureLod(u_derivatives, vec3(r2 * v_lag * 3.1 / 7.1, 3.0), max(log2(footprint / texel2), 0.0)).xy;
        float nearAtt = (u_hull == 1) ? 0.035 :
#ifdef USE_SHORE
            (shoreActive ? shoreAttenuate(3, max(seaDepth, 0.0)) : 1.0);
#else
            1.0;
#endif
        slopes += (transpose(r1) * g1 * 0.55 + transpose(r2) * g2 * 0.35) * nearV * nearAtt;
    }

    vec4 wake = (u_hull == 1) ? vec4(0.0) : texture(u_wake, clamp(v_world.xz / 204.8 + 0.5, 0.0, 1.0));
    slopes += wake.yz;

    float hazardH = 0.0;
    if (u_hull == 0 && u_wave.y > 0.0) {
        hazardH = hazard(v_world.xz);
        slopes += vec2(hazard(v_world.xz + vec2(0.12, 0.0)) - hazard(v_world.xz - vec2(0.12, 0.0)),
                       hazard(v_world.xz + vec2(0.0, 0.12)) - hazard(v_world.xz - vec2(0.0, 0.12))) / 0.24;
    }

    vec3 N = normalize(vec3(-slopes.x, 1.0, -slopes.y));
#ifdef USE_SHORE
    if (shoreActive) {
        N = normalize(vec3(N.x - surf.grad.x * N.y, N.y, N.z - surf.grad.y * N.y));
        if (v_shore.w > 0.0) {
            vec2 terrain = shoreTerrainSample(v_lag).gb;
            vec3 terrainNormal = vec3(terrain.x, sqrt(max(1.0 - dot(terrain, terrain), 0.01)), terrain.y);
            N = normalize(mix(N, terrainNormal, v_shore.w));
        }
    }
#endif

    if (u_hull == 1) {
        vec3 up = normalize(mat3(u_hullTransform) * vec3(0.0, 1.0, 0.0));
        vec3 geometric = normalize(v_surfaceNormal);
        if (dot(geometric, up) < 0.0) geometric = -geometric;
        N = normalize(geometric + mat3(u_hullTransform) * vec3(-slopes.x, 0.0, -slopes.y));
    }
#ifdef UNDERWATER
    if (u_eyeDepth > 0.0) {
        // Carlo is under the sea, so any surface he sees is its underside. The real wave normals
        // bend the sky into Snell's window overhead; past its edge the surface mirrors the deep.
        vec3 I = normalize(vec3(-V.x, max(-V.y, 0.002), -V.z)), n = -N;
        vec3 T = refract(I, n, 1.333);
        float F = dot(T, T) < 0.5 ? 1.0 : fresnel(dot(V, n), 1.0 / 1.333);
        vec3 color = underwaterHaze(reflect(I, n));
        if (F < 1.0) {
            float warmthU = 1.0 - sin(0.055 + u_dayProgress * (PI - 0.11));
            vec3 sunU = mix(vec3(3.2, 3.0, 2.7), vec3(3.2, 1.75, 0.9), warmthU) * (1.0 - u_storm * 0.94)
                      * smoothstep(-0.02, 0.06, L.y);
            float toSun = max(dot(T, L), 0.0);
            vec3 through = sky(T) * 1.25 + sunU * (pow(toSun, 900.0) * 9.0 + pow(toSun, 80.0) * 0.5);
            color = mix(tone(through * vec3(0.80, 0.97, 1.0)), color, F);
        }
        // Whitecaps seen from below: pale, light-soaked patches that block the window.
        float jacU = (d.z + 1.0) * (d.w + 1.0);
        float capsU = sat(v_foam + sat((0.45 - jacU) * 2.0));
        color = mix(color, u_waterHaze * 1.8 + vec3(0.04), capsU * 0.5);
        float dist = length(u_cameraPosition - v_world);
        color = mix(underwaterHaze(I), color, exp(-dist * u_waterMurk) * step(0.0, -V.y));
        fragColor = vec4(color, 1.0);
        return;
    }
#endif
    N = normalize(N + V * max(-dot(N, V) + 0.03, 0.0));
#ifdef USE_SHORE
    if (shoreActive) {
        N = normalize(N + vec3(swash.meniscusTilt.x, 0.0, swash.meniscusTilt.y));
        N = normalize(N + V * max(-dot(N, V) + 0.03, 0.0));
    }
#endif

    float jac = (d.z + 1.0) * (d.w + 1.0);
    float movingFoam = 0.0;
    if (u_hull == 0 && u_travelWake > 0.0) {
        vec3 local = (u_inverseHullTransform * vec4(v_world, 1.0)).xyz;
        float aft = local.z - 2.0;
        float rim = abs(abs(local.x) - (0.8 + 0.22 * aft));
        movingFoam = u_travelWake * smoothstep(0.0, 3.0, aft) * (1.0 - smoothstep(9.0, 29.0, aft))
                   * max(0.95 * (1.0 - smoothstep(0.18, 1.4, rim)), 0.6 * exp(-local.x * local.x * 0.6));
    }
    float foamBias = 0.5 + 0.16 * (0.2 + u_roughness * 0.8) + 0.01 * clamp(u_windSpeed - 7.0, -5.0, 12.0);
    float whitecaps = (v_foam + sat((foamBias - 0.15 - jac) * 2.0)) * mix(0.5, 1.5, gust) + streak * 0.5;
    float foamSum = max(movingFoam, smoothstep(1.0, 1.7, hazardH) * (0.65 + noise(v_world.xz * 3.0) * 0.35));
    float flowFoam = 0.0;
    for (int i = 0; i < u_flowCount; i++) {
        float distFlow = length((u_hull == 1 ? v_lag : v_world.xz) - u_flowImpacts[i].xy);
        flowFoam += u_flowImpacts[i].z * exp(-distFlow * distFlow / 0.014)
                  * (0.65 + 0.35 * noise((u_hull == 1 ? v_lag : v_world.xz) * 55.0 - u_time * 1.8));
    }
    float coverage = (u_hull == 1) ? sat(flowFoam) : sat(whitecaps + foamSum + wake.w + flowFoam);

#ifdef USE_SHORE
    float foamFootprint = owlFoamFootprint(dFdx(v_lag), dFdy(v_lag));
    WaterFoam fl = WaterFoam(0.0, 1.0, 0.0);
    float bubbles = 0.0;
    bool owlShore = false;
    if (shoreActive) {
        // Negative depth belongs to the retained run-up sheet. Use waterline depth on that sheet.
        float swashDensity = clamp(owlSwashFoamDensity(v_lag, max(v_shore.x, 0.0), u_time,
                                                     OWL_WAVE_HS, shoreSurfHeight(u_roughness)), 0.0, 1.0);
        swashDensity *= shoreWeight;
        WaterSurf foamSurf = surf;
        float shelf = smoothstep(0.8, 1.15, seaDepth);
        if (shelf > 0.0 && surf.breaking > 0.001) {
            // A fixed shoreward texture axis avoids combing the foam around bends in the crest.
            foamSurf.dir = normalize(mix(surf.dir, vec2(-1.0, 0.0), shelf));
            if (surf.phase > 0.94 && surf.phase < 1.0) {
                // Reuse OWL's lace thickness noise to roughen the leading edge without moving the wave.
                float front = smoothstep(0.94, 0.965, surf.phase) * (1.0 - smoothstep(0.989, 1.0, surf.phase));
                float lace = waterNoise(v_lag * 0.7 + 7.0) - 0.5;
                float offset = 0.035 * lace + 0.75 * (surf.phase - 0.98);
                foamSurf.phase = min(surf.phase + shelf * front * offset, 1.0);
            }
        }
        float surfDensity = waterSurfFoamDensity(foamSurf);
        owlShore = max(swashDensity, surfDensity) > 0.0;
        if (owlShore) {
            // Mariana supplies the background crest and wake state in place of OWL's FFT foam texture.
            float background = clamp(max(swashDensity, max(whitecaps, max(wake.w, movingFoam))), 0.0, 1.0);
            fl = owlShoreFoam(v_lag, foamSurf, surfDensity, background, foamFootprint);
            bubbles = max(background, surfDensity);
        }
    }
    vec3 foamNormal = waterBumpNormal(N, dFdx(v_world), dFdy(v_world), dFdx(fl.height), dFdy(fl.height));
    bool needsBase = !(owlShore && shoreWeight == 1.0);
#else
    const bool needsBase = true;
#endif

    // Legacy foam still gates SSR on fully OWL-shaded pixels.
    bool needsReflection = needsBase || u_reflectionSteps > 0;
    float foam = 0.0;
    if (needsReflection && u_hull == 1) {
        foam = coverage * smoothstep(0.25, 0.70, noise(v_lag * 90.0 - u_time * 2.0));
    } else if (needsReflection && coverage > 0.01) {
        vec2 fuv = v_lag * 0.09;
        float lod1 = max(log2(footprint * 0.09 * 512.0), 0.0);
        vec4 p1 = textureLod(u_foamPattern, fuv, lod1);
        vec2 r2 = vec2(fuv.x * 0.8 - fuv.y * 0.6, fuv.x * 0.6 + fuv.y * 0.8);
        vec4 p2 = textureLod(u_foamPattern, r2 * 2.37 + vec2(0.31, 0.77), lod1 + 1.245);
        // SurfFoamLace channels: R = hole distance (0 on strand), G = bubbles, B = mottling.
        float pattern = (1.0 - p1.r) * 0.45 + p1.b * 0.25 + (1.0 - p2.r) * 0.20 + p2.b * 0.10;
        float thresh = 1.05 - coverage * 1.1;
        float soft = 0.06 + footprint * 0.1;
        float detail = smoothstep(thresh - soft, thresh + soft, pattern) * (p1.g * 0.25 + 0.8);
        float far = smoothstep(0.15, 1.2, footprint);
        foam = mix(detail, coverage * 0.85, far);
    }

    float NdV = max(dot(N, V), 0.0001), F = fresnel(NdV, 1.333);
    if (retro) F = mix(F, 0.82, 0.68);
    if (u_hull == 1) F = mix(F, 1.0, 0.08);
    float mss = 0.003 + u_windSpeed * 0.00512, unresolved = sat(log2(110.0 / (PI / footprint)) / 9.0);
    vec3 skyRefl = vec3(0.0), refl = vec3(0.0);
    if (needsReflection) {
        vec3 Rraw = reflect(-V, N);
        vec3 R = normalize(vec3(Rraw.x, max(Rraw.y, 0.004) + sqrt(mss * unresolved) * 1.3 * (1.0 - max(Rraw.y, 0.0)), Rraw.z));
#ifdef USE_SHORE
        float horizonOcc = shoreActive
            ? max(smoothstep(-0.12, 0.08, Rraw.y), smoothstep(0.25, 0.06, swash.thickness))
            : smoothstep(-0.12, 0.08, Rraw.y);
#else
        float horizonOcc = smoothstep(-0.12, 0.08, Rraw.y);
#endif
        skyRefl = sky(R);
        refl = skyRefl;
        if (horizonOcc < 1.0)
            refl = mix(sky(vec3(R.x, 0.01, R.z)) * 0.35, skyRefl, horizonOcc);

        // Guarded 24-step SSR: skip completely on opaque foam or thin swash.
        if (Rraw.y < 0.45 && F > 0.05 && foam < 0.85 && coverage < 0.85
#ifdef USE_SHORE
            && fl.cover < 0.85
#endif
            && seaDepth >= 0.35) {
            float prev = 0.0;
            for (int i = 0; i < 24; i++) {
                if (i >= u_reflectionSteps) break;
                float len = 0.3 * pow(1.25, float(i));
                vec3 q = v_world + Rraw * len;
                vec2 suv = screenAt(q);
                if (any(lessThan(suv, vec2(0.005))) || any(greaterThan(suv, vec2(0.995)))) break;
                float sdep = texture(u_sceneDepth, suv).r;
                vec3 hit = worldAt(suv, sdep);
                float delta = length(q - u_cameraPosition) - length(hit - u_cameraPosition);
                if (sdep < 0.99999 && delta > 0.0 && delta < max(0.5, len * 0.12) && prev < 0.0 && hit.y > -0.15) {
                    float edge = smoothstep(0.0, 0.10, min(min(suv.x, suv.y), min(1.0 - suv.x, 1.0 - suv.y)));
                    refl = mix(refl, pow(texture(u_sceneColor, suv).rgb, vec3(2.2)) * 1.6, edge);
                    break;
                }
                prev = delta;
            }
        }
    }

    float warmth = 1.0 - sin(0.055 + u_dayProgress * (PI - 0.11));
    vec3 sun = (mix(vec3(3.2, 3.0, 2.7), vec3(3.2, 1.75, 0.9), warmth) * (1.0 - u_storm * 0.94) + vec3(0.8, 1.0, 1.2) * u_lightning) * waterShadow(v_world);
    vec2 uv = gl_FragCoord.xy / u_resolution;
    float dep = texture(u_sceneDepth, uv).r;
    vec3 ground = worldAt(uv, dep);
    float sceneDepthV = (dep < 0.99999) ? max(v_world.y - ground.y, 0.0) : 500.0;
    vec3 amb = u_skyIrradiance;
    vec3 rawScene = pow(texture(u_sceneColor, uv).rgb, vec3(2.2));
    vec2 cf = vec2(1.0), cb = vec2(1.0);
    if (u_causticsEnabled != 0) {
        vec3 flatT = refract(-L, vec3(0.0, 1.0, 0.0), 1.0 / 1.333);
        vec2 cauPos = ground.xz - flatT.xz / max(-flatT.y, 0.15) * sceneDepthV;
        vec2 fineUV = cauPos / 7.1, broadUV = cauPos / 33.3;
        // Compute gradients before the material branch and double them for the original +1 mip bias.
        vec2 fineDx = dFdx(fineUV) * 2.0, fineDy = dFdy(fineUV) * 2.0;
        vec2 broadDx = dFdx(broadUV) * 2.0, broadDy = dFdy(broadUV) * 2.0;
        if (needsBase) {
            cf = textureGrad(u_caustics, vec3(fineUV, 0.0), fineDx, fineDy).xy;
            cb = textureGrad(u_caustics, vec3(broadUV, 1.0), broadDx, broadDy).xy;
        }
    }

    vec3 litFoam = vec3(0.0), water = vec3(0.0);
    if (needsBase) {
        float alpha2 = 0.035 * 0.035 + mss * 2.0 * unresolved * rough * rough + foam * 0.2;
        vec3 H = normalize(V + L);
        float NdL = max(dot(N, L), 0.0), NdH = max(dot(N, H), 0.0), den = NdH * NdH * (alpha2 - 1.0) + 1.0;
        float D = alpha2 / (PI * den * den);
        float visibility = 0.5 / max(NdL * sqrt(NdV * NdV * (1.0 - alpha2) + alpha2) + NdV * sqrt(NdL * NdL * (1.0 - alpha2) + alpha2), 0.0001);
        vec3 sunSpec = sun * min(D * visibility * fresnel(max(dot(V, H), 0.0), 1.333) * NdL, 400.0);

        vec3 Tv = refract(-V, N, 1.0 / 1.333);
        Tv.y = min(Tv.y, -0.08);
        Tv = normalize(Tv);

#ifdef USE_SHORE
        // Fade the optical shelf before the depth texture ends. Preserve any closer geometry.
        float shelfWeight = shoreActive ? shoreWeight * (1.0 - smoothstep(5.0, 22.0, seaDepth)) : 0.0;
        float shelfDepth = max(v_world.y - v_shore.z, 0.0);
        float effDepth = shelfWeight > 0.0 ? min(sceneDepthV, mix(max(80.0, shelfDepth), shelfDepth, shelfWeight)) : sceneDepthV;
#else
        float effDepth = sceneDepthV;
#endif
        float path = min(effDepth / max(-Tv.y, 0.15), 500.0);

        vec3 scene = (u_hull == 1 || sceneDepthV <= 0.02) ? rawScene : vec3(0.0);
        if (effDepth < 36.0 && dep < 0.99999 && ground.y < v_world.y - 0.02) {
            vec2 ruv = screenAt(v_world + Tv * min(effDepth / max(-Tv.y, 0.15), 80.0));
            // The captured scene buffers have a single, nearest-filtered level.
            float rd = textureLod(u_sceneDepth, clamp(ruv, 0.001, 0.999), 0.0).r;
            vec3 rg = worldAt(ruv, rd);
            if (rd < 0.99999 && rg.y < v_world.y - 0.02 && all(greaterThan(ruv, vec2(0.0))) && all(lessThan(ruv, vec2(1.0))))
                scene = pow(textureLod(u_sceneColor, ruv, 0.0).rgb, vec3(2.2));
            else
                scene = rawScene;
            scene *= smoothstep(36.0, 20.0, effDepth);
        }

        vec3 sigA = vec3(0.42, 0.075, 0.035) * (u_hull == 1 ? 0.45 : 1.0);
        vec3 sigS = vec3(0.012, 0.018, 0.024) + coverage * 0.03;
        vec3 sigT = sigA + sigS;

        // Sunlight enters through the wave's own surface: a steep face turned to a low sun takes most of
        // it in (a flat surface would reflect nearly all of it and leave the face black at dusk). Faces
        // turned away fall back to the flat sea's entry.
        vec3 baseNormal = vec3(0.0, 1.0, 0.0);
#ifdef USE_SHORE
        if (shoreActive) baseNormal = normalize(vec3(-surf.grad.x, 1.0, -surf.grad.y));
#endif
        vec3 nIn = normalize(mix(vec3(0.0, 1.0, 0.0), baseNormal, smoothstep(0.02, 0.25, dot(baseNormal, L))));
        vec3 Ls = -refract(-L, nIn, 1.0 / 1.333);
        float muS = max(Ls.y, 0.1), muV = max(-Tv.y, 0.15), cosPh = dot(Tv, Ls), g = 0.86;
        float phase = (1.0 - g * g) / (4.0 * PI * pow(max(1.0 + g * g - 2.0 * g * cosPh, 0.0001), 1.5)) * 0.7 + 0.3 / (4.0 * PI);
        vec3 bb = sigS * 0.035;
        vec3 albedo = bb * 1.32 / (sigA + bb);
        vec3 kSun = sigT * (1.0 + muV / muS), kAmb = sigT * (1.0 + muV / 0.75);
        vec3 sunIn = sun * (1.0 - fresnel(max(dot(nIn, L), 0.02), 1.333));
        vec3 inSun = sunIn * (sigS * phase + albedo * sigT / PI) * (1.0 - exp(-kSun * path)) / kSun;
        vec3 inAmb = amb * (sigS * 0.25 + albedo * sigT) * (1.0 - exp(-kAmb * path)) / kAmb;

        float back = pow(sat(dot(normalize(V.xz + vec2(0.00001)), -normalize(L.xz + vec2(0.00001))) * 0.6 + 0.4), 2.5);
        float crest = sat((v_world.y + 0.13) * 0.9 + 0.1) * (sat((1.0 - N.y) * 4.0) + 0.25);
        vec3 sss = sun * vec3(0.12, 0.55, 0.45) * 0.06 * back * crest * smoothstep(0.0, 0.25, L.y);

        if (u_causticsEnabled != 0) {
            float cau = mix(cf.x, cf.y, sat((effDepth - 1.2) / 2.8)) * mix(cb.x, cb.y, sat((effDepth - 3.0) / 6.0));
            float cauAtt = (u_hull == 1) ? 1.0 :
#ifdef USE_SHORE
                (shoreActive ? shoreAttenuate(3, max(seaDepth, 0.0)) : 1.0);
#else
                1.0;
#endif
            scene *= max(0.1, 1.0 + (cau - 1.0) * 0.7 * (1.0 - u_storm) * (1.0 - coverage) * exp(-effDepth * 0.08) * smoothstep(1.2, 3.0, effDepth) * cauAtt);
        }

        float lipShade = 1.0;
        float skyRim = 0.0;
#ifdef USE_SHORE
        if (shoreActive) {
            lipShade = 1.0 - 0.3 * swash.lipW;
            skyRim = swash.skyRim;
        }
#endif
        float scenePath = min(sceneDepthV / max(-Tv.y, 0.15), 500.0);
        float transPath = max(path, scenePath);
        // Churn around the submerged canopy and cockpit obscures them below the overturned hull.
        if (u_capsize > 0.0 && sceneDepthV > 0.02) {
            vec3 local = (u_inverseHullTransform * vec4(ground, 1.0)).xyz;
            float boat = (1.0 - smoothstep(4.1, 4.8, abs(local.x)))
                       * (1.0 - smoothstep(6.0, 6.6, abs(local.z)));
            scene *= exp(-5.0 * sceneDepthV * u_capsize * boat * smoothstep(0.48, 1.2, local.y));
        }
        vec3 transmitted = scene * exp(-sigT * transPath) * lipShade + inSun + inAmb + sss;

        vec3 foamCol = (sun * (mix(max(L.y, 0.0), NdL, smoothstep(0.05, 0.35, effDepth)) * 0.75 + 0.25) / PI + amb * 0.95) * 0.85;

        vec3 waterLinear = mix(transmitted, refl, F) + sunSpec + skyRefl * (0.22 * skyRim);
        litFoam = tone(foamCol + sunSpec * 0.05 * smoothstep(0.05, 0.35, effDepth));
        water = mix(tone(waterLinear), litFoam, sat(foam));
    }

#ifdef USE_SHORE
    if (owlShore) {
        // OWL bends the scene lookup in view space and rejects samples in front of the water.
        float dist = length(u_cameraPosition - v_world);
        float surfaceZ = (u_projectionView * vec4(v_world, 1.0)).w;
        float sceneZ = (u_projectionView * vec4(ground, 1.0)).w;
        float thick0 = max(sceneZ - surfaceZ, 0.0) * dist / surfaceZ;
        mat4 rows = transpose(u_projectionView);
        vec3 normalXZ = vec3(N.x, 0.0, N.z);
        vec2 bend = vec2(dot(normalize(rows[0].xyz), normalXZ), dot(normalize(rows[1].xyz), normalXZ));
        vec2 refrUV = uv + bend * (0.25 * min(thick0, 4.0) / max(dist, 1.0));
        vec3 refrGround = worldAt(refrUV, texture(u_sceneDepth, refrUV).r);
        float refrZ = (u_projectionView * vec4(refrGround, 1.0)).w;
        vec3 refraction = rawScene;
        if (refrZ < surfaceZ)
            refrZ = sceneZ;
        else
            refraction = pow(texture(u_sceneColor, refrUV).rgb, vec3(2.2));
        float thickness = max(refrZ - surfaceZ, 0.0) * dist / surfaceZ;
        float lostVar = mss * 2.0 * unresolved * rough * rough;
        float sigma = sqrt(waterAlpha2(owlShoreMaterial().roughness, lostVar));
        vec3 owlReflection = u_reflectionSteps > 0 ? refl : sky(waterReflectDir(N, V, sigma));
        vec3 shore = owlShoreShade(N, foamNormal, V, L, sun, amb, owlReflection, refraction, thickness,
                                   v_shoreWaveHeight, fl, bubbles, lostVar, v_lag, foamFootprint, u_time);
        vec3 shoreWater = tone(shore);
        water = needsBase ? mix(water, shoreWater, shoreWeight) : shoreWater;
    }
#endif

    float distanceV = length(v_world.xz - u_cameraPosition.xz);
    // Clouds have zero coverage on the horizontal fog ray.
    vec3 horizonRay = normalize(vec3(v_world.x - u_cameraPosition.x, 0.00001, v_world.z - u_cameraPosition.z));
    vec3 horizon = max(atmosphereDirection(horizonRay, false), vec3(0.0));
    float fog = 1.0 - exp(-distanceV * (mix(0.0016, 0.0145, u_storm * u_storm) + u_fogAmount * 0.14));
    if (retro) fog = 1.0 - exp(-distanceV * (mix(0.0051, 0.017, u_storm * u_storm) + u_fogAmount * 0.14));
    water = mix(water, horizon, fog);
    water = mix(water, water * vec3(1.08, 1.025, 0.89), u_heat * (1.0 - u_storm) * 0.5);
    vec3 color = water + vec3(0.25, 0.33, 0.39) * u_lightning;
    if (u_hull == 0 && u_fishingSplashCount > 0)
        color = mix(color, max(litFoam, vec3(0.63, 0.72, 0.74)), fishingFoam(v_world.xz));
    if (retro) color = mix(color, color * vec3(1.08, 1.025, 0.89), 0.24);

#ifdef USE_SHORE
    if (shoreActive) {
        // Zero-discard meniscus edge feathering + MSAA-safe analytic 15 cm contact shadow.
        if (swash.edgeAA < 1.0 && dep < 0.99999 && seaDepth < 0.45) {
            vec3 sandC = pow(rawScene * (1.0 - 0.3 * swash.contactShadow), vec3(1.0 / 2.2));
            color = mix(sandC, color, swash.edgeAA);
        }
    } else if (u_hull == 0 && sceneDepthV < 0.02) {
        vec3 baseSand = mix(pow(rawScene, vec3(1.0 / 2.2)), litFoam, sat(foam));
        color = mix(baseSand, color, smoothstep(0.0, 0.02, sceneDepthV));
    }
#else
    if (u_hull == 0 && sceneDepthV < 0.02) {
        vec3 baseSand = mix(pow(rawScene, vec3(1.0 / 2.2)), litFoam, sat(foam));
        color = mix(baseSand, color, smoothstep(0.0, 0.02, sceneDepthV));
    }
#endif

    fragColor = vec4(color, 1.0);
}
