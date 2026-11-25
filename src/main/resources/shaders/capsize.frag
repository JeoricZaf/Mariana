#version 430
in vec2 uv;
uniform sampler2D image;
uniform float submerged, wetness, progress, aspect, effects, flicker;
out vec4 color;

float hash(float x) {
    return fract(sin(x * 127.1) * 43758.5453);
}

void main() {
    vec2 p = uv * vec2(aspect, 1.0);
    vec2 refraction = vec2(sin(uv.y * 20.0 + progress * 35.0),
                           sin(uv.x * 29.0 - progress * 29.0)) * submerged * 0.004;
    float beads = 0.0, bubbles = 0.0;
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

    vec2 sampleUv = uv + refraction;
    vec2 blur = (wetness * 0.001 + submerged * 0.005) * vec2(1.0 / aspect, 1.0);
    vec3 scene = texture(image, sampleUv).rgb * 0.40;
    scene += 0.15 * (texture(image, sampleUv + blur).rgb + texture(image, sampleUv - blur).rgb
                   + texture(image, sampleUv + vec2(blur.x, -blur.y)).rgb
                   + texture(image, sampleUv + vec2(-blur.x, blur.y)).rgb);
    float light = sin(progress * 43.0) * sin(progress * 19.0);
    vec3 water = scene * vec3(0.64, 0.93, 0.94) + vec3(0.012, 0.060, 0.067);
    water *= 1.0 - 0.25 * smoothstep(0.25, 0.72, length(uv - 0.5));
    water *= 1.0 + flicker * 0.09 * light * smoothstep(0.30, 0.88, uv.y);
    scene = mix(scene, water, submerged);
    scene += vec3(0.52, 0.71, 0.73) * (0.15 * beads * wetness + 0.36 * bubbles * submerged);
    color = vec4(scene, 1.0);
}
