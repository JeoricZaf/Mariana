#version 430
// Port of Tidewater Spray.js sprite fragment stage (MIT (c) 2026 DRG Software Solutions LLC).
// Drops: gaussian streaks; ligaments: beaded blobs; dense spray: torn sheets breaking into drop
// clusters; mist: a soft drifting veil. The puff and dot textures are taken from the SurfFoamLace
// channels (b: soft mottling, g: small bubbles). Output is premultiplied (GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
// and already tone-mapped, gamma-encoded and fogged.
const float KIND_DROPLET = 0.0, KIND_LIGAMENT = 1.0, KIND_SPRAY = 2.0, KIND_MIST = 3.0;
uniform sampler2D u_pattern; // unit 8, SurfFoamLace
uniform vec3 u_cameraPosition, u_sunDirection;
uniform float u_storm, u_fogAmount, u_lightning;
in vec2 v_uv;
in vec3 v_world;
flat in vec4 v_sky;
flat in vec3 v_sun;
flat in vec4 v_fwd;
flat in vec4 v_misc;
flat in float v_shadow;
out vec4 color;

// Tidewater's puff texture: tileable value noise, contrast-stretched as (n - 0.2) * 1.6
float puff(vec2 uv) { return clamp((texture(u_pattern, uv).b - 0.2) * 1.6, 0.0, 1.0); }

vec3 tone(vec3 c) { c *= 0.6; return pow(clamp(c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14), 0.0, 1.0), vec3(1.0 / 2.2)); }

// The water shader's horizon colour (display space), for the fog.
vec3 horizonColor() {
    float warm = 1.0 - smoothstep(0.08, 0.65, max(u_sunDirection.y, 0.0));
    vec3 h = mix(mix(vec3(0.72, 0.84, 0.91), vec3(0.98, 0.59, 0.33), warm), vec3(0.34, 0.42, 0.46), u_storm);
    return mix(h, vec3(0.43, 0.51, 0.53), u_fogAmount * 0.9);
}

void main() {
    vec2 uv = v_uv;
    float kind = v_misc.x;
    bool isDrop = kind < 0.5, isLig = kind > 0.5 && kind < 1.5, isSheet = kind > 1.5 && kind < 2.5;
    float t = clamp(fract(kind) / 0.45, 0.0, 1.0); // life fraction
    float r2 = dot(uv, uv);
    vec2 sd = vec2(v_misc.w, v_misc.w * 1.7);
    float env = clamp(1.0 - r2, 0.0, 1.0);
    float shape, shade = 1.0, glow = 1.0, farK = 0.0;
    // (kind is constant over the sprite, so these branches are uniform within every pixel quad)
    if (isDrop) {
        shape = max(exp(r2 * -3.5) - 0.03, 0.0);
    } else if (isLig) {
        shape = max(exp(r2 * -4.5) * (sin(uv.y * 5.0 + v_misc.w * 40.0) * 0.2 + 0.9) - 0.03, 0.0);
    } else if (isSheet) {
        // torn sheet: noise streaked along the motion, eroded from its edges inward as it ages
        float fib = puff(vec2(uv.x * 0.65, uv.y * 0.34) + sd);
        float fine = puff(vec2(uv.x * 1.6, uv.y * 0.8) + sd * 2.3);
        // (the noise, not the sprite's round envelope, sets the outline: else a small sheet reads as a disc)
        float field = fib * 0.6 + fine * 0.4 + (env - 0.55) * 0.45 - smoothstep(0.55, 1.0, r2) * 0.8;
        // only a few pixels across it can't show its tears: thinner and more torn
        farK = 1.0 - smoothstep(3.0, 14.0, v_fwd.w);
        float erode = mix(0.26, 0.7, t) + farK * 0.16;
        float dens = clamp((field - erode) * 3.0, 0.0, 1.0);
        float torn = smoothstep(erode - 0.12, erode + 0.3, field) * (dens * 0.45 + 0.55);
        // ... breaking up into a cluster of drops that thins out as it ages
        float dots = texture(u_pattern, uv * vec2(0.08, 0.05) + sd * 3.7).g;
        float swarm = dots * smoothstep(0.25, 0.55, fib + env * 0.45 - t * 0.2) * (1.0 - t * 0.5);
        shape = max(torn * (1.0 - smoothstep(0.15, 0.6, t)), swarm) * (1.0 - smoothstep(0.25, 1.0, r2));
        shade = 1.0 - dens * 0.15;
        glow = 1.0 - dens * 0.6;
    } else {
        // mist: a soft veil of low-frequency noise that drifts and thins, never a disc
        float m1 = puff(uv * 0.26 + sd);
        float m2 = puff(uv * 0.7 + sd * 3.1);
        shape = smoothstep(0.28, 0.8, m1 * 0.7 + m2 * 0.3 + env * 0.3 - 0.12) * sqrt(env) * (1.0 - t * 0.4);
    }
    // soft intersection with the water surface under the particle
    float soft = v_misc.z * 1.5 + 0.03;
    float fadeWater = clamp((v_world.y - v_misc.y) / (soft * 0.6) + 0.15, 0.0, 1.0);
    float aOut = v_sky.w * shape * fadeWater * (1.0 - farK * 0.4);
    if (aOut < 0.002) discard;
    vec3 radiance = (v_sky.rgb + v_sun * v_shadow) * shade + v_fwd.rgb * v_shadow * glow;
    vec3 c = tone(radiance);
    float fog = 1.0 - exp(-length(u_cameraPosition - v_world) * (mix(0.0016, 0.0145, u_storm * u_storm) + u_fogAmount * 0.14));
    c = mix(c, horizonColor(), fog) + vec3(0.25, 0.33, 0.39) * u_lightning;
    color = vec4(c * aOut, aOut);
}
