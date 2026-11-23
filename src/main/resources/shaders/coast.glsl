// Tidewater ShoreWaves / WaterSurface / WaterMaterial coastal wave library (GLSL 430).
// Self-contained: compiles cleanly in vertex, fragment, AND compute shaders (no dFdx/dFdy/fwidth).
// Adapted from dgreenheck/tidewater (MIT (c) 2026 DRG Software Solutions LLC).
//
// ============================================================================
// EXPORTED UNIFORMS (bound by WaterCoast.bind / WaterCoast.bindCompute)
// ============================================================================
//   uniform sampler2D u_shoreField;       // unit 11, RGBA32F: (T, dirX*exp, dirZ*exp, Tshore)
//   uniform sampler2D u_terrainTex;       // unit 13, RGBA16F: (groundH, normalX, normalZ, beachMask)
//   uniform vec4      u_shoreFieldBounds; // (x0, z0, 1/sx, 1/sz)
//   uniform float     u_seaLevel;         // -0.13
//   uniform float     u_shoreEnabled;     // 1.0 ashore, 0.0 open sea
//
// ============================================================================
// EXPORTED STRUCTS & FUNCTIONS
// ============================================================================
//   vec2           shoreFieldUV(vec2 xz)
//   bool           shoreInBounds(vec2 xz)
//   vec4           shoreFieldSample(vec2 xz)
//   vec4           shoreTerrainSample(vec2 xz)
//   float          shoreGroundHeight(vec2 xz)
//   float          shoreDepth(vec2 xz)
//   vec3           shoreDirAt(vec2 xz)                       // (dir.x, dir.z, exposure)
//   float          shoreAttenuate(int c, float depth)        // alias: attenuate(int c, float depth)
//   float          shorePerlin2(vec2 p)
//   float          shoreHash1(float x)
//   ShoreBar       shoreBar(float along)
//   float          shoreWobble(float along)
//   float          shoreWaveAmp(float m, float along, float roughness)
//   ShoreBreak     shoreBreakParams(float A, float d)
//   float          shoreBreakDepth(vec2 xz, vec2 dir, float u, float lam, float d)
//   float          shoreFaceFill(float b, float s)
//   float          shoreWhitewater(float xi, float lam, ShoreBreak P)
//   ShoreProfile   shoreProfile(float u, float lam, ShoreBreak P, bool withFoam)
//   vec4           shoreShape(float u, float A, float d, float lam)
//   ShorePair      shoreShapePair(float u, float du, float A, float d, float lam)
//   vec4           shoreWorld(float u, float A, float d, float lam, float env)
//   vec4           shoreCrest(float A, float d)              // (b, H, troughY, lipThrow)
//   vec4           shoreBore(float A, float d)               // (Hb, Wt, Xc, wBore)
//   ShorePhase     shorePhaseAt(vec2 xz, float time)
//   ShoreMedium    shoreSurfMedium(vec2 xz, float depth)
//   float          shoreCrestPath(vec3 worldPos, vec3 refrDir, vec2 xz, float time, float roughness, int steps)
//   ShoreRunup     shoreSwashRunup(vec4 sh, float along, float groundH, float beachMask, float time, float roughness)
//   ShoreRunup     shoreSwashRunup(vec4 sh, float along, float groundH, float time, float roughness)
//   ShoreSwashEdge shoreSwashEdge(vec2 xz, float worldY, float thickness, float vDepth, float time, float roughness, float thickDeriv)
//   float          shoreSwashClip(vec2 xz, float thickness, float time, float roughness)
//   ShoreEval      shoreEvaluate(vec2 xz, float time, float roughness)
//   ShoreEval      shoreEvaluateNoNormal(vec2 xz, float time, float roughness)
//   ShoreEval      shoreEvaluateWorld(vec2 xz, float time, float roughness)

uniform sampler2D u_shoreField;
uniform sampler2D u_terrainTex;
uniform vec4 u_shoreFieldBounds; // (x0, z0, 1/sx, 1/sz)
uniform float u_seaLevel;        // -0.13
uniform float u_shoreEnabled;    // 1.0 ashore, 0.0 open sea

