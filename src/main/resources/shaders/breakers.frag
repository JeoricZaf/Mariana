#version 430
// Port of Tidewater Breakers.js lip sheet shading (MIT (c) 2026 DRG Software Solutions LLC).
// Clear glassy water in the air (Fresnel sky reflection, sun glint, turquoise light through the thin
// sheet) whose leading edge tears into aerated fingers, and which breaks up into blotchy whitewater
// once it lands. Premultiplied output (GL_ONE, GL_ONE_MINUS_SRC_ALPHA), tone-mapped and fogged first.
uniform sampler2D u_pattern; // unit 8, SurfFoamLace
uniform vec3 u_cameraPosition, u_sunDirection;
uniform float u_time, u_storm, u_dayProgress, u_lightning, u_fogAmount, u_heat;
uniform vec3 u_skyIrradiance; // sky light (SkyLight), as on the water
in vec3 v_world;
in vec3 v_lipN;
in vec4 v_lip;
in float v_fade;
out vec4 color;

const float PI_B = 3.14159265359;
const float LACE_TILE = 3.5;

vec3 tone(vec3 c) { c *= 0.6; return pow(clamp(c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14), 0.0, 1.0), vec3(1.0 / 2.2)); }

// The same sky the sea reflects (clouds and all): a clear-sky stand-in made the lip a blue the sky never had.
#include atmosphere.glsl

float fresnelDielectric(float cosI, float eta) {
    float c = clamp(cosI, 0.0, 1.0);
    float g2 = eta * eta - 1.0 + c * c;
    if (g2 < 0.0) return 1.0;
    float g = sqrt(g2);
    float a = (g - c) / (g + c);
    float b = (c * (g + c) - 1.0) / (c * (g - c) + 1.0);
    return 0.5 * a * a * (b * b + 1.0);
}

