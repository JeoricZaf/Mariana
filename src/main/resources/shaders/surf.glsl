// Port of Tidewater SurfFoam.js foam look + ShoreSim.js sampling (MIT (c) 2026 DRG Software Solutions LLC).
// Included by ocean.frag AFTER coast.glsl and AFTER ocean.frag declares (not re-declared here):
//   sampler2D u_foamPattern     unit 8, SurfFoamLace (r dist to strand, g bubbles, b mottling, a cell id)
//   sampler2D u_shoreSim        unit 14, ShoreSim (r foam, g wetness, b stranded foam, a flow along dir)
//   vec4  u_shoreSimBounds      (x0, z0, 1/sx, 1/sz)
//   float u_shoreSimEnabled, u_effectsTier (0 Low, 1 Medium, 2 High), u_time
//   vec3  u_cameraPosition
// Uses only coast.glsl symbols and its own surf* helpers (ocean.frag's sat/PI/hash come later).
// Lace lookups use textureLod (LOD from the pixel footprint), so surfFoamShading may sit in branches;
// surfFoamLight differentiates (dFdx/dFdy): call it in uniform control flow, outside branches.
//
//   vec4         shoreSimSample(vec2 xz)
//   vec4         surfFoamFlowLace(vec2 q, vec2 flow, float salt, float dist)
//   SurfFoamInfo surfFoamShading(SurfFoamArgs a, vec3 L)
//   vec3         surfFoamLight(SurfFoamInfo info, vec3 N, vec3 L, vec3 V, vec3 sunColor, vec3 skyAmbient, vec3 P)

const float SURF_LACE_TILE = 3.5; // metres per lace tile
const float SURF_LACE_TEXELS = 512.0;
const float SURF_PERIOD = 1.2;    // s, flow map cycle
const float SURF_MAX_FLOW = 2.5;  // m/s, the pattern lags behind faster flow
const float SURF_BUMP = 0.7;      // relief of whitewater and thick foam

// coverage: total foam (0..1, all sources); foam: the default (offshore whitecap) foam; footprint:
// pixel size on the surface (m); depth: sea depth; bubbles: fine bubble detail; lagXZ: rest position;
// normal: surface normal; baseNormal: normal of the wave itself (no ripples); fresh: whitewater made
// right here (roller, plunge point, swash front); sim: foam carried by the water (ShoreSim); simState:
// shoreSimSample(); roller: whitewater roller relief (m); P: world position (zero = use lagXZ).
struct SurfFoamArgs {
    float coverage;
    float foam;
    float footprint;
    float depth;
    float bubbles;
    vec2 lagXZ;
    vec3 normal;
    vec3 baseNormal;
    float fresh;
    float sim;
    vec4 simState;
    float roller;
    vec3 P;
};

// height / relief = pattern x weight; only the *Pat world patterns are differentiated by the lighting
// (the *K weights come from mesh-interpolated values and would draw every triangle as a facet).
struct SurfFoamInfo {
    float foam;
    float density;
    float height;
    float surf;
    float ww;
    float relief;
    float selfShadow;
    float cavity;
    float reliefPat;
    float reliefK;
    float thinPat;
    float thinK;
    float bubPat;
    float bubK;
};

vec2 _surfSimUV(vec2 xz) { return (xz - u_shoreSimBounds.xy) * u_shoreSimBounds.zw; }

// 1 inside the ShoreSim box, fading out over its outer 2%
float _surfSimInside(vec2 uv) {
    return smoothstep(0.0, 0.02, uv.x) * (1.0 - smoothstep(0.98, 1.0, uv.x))
         * smoothstep(0.0, 0.02, uv.y) * (1.0 - smoothstep(0.98, 1.0, uv.y));
}

// vec4(foam on the water, sand wetness, foam left on the sand, flow speed along the wave direction)
vec4 shoreSimSample(vec2 xz) {
    vec2 uv = _surfSimUV(xz);
    if (!(u_shoreSimEnabled > 0.5 && uv.x > 0.0 && uv.x < 1.0 && uv.y > 0.0 && uv.y < 1.0)) return vec4(0.0);
    return textureLod(u_shoreSim, uv, 0.0) * _surfSimInside(uv);
}

float _surfHash11(float x) { return fract(sin(x * 91.7 + 17.3) * 43758.5453); }

float _surfPhaseHG(float cosT, float g) {
    float g2 = g * g;
    return ((1.0 - g2) / (4.0 * SHORE_PI)) / pow(max(1.0 + g2 - cosT * 2.0 * g, 1e-4), 1.5);
}

// mip level of a lace lookup at pattern scale q / div for a pixel footprint fp (m)
float _surfLod(float fp, float div) {
    return log2(max(fp * SURF_LACE_TEXELS / (SURF_LACE_TILE * div), 1e-4));
}

