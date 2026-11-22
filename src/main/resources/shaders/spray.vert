#version 430
// Port of Tidewater Spray.js sprite vertex stage and Breakers.js breakersSprayShadow
// (MIT (c) 2026 DRG Software Solutions LLC). One camera-facing quad per ring slot (instanced,
// 6 vertices); dead slots collapse to a degenerate off-screen point.
const float KIND_DROPLET = 0.0, KIND_LIGAMENT = 1.0, KIND_SPRAY = 2.0, KIND_MIST = 3.0;
const float PI_S = 3.14159265359;
layout(std430, binding = 0) readonly buffer SprayPos { vec4 sprayPos[]; };
layout(std430, binding = 1) readonly buffer SprayVel { vec4 sprayVel[]; };
layout(std430, binding = 2) readonly buffer SprayInfo { vec4 sprayInfo[]; };
// WaterBreakers crests, 6 x vec4 per station: (root.xyz, b) (back.xyz, H) (dir.xz, trough, id) per slot
layout(std430, binding = 5) readonly buffer Crests { vec4 crests[]; };
uniform mat4 u_projectionView;
uniform vec3 u_cameraPosition, u_sunDirection;
uniform float u_p11;       // projection[1][1]
uniform float u_viewportH; // pixels
uniform float u_maxScreen; // largest quad height as a fraction of the viewport (0.04 / 0.06 / 0.08)
uniform int u_stationCount;
uniform float u_storm, u_dayProgress, u_lightning;
uniform vec3 u_skyIrradiance; // sky light (SkyLight), as on the water
const float MAX_DISTANCE = 320.0;

out vec2 v_uv;
out vec3 v_world;
flat out vec4 v_sky;    // sky-lit radiance, opacity
flat out vec3 v_sun;    // sun-lit radiance (before the wave shadow)
flat out vec4 v_fwd;    // forward-scattered sun, w: half-size in pixels
flat out vec4 v_misc;   // kind + 0.45 * life fraction, water height, size, seed
flat out float v_shadow;

float byKind(float k, float drop, float lig, float spray, float mist) {
    return k < 0.5 ? drop : (k < 1.5 ? lig : (k < 2.5 ? spray : mist));
}

float phaseHG(float cosT, float g) {
    float g2 = g * g;
    return ((1.0 - g2) / (4.0 * PI_S)) / pow(max(1.0 + g2 - 2.0 * g * cosT, 1e-4), 1.5);
}

// Sun visibility for a particle made by a breaking crest: in front of the wave with the sun behind
// it, particles below the crest line sit in the shadow of the wave (and of the plunging lip).
float breakersSprayShadow(vec3 p, float tag) {
    float idx = floor(tag) - 1.0;
    if (!(idx >= 0.0 && idx < float(u_stationCount * 2))) return 1.0;
    uint k = uint(idx) * 3u;
    vec4 c0 = crests[k], c1 = crests[k + 1u], c2 = crests[k + 2u];
    vec3 L = u_sunDirection;
    vec2 d2 = c2.xy;
    float Ld = dot(L.xz, d2); // < 0: the sun is on the sea side of the wave
    if (!(c2.w > 0.5 && Ld < -0.02)) return 1.0;
    vec3 root = c0.xyz;
    float b = c0.w, H = c1.w;
    float q = clamp(b / 0.9, 0.0, 1.0) * (1.0 - smoothstep(1.0, 1.3, b));
    // vertical plane through the crest (moved forward under the overhanging lip)
    vec2 plane = root.xz + d2 * (H * 0.8 * q * 0.6);
    float s = dot(p.xz - plane, d2); // > 0: in front of it
    float yRay = p.y + L.y * (s / -Ld); // height of the ray toward the sun where it crosses the plane
    float top = root.y + 0.05;
    float shade = (1.0 - smoothstep(top - 0.4, top, yRay)) * smoothstep(-0.1, 0.1, s) * (1.0 - smoothstep(6.0, 14.0, s));
    return 1.0 - shade * 0.55;
}

