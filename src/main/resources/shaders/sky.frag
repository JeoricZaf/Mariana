#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_uv;
uniform mat4 u_invProjectionView;
uniform vec3 u_cameraPosition;
uniform vec3 u_sunDirection;
uniform float u_time;
uniform float u_storm;
uniform float u_dayProgress;
uniform float u_lightning;
uniform float u_heat;
uniform float u_fogAmount;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1,311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1.0,0.0)),f.x),
               mix(hash(i+vec2(0.0,1.0)),hash(i+vec2(1.0,1.0)),f.x),f.y);
}
float fbm(vec2 p) {
    float v = 0.0;
    v += noise(p)*0.55; p = p*2.03+17.4;
    v += noise(p)*0.26; p = p*2.01-8.2;
    v += noise(p)*0.13; p = p*2.04+13.1;
    v += noise(p)*0.06;
    return v;
}
void main() {
    vec4 world = u_invProjectionView * vec4(v_uv*2.0-1.0,1.0,1.0);
    vec3 rd = normalize(world.xyz/world.w-u_cameraPosition);
    float h = max(rd.y,0.0);
    float dusk = smoothstep(0.60,1.0,u_dayProgress);
    float warmth = max(1.0-smoothstep(0.0,0.27,u_dayProgress),dusk);
    vec3 zenith = mix(vec3(0.25,0.52,0.68),vec3(0.21,0.27,0.43),dusk);
    vec3 horizon = mix(vec3(0.86,0.83,0.70),vec3(0.95,0.59,0.38),warmth);
    zenith = mix(zenith,vec3(0.075,0.12,0.17),u_storm);
    horizon = mix(horizon,vec3(0.34,0.42,0.46),u_storm);
    vec3 color = mix(horizon,zenith,pow(h,0.40));

    float sun = max(dot(rd,u_sunDirection),0.0);
    vec3 sunlight = mix(vec3(1.0,0.83,0.50),vec3(1.0,0.53,0.28),warmth);
    color += sunlight * pow(sun,18.0) * 0.20 * (1.0-u_storm);
    color += sunlight * pow(sun,180.0) * 0.24 * (1.0-u_storm);
    color += vec3(1.0,0.96,0.78) * smoothstep(0.9990,0.99955,sun) * (1.0-u_storm*0.94);

    // Layers live on the sky, so clouds remain steady during camera movement.
    vec2 cloudUV = rd.xz / (max(rd.y,0.025)+0.24);
    cloudUV *= 1.7;
    // Weather changes cloud cover/color, while drift keeps the same gentle pace.
    cloudUV += vec2(u_time*0.008,u_time*0.003);
    float n = fbm(cloudUV);
    float coverage = smoothstep(mix(0.54,0.28,u_storm),mix(0.77,0.65,u_storm),n);
    coverage *= smoothstep(-0.04,0.12,rd.y);
    float inner = fbm(cloudUV*1.53+vec2(4.8,-2.1));
    vec3 cloudLight = mix(vec3(0.99,0.94,0.80),vec3(0.40,0.47,0.50),u_storm);
    vec3 cloudShade = mix(vec3(0.57,0.66,0.69),vec3(0.12,0.19,0.24),u_storm);
    vec3 cloudColor = mix(cloudShade,cloudLight,smoothstep(0.27,0.75,inner));
    cloudColor += sunlight*pow(sun,10.0)*0.18*(1.0-u_storm);
    color = mix(color,cloudColor,coverage*0.94);

    // A low marine haze joins sky, sea, and distant islands without a hard seam.
    float haze = exp(-abs(rd.y)*22.0)*0.30;
    color = mix(color,horizon,haze);
    float heatHaze=u_heat*(1.0-u_storm*0.80);
    color=mix(color,color*vec3(1.10,1.035,0.88)+vec3(0.018,0.008,0.0),heatHaze*.58);
    color=mix(color,vec3(0.89,0.78,0.59),exp(-abs(rd.y)*13.0)*heatHaze*.21);
    color = mix(color,vec3(0.43,0.51,0.53),u_fogAmount*(0.42+exp(-abs(rd.y)*4.0)*0.48));
    color += vec3(0.58,0.67,0.76)*u_lightning*0.72;
    color += (hash(gl_FragCoord.xy)-0.5)/280.0;
    gl_FragColor = vec4(color,1.0);
}
