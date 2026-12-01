// Tidewater ShoreWaves / WaterSurface / WaterMaterial coastal wave library (GLSL 430).
// Self-contained: compiles cleanly in vertex, fragment, AND compute shaders (no dFdx/dFdy/fwidth).
// Adapted from dgreenheck/tidewater (MIT (c) 2026 DRG Software Solutions LLC).
//
// Shared depth field, swell arrival and run-up for the village water and ShoreSim.
uniform sampler2D u_shoreField;
uniform sampler2D u_terrainTex;
uniform vec4 u_shoreFieldBounds; // (x0, z0, 1/sx, 1/sz)
uniform float u_seaLevel;        // -0.13
uniform float u_shoreEnabled;    // 1.0 ashore, 0.0 open sea
uniform float u_surfTime;        // WaterCoast surf clock: pass to waterSurf/shoreSwashRunup instead of u_time

const float SHORE_PI = 3.14159265359;
const float SHORE_VARIATION = 0.55;
const float WATER_SURF_SLOPE = 0.068; // nominal grade of WaterCoast's shoaling shelf
const float SHORE_BEACH_SLOPE = 0.066;
const float SHORE_SWASH_UP = 0.40;
const float SHORE_SWASH_DOWN = 0.55;
const float SHORE_SWASH_OVERSHOOT = 1.2;
const float SHORE_RUNUP_SCALE = 0.48; // Calibrated to Trintsera's 0.41 m foreshore rise (walkArea stays dry)
const float SHORE_RUNUP_MAX = 5.4;    // Max horizontal excursion (0.356 m vertical < 0.41 m beach lip)
const float SHORE_CASCADE_SIZES[4] = float[4](733.0, 157.0, 33.3, 7.1);
const float SHORE_CASCADE_FLOOR[4] = float[4](0.0, 0.05, 0.25, 0.5);

float _shoreSat(float x) { return clamp(x, 0.0, 1.0); }

// ------------------------------------------------------------ field & terrain samplers

vec2 shoreFieldUV(vec2 xz) {
    return (xz - u_shoreFieldBounds.xy) * u_shoreFieldBounds.zw;
}

vec4 shoreFieldSample(vec2 xz) {
    if (u_shoreEnabled < 0.5) return vec4(0.0, 0.0, 0.0, 500.0);
    vec2 uv = shoreFieldUV(xz);
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return vec4(0.0, 0.0, 0.0, 500.0);
    return textureLod(u_shoreField, uv, 0.0);
}

vec4 shoreTerrainSample(vec2 xz) {
    if (u_shoreEnabled < 0.5) return vec4(u_seaLevel - 500.0, 0.0, 0.0, 0.0);
    vec2 uv = shoreFieldUV(xz);
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
        return vec4(u_seaLevel - 500.0, 0.0, 0.0, 0.0);
    }
    return textureLod(u_terrainTex, uv, 0.0);
}

float shoreDepth(vec2 xz) {
    return shoreFieldSample(xz).a; // Breaker bathymetry, separate from ground and run-up.
}

// Taper ocean breakers before the village shelf turns down into the bay at |z| = 66 m.
float shoreSurfEndWeight(vec2 xz) {
    return 1.0 - smoothstep(50.0, 72.0, abs(xz.y));
}

float shoreAttenuate(int c, float depth) {
    float a = smoothstep(0.0, min(40.0, SHORE_CASCADE_SIZES[c] * 0.08), depth);
    return mix(SHORE_CASCADE_FLOOR[c] * smoothstep(0.0, 0.6, depth), 1.0, a);
}

// ------------------------------------------------------------ MaterialX 2D Perlin noise (Tidewater common.js)

uint _shoreRotl(uint x, uint k) {
    return (x << k) | (x >> (32u - k));
}

uint _shoreMxFinal(uint a, uint b, uint c) {
    c ^= b; c -= _shoreRotl(b, 14u);
    a ^= c; a -= _shoreRotl(c, 11u);
    b ^= a; b -= _shoreRotl(a, 25u);
    c ^= b; c -= _shoreRotl(b, 16u);
    a ^= c; a -= _shoreRotl(c, 4u);
    b ^= a; b -= _shoreRotl(a, 14u);
    c ^= b; c -= _shoreRotl(b, 24u);
    return c;
}