void main() {
    float v = v_lip.x, b = v_lip.y, a = v_lip.z, len = v_lip.w;
    vec3 pos = v_world;
    vec3 V = normalize(u_cameraPosition - pos);
    vec3 Nw = normalize(v_lipN);
    // the side of the sheet that is seen faces the camera (the strip's winding is opposite to vLipN
    // in GL, so gl_FrontFacing picked the far side: NdV clamped to 0, Fresnel 1, a mirror of the zenith)
    vec3 N0 = dot(Nw, V) >= 0.0 ? Nw : -Nw;
    float t = u_time;
    // streaks and ripples running down the curtain (lace stretched along the jet, moving with it)
    float flowS = v * len - t * 1.1;
    // along-crest coordinate warped by three incommensurate scales: no fixed period, no comb
    float aw = a + sin(a * 0.23 + 1.7) * 1.6 + sin(a * 0.61 + 4.2) * 0.4 + sin(a * 1.37 + 0.4) * 0.12;
    vec4 sv = texture(u_pattern, vec2(aw / 0.83, flowS / 3.0));
    // broad bands: sections of the lip thicker or thinner than others
    vec4 sbv = texture(u_pattern, vec2(aw / 2.9, flowS / 9.0) + vec2(0.37, 0.61));
    float sb = sbv.z;
    // relief normal from the screen-space gradient of a small height (Mikkelsen surface gradient)
    float hS = sv.x * 0.02 + sv.z * 0.012;
    vec3 dpx = dFdx(pos), dpy = dFdy(pos);
    vec3 r1 = cross(dpy, N0), r2 = cross(N0, dpx);
    float det = dot(dpx, r1);
    vec3 grad = (r1 * dFdx(hS) + r2 * dFdy(hS)) * sign(det);
    grad *= min(1.0, 0.6 * abs(det) / max(length(grad), 1e-20)); // bounded tilt: no sparkle noise edge-on
    vec3 N = normalize(N0 * abs(det) - grad + N0 * 1e-9);
    float NdV = max(dot(N, V), 1e-3);
    float F = fresnelDielectric(NdV, 1.333);
    vec3 L = u_sunDirection;
    float warmth = 1.0 - sin(0.055 + u_dayProgress * (PI_B - 0.11));
    vec3 sun = (mix(vec3(3.2, 3.0, 2.7), vec3(3.2, 1.75, 0.9), warmth) * (1.0 - u_storm * 0.94) + vec3(0.8, 1.0, 1.2) * u_lightning)
             * smoothstep(-0.05, 0.05, L.y);
    vec3 skyIrr = u_skyIrradiance;

    // reflection: sky + sun glint
    vec3 Rr = reflect(-V, N);
    vec3 R = normalize(vec3(Rr.x, max(Rr.y, 0.004), Rr.z));
    vec3 refl = pow(max(atmosphere(R), vec3(0.0)), vec3(2.2)) * 1.6;
    vec3 Hh = normalize(L + V);
    vec3 spec = sun * (pow(max(dot(N, Hh), 0.0), 180.0) * 12.0) * F;

    // light through the thin sheet: turquoise when backlit; thick and deep green at the root,
    // thin, bright and clear toward the tip, uneven along the streaks
    vec3 tint = vec3(0.16, 0.62, 0.56);
    float backL = pow(clamp(dot(-V, L) * 0.5 + 0.5, 0.0, 1.0), 4.0);
    float thin = mix(1.5, 0.7, v) * (sv.z * 0.3 + 0.8) * (sb * 0.8 + 0.6);
    vec3 glow = (sun * tint * (backL * 0.9 + 0.08) + skyIrr * tint * 1.4) * thin;
    float aW = F + min((1.0 - F) * mix(0.42, 0.16, v) * (sv.x * 0.5 + 0.75) * (sb * 0.7 + 0.65), 0.85);
    vec3 cW = refl * F + spec + glow * (1.0 - F) * 0.42;

    // the jet stays glassy in the air: only its leading edge tears into aerated fingers
    vec4 fl = texture(u_pattern, vec2(aw / 1.9 + 0.53, (v * len - t * 1.1) / 1.8));
    float vary = fl.z - 0.5 + sin(aw * 0.29 + b * 2.1) * 0.15;
    float tipN = sin(aw * 1.3 + t * 0.3) * 0.6 + sin(aw * 4.7 + 1.3) * 0.4;
    float edge = v + tipN * 0.03 + vary * 0.04;
    float thrown = smoothstep(0.35, 0.8, b);
    // a thin, translucent aerated rim along the leading edge
    float rim = smoothstep(0.9, 0.96, edge) * (fl.z * 0.2 + 0.2) * thrown;
    // once landed the curtain is falling whitewater that dissolves (blotchy, in fingers that run
    // down ahead of the rest, each its own length) into the splash-up and the roller
    float fing = (sv.w * 0.55 + sv.z * 0.2) * (smoothstep(0.25, 0.75, sbv.w * 0.6 + sb * 0.4) * 0.8 + 0.2) * 0.34;
    float wh = smoothstep((1.0 - v) * 0.18 + 0.9 - fing, (1.0 - v) * 0.18 + 1.0 - fing, b); // from the tip up
    vec4 lc = texture(u_pattern, vec2(aw * 0.83 + 1.9, v * len - t * 1.3) / (LACE_TILE * 0.8));
    float blot = lc.z * 0.7 + lc.y * 0.3;
    float gone = smoothstep(1.0, 1.25, b);
    float clumpW = smoothstep(gone - 0.12, gone + 0.12, blot);
    float clumps = clamp((blot - gone) * 2.5, 0.0, 1.0);
    // thin aerated filaments stretched down the curtain, more of them toward the tip
    float fil = (1.0 - smoothstep(0.02, 0.12, sv.x)) * smoothstep(0.15, 0.8, v) * (sv.w * 0.5 + 0.25) * (sb * 0.9 + 0.3) * thrown;
    float aer = mix(max(rim, fil), 0.95, wh);
    // aerated water is a dense scatterer: bright from every side, glowing when backlit
    vec3 foamLit = (sun * (max(dot(N, L), 0.0) * 0.5 + 0.5 + backL * 1.2) / PI_B + skyIrr) * 0.9;

    float tip = 1.0 - smoothstep(0.93, 1.0, edge);
    float alpha = v_fade * tip * mix(1.0, clumpW, wh);
    float aF = aer * 0.92;
    vec3 col = foamLit * mix(1.0, clumps * 0.4 + 0.75, wh) * aF + cW * (1.0 - aF); // coverage-weighted radiance
    float cover = aF + aW * (1.0 - aF);
    float aOut = clamp(cover * alpha, 0.0, 1.0);
    // tone map the radiance of the covered part, fog it, then premultiply
    vec3 c = tone(col / max(cover, 1e-4));
    float fog = 1.0 - exp(-length(u_cameraPosition - pos) * (mix(0.0016, 0.0145, u_storm * u_storm) + u_fogAmount * 0.14));
    vec3 horizon = atmosphere(normalize(vec3(pos.x - u_cameraPosition.x, 1e-5, pos.z - u_cameraPosition.z)));
    c = mix(c, horizon, fog) + vec3(0.25, 0.33, 0.39) * u_lightning;
    color = vec4(c * aOut, aOut);
}