const float SHORE_PI = 3.14159265359;
const float SHORE_TAU = 6.28318530718;
const float SHORE_HALF_PI = 1.57079632679;
const float SHORE_GRAVITY = 9.81;
const float SHORE_PERIOD = 9.0;
const float SHORE_VARIATION = 0.55;
const float SHORE_GAMMA = 0.78;
// Fraction of the break depth over which the lip plunges; also how fast the breaking state changes
// along a crest of varying height. Tidewater's 0.13 turned along-crest height texture into curl /
// no-curl walls a metre or two apart (separate barrels); 0.17 with the gentler variation below
// keeps the shoulder of a breaking section several metres long (peeling, not cut out).
const float SHORE_BREAK_SPAN = 0.17;
const float SHORE_CURL = 1.0;
const float SHORE_TURBIDITY = 0.16;
const float SHORE_BEACH_SLOPE = 0.066;
const float SHORE_SWASH_UP = 0.40;
const float SHORE_SWASH_DOWN = 0.55;
const float SHORE_SWASH_OVERSHOOT = 1.2;
const float SHORE_RUNUP_SCALE = 0.48; // Calibrated to Malitbog's 0.41 m foreshore rise (walkArea stays dry)
const float SHORE_RUNUP_MAX = 5.4;    // Max horizontal excursion (0.356 m vertical < 0.41 m beach lip)
const float SHORE_CASCADE_SIZES[4] = float[4](733.0, 157.0, 33.3, 7.1);
const float SHORE_CASCADE_FLOOR[4] = float[4](0.0, 0.05, 0.25, 0.5);

float _shoreSat(float x) { return clamp(x, 0.0, 1.0); }

// ------------------------------------------------------------ field & terrain samplers

vec2 shoreFieldUV(vec2 xz) {
    return (xz - u_shoreFieldBounds.xy) * u_shoreFieldBounds.zw;
}

bool shoreInBounds(vec2 xz) {
    vec2 uv = shoreFieldUV(xz);
    return uv.x >= 0.0 && uv.x <= 1.0 && uv.y >= 0.0 && uv.y <= 1.0;
}

