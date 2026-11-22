#version 430
// Tidewater WaterMaterial / WaterSurface adaptation (MIT © 2026 DRG Software Solutions LLC).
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
uniform int u_hull;
uniform vec2 u_resolution;
uniform vec3 u_wave;
uniform int u_flowCount;
uniform vec4 u_flowImpacts[8];
uniform sampler2D u_wake;
uniform sampler2DArray u_caustics;
uniform int u_reflectionSteps, u_causticsEnabled;
// High-tier sun shadow on the surface; x = 0 means lit (see SunShadow).
uniform vec4 u_shadowParams;
uniform mat4 u_shadowMatrix;
uniform sampler2DShadow u_shadowMap;
// ShoreSim & quality tier uniforms (must precede the surf.glsl include).
uniform sampler2D u_shoreSim;
uniform vec4 u_shoreSimBounds;
uniform float u_shoreSimEnabled;
uniform float u_effectsTier;

in vec3 v_world;
in vec2 v_lag;
in float v_foam;
in vec3 v_surfaceNormal;
#ifdef USE_SHORE
in vec3 v_shoreN;
in vec4 v_shoreData;  // x = foam, y = face, z = roller, w = seaDepth
in vec3 v_shoreExtra; // x = waveH, y = thick, z = groundH
#endif

out vec4 fragColor;

const float PI = 3.14159265359;
const float sizes[4] = float[4](733.0, 157.0, 33.3, 7.1);

#ifdef USE_SHORE
#include coast.glsl
#include surf.glsl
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

float hazard(vec2 p) {
    float q = p.x * (u_wave.y < 0.0 ? -1.0 : 1.0) - (9.0 - u_wave.x * 9.0);
    return (exp(-pow((q - 0.15) / 1.8, 2.0)) * 2.3 + exp(-pow((q + 1.0) / 3.4, 2.0)) * 0.45)
         * (0.45 + u_wave.x * 0.85) * (1.0 - smoothstep(9.0, 13.0, abs(p.y + 1.0)))
         * smoothstep(0.0, 0.12, u_wave.x) * u_wave.z;
}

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

float fresnel(float c, float eta) {
    c = sat(c);
    float g2 = eta * eta - 1.0 + c * c;
    if (g2 < 0.0) return 1.0;
    float g = sqrt(g2), a = (g - c) / (g + c), b = (c * (g + c) - 1.0) / (c * (g - c) + 1.0);
    return 0.5 * a * a * (b * b + 1.0);
}

#include atmosphere.glsl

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
    vec3 V = normalize(u_cameraPosition - v_world), L = u_sunDirection;
    float footprint = max(length(fwidth(v_lag)), 0.0001);
#ifdef USE_SHORE
    // capped: on the compressed bore front a triangle spans crest to toe, and its (per-triangle) slope
    // would feather sand through the middle of the water in flat facets
    float thickDeriv = min(fwidth(v_shoreExtra.y), 0.008);
#endif

    vec2 wind = vec2(0.9063, 0.4226), p = v_lag - wind * u_time * u_windSpeed * 0.7;
    float gust = sat((fbm(p / 155.0) * 0.62 + fbm(p / 46.0 + u_time * 0.0009) * 0.38 - 0.5) * 2.4 + 0.5);
    float across = dot(v_lag, vec2(-wind.y, wind.x)) + (noise(p / 50.0) - 0.5) * 26.0;
    float slick = smoothstep(0.64, 0.76, noise(vec2(dot(v_lag, wind) / 275.0, across / 17.5))) * (1.0 - gust * 0.8) * (1.0 - u_storm);
    float streak = smoothstep(0.68, 0.82, noise(vec2(dot(v_lag, wind) / 95.0, across / 2.75))) * u_storm * 0.3;
    float rough = mix(0.5, 1.5, gust) * (1.0 - slick * 0.8) * (1.0 - streak * 1.5);

