#version 430
// Carlo's eyes under the sea, and the wet lens of the Day 5 capsize.
in vec2 uv;
uniform sampler2D image, sceneDepth;
uniform float submerged, wetness, progress, aspect, effects, flicker, time;
uniform int pixelSize, boldPixels, hasDepth, shaftSteps;
uniform mat4 invProjectionView;
uniform vec3 eye, shaftColor;
uniform float surfaceY, murk;
uniform vec4 underSun; // xyz: toward the sun under the surface; w: shaft strength
out vec4 color;

const int bayer[16] = int[16](0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5);

float hash(float x) {
    return fract(sin(x * 127.1) * 43758.5453);
}

float hash2(vec2 p) {
    p = fract(p * vec2(.1031, .11369));
    p += dot(p, p.yx + 19.19);
    return fract(p.x * p.y * (p.x + p.y));
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1.0, 0.0)), f.x),
               mix(hash2(i + vec2(0.0, 1.0)), hash2(i + vec2(1.0, 1.0)), f.x), f.y);
}

vec3 worldAt(vec2 p, float depth) {
    vec4 q = invProjectionView * vec4(p * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return q.xyz / q.w;
}

// Light shafts: sunlight focused by the waves, carried down along the refracted sun direction.
// Each sample looks up along that direction to where its light crossed the surface.
float shafts(vec2 p) {
    vec3 rd = normalize(worldAt(p, 1.0) - eye);
    float tMax = 26.0;
    if (hasDepth != 0) {
        float d = textureLod(sceneDepth, p, 0.0).r;
        if (d < 0.99999) tMax = min(tMax, length(worldAt(p, d) - eye));
    }
    if (rd.y > 0.0005) tMax = min(tMax, (surfaceY - eye.y) / rd.y);
    if (tMax <= 0.05) return 0.0;
    vec3 s = underSun.xyz;
    vec2 slant = s.xz / max(s.y, 0.25);
    vec2 drift = vec2(0.31, 0.17) * time;
    float dt = tMax / float(shaftSteps);
    float jitter = hash2(gl_FragCoord.xy + fract(time * 7.0) * 61.0);
    float sum = 0.0;
    for (int i = 0; i < 16; i++) {
        if (i >= shaftSteps) break;
        float t = (float(i) + jitter) * dt;
        vec3 q = eye + rd * t;
        float below = max(surfaceY - q.y, 0.0);
        vec2 entry = q.xz + slant * below;
        // Broad bands with finer focus lines moving through them, like a rippled lens overhead.
        float broad = noise(entry * 0.42 + drift);
        float fine = noise(entry * vec2(1.35, 1.1) - drift * 1.7);
        float beam = smoothstep(0.52, 0.92, broad * 0.65 + fine * 0.45);
        sum += beam * exp(-murk * (t + below / max(s.y, 0.25))) * dt;
    }
    float forward = max(dot(rd, s), 0.0);
    return sum * (0.22 + 0.78 * pow(forward, 3.0)) * 0.2;
}

void main() {
    vec2 at = uv;
    if (pixelSize > 0) {
        ivec2 size = textureSize(image, 0);
        ivec2 texel = min(ivec2(gl_FragCoord.xy) / pixelSize, size - ivec2(1));
        at = (vec2(texel) + 0.5) / vec2(size);
    }
    vec2 p = at * vec2(aspect, 1.0);
    vec2 refraction = vec2(sin(at.y * 20.0 + time * 2.2),
                           sin(at.x * 29.0 - time * 1.9)) * submerged * 0.0025;
    float beads = 0.0, bubbles = 0.0;
    if (wetness > 0.0) {
        int count = 8 + int(effects * 10.0);
        for (int i = 0; i < count; i++) {
            float seed = float(i) + 1.0;
            vec2 drop = vec2(hash(seed) * aspect, hash(seed + 22.0) - progress * 0.49);
            vec2 d = (p - drop) * vec2(1.0, 0.44);
            float radius = mix(0.007, 0.021, hash(seed + 39.0));
            float bead = 1.0 - smoothstep(radius * 0.75, radius, length(d));
            beads += bead * smoothstep(0.0, radius, d.y);
            refraction += d * bead * wetness * (0.12 + effects * 0.15);

            float age = (progress - 0.49) * mix(2.2, 4.1, hash(seed + 17.0)) - hash(seed + 9.0) * 0.55;
            vec2 center = vec2(hash(seed + 51.0) * aspect + 0.032 * sin(age * 10.0 + seed), age);
            float r = mix(0.005, 0.021, hash(seed + 67.0));
            vec2 delta = (p - center) * vec2(1.0, 1.12);
            float ring = 1.0 - smoothstep(0.15, 0.42, abs(length(delta) / r - 0.80));
            bubbles += ring * (0.35 + 0.65 * smoothstep(-r, r, delta.y));
        }
    }

    vec2 sampleUv = at + refraction;
    vec3 scene;
    if (pixelSize > 0) {
        scene = texture(image, sampleUv).rgb;
    } else {
        vec2 blur = (wetness * 0.001 + submerged * 0.0018) * vec2(1.0 / aspect, 1.0);
        scene = texture(image, sampleUv).rgb * 0.40;
        scene += 0.15 * (texture(image, sampleUv + blur).rgb + texture(image, sampleUv - blur).rgb
                       + texture(image, sampleUv + vec2(blur.x, -blur.y)).rgb
                       + texture(image, sampleUv + vec2(-blur.x, blur.y)).rgb);
    }
    if (submerged > 0.0) {
        vec3 water = scene;
        if (underSun.w > 0.001 && shaftSteps > 0)
            water += shaftColor * shafts(at) * underSun.w;
        float light = sin(time * 3.1) * sin(time * 1.7);
        water *= 1.0 - 0.22 * smoothstep(0.30, 0.75, length(at - 0.5));
        water *= 1.0 + flicker * 0.06 * light * smoothstep(0.30, 0.88, at.y);
        scene = mix(scene, water, submerged);
    }
    scene += vec3(0.52, 0.71, 0.73) * (0.15 * beads * wetness + 0.36 * bubbles * submerged * step(0.001, wetness));
    if (pixelSize > 0 && boldPixels == 0) {
        ivec2 texel = ivec2(gl_FragCoord.xy) / pixelSize;
        float threshold = (float(bayer[(texel.y % 4) * 4 + texel.x % 4]) + 0.5) / 16.0;
        scene = floor(clamp(scene, 0.0, 1.0) * 31.0 + threshold) / 31.0;
    }
    color = vec4(scene, 1.0);
}