uint _shoreMxHash2(int x, int y) {
    uint s = 0xdeadbeefu + (2u << 2u) + 13u;
    return _shoreMxFinal(s + uint(x), s + uint(y), s);
}

float _shoreMxGrad2(uint h, float x, float y) {
    uint hh = h & 7u;
    float u = (hh < 4u) ? x : y;
    float v = 2.0 * ((hh < 4u) ? y : x);
    return (((hh & 1u) != 0u) ? -u : u) + (((hh & 2u) != 0u) ? -v : v);
}

float shorePerlin2(vec2 p) {
    vec2 fl = floor(p);
    int X = int(fl.x);
    int Y = int(fl.y);
    float fx = p.x - fl.x;
    float fy = p.y - fl.y;
    vec2 f = vec2(fx, fy);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float v0 = _shoreMxGrad2(_shoreMxHash2(X, Y), fx, fy);
    float v1 = _shoreMxGrad2(_shoreMxHash2(X + 1, Y), fx - 1.0, fy);
    float v2 = _shoreMxGrad2(_shoreMxHash2(X, Y + 1), fx, fy - 1.0);
    float v3 = _shoreMxGrad2(_shoreMxHash2(X + 1, Y + 1), fx - 1.0, fy - 1.0);
    float s1 = 1.0 - u.x;
    return ((1.0 - u.y) * (v0 * s1 + v1 * u.x) + u.y * (v2 * s1 + v3 * u.x)) * 0.6616;
}

// ------------------------------------------------------------ wave sets, bar & wobble

struct ShoreRunup {
    float tau;
    float Rt;
    float inland;
    float RhMax;
    float su;
    float sb;
    bool isUp;
};

struct ShoreSwashEdge {
    float thickness;     // clipped film thickness (m)
    float frontD;        // signed distance to swash front (m, > 0 water side, 1e3 away)
    float tau;           // 0..1 wave swash phase
    float runup;         // weighted run-up Rt
    float lipW;          // meniscus lip weight (0..1)
    vec2 meniscusTilt;   // XZ normal tilt to add to Nview: uphill * (edgeW * edgeW * 0.7)
    float skyRim;        // bright meniscus sky-catching rim weight (0..1)
    float edgeAA;        // anti-aliased edge feather (0..1, 0 = dry sand, 1 = water)
    float contactShadow; // analytic 15 cm contact shadow mask (0..1, beach-gated)
};

float shoreHash1(float x) {
    uint h = uint(int(floor(x + 0.5)));
    h ^= h >> 16u;
    h *= 0x7feb352du;
    h ^= h >> 15u;
    h *= 0x846ca68bu;
    h ^= h >> 16u;
    return float(h & 0x00ffffffu) * (1.0 / 16777216.0);
}

float shoreBarScale(float along) {
    float w = sin(along * 0.021 + 1.9) * 1.4 + sin(along * 0.009 + 0.3) * 0.9;
    float r = sin(along * 0.059 + w);
    float width = 0.8 + sin(along * 0.017 + 4.1) * 0.08;
    float rip = smoothstep(width - 0.6, 0.985, r); // gentle channel sides (Tidewater: ~8 m, a cut-off crest)
    float bar = 0.9 + (sin(along * 0.031 + 7.3) * 0.6 + sin(along * 0.083 + 1.1) * 0.4) * 0.14;
    return bar * (1.0 - rip * 0.36);
}

float shoreSurfPeriod(float roughness) {
    return mix(6.5, 9.5, smoothstep(0.1, 0.85, roughness));
}

float shoreSurfHeight(float roughness) {
    return mix(0.16, 2.4, smoothstep(0.1, 0.85, roughness));
}

float shoreSurfPsi(vec2 p, float time, float depth, float period) {
    float tau = 2.0 * sqrt(max(depth, 0.0) / 9.81) / WATER_SURF_SLOPE;
    float vary = 0.6 * sin(dot(p, vec2(0.031, -0.024))) + 0.4 * sin(dot(p, vec2(-0.013, 0.041)));
    return 6.2831853 * (time + tau) / period + vary;
}