vec4 shoreFieldSample(vec2 xz) {
    if (u_shoreEnabled < 0.5) return vec4(0.0);
    vec2 uv = shoreFieldUV(xz);
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return vec4(0.0);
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

float shoreGroundHeight(vec2 xz) {
    return shoreTerrainSample(xz).r;
}

float shoreDepth(vec2 xz) {
    return u_seaLevel - shoreTerrainSample(xz).r;
}

// Derived directly from u_shoreField.yz (exp = length(sh.yz)); no separate shoreDirTex.
vec3 shoreDirAt(vec2 xz) {
    vec4 sh = shoreFieldSample(xz);
    float expo = length(sh.yz);
    vec2 dir = sh.yz / max(expo, 1e-4);
    return vec3(dir.x, dir.y, expo);
}

float shoreAttenuate(int c, float depth) {
    float a = smoothstep(0.0, min(40.0, SHORE_CASCADE_SIZES[c] * 0.08), depth);
    return mix(SHORE_CASCADE_FLOOR[c] * smoothstep(0.0, 0.6, depth), 1.0, a);
}

float attenuate(int c, float depth) {
    return shoreAttenuate(c, depth);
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

struct ShoreBar {
    float k;
    float rip;
};

struct ShorePhase {
    vec4 sh;
    float T;
    vec2 dir;
    float exposure;
    float along;
    float s;
};

struct ShoreBreak {
    float db;
    float b;
    float Ash;
    float p;
    float meanP;
    float crestPeak;
    float yc;
    float yt;
    float H;
    float wBore;
    float Xi;
    float Hb;
    float ycB;
    float ytB;
    float Xc;
    float Wt;
};

struct ShoreProfile {
    float x;
    float y;
    float b;
    float foam;
    float face;
    float roller;
};

struct ShorePair {
    vec4 s0; // (x0, y0, foam, b)
    vec4 s1; // (x1, y1, face, roller)
};

struct ShoreMedium {
    vec3 scatter;
    vec3 absorb;
};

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
    float edgeFoam;      // bubbly bead + trailing lace foam at swash front
    float lipW;          // meniscus lip weight (0..1)
    vec2 meniscusTilt;   // XZ normal tilt to add to Nview: uphill * (edgeW * edgeW * 0.7)
    float skyRim;        // bright meniscus sky-catching rim weight (0..1)
    float edgeAA;        // anti-aliased edge feather (0..1, 0 = dry sand, 1 = water)
    float contactShadow; // analytic 15 cm contact shadow mask (0..1, beach-gated)
};

struct ShoreEval {
    vec3 disp;
    vec3 normal;
    float foam;
    float face;
    float roller;
    float swashLevel;
    float depth;
    float groundH;
    float beachMask;
    float waveH;         // crest-to-trough wave height H * env (for crest displacement use disp.y)
    vec2 dir;
    vec2 flow;
    float bore;          // bore transition weight wBore (0..1)
    float b;             // breaking progress (<0 shoaling, 0..1 plunging, >1 bore)
    // Additional swash/Eulerian fields for ocean.vert & shoresim.comp:
    vec2 terrainNormal;
    float swashFoam;
    float runup;
    float inland;
    float swashCovered;
    float thick;
    float dRdt;
    float tau;
    float flowSpeed;
    float env;
    float exposure;
    float u;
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

ShoreBar shoreBar(float along) {
    float w = sin(along * 0.021 + 1.9) * 1.4 + sin(along * 0.009 + 0.3) * 0.9;
    float r = sin(along * 0.059 + w);
    float width = 0.8 + sin(along * 0.017 + 4.1) * 0.08;
    float rip = smoothstep(width - 0.6, 0.985, r); // gentle channel sides (Tidewater: ~8 m, a cut-off crest)
    float bar = 0.9 + (sin(along * 0.031 + 7.3) * 0.6 + sin(along * 0.083 + 1.1) * 0.4) * 0.14;
    return ShoreBar(bar * (1.0 - rip * 0.36), rip);
}

float shoreWobble(float along) {
    return sin(along * 0.029 + 0.7) * 0.07
         + sin(along * 0.083 + 2.1) * 0.035
         + sin(along * 0.19 + 0.4) * 0.022
         + sin(along * 0.37 + 2.6) * 0.011
         + shoreBar(along).rip * 0.045;
}

// Per-wave offshore amplitude (H/2): clear-day default 0.34 m scaled cleanly by roughness.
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
    return max(baseAmp * waveSet * (1.0 + rnd * SHORE_VARIATION * 0.5 + alongV * SHORE_VARIATION * 0.7) * shoreBar(along).k, 0.02);
}

// ------------------------------------------------------------ cross-section & breaking

ShoreBreak shoreBreakParams(float A, float d) {
    ShoreBreak P;
    P.db = pow(max(A * 3.556 / SHORE_GAMMA, 1e-5), 0.8);
    P.b = (P.db - d) / (P.db * SHORE_BREAK_SPAN);
    float shoal = pow(10.0 / clamp(d, 0.35, 10.0), 0.25);
    P.Ash = A * shoal;
    P.p = mix(1.0, 3.0, smoothstep(-2.5, 0.0, P.b));
    P.meanP = 1.0 / sqrt((P.p + 0.25) * SHORE_PI);
    P.crestPeak = 1.0 + smoothstep(-1.0, 0.3, P.b) * 0.22;
    P.yc = P.Ash * 2.0 * (1.0 - P.meanP) * P.crestPeak;
    P.yt = P.Ash * -2.0 * P.meanP * P.crestPeak;
    P.H = P.yc - P.yt;
    P.wBore = smoothstep(0.85, 1.35, P.b);
    P.Xi = P.H * 0.8;
    P.Hb = min(P.H * 0.6, max(d, 0.0) * 0.75) * (smoothstep(0.0, 0.3, d) * 0.7 + 0.3);
    P.ycB = mix(P.yc, P.yt * 0.6 + P.Hb, P.wBore);
    P.ytB = mix(P.yt, P.yt * 0.6, P.wBore);
    P.Xc = mix(0.0, P.Xi - P.Hb * 0.55, P.wBore) * smoothstep(0.03, 0.3, P.Hb);
    P.Wt = mix(P.H * mix(0.25, 0.55, smoothstep(0.1, 0.9, P.b)), P.Hb * 1.4 + 0.12, P.wBore);
    return P;
}

// Depth under this wave's crest (reads u_terrainTex); hands over to local depth near troughs.
float shoreBreakDepth(vec2 xz, vec2 dir, float u, float lam, float d) {
    vec2 pc = xz + dir * (u * lam);
    float dc = u_seaLevel - shoreTerrainSample(pc).r;
    return mix(dc, d, smoothstep(0.3, 0.5, abs(u)));
}

float shoreFaceFill(float b, float s) {
    float k = (1.0 - s) * 0.45;
    return smoothstep(k + 0.9, k + 1.08, b);
}

float shoreWhitewater(float xi, float lam, ShoreBreak P) {
    float landed = smoothstep(0.86, 0.99, P.b);
    float spread = _shoreSat((P.b - 0.9) / 0.45);
    float reach = max(P.Xi * 0.25 + spread * (P.Xi * 0.9 + 1.0), 1e-4);
    float impact = landed * (1.0 - smoothstep(reach * 0.6, reach, abs(xi - P.Xi))) * (1.0 - smoothstep(1.4, 1.9, P.b));
    float toe = P.Xc + P.Wt;
    float faceFill = shoreFaceFill(P.b, _shoreSat((xi - P.Xc) / max(P.Wt, 0.05)));
    float ahead = exp((xi - toe) * -3.0) * P.wBore;
    float behind = exp((P.Xc - xi) / max(lam, 1e-3) * -16.0) * P.wBore;
    float roller = (xi > toe) ? ahead : ((xi < P.Xc) ? behind : max(faceFill, P.wBore));
    return _shoreSat(max(impact, roller));
}

ShoreProfile shoreProfile(float u, float lam, ShoreBreak P, bool withFoam) {
    float skew = smoothstep(-3.0, 0.0, P.b) * 0.55;
    float phi = u - skew * (1.0 - cos(u * SHORE_TAU)) / SHORE_TAU;
    float c = max((cos(phi * SHORE_TAU) + 1.0) * 0.5, 0.0);
    float yPre = P.Ash * 2.0 * ((c <= 0.0 ? 0.0 : pow(c, P.p)) - P.meanP) * P.crestPeak;
    float Q = smoothstep(-3.0, 0.0, P.b) * 0.25 + 0.1;
    float xPre = sin(u * SHORE_TAU) * P.Ash * Q;

    float uf = 0.09;
    bool inFace = u > -uf;
    float th = clamp(-u / uf, 0.0, 1.0) * SHORE_HALF_PI;
    // bore front: a smooth S over the whole face (cos^2), never vertical, so the mesh can't saw-tooth it
    float cth = cos(th);
    float fx = mix(1.0 - cth, th / SHORE_HALF_PI, P.wBore);
    float fy = mix(1.0 - sin(th), cth * cth, P.wBore);
    float sTr = clamp((-u - uf) / (0.5 - uf), 0.0, 1.0);
    float ul = u * lam;
    float xFront = (inFace ? (P.Xc + P.Wt * fx) : mix(P.Xc + P.Wt, lam * 0.5, sTr)) + ul;
    float yFront = inFace ? (P.ytB + (P.ycB - P.ytB) * fy) : P.ytB;

    float cbBase = max((cos(u * (SHORE_TAU * 0.85)) + 1.0) * 0.5, 0.0);
    float cb = (cbBase <= 0.0) ? 0.0 : pow(cbBase, P.p);
    float yBack = P.ytB + (P.ycB - P.ytB) * mix(cb, exp(u * -7.0), P.wBore);
    float xBack = P.Xc * exp(u * -6.0) * (1.0 - smoothstep(0.35, 0.5, u)) + xPre * (1.0 - P.wBore);

    bool front = u < 0.0;
    float wC = smoothstep(-0.8, 0.35, P.b) * SHORE_CURL; // the face steepens gradually into the curl
    ShoreProfile r;
    r.x = mix(xPre, front ? xFront : xBack, wC);
    r.y = mix(yPre, front ? yFront : yBack, wC);
    r.b = P.b;
    r.foam = 0.0;
    r.face = 0.0;
    r.roller = 0.0;
    if (withFoam) {
        r.foam = shoreWhitewater(r.x - u * lam, lam, P);
        bool onFace = front && inFace;
        float faceFill = shoreFaceFill(P.b, fx);
        r.face = (onFace ? 1.0 : 0.0) * smoothstep(-0.4, 0.0, P.b) * (1.0 - faceFill);
        r.roller = (front ? (inFace ? 1.0 : 0.0) : exp(u * -25.0)) * P.wBore * P.Hb * wC;
    }
    return r;
}

vec4 shoreShape(float u, float A, float d, float lam) {
    ShoreProfile s = shoreProfile(u, lam, shoreBreakParams(A, d), true);
    return vec4(s.x, s.y, s.foam, s.b);
}

ShorePair shoreShapePair(float u, float du, float A, float d, float lam) {
    ShoreBreak P = shoreBreakParams(A, d);
    ShoreProfile s0 = shoreProfile(u, lam, P, true);
    ShoreProfile s1 = shoreProfile(u + du, lam, P, false);
    return ShorePair(vec4(s0.x, s0.y, s0.foam, s0.b), vec4(s1.x, s1.y, s0.face, s0.roller));
}

// Eulerian surface at a fixed world point (for ShoreSim): (foam, height, dispX, b).
vec4 shoreWorld(float u, float A, float d, float lam, float env) {
    ShoreBreak P = shoreBreakParams(A, d);
    ShoreProfile s0 = shoreProfile(u, lam, P, false);
    ShoreProfile s1 = shoreProfile(u + s0.x * env / max(lam, 1e-3), lam, P, false);
    return vec4(shoreWhitewater(-u * lam, lam, P), s1.y, s0.x, P.b);
}

// For breakers.comp crest search: (b, H, troughY, lipThrow).
vec4 shoreCrest(float A, float d) {
    ShoreBreak P = shoreBreakParams(A, d);
    return vec4(P.b, P.yc - P.yt, P.ytB, P.Xi);
}

// Bore roller metrics: (Hb, Wt, Xc, wBore).
vec4 shoreBore(float A, float d) {
    ShoreBreak P = shoreBreakParams(A, d);
    return vec4(P.Hb, P.Wt, P.Xc, P.wBore);
}

// ------------------------------------------------------------ phase, surf medium & crest path

ShorePhase shorePhaseAt(vec2 xz, float time) {
    vec4 sh = shoreFieldSample(xz);
    float T = sh.x;
    vec2 dirE = sh.yz;
    float exposure = length(dirE);
    vec2 dir = dirE / max(exposure, 1e-4);
    float along = dot(xz, vec2(-dir.y, dir.x));
    float s = (time - T) / SHORE_PERIOD + shoreWobble(along);
    return ShorePhase(sh, T, dir, exposure, along, s);
}

ShoreMedium shoreSurfMedium(vec2 xz, float depth) {
    float k = 0.0;
    if (u_shoreEnabled > 0.5 && depth < 4.5 && depth > -0.2) {
        float expo = _shoreSat(shoreDirAt(xz).z * 1.4);
        k = (1.0 - smoothstep(1.2, 4.5, depth)) * smoothstep(-0.2, 0.15, depth) * expo * SHORE_TURBIDITY * u_shoreEnabled;
    }
    return ShoreMedium(vec3(0.9, 1.0, 0.85) * k, vec3(0.1, 0.2, 0.62) * k);
}

// Water path (m) along refrDir through a thin steep crest until exit into sky (1e4 if no exit).
// Tierable via steps: 3 (High), 2 (Medium), 1 (Low march), or 0 (Low analytic fallback).
float shoreCrestPath(vec3 worldPos, vec3 refrDir, vec2 xz, float time, float roughness, int steps) {
    float outDist = 1e4;
    if (u_shoreEnabled < 0.5) return outDist;
    float d = u_seaLevel - shoreTerrainSample(xz).r;
    if (d >= 6.0) return outDist;

    ShorePhase ph = shorePhaseAt(xz, time);
    float tXi = dot(refrDir.xz, ph.dir);
    float env = (1.0 - smoothstep(13.0, 26.0, d)) * _shoreSat(ph.exposure * 1.4) * u_shoreEnabled;
    if (env > 0.05 && tXi < -0.05) {
        float lam = sqrt(clamp(d, 0.3, 25.0) * SHORE_GRAVITY) * SHORE_PERIOD;
        float m = floor(ph.s + 0.5);
        float u = ph.s - m;
        float A = shoreWaveAmp(m, ph.along, roughness);
        ShoreBreak P = shoreBreakParams(A, shoreBreakDepth(xz, ph.dir, u, lam, d));
        ShoreProfile s0 = shoreProfile(u, lam, P, false);
        float y0 = s0.y * env;
        if (y0 > A * 0.2 && P.b > -1.5) {
            if (steps <= 0) {
                // Analytic thin-crest thickness estimate for Low tier.
                float crestFrac = _shoreSat((y0 - A * 0.2) / max(P.H * 0.65, 0.15));
                outDist = mix(3.6, max(P.Wt * 1.4, 0.45), crestFrac) / -tXi;
            } else {
                float xi0 = -u * lam + s0.x * env;
                float slope = refrDir.y / -tXi;
                float prevGap = 0.0;
                float prevDist = 0.0;
                float off = 0.45;
                for (int k = 0; k < 3; k++) {
                    if (k >= steps) break;
                    float uk = min(u + off / lam, 0.5);
                    ShoreProfile sk = shoreProfile(uk, lam, P, false);
                    float dist = abs(xi0 - (-uk * lam + sk.x * env));
                    float gap = y0 + slope * dist - sk.y * env;
                    if (gap > 0.0) {
                        float hitDist = (k == 0)
                            ? max(dist * 0.5, 0.35)
                            : max(mix(prevDist, dist, _shoreSat(-prevGap / max(gap - prevGap, 1e-4))), 0.35);
                        outDist = hitDist / -tXi;
                        break;
                    }
                    prevGap = gap;
                    prevDist = dist;
                    off *= 2.4;
                }
            }
        }
    }
    return outDist;
}

// ------------------------------------------------------------ swash runup & analytic edge

ShoreRunup shoreSwashRunup(vec4 sh, float along, float groundH, float beachMask, float time, float roughness) {
    float exposure = length(sh.yz);
    float Ts = sh.w;
    float inland = max(groundH - u_seaLevel, 0.0) / SHORE_BEACH_SLOPE;
    float ss = (time - Ts) / SHORE_PERIOD + shoreWobble(along);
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
    float Rt = max(Rh + lobes * (max(Rh, 0.0) * 0.07 + 0.35), 0.35) * u_shoreEnabled * beachMask;
    return ShoreRunup(tau, Rt, inland, RhMax, su, sb, isUp);
}

ShoreRunup shoreSwashRunup(vec4 sh, float along, float groundH, float time, float roughness) {
    return shoreSwashRunup(sh, along, groundH, 1.0, time, roughness);
}

// Per-pixel analytic swash edge: meniscus normal tilt, sky rim, bubbly edgeFoam, edgeAA, and
// MSAA-safe analytic 15 cm contact shadow gated to the beach surface.
// Pass thickDeriv = fwidth(thickness) in fragment shaders (or 0.004 in non-fragment stages).
ShoreSwashEdge shoreSwashEdge(vec2 xz, float worldY, float thickness, float vDepth, float time, float roughness, float thickDeriv) {
    ShoreSwashEdge res;
    res.thickness = thickness;
    res.frontD = 1e3;
    res.tau = 0.0;
    res.runup = 0.0;
    res.edgeFoam = 0.0;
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
        ShorePhase ph = shorePhaseAt(xz, time);
        ShoreRunup r = shoreSwashRunup(ph.sh, ph.along, g, ter.a, time, roughness);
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
            float n = shorePerlin2(xz * 1.1) * 0.35 + shorePerlin2(xz * 3.7 + vec2(5.3, 1.9)) * 0.06;
            res.frontD += n * 0.3 * backwash * edgeBand;
            res.thickness = min(tRaw, max(res.frontD, 0.0) * mix(0.08, 0.025, backwash));
        }
    }

    float uprush = 1.0 - smoothstep(0.32, 0.46, res.tau);
    float bead = smoothstep(-0.01, 0.05, res.frontD) * (1.0 - smoothstep(0.12, 0.6, res.frontD));
    float trail = smoothstep(-0.01, 0.25, res.frontD) * (1.0 - smoothstep(0.3, 2.2, res.frontD));
    float edgePatch = 1.0;
    if (res.runup > 0.0 && vDepth < 0.4) {
        edgePatch = smoothstep(-0.45, 0.55, shorePerlin2(xz * 0.42)) * 0.7
                  + smoothstep(-0.3, 0.6, shorePerlin2(xz * 1.7 + vec2(3.1, 7.7))) * 0.3;
    }
    res.edgeFoam = (bead * mix(0.45, 1.1, uprush) * mix(0.35, 1.0, edgePatch)
                  + trail * mix(0.12, 0.4, uprush) * edgePatch)
                  * smoothstep(0.0, 1.0, res.runup) * (1.0 - smoothstep(-0.2, 0.4, vDepth));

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

