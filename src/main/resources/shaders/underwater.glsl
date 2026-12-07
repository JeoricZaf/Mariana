// Light below the sea surface, set from UnderwaterLight. Colors are display-space.
uniform vec3 u_waterDeep;
uniform vec3 u_waterHaze;
uniform vec4 u_underSun; // xyz: toward the sun from under the surface; w: shaft and glow strength
uniform float u_waterMurk; // extinction per metre
// What a ray sees when the water itself is all there is in that direction.
vec3 underwaterHaze(vec3 rd) {
    vec3 c = mix(u_waterDeep, u_waterHaze, smoothstep(-0.55, 0.6, rd.y));
    float toward = max(dot(rd, u_underSun.xyz), 0.0);
    return c + u_waterHaze * u_underSun.w * (0.55 * pow(toward, 5.0) + 0.5 * pow(toward, 48.0));
}