// Lace (r: 0 on a bubble strand .. 1 in a hole) at pattern coordinates q (m), carried by flow (m/s)
// with the dual-phase flow map: two copies half a cycle apart, each advected for one cycle and then
// re-placed at random, cross-faded. Beyond 35 m (Medium) / 45 m (High), and always on Low, one static
// tap; the switch is cross-faded over the last 20% of that distance.
vec4 _surfFlowLace(vec2 q, vec2 flow, float salt, float dist, float lod) {
    float D = u_effectsTier > 1.5 ? 45.0 : 35.0;
    float single = u_effectsTier < 0.5 ? 1.0 : smoothstep(D * 0.8, D, dist);
    vec4 o = vec4(0.0);
    if (single < 1.0) {
        float t = u_time / SURF_PERIOD;
        vec2 v = clamp(flow, vec2(-SURF_MAX_FLOW), vec2(SURF_MAX_FLOW)) * SURF_PERIOD;
        for (int k = 0; k < 2; k++) {
            float tk = t + (float(k) * 0.5 + salt * 0.37);
            float ph = fract(tk);
            float cycle = floor(tk) + (float(k) * 13.1 + salt * 5.7);
            vec2 jitter = vec2(_surfHash11(cycle), _surfHash11(cycle + 0.5)) * 7.0;
            vec2 p = (q - v * (ph - 0.5)) / SURF_LACE_TILE + jitter;
            o += textureLod(u_foamPattern, p, lod) * (1.0 - abs(ph * 2.0 - 1.0)); // weights sum to 1
        }
    }
    if (single > 0.0) {
        vec2 jitter = vec2(_surfHash11(salt * 5.7 + 3.1), _surfHash11(salt * 5.7 + 3.6)) * 7.0;
        o = mix(o, textureLod(u_foamPattern, q / SURF_LACE_TILE + jitter, lod), single);
    }
    return o;
}

// dist: camera distance (m); the mip level is estimated from it (~1080p, 60 degree field of view).
vec4 surfFoamFlowLace(vec2 q, vec2 flow, float salt, float dist) {
    return _surfFlowLace(q, flow, salt, dist, _surfLod(dist * 0.0011, 1.0));
}

float _surfBigAt(vec2 qq, vec2 pflow, float dist, float lod) {
    return sqrt(_surfFlowLace(qq / 6.0, pflow / 6.0, 2.0, dist, lod).x);
}

