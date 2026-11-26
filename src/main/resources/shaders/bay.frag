varying vec3 v_position;
varying vec3 v_normal;
uniform vec4 u_diffuseColor;
uniform vec3 u_chartEye;
uniform vec3 u_sunDirection;
uniform float u_bayExtinction;
uniform float u_time, u_storm, u_lightning, u_heat, u_fogAmount;

#include atmosphere.glsl

void main() {
    vec3 ray = v_position - u_chartEye;
    float distanceKm = length(ray) * 0.001;
    vec3 skyColor = atmosphere(normalize(ray));
    float sunlit = max(dot(normalize(v_normal), u_sunDirection), 0.0);
    vec3 land = u_diffuseColor.rgb * (0.58 + 0.38 * sunlit);
    vec3 distantLand = skyColor * vec3(0.68, 0.77, 0.82);
    land = mix(land, distantLand, smoothstep(1.5, 6.0, distanceKm));
    float transmission = exp(-distanceKm * u_bayExtinction);
    gl_FragColor = vec4(mix(skyColor, land, transmission), 1.0);
}