#ifdef USE_SHORE
    bool shoreActive = (u_hull == 0 && u_shoreEnabled > 0.5);
    float seaDepth = shoreActive ? v_shoreData.w : 500.0;
    float face = shoreActive ? sat(v_shoreData.y) : 0.0;
    float roller = shoreActive ? v_shoreData.z : 0.0;
    float shoreFoam = shoreActive ? v_shoreData.x : 0.0;

    ShoreSwashEdge swash;
    swash.thickness = v_shoreExtra.y;
    swash.frontD = 1e3;
    swash.tau = 0.0;
    swash.runup = 0.0;
    swash.edgeFoam = 0.0;
    swash.lipW = 0.0;
    swash.meniscusTilt = vec2(0.0);
    swash.skyRim = 0.0;
    swash.edgeAA = 1.0;
    swash.contactShadow = 0.0;
    if (shoreActive && seaDepth < 0.45) {
        swash = shoreSwashEdge(v_world.xz, v_world.y, v_shoreExtra.y, seaDepth, u_time, u_roughness, thickDeriv);
    }
    shoreFoam += swash.edgeFoam;

    vec4 simState = shoreActive ? shoreSimSample(v_world.xz) : vec4(0.0);
    // Keep depth-averaged ShoreSim foam mostly off the glassy concave plunging face.
    float simFoam = simState.r * (1.0 - face * 0.72);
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
    if (u_hull == 0 && u_wave.z >= 0.001) {
        hazardH = hazard(v_world.xz);
        slopes += vec2(hazard(v_world.xz + vec2(0.12, 0.0)) - hazard(v_world.xz - vec2(0.12, 0.0)),
                       hazard(v_world.xz + vec2(0.0, 0.12)) - hazard(v_world.xz - vec2(0.0, 0.12))) / 0.24;
    }

    vec3 baseNormal = vec3(0.0, 1.0, 0.0);
    vec3 N;
#ifdef USE_SHORE
    if (shoreActive) {
        // Reoriented Normal Mapping (RNM): rotate FFT capillary/chop normal onto vertex shore normal.
        vec3 sn = clamp(v_shoreN, vec3(-1.0), vec3(1.0)) + vec3(0.0, 1e-3, 0.0);
        vec3 Ns0 = sn / max(length(sn), 1e-4);
        vec3 Ns = normalize(vec3(Ns0.x, max(Ns0.y, 0.12), Ns0.z));
        baseNormal = Ns;
        vec3 nd = normalize(vec3(-slopes.x, 1.0, -slopes.y));
        vec3 tq = Ns + vec3(0.0, 1.0, 0.0);
        vec3 uq = vec3(slopes.x, 1.0, slopes.y) * nd.y;
        N = normalize(tq * (dot(tq, uq) / tq.y) - uq);
    } else {
        N = normalize(vec3(-slopes.x, 1.0, -slopes.y));
    }
#else
    N = normalize(vec3(-slopes.x, 1.0, -slopes.y));
#endif

    if (u_hull == 1) {
        vec3 up = normalize(mat3(u_hullTransform) * vec3(0.0, 1.0, 0.0));
        vec3 geometric = normalize(v_surfaceNormal);
        if (dot(geometric, up) < 0.0) geometric = -geometric;
        N = normalize(geometric + mat3(u_hullTransform) * vec3(-slopes.x, 0.0, -slopes.y));
    }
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
    float aeration = 0.0;
#ifdef USE_SHORE
    if (shoreActive) {
        foamSum += simFoam + shoreFoam * 0.55;
        aeration = sat((shoreFoam * 1.2 + simFoam * 0.7) * (1.0 - face) * smoothstep(-0.1, 0.3, seaDepth));
    }
#endif
    float flowFoam = 0.0;
    for (int i = 0; i < u_flowCount; i++) {
        float distFlow = length((u_hull == 1 ? v_lag : v_world.xz) - u_flowImpacts[i].xy);
        flowFoam += u_flowImpacts[i].z * exp(-distFlow * distFlow / 0.014)
                  * (0.65 + 0.35 * noise((u_hull == 1 ? v_lag : v_world.xz) * 55.0 - u_time * 1.8));
    }
    float coverage = (u_hull == 1) ? sat(flowFoam) : sat(whitecaps + foamSum + wake.w + flowFoam);

    float foam = 0.0;
    float bubbles = 0.0;
    if (u_hull == 1) {
        foam = coverage * smoothstep(0.25, 0.70, noise(v_lag * 90.0 - u_time * 2.0));
    } else if (coverage > 0.01) {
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
        bubbles = p1.g;
    }