SurfFoamInfo surfFoamShading(SurfFoamArgs a, vec3 L) {
    SurfFoamInfo info = SurfFoamInfo(a.foam, _shoreSat(a.coverage), 0.0, 0.0, 0.0, 0.0, 1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
    if (max(a.coverage, a.foam) < 0.01) return info;
    // world position of the fragment (the pattern lives in world space)
    vec3 P = all(equal(a.P, vec3(0.0))) ? vec3(a.lagXZ.x, u_seaLevel, a.lagXZ.y) : a.P;
    vec2 xz = P.xz;
    float coverage = a.coverage;
    // surf look near the beach, the default whitecap look offshore
    float surf = (1.0 - smoothstep(3.0, 7.0, a.depth)) * _surfSimInside(_surfSimUV(xz));
    if (!(surf > 0.0 && coverage > 0.04)) return info;

    // flow of the water here, from the shore simulation (along the local wave direction)
    vec2 dir = shoreDirAt(xz).xy;
    vec2 flow = dir * a.simState.w;
    float dist = length(P - u_cameraPosition);
    // pixel footprint on the foam (m) from the distance (~1080p, 60 degrees) and how obliquely the wave
    // is seen: smooth over the surface, where the displaced mesh's fwidth jumps from triangle to triangle
    // and switched lace detail on and off in patches
    float fp = max(dist * 0.0011 / max(abs(dot((u_cameraPosition - P) / max(dist, 1e-3), a.baseNormal)), 0.12), a.footprint * 0.25);
    // world-space lace carried by the flow; on steep roller fronts a vertical projection (along the
    // crest x height) rolling down the face (from the wave's own normal, never the ripples)
    float steep = a.roller > 0.05 ? 1.0 - smoothstep(0.5, 0.82, a.baseNormal.y) : 0.0;
    float ww = _shoreSat(a.fresh * 1.4);
    // far pixels (a lace cell under a few pixels) only use the pattern's average
    // a lace cell (~0.2 m) needs ~10 pixels to read as lace; past that it breaks into crawling
    // dashes at grazing angles, so the pattern's average takes over early
    bool farOnly = fp >= 0.05;
    float lod = _surfLod(fp, 1.0);
    vec4 flatLace = vec4(0.5);
    if (!farOnly) flatLace = _surfFlowLace(xz, flow, 0.0, dist, lod);
    vec4 lace = flatLace;
    float lumps = 0.5;
    vec2 tangent = vec2(-dir.y, dir.x);
    // along-crest coordinate warped by low-frequency noise, compressed vertically
    float al = dot(xz, tangent);
    vec2 qv = vec2(al + sin(al * 0.19 + 0.8) * 2.1 + sin(al * 0.47 + 2.9) * 0.6 + sin(P.y * 1.7 + al * 0.11) * 0.5, P.y * 1.1);
    if (steep > 0.01 && !farOnly) {
        vec4 vert = _surfFlowLace(qv, vec2(0.0, -0.9), 1.0, dist, lod);
        lace = mix(flatLace, vert, steep);
    }
    float reliefPat = 0.0, wwRelief = 0.0, wwShadow = 1.0, wwCav = 1.0;
    // churning whitewater: foam lumps at several scales, a relief (m) for the normals, sunlit caps and
    // self-shadowed crevices (a short march toward the sun through the lump field)
    if (ww > 0.02 && !farOnly) {
        vec2 pq = mix(xz, qv, steep);
        vec2 pflow = mix(flow, vec2(0.0, -0.9), steep);
        float lodBig = _surfLod(fp, 6.0);
        float big = _surfBigAt(pq, pflow, dist, lodBig);
        float mid = sqrt(_surfFlowLace(pq / 2.2, pflow / 2.2, 3.0, dist, _surfLod(fp, 2.2)).x);
        lumps = big * 0.6 + mid * 0.4;
        const float A = 0.22; // relief of the lumps (m)
        reliefPat = big * A + mid * (A * 0.45) + (1.0 - lace.x) * (A * 0.12);
        wwRelief = reliefPat * ww;
        // the sun direction in the pattern's coordinates, and its elevation above the local surface
        vec2 Lp = mix(L.xz, vec2(dot(L.xz, tangent), L.y * 1.1), steep);
        vec2 Ld = Lp / max(length(Lp), 1e-3);
        float NdL = dot(a.normal, L);
        float tanE = NdL / max(length(L - a.normal * NdL), 0.05);
        float occ;
        if (u_effectsTier > 1.5) {
            // High: two steps toward the sun
            occ = smoothstep(0.0, 0.05, (_surfBigAt(pq + Ld * 0.08, pflow, dist, lodBig) - big) * A - tanE * 0.08);
            occ = max(occ, smoothstep(0.0, 0.05, (_surfBigAt(pq + Ld * 0.22, pflow, dist, lodBig) - big) * A - tanE * 0.22));
        } else if (u_effectsTier > 0.5) {
            // Medium: one step
            occ = smoothstep(0.0, 0.05, (_surfBigAt(pq + Ld * 0.14, pflow, dist, lodBig) - big) * A - tanE * 0.14);
        } else {
            // Low: analytic wrap, the dips between lumps shaded more under a low sun
            occ = _shoreSat((0.55 - big) * 2.0) * (1.0 - smoothstep(0.15, 1.2, tanE));
        }
        wwShadow = 1.0 - occ * mix(0.85, 0.7, steep);
        // crevices between the lumps: occluded from the sky too
        wwCav = mix(0.5, 1.0, smoothstep(0.05, 0.75, lumps));
    }

    // whitewater: dense and opaque, its surface boiling; it only tears at its edges
    float boil = lace.x * 0.7 + lace.z * 0.3;
    float wwEdge = smoothstep(0.25, 0.75, ww * 1.35 - boil * 0.3 - (1.0 - lumps) * 0.5);
    float whitewater = (ww * 0.25 + wwEdge * 0.75) * ((1.0 - boil) * 0.12 + 0.88);

    // foam carried by the water: a lacy web of bubble strands around holes, widening into a mat
    // with more foam, tearing into filaments as it thins (w: strand half-width)
    float c = _shoreSat((a.sim + max(coverage - a.sim - a.fresh, 0.0) * 0.5 - 0.05) / 0.95);
    float w = max(pow(c, 1.4) * 0.9 * (lace.z * 0.5 + 0.75) + (lace.y - 0.5) * 0.06, 0.0);
    float soft = 0.05 + fp * 4.5;
    float mat = (1.0 - smoothstep(w - soft, w + soft, lace.x)) * smoothstep(0.0, 0.05, c);
    // scattered bubbles in the holes next to the strands
    float bub = lace.y * (1.0 - smoothstep(w, w + 0.25, lace.x)) * smoothstep(0.02, 0.2, c) * 0.5;
    // thin foam is translucent and uneven, thick foam is opaque
    float inner = _shoreSat((w - lace.x) / 0.25);
    float laceFoam = max(mat * _shoreSat(inner * 0.35 + 0.45 + lace.z * 0.3), bub);

    // once a lace cell (~0.2 m) covers a few pixels, use the average of the pattern
    float far = smoothstep(0.015, 0.05, fp);
    // the relief normal comes from screen-space derivatives: once a pixel spans more than a few cm of
    // foam (grazing views past ~10 m) they turn to noise and light the foam in crawling dark dashes
    float bumpFade = 1.0 - smoothstep(0.006, 0.025, fp);
    float average = max(_shoreSat(pow(w, 1.45) * 1.9) * 0.8, ww * 0.95);
    float near = max(laceFoam, whitewater);
    info.foam = mix(a.foam, mix(near, average, far), surf);

    // optical thickness and relief height for the lighting
    info.density = max(_shoreSat(c * 1.3) * (inner * 0.5 + 0.5), ww);
    float reliefThin = inner * _shoreSat(c * 1.5);
    float relief = reliefThin * (1.0 - ww);
    info.ww = ww * (1.0 - far * 0.6);
    // far away the lumps average out: a mean shadowing of the churn instead
    info.selfShadow = mix(wwShadow, 0.82, max(far, 1.0 - bumpFade));
    info.cavity = mix(wwCav, 0.8, far);
    info.relief = wwRelief * (1.0 - far);
    info.height = (relief + a.bubbles * 0.15) * surf * (1.0 - far);
    info.surf = surf;
    info.reliefPat = reliefPat;
    info.reliefK = ww * (1.0 - far) * bumpFade;
    info.thinPat = reliefThin;
    info.thinK = (1.0 - ww) * surf * (1.0 - far) * bumpFade;
    info.bubPat = a.bubbles * 0.15;
    info.bubK = surf * (1.0 - far) * bumpFade;
    return info;
}

// Foam radiance (linear, before tone mapping): a dense scatterer with wrapped diffuse sun, sky
// ambient darker in the dips of the bubbly relief, green-white glow through thin parts when backlit.
vec3 surfFoamLight(SurfFoamInfo info, vec3 N, vec3 L, vec3 V, vec3 sunColor, vec3 skyAmbient, vec3 P) {
    float ww = info.ww;
    float cavity = info.cavity;
    // relief normal from the screen-space gradient of the height (Mikkelsen surface gradient),
    // differentiating the world-space patterns only, scaled by their weights
    float kb = SURF_BUMP * 0.04;
    vec3 dpx = dFdx(P), dpy = dFdy(P);
    float dhdx = dFdx(info.reliefPat) * info.reliefK + (dFdx(info.thinPat) * info.thinK + dFdx(info.bubPat) * info.bubK) * kb;
    float dhdy = dFdy(info.reliefPat) * info.reliefK + (dFdy(info.thinPat) * info.thinK + dFdy(info.bubPat) * info.bubK) * kb;
    vec3 r1 = cross(dpy, N), r2 = cross(N, dpx);
    float det = dot(dpx, r1);
    vec3 grad = (r1 * dhdx + r2 * dhdy) * sign(det);
    // the tilt is |grad| / |det|: seen edge-on (distant foam, sub-pixel triangles) det collapses and the
    // tilt explodes into crawling dark dashes, so it is held under ~30 degrees
    grad *= min(1.0, 0.6 * abs(det) / max(length(grad), 1e-20));
    vec3 Nf = normalize(N * abs(det) - grad + N * 1e-6);
    float NdL = dot(Nf, L);
    // foam lets light diffuse into it (wrap); churning whitewater much less, its crevices self-shadowed
    float wrap = mix(0.45, 0.12, ww);
    float diff = _shoreSat(NdL * (1.0 - wrap) + wrap) * mix(1.0, info.selfShadow, ww);
    float ao = mix(mix(1.0, info.height * 0.3 + 0.76, info.surf), cavity, ww);
    // light through thin aerated water: green-white, strongly forward scattered
    float thin = (1.0 - info.density) * 0.8 + ww * (1.0 - cavity) * 0.3;
    float trans = _surfPhaseHG(dot(-V, L), 0.55) * thin * 1.3;
    vec3 transCol = mix(vec3(1.0), vec3(0.6, 0.92, 0.82), ww * 0.7 + 0.3);
    // light bounced inside the churn keeps shaded foam from going as dark and blue as the sky alone
    vec3 skyGrey = vec3(dot(skyAmbient, vec3(0.2126, 0.7152, 0.0722)));
    vec3 amb = mix(skyAmbient, skyGrey, ww * 0.35) * ao + sunColor * (ww * 0.05) * ao;
    return (sunColor * (diff * mix(1.0, sqrt(max(cavity, 0.0)), ww) / SHORE_PI + transCol * trans) + amb) * 0.86;
}