float shoreWaveAmp(float m, float along, float roughness) {
    float baseAmp = 0.34 + roughness * 0.26;
    float waveSet = abs(sin(m * (SHORE_PI / 7.0))) * 0.6 + 0.55;
    float rnd = (shoreHash1(m) - 0.5) * 2.0;
    float warp = sin(along * 0.016 + m * 0.9) * 1.6;
    float a1 = sin(along * 0.062 + m * 1.7 + warp);
    float a2 = sin(along * 0.13 + m * 4.1 + 1.3 - warp * 0.7);
    float a3 = sin(along * 0.29 + m * 2.3 + warp * 0.5) * 0.6 + sin(along * 0.47 + m * 5.9 + 0.8) * 0.4;
    // swell crests are long: the ~13-22 m wiggle (a3) is kept as a faint texture, it otherwise cut
    // crests into separate short barrels
    float alongV = a1 * 0.6 + a2 * 0.3 + a3 * 0.07;
    return max(baseAmp * waveSet * (1.0 + rnd * SHORE_VARIATION * 0.5 + alongV * SHORE_VARIATION * 0.7) * shoreBarScale(along), 0.02);
}

// ------------------------------------------------------------ surf medium and run-up

ShoreRunup shoreSwashRunup(vec2 p, vec4 sh, vec4 ter, float time, float roughness) {
    float exposure = length(sh.yz);
    vec2 dir = sh.yz / max(exposure, 1e-4);
    float along = dot(p, vec2(-dir.y, dir.x));
    float inland = max(ter.r - u_seaLevel, 0.0) / SHORE_BEACH_SLOPE;
    // Above the waterline the zero-depth phase drives the advancing sheet.
    float ss = shoreSurfPsi(p, time, u_seaLevel - ter.r, shoreSurfPeriod(roughness)) / 6.2831853;
    float ms = floor(ss);
    float tau = ss - ms;
    float Am = shoreWaveAmp(ms, along, roughness);
    float RhMax = min(Am * 2.1 * SHORE_RUNUP_SCALE * _shoreSat(exposure * 1.4) / SHORE_BEACH_SLOPE, SHORE_RUNUP_MAX);
    float su = _shoreSat(tau / SHORE_SWASH_UP);
    float sb = _shoreSat((tau - SHORE_SWASH_UP) / SHORE_SWASH_DOWN);
    bool isUp = tau < SHORE_SWASH_UP;
    float upCurve = 1.0 - (1.0 - su <= 0.0 ? 0.0 : pow(1.0 - su, 1.5));
    float dnCurve = 1.0 - (sb <= 0.0 ? 0.0 : pow(sb, 1.6));
    float Rh = (isUp ? upCurve : dnCurve) * RhMax - 0.3;
    float lobes = sin(along * 0.61 + ms * 2.3) * 0.5
                + sin(along * 1.73 + ms * 5.1) * 0.3
                + sin(along * 4.30 + ms * 1.7) * 0.2;
    // beachMask smoothly hits 0 at shoreX(z), keeping walkArea, buildings, and concrete path 100% dry.
    float Rt = max(Rh + lobes * (max(Rh, 0.0) * 0.07 + 0.35), 0.35) * u_shoreEnabled * ter.a;
    return ShoreRunup(tau, Rt, inland, RhMax, su, sb, isUp);
}