#ifdef USE_SHORE
    SurfFoamInfo foamInfo;
    foamInfo.foam = foam;
    foamInfo.density = 0.0;
    foamInfo.height = 0.0;
    foamInfo.surf = 0.0;
    foamInfo.ww = 0.0;
    foamInfo.relief = 0.0;
    foamInfo.selfShadow = 1.0;
    foamInfo.cavity = 0.0;
    foamInfo.reliefPat = 0.0;
    foamInfo.reliefK = 0.0;
    foamInfo.thinPat = 0.0;
    foamInfo.thinK = 0.0;
    foamInfo.bubPat = 0.0;
    foamInfo.bubK = 0.0;
    if (shoreActive) {
        SurfFoamArgs fa;
        fa.coverage = coverage;
        fa.foam = foam;
        fa.footprint = footprint;
        fa.depth = seaDepth;
        fa.bubbles = bubbles;
        fa.lagXZ = v_lag;
        fa.normal = N;
        fa.baseNormal = baseNormal;
        fa.fresh = shoreFoam;
        fa.sim = simFoam;
        fa.simState = simState;
        fa.roller = roller;
        fa.P = v_world;
        foamInfo = surfFoamShading(fa, L);
        foam = foamInfo.foam;
    }
#endif

    float NdV = max(dot(N, V), 0.0001), F = fresnel(NdV, 1.333);
    float mss = 0.003 + u_windSpeed * 0.00512, unresolved = sat(log2(110.0 / (PI / footprint)) / 9.0);
    float alpha2 = 0.035 * 0.035 + mss * 2.0 * unresolved * rough * rough + foam * 0.2 + aeration * 0.03;
    vec3 Rraw = reflect(-V, N);
    vec3 R = normalize(vec3(Rraw.x, max(Rraw.y, 0.004) + sqrt(mss * unresolved) * 1.3 * (1.0 - max(Rraw.y, 0.0)), Rraw.z));
#ifdef USE_SHORE
    float horizonOcc = shoreActive
        ? max(smoothstep(-0.12, 0.08, Rraw.y), smoothstep(0.25, 0.06, swash.thickness))
        : smoothstep(-0.12, 0.08, Rraw.y);
#else
    float horizonOcc = smoothstep(-0.12, 0.08, Rraw.y);
