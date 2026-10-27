#ifdef GL_ES
precision mediump float;
#endif
uniform vec3 u_cameraPosition;
uniform vec3 u_sunDirection;
uniform float u_time;
uniform float u_storm;
uniform float u_dayProgress;
uniform float u_lightning;
uniform float u_heat;
uniform float u_fogAmount;
varying vec3 v_world;
varying vec3 v_normal;
varying float v_crest;
float hash(vec2 p) {
    vec3 q=fract(vec3(p.x,p.y,p.x)*0.1031);
    q+=dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}
float noise(vec2 p) {
    vec2 i=floor(p),f=fract(p);
    f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1.0,0.0)),f.x),
               mix(hash(i+vec2(0.0,1.0)),hash(i+vec2(1.0,1.0)),f.x),f.y);
}
void main() {
    vec3 view = normalize(u_cameraPosition-v_world);
    float distanceToEye=length(v_world.xz-u_cameraPosition.xz);
    // Fine ripples disappear before their screen footprint becomes subpixel.
    // Smooth, warped noise avoids the artificial grid made by intersecting sines.
    float detail=(1.0-smoothstep(17.0,85.0,distanceToEye))*smoothstep(0.025,0.22,view.y);
    vec2 flow=vec2(u_time*0.12,u_time*-0.067);
    vec2 uv=v_world.xz*0.38+flow;
    float warp=noise(v_world.xz*0.071+flow*0.30);
    uv+=vec2(warp,-warp)*1.8;
    float r1=noise(uv+vec2(3.1,7.7))*2.0-1.0;
    float r2=noise(uv*1.17+vec2(8.3,2.6))*2.0-1.0;
    vec3 n = normalize(v_normal+vec3(r1*0.12,0.0,r2*0.12)*detail);
    float fresnel = pow(1.0-max(dot(n,view),0.0),3.0);
    float dusk = smoothstep(0.60,1.0,u_dayProgress);
    vec3 deep = mix(vec3(0.035,0.25,0.29),vec3(0.045,0.14,0.18),u_storm);
    vec3 shallow = mix(vec3(0.13,0.43,0.43),vec3(0.15,0.28,0.31),u_storm);
    vec3 reflection = mix(vec3(0.54,0.69,0.71),vec3(0.32,0.41,0.46),u_storm);
    reflection = mix(reflection,vec3(0.66,0.49,0.40),dusk*(1.0-u_storm)*0.38);
    float waterPatch=noise(v_world.xz*0.085+flow*0.4);
    vec3 water = mix(deep,shallow,0.25+v_crest*0.13+waterPatch*0.22);
    water = mix(water,reflection,fresnel*0.72);
    vec3 halfRay = normalize(view+u_sunDirection);
    float specular = pow(max(dot(n,halfRay),0.0),74.0)*(.25+detail*.75);
    float broad = pow(max(dot(n,halfRay),0.0),12.0)*0.09;
    water += vec3(1.0,0.86,0.60)*(specular*.90+broad)*(1.0-u_storm*0.93);

    float foamNoise = noise(v_world.xz*0.42+flow*1.4+vec2(warp*1.8));
    float whiteCap = smoothstep(0.62,0.91,v_crest)*smoothstep(0.48,0.83,foamNoise)*u_storm*0.40*detail;
    float hullDistance = length(v_world.xz/vec2(4.7,8.9));
    float hullFoam = (1.0-smoothstep(0.03,0.16,abs(hullDistance-1.0))) * (0.20+foamNoise*0.43);
    water = mix(water,vec3(0.72,0.84,0.80),clamp(whiteCap+hullFoam*0.5,0.0,0.7));

    float fog = 1.0-exp(-distanceToEye*(mix(0.0016,0.0145,u_storm*u_storm)+u_fogAmount*0.14));
    vec3 horizon = mix(vec3(0.75,0.79,0.74),vec3(0.34,0.42,0.46),u_storm);
    horizon = mix(horizon,vec3(0.83,0.60,0.44),dusk*(1.0-u_storm));
    horizon = mix(horizon,vec3(0.43,0.51,0.53),u_fogAmount);
    water = mix(water,horizon,fog);
    water=mix(water,water*vec3(1.08,1.025,0.89),u_heat*(1.0-u_storm)*.50);
    water += vec3(0.25,0.33,0.39)*u_lightning;
    gl_FragColor = vec4(water,1.0);
}
