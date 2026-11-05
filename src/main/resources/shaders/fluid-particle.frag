#version 130
// Modified from Babylon.js particle depth/thickness shaders (Apache-2.0).
uniform mat4 u_projection;
uniform sampler2D u_sceneDepth;
uniform vec2 u_resolution;
uniform int u_thickness;
varying vec2 v_uv;
varying vec3 v_center;
varying vec2 v_fluid;
void main() {
    float r2=dot(v_uv,v_uv);if(r2>1.0)discard;
    float nz=sqrt(1.0-r2);
    vec3 p=v_center+vec3(v_uv,nz)*v_fluid.x;
    vec4 clip=u_projection*vec4(p,1);
    float depth=clip.z/clip.w*.5+.5;
    if(depth>=texture(u_sceneDepth,gl_FragCoord.xy/u_resolution).r)discard;
    gl_FragDepth=depth;
    gl_FragColor=vec4(u_thickness==1?2.0*v_fluid.x*nz*v_fluid.y:-p.z,0,0,1);
}