void main() {
    const vec2 corners[6] = vec2[6](vec2(-1, -1), vec2(1, -1), vec2(1, 1), vec2(-1, -1), vec2(1, 1), vec2(-1, 1));
    vec2 corner = corners[gl_VertexID % 6];
    uint id = uint(gl_InstanceID);
    vec4 posA = sprayPos[id], velA = sprayVel[id], info = sprayInfo[id];
    float age = posA.w, kind = info.x, life = info.y;
    v_uv = corner;
    if (!(life > 0.0 && age < life)) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }
    vec3 p = posA.xyz, vel = velA.xyz;
    bool isDrop = kind < 0.5, isLig = kind > 0.5 && kind < 1.5, isSheet = kind > 1.5 && kind < 2.5, isMist = kind > 2.5;
    bool water = isDrop || isLig; // clear water

    vec3 toCam = u_cameraPosition - p;
    float dist = max(length(toCam), 0.05);
    vec3 Vd = toCam / dist;
    // pixel footprint at this distance: drops are drawn at least ~1.3 px wide
    float pixel = dist * 2.0 / (u_p11 * u_viewportH);
    float r0 = velA.w;
    float tAge = age / max(life, 1e-3);
    // dense spray is thrown out of the splash as a compact mass and spreads
    float r = isSheet ? r0 * mix(0.45, 1.0, smoothstep(0.0, 0.25, tAge)) : r0;
    float size = max(r, pixel * 1.3);

    // motion blur along the velocity projected on the view plane; ligaments are elongated anyway
    vec3 vPerp = vel - Vd * dot(vel, Vd);
    float speed = length(vPerp);
    float stretchLen = speed * byKind(kind, 1.0 / 40.0, 1.0 / 40.0, 1.0 / 30.0, 0.0);
    float elong = isLig ? r * 2.0 : 0.0;
    vec3 up = speed > 1e-3 ? vPerp / speed : vec3(0.0, 1.0, 0.0);
    // clouds: random rotation that slowly turns
    float rot = fract(info.w) * 6.283 + age * (fract(info.w) - 0.5);
    vec3 camRight = normalize(cross(vec3(0.0, 1.0, 0.0), Vd) + vec3(1e-5, 0.0, 0.0));
    vec3 camUp = cross(Vd, camRight);
    vec3 mRight = camRight * cos(rot) + camUp * sin(rot);
    vec3 mUp = camUp * cos(rot) - camRight * sin(rot);
    // torn sheets: drawn along their motion, tilted a little at random and stretched by their speed
    vec3 side = normalize(cross(Vd, up) + vec3(0.0, 1e-6, 0.0));
    float tilt = (fract(info.w * 7.31) - 0.5) * 0.7;
    vec3 sUp = up * cos(tilt) + side * sin(tilt);
    vec3 sSide = side * cos(tilt) - up * sin(tilt);
    // mist streams with the air: drawn along its motion (wisps, not discs)
    bool alongMotion = isSheet || (isMist && speed > 0.3);
    vec3 axisY = water ? up : (alongMotion ? sUp : mUp);
    vec3 axisX = water ? side : (alongMotion ? sSide : mRight);
    float sheetLen = isSheet ? size * clamp(speed * 0.08, 0.0, 0.8) : 0.0;
    float mistLen = isMist ? size * clamp((speed - 0.3) * 0.35, 0.0, 1.4) : 0.0;
    float halfY = size + stretchLen * 0.5 + elong + sheetLen + mistLen;
    float halfX = isSheet ? size * 1.05 : size;
    // overdraw cap: no sprite taller than u_maxScreen of the viewport
    float maxHalf = u_maxScreen * dist / u_p11;
    halfY = min(halfY, maxHalf);
    halfX = min(halfX, maxHalf);
    vec3 world = p + axisX * (corner.x * halfX) + axisY * (corner.y * halfY);

    // coverage that conserves the water's cross-section over the drawn footprint
    float kShape = isLig ? 4.5 : 3.5;
    float cover = water ? min(r * (r + elong) * kShape / (halfX * halfY), 1.0) : clamp(r / size, 0.0, 1.0);

    // ---- lighting (per particle)
    float warmth = 1.0 - sin(0.055 + u_dayProgress * (PI_S - 0.11));
    vec3 L = u_sunDirection;
    vec3 sunC = (mix(vec3(3.2, 3.0, 2.7), vec3(3.2, 1.75, 0.9), warmth) * (1.0 - u_storm * 0.94) + vec3(0.8, 1.0, 1.2) * u_lightning)
              * smoothstep(-0.05, 0.05, L.y);
    vec3 sky = u_skyIrradiance;
    float cosT = dot(-Vd, L); // 1 = looking toward the sun through the particle
    float cosA = dot(Vd, L);
    // clear water: the sky it refracts, a strong forward lobe when backlit, a small glint
    float sunWater = phaseHG(cosT, 0.85) * 1.2 + 0.12;
    // dense spray: multiply scattered (a diffuse sphere), plus a forward lobe passed on separately
    float lambert = (sqrt(max(1.0 - cosA * cosA, 0.0)) + (PI_S - acos(clamp(cosA, -1.0, 1.0))) * cosA) / PI_S;
    float sunSpray = (lambert * 0.65 + 0.35) / PI_S;
    v_sky = vec4(sky * byKind(kind, 0.9, 0.9, 1.15, 0.9), 0.0);
    v_sun = sunC * byKind(kind, sunWater, sunWater, sunSpray, 0.25 / PI_S);
    v_fwd = vec4(sunC * (isSheet ? phaseHG(cosT, 0.6) * 0.9 : (isMist ? phaseHG(cosT, 0.75) : 0.0)), halfX / pixel);
    v_shadow = breakersSprayShadow(p, info.w);

    // opacity over the particle's life
    float t = tAge;
    float fadeIn = smoothstep(0.0, byKind(kind, 0.02, 0.02, 0.12, 0.2), t);
    float fadeOut = 1.0 - smoothstep(byKind(kind, 0.8, 0.8, 0.7, 0.45), 1.0, t);
    // far: fade out; near the eye, sheets and mist would fill the screen (and cost overdraw)
    float distFade = (1.0 - smoothstep(MAX_DISTANCE * 0.55, MAX_DISTANCE, dist)) * (water ? 1.0 : smoothstep(1.0, 4.0, dist));
    float a = byKind(kind, 0.55, 0.8, 0.66, 0.06) * fadeIn * fadeOut * cover * distFade;
    v_sky.w = a;
    v_misc = vec4(kind + clamp(t, 0.0, 1.0) * 0.45, info.z, size, fract(info.w));
    v_world = world;
    gl_Position = a > 1e-4 ? u_projectionView * vec4(world, 1.0) : vec4(2.0, 2.0, 2.0, 1.0);
}