#endif
    vec3 skyRefl = sky(R);
    vec3 refl = mix(sky(vec3(R.x, 0.01, R.z)) * 0.35, skyRefl, horizonOcc);

    // Guarded 24-step SSR: skip completely on opaque foam or thin swash.
    if (Rraw.y < 0.45 && F > 0.05 && foam < 0.85 && coverage < 0.85 && seaDepth >= 0.35) {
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

    vec3 H = normalize(V + L);
    float NdL = max(dot(N, L), 0.0), NdH = max(dot(N, H), 0.0), den = NdH * NdH * (alpha2 - 1.0) + 1.0;
    float D = alpha2 / (PI * den * den);
    float visibility = 0.5 / max(NdL * sqrt(NdV * NdV * (1.0 - alpha2) + alpha2) + NdV * sqrt(NdL * NdL * (1.0 - alpha2) + alpha2), 0.0001);
    float warmth = 1.0 - sin(0.055 + u_dayProgress * (PI - 0.11));
    vec3 sun = (mix(vec3(3.2, 3.0, 2.7), vec3(3.2, 1.75, 0.9), warmth) * (1.0 - u_storm * 0.94) + vec3(0.8, 1.0, 1.2) * u_lightning) * waterShadow(v_world);
    vec3 sunSpec = sun * min(D * visibility * fresnel(max(dot(V, H), 0.0), 1.333) * NdL, 400.0);

    vec3 Tv = refract(-V, N, 1.0 / 1.333);
    Tv.y = min(Tv.y, -0.08);
    Tv = normalize(Tv);
    vec2 uv = gl_FragCoord.xy / u_resolution;
    float dep = texture(u_sceneDepth, uv).r;
    vec3 ground = worldAt(uv, dep);
    float sceneDepthV = (dep < 0.99999) ? max(v_world.y - ground.y, 0.0) : 500.0;
#ifdef USE_SHORE
    // Surf seabed fix: clamp surf-zone optical depth to the Tidewater shelf while respecting closer hulls/rocks.
    float effDepth = shoreActive ? min(sceneDepthV, max(v_world.y - v_shoreExtra.z, 0.0)) : sceneDepthV;
#else
    float effDepth = sceneDepthV;
#endif
    float path = min(effDepth / max(-Tv.y, 0.15), 500.0);

    vec3 amb = u_skyIrradiance;
    vec3 rawScene = pow(texture(u_sceneColor, uv).rgb, vec3(2.2));
    vec3 scene = (u_hull == 1 || sceneDepthV <= 0.02) ? rawScene : vec3(0.0);
    if (effDepth < 36.0 && dep < 0.99999 && ground.y < v_world.y - 0.02) {
        vec2 ruv = screenAt(v_world + Tv * min(effDepth / max(-Tv.y, 0.15), 80.0));
        float rd = texture(u_sceneDepth, clamp(ruv, 0.001, 0.999)).r;
        vec3 rg = worldAt(ruv, rd);
        if (rd < 0.99999 && rg.y < v_world.y - 0.02 && all(greaterThan(ruv, vec2(0.0))) && all(lessThan(ruv, vec2(1.0))))
            scene = pow(texture(u_sceneColor, ruv).rgb, vec3(2.2));
        else
            scene = rawScene;
        scene *= smoothstep(36.0, 20.0, effDepth);
    }

    bool thruCrest = false;
#ifdef USE_SHORE
    // Guarded shoreCrestPath: smoothly blended translucent backlit glow through thin curling crests.
    if (shoreActive && face > 0.04 && foam < 0.85 && seaDepth < 8.0) {
        int crestSteps = (u_effectsTier >= 1.5) ? 3 : ((u_effectsTier >= 0.5) ? 2 : 1);
        float crestT = shoreCrestPath(v_world, Tv, v_lag, u_time, u_roughness, crestSteps);
        if (crestT < path) {
            float crestW = smoothstep(0.04, 0.28, face) * (1.0 - smoothstep(0.55, 0.85, foam))
                         * smoothstep(path, path * 0.7, crestT);
            path = mix(path, crestT, crestW);
            vec3 crestSky = sky(normalize(vec3(Tv.x, max(abs(Tv.y), 0.03), Tv.z)));
            scene = mix(scene, crestSky, crestW);
            thruCrest = crestW > 0.5;
        }
    }
#endif

    vec3 sigA = vec3(0.42, 0.075, 0.035) * (u_hull == 1 ? 0.45 : 1.0);
    vec3 sigS = vec3(0.012, 0.018, 0.024) + coverage * 0.03;
#ifdef USE_SHORE
    if (shoreActive) {
        float sandK = sat(simState.r * 2.5) * 1.8 + 0.45;
        ShoreMedium surfMed = shoreSurfMedium(v_world.xz, effDepth);
        sigA += surfMed.absorb * sandK;
        sigS += surfMed.scatter * sandK + aeration * 1.6;
    }
#endif
    vec3 sigT = sigA + sigS;

    // Sunlight enters through the wave's own surface: a steep face turned to a low sun takes most of
    // it in (a flat surface would reflect nearly all of it and leave the face black at dusk). Faces
    // turned away fall back to the flat sea's entry.
    vec3 nIn = normalize(mix(vec3(0.0, 1.0, 0.0), baseNormal, smoothstep(0.02, 0.25, dot(baseNormal, L))));
    vec3 Ls = -refract(-L, nIn, 1.0 / 1.333);
    float muS = max(Ls.y, 0.1), muV = max(-Tv.y, 0.15), cosPh = dot(Tv, Ls), g = 0.86;
    float phase = (1.0 - g * g) / (4.0 * PI * pow(max(1.0 + g * g - 2.0 * g * cosPh, 0.0001), 1.5)) * 0.7 + 0.3 / (4.0 * PI);
    vec3 bb = sigS * mix(0.035, 0.06, sat(aeration * 2.0));
    vec3 albedo = bb * 1.32 / (sigA + bb);
    vec3 kSun = sigT * (1.0 + muV / muS), kAmb = sigT * (1.0 + muV / 0.75);
    vec3 sunIn = sun * (1.0 - fresnel(max(dot(nIn, L), 0.02), 1.333));
    vec3 inSun = sunIn * (sigS * phase + albedo * sigT / PI) * (1.0 - exp(-kSun * path)) / kSun;
    vec3 inAmb = amb * (sigS * 0.25 + albedo * sigT) * (1.0 - exp(-kAmb * path)) / kAmb;

    float back = pow(sat(dot(normalize(V.xz + vec2(0.00001)), -normalize(L.xz + vec2(0.00001))) * 0.6 + 0.4), 2.5);
    float crest = sat((v_world.y + 0.13) * 0.9 + 0.1) * (sat((1.0 - N.y) * 4.0) + 0.25);
    vec3 sss = sun * vec3(0.12, 0.55, 0.45) * 0.06 * back * crest * smoothstep(0.0, 0.25, L.y);

    if (!thruCrest) {
        vec3 flatT = refract(-L, vec3(0.0, 1.0, 0.0), 1.0 / 1.333);
        vec2 cauPos = ground.xz - flatT.xz / max(-flatT.y, 0.15) * sceneDepthV;
        vec2 cf = texture(u_caustics, vec3(cauPos / 7.1, 0.0), 1.0).xy;
        vec2 cb = texture(u_caustics, vec3(cauPos / 33.3, 1.0), 1.0).xy;
        float cau = (u_causticsEnabled == 0) ? 1.0 : mix(cf.x, cf.y, sat((effDepth - 1.2) / 2.8)) * mix(cb.x, cb.y, sat((effDepth - 3.0) / 6.0));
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
    float transPath = thruCrest ? path : max(path, scenePath);
    vec3 transmitted = scene * exp(-sigT * transPath) * lipShade + inSun + inAmb + sss;

#ifdef USE_SHORE
    vec3 foamCol = shoreActive
        ? surfFoamLight(foamInfo, N, L, V, sun, amb, v_world)
        : (sun * (mix(max(L.y, 0.0), NdL, smoothstep(0.05, 0.35, effDepth)) * 0.75 + 0.25) / PI + amb * 0.95) * 0.85;
#else
    vec3 foamCol = (sun * (mix(max(L.y, 0.0), NdL, smoothstep(0.05, 0.35, effDepth)) * 0.75 + 0.25) / PI + amb * 0.95) * 0.85;
#endif

    vec3 waterLinear = mix(transmitted, refl, F) + sunSpec + skyRefl * (0.22 * skyRim);
    vec3 litFoam = tone(foamCol + sunSpec * 0.05 * smoothstep(0.05, 0.35, effDepth));
    vec3 water = mix(tone(waterLinear), litFoam, sat(foam));

    float distanceV = length(v_world.xz - u_cameraPosition.xz);
    vec3 horizon = pow(sky(normalize(vec3(v_world.x - u_cameraPosition.x, 0.00001, v_world.z - u_cameraPosition.z))) / 1.6, vec3(1.0 / 2.2));
    float fog = 1.0 - exp(-distanceV * (mix(0.0016, 0.0145, u_storm * u_storm) + u_fogAmount * 0.14));
    water = mix(water, horizon, fog);
    water = mix(water, water * vec3(1.08, 1.025, 0.89), u_heat * (1.0 - u_storm) * 0.5);
    vec3 color = water + vec3(0.25, 0.33, 0.39) * u_lightning;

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