// Per-pixel analytic swash edge: meniscus normal tilt, sky rim, edgeAA, and
// MSAA-safe analytic 15 cm contact shadow gated to the beach surface.
// Pass thickDeriv = fwidth(thickness) in fragment shaders (or 0.004 in non-fragment stages).
ShoreSwashEdge shoreSwashEdge(vec2 xz, float worldY, float thickness, float vDepth, float time, float roughness, float thickDeriv) {
    ShoreSwashEdge res;
    res.thickness = thickness;
    res.frontD = 1e3;
    res.tau = 0.0;
    res.runup = 0.0;
    res.lipW = 0.0;
    res.meniscusTilt = vec2(0.0);
    res.skyRim = 0.0;
    res.edgeAA = smoothstep(0.0, max(thickDeriv * 1.5, 0.004), thickness);
    res.contactShadow = 0.0;

    if (u_shoreEnabled < 0.5 || vDepth >= 0.85) return res;

    vec4 ter = shoreTerrainSample(xz);
    float g = ter.r;
    float tRaw = thickness;
    float inland = 0.0;
    if (thickness < 0.3 && g > u_seaLevel - 0.8) {
        ShoreRunup r = shoreSwashRunup(xz, shoreFieldSample(xz), ter, time, roughness);
        float front = r.Rt - r.inland;
        inland = r.inland;
        float w = smoothstep(u_seaLevel - 0.8, u_seaLevel - 0.4, g) * (1.0 - smoothstep(0.15, 0.3, thickness));
        if (w > 0.0) {
            res.thickness = mix(thickness, min(thickness, front * 0.08), w);
            res.frontD = front / max(w, 1e-3);
            res.tau = r.tau;
            res.runup = r.Rt * w;
        }
        // Ragged backwash edge: the noise only moves the edge of the draining sheet (a band within
        // 0.6 m of it, on sand above the sea where the front is a true distance; below the waterline
        // the front is the fixed 0.35 m floor), and it changes slower than the distance to the front,
        // so it notches and tongues the edge but never opens a dry hole inside the water.
        float backwash = smoothstep(0.32, 0.46, res.tau);
        if (backwash > 0.0 && res.runup > 0.0 && res.frontD < 3.0 && vDepth < 0.65) {
            float edgeBand = (1.0 - smoothstep(0.05, 0.6, max(res.frontD, 0.0))) * smoothstep(0.0, 1.5, inland);
            if (edgeBand > 0.0) {
                float n = shorePerlin2(xz * 1.1) * 0.35 + shorePerlin2(xz * 3.7 + vec2(5.3, 1.9)) * 0.06;
                res.frontD += n * 0.3 * backwash * edgeBand;
            }
            res.thickness = min(tRaw, max(res.frontD, 0.0) * mix(0.08, 0.025, backwash));
        }
    }

    float uprush = 1.0 - smoothstep(0.32, 0.46, res.tau);
    res.lipW = (1.0 - smoothstep(0.0, 0.14, res.frontD)) * uprush;
    float edgeW = max((1.0 - smoothstep(0.0, 0.006, res.thickness)) * uprush, res.lipW);
    vec2 uphill = normalize(-ter.gb + vec2(1e-5, 0.0));
    res.meniscusTilt = uphill * (edgeW * edgeW * 0.7);
    res.skyRim = smoothstep(0.0, 0.025, res.frontD) * (1.0 - smoothstep(0.035, 0.1, res.frontD)) * uprush;
    res.edgeAA = smoothstep(0.0, max(thickDeriv * 1.5, 0.004), res.thickness);

    // Analytic 15 cm contact shadow ahead of advancing lip, gated to terrain height (MSAA/hull safe).
    float onBeach = (1.0 - smoothstep(0.12, 0.25, abs(worldY - g))) * ter.a;
    res.contactShadow = smoothstep(-0.16, -0.005, res.frontD) * (1.0 - res.edgeAA) * uprush * onBeach;
    return res;
}

float shoreSwashThickness(float front) {
    float fm = front + SHORE_SWASH_OVERSHOOT;
    return clamp(min(fm * 0.3, max(fm - 0.1, 0.0) * (SHORE_BEACH_SLOPE * 0.22) + 0.03), -0.1, 0.12);
}

float shoreSwashVelocity(ShoreRunup run, float roughness) {
    float dRdt = (run.isUp
        ? sqrt(max(1.0 - run.su, 0.0)) * (1.5 / SHORE_SWASH_UP)
        : pow(max(run.sb, 1e-3), 0.6) * (-1.6 / SHORE_SWASH_DOWN)) * run.RhMax / shoreSurfPeriod(roughness);
    float rel = _shoreSat(run.inland / max(run.Rt, 0.5));
    return dRdt * (run.isUp ? clamp((run.inland + 3.0) / (run.Rt + 3.0), 0.15, 1.0)
                           : ((1.0 - rel) * 0.6 + 0.9));
}