float shoreSwashClip(vec2 xz, float thickness, float time, float roughness) {
    if (u_shoreEnabled < 0.5 || thickness >= 0.3) return thickness;
    vec4 ter = shoreTerrainSample(xz);
    float g = ter.r;
    if (g <= u_seaLevel - 0.8) return thickness;
    ShorePhase ph = shorePhaseAt(xz, time);
    ShoreRunup r = shoreSwashRunup(ph.sh, ph.along, g, ter.a, time, roughness);
    float front = r.Rt - r.inland;
    float w = smoothstep(u_seaLevel - 0.8, u_seaLevel - 0.4, g) * (1.0 - smoothstep(0.15, 0.3, thickness));
    return mix(thickness, min(thickness, front * 0.08), w);
}

// ------------------------------------------------------------ full wave evaluation (vertex / query / sim)

ShoreEval _shoreEvalImpl(vec2 xz, float time, float roughness, int mode) {
    // mode: 0 = full with normal + roller lumps (water mesh), 1 = no normal (queries), 2 = world Eulerian (ShoreSim)
    ShoreEval o;
    o.disp = vec3(0.0);
    o.normal = vec3(0.0, 1.0, 0.0);
    o.foam = 0.0;
    o.face = 0.0;
    o.roller = 0.0;
    o.swashLevel = -1e4;
    o.waveH = 0.0;
    o.dir = vec2(0.0);
    o.flow = vec2(0.0);
    o.bore = 0.0;
    o.b = -10.0;
    o.swashFoam = 0.0;
    o.runup = 0.0;
    o.inland = 0.0;
    o.swashCovered = 0.0;
    o.thick = -0.1;
    o.dRdt = 0.0;
    o.tau = 0.0;
    o.flowSpeed = 0.0;
    o.env = 0.0;
    o.exposure = 0.0;
    o.u = 0.0;

    vec4 ter = shoreTerrainSample(xz);
    float groundH = ter.r;
    float d = u_seaLevel - groundH;
    o.groundH = groundH;
    o.depth = d;
    o.beachMask = ter.a;
    o.terrainNormal = ter.gb;

    if (u_shoreEnabled < 0.5 || d >= 26.0) return o;

    ShorePhase ph = shorePhaseAt(xz, time);
    float c = sqrt(clamp(d, 0.3, 25.0) * SHORE_GRAVITY);
    float lam = c * SHORE_PERIOD;
    float m = floor(ph.s + 0.5);
    float u = ph.s - m;

    float A0 = shoreWaveAmp(m, ph.along, roughness);
    float An = shoreWaveAmp(m + sign(u), ph.along, roughness);
    float A = mix(A0, An, smoothstep(0.32, 0.5, abs(u)) * 0.5);
    float dB = shoreBreakDepth(xz, ph.dir, u, lam, d);

    float env = (1.0 - smoothstep(13.0, 26.0, d)) * smoothstep(-0.25, 0.05, d) * _shoreSat(ph.exposure * 1.4) * u_shoreEnabled;
    ShoreBreak P = shoreBreakParams(A, dB);

    float e = 0.15;
    float face = 0.0;
    float roller = 0.0;
    vec4 s0;
    vec4 s1 = vec4(0.0);

    if (mode == 2) {
        vec4 r = shoreWorld(u, A, dB, lam, env);
        s0 = vec4(r.z, r.y, r.x, r.w);
    } else if (mode == 0) {
        ShoreProfile p0 = shoreProfile(u, lam, P, true);
        ShoreProfile p1 = shoreProfile(u - e / lam, lam, P, false);
        s0 = vec4(p0.x, p0.y, p0.foam, p0.b);
        s1 = vec4(p1.x, p1.y, p0.face, p0.roller);
        face = p0.face * env;
        roller = p0.roller * env;
    } else {
        ShoreProfile p0 = shoreProfile(u, lam, P, true);
        s0 = vec4(p0.x, p0.y, p0.foam, p0.b);
        face = p0.face * env;
        roller = p0.roller * env;
    }

    vec3 disp = vec3(ph.dir.x * s0.x, s0.y, ph.dir.y * s0.x) * env;
    vec3 nShore = vec3(0.0, 1.0, 0.0);

    if (mode == 0) {
        float dX = e + (s1.x - s0.x) * env;
        float dY = (s1.y - s0.y) * env;
        vec3 tAlong = vec3(ph.dir.x * dX, dY, ph.dir.y * dX);
        vec3 tAcross = vec3(-ph.dir.y, 0.0, ph.dir.x);
        vec3 n = normalize(cross(tAcross, tAlong) + vec3(0.0, 1e-4, 0.0));
        if (roller != 0.0) {
            float sx = u * lam;
            float lumpy = _shoreSat(shorePerlin2(vec2(ph.along * 0.045, m * 3.7)) * 1.2 + 0.55);
            float ampL = roller * mix(0.25, 0.7, lumpy);
            vec2 q1 = vec2(ph.along * 0.28, sx * 0.7 - time * 0.8);
            vec2 q2 = vec2(ph.along * 0.8 + 11.3, sx * 1.6 - time * 1.5);
            float eL = 0.25;
            float L0 = shorePerlin2(q1) * 0.7 + shorePerlin2(q2) * 0.3;
            float La = shorePerlin2(q1 + vec2(eL * 0.28, 0.0)) * 0.7 + shorePerlin2(q2 + vec2(eL * 0.8, 0.0)) * 0.3;
            float Ls = shorePerlin2(q1 + vec2(0.0, eL * 0.7)) * 0.7 + shorePerlin2(q2 + vec2(0.0, eL * 1.6)) * 0.3;
            float lump = max(L0 * 1.5 + 0.2, -0.3);
            disp.y += lump * ampL;
            bool above = (L0 * 1.5 + 0.2) > -0.3;
            float dAlong = above ? ((La - L0) / eL * 1.5) : 0.0;
            float dSx = above ? ((Ls - L0) / eL * 1.5) : 0.0;
            float dShore = -dSx;
            vec2 g = (vec2(-ph.dir.y, ph.dir.x) * dAlong + ph.dir * dShore) * ampL * n.y;
            nShore = normalize(vec3(n.x - g.x, max(n.y, 0.04), n.z - g.y));
        } else {
            nShore = normalize(vec3(n.x, max(n.y, 0.04), n.z));
        }
    }

    // Swash run-up (safely capped short of village walkArea via beachMask).
    ShoreRunup swr = shoreSwashRunup(ph.sh, ph.along, groundH, ter.a, time, roughness);
    float front = swr.Rt - swr.inland;
    bool covered = front > 0.0;
    float dRdt = (swr.isUp
        ? sqrt(max(1.0 - swr.su, 0.0)) * (1.5 / SHORE_SWASH_UP)
        : pow(max(swr.sb, 1e-3), 0.6) * (-1.6 / SHORE_SWASH_DOWN)) * swr.RhMax / SHORE_PERIOD;
    float fm = front + SHORE_SWASH_OVERSHOOT;
    float thick = clamp(min(fm * 0.3, max(fm - 0.1, 0.0) * (SHORE_BEACH_SLOPE * 0.22) + 0.03), -0.1, 0.12);
    float swashLevel = groundH + thick;
    float uprush = 1.0 - smoothstep(0.32, 0.46, swr.tau);
    float swEdge = (1.0 - smoothstep(0.0, 0.8, front)) * smoothstep(-0.05, 0.05, front) * uprush * smoothstep(0.0, 1.0, swr.Rt);
    float swashFoam = swEdge * 0.9;

    // Depth-averaged flow velocity along dir for ShoreSim foam advection.
    float eta = disp.y;
    float uWave = clamp(c * eta / (max(d, 0.0) + max(eta, d * -0.8) + 0.15), -2.5, 4.0);
    float rel = _shoreSat(swr.inland / max(swr.Rt, 0.5));
    float uSwash = dRdt * (swr.isUp
        ? clamp((swr.inland + 3.0) / (swr.Rt + 3.0), 0.15, 1.0)
        : ((1.0 - rel) * 0.6 + 0.9));
    float wSwash = 1.0 - smoothstep(0.05, 0.3, d);
    float uFlow = mix(uWave, uSwash, wSwash) * ((covered || d > 0.02) ? 1.0 : 0.0);

    // Uneven patchy whitewater churn along the bore crest.
    float wwPatch = 0.0;
    if (s0.z * env != 0.0) {
        wwPatch = smoothstep(-0.5, 0.45, shorePerlin2(vec2(ph.along * 0.06 + time * 0.05, m * 2.9 + 0.4)));
    }

    o.disp = disp;
    o.normal = nShore;
    o.foam = s0.z * env * mix(0.3, 1.0, wwPatch);
    o.face = face;
    o.roller = roller;
    o.swashLevel = swashLevel;
    o.waveH = P.H * env;
    o.dir = ph.dir;
    o.flow = ph.dir * uFlow;
    o.bore = P.wBore;
    o.b = s0.w;
    o.swashFoam = swashFoam;
    o.runup = swr.Rt;
    o.inland = swr.inland;
    o.swashCovered = covered ? 1.0 : 0.0;
    o.thick = thick;
    o.dRdt = dRdt;
    o.tau = swr.tau;
    o.flowSpeed = uFlow;
    o.env = env;
    o.exposure = ph.exposure;
    o.u = u;
    return o;
}

ShoreEval shoreEvaluate(vec2 xz, float time, float roughness) {
    return _shoreEvalImpl(xz, time, roughness, 0);
}

ShoreEval shoreEvaluateNoNormal(vec2 xz, float time, float roughness) {
    return _shoreEvalImpl(xz, time, roughness, 1);
}

ShoreEval shoreEvaluateWorld(vec2 xz, float time, float roughness) {
    return _shoreEvalImpl(xz, time, roughness, 2);
}
