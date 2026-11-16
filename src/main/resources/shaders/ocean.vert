#version 130
// Tidewater WaterSurface adaptation; see third-party-licenses/tidewater-LICENSE.txt.
attribute vec3 a_position;
uniform mat4 u_projectionView;
uniform sampler2DArray u_displacement;
uniform vec3 u_cameraPosition;
uniform vec3 u_lodPosition;
uniform vec3 u_wave;
uniform float u_time;
uniform vec2 u_waterLod;
uniform sampler2D u_wake;
varying vec3 v_world;
varying vec2 v_lag;
varying float v_foam;
varying vec3 v_surfaceNormal;
const float sizes[4]=float[4](733.0,157.0,33.3,7.1);
#include coast.glsl
float hazard(vec2 p) {
    float q=p.x*(u_wave.y<0.0?-1.0:1.0)-(9.0-u_wave.x*9.0);
    return (exp(-pow((q-.15)/1.8,2.0))*2.3+exp(-pow((q+1.0)/3.4,2.0))*.45)*(.45+u_wave.x*.85)*(1.0-smoothstep(9.0,13.0,abs(p.y+1.0)))*smoothstep(0.0,.12,u_wave.x)*u_wave.z;
}
void main() {
    v_surfaceNormal=vec3(0,1,0);
    vec3 d=vec3(0);float foam=0.0;
    float weights[4]=float[4](.35,.45,.5,.25);
    float distanceV=length(a_position.xz-u_lodPosition.xz);
    float depth=coastDepth(a_position.xz);
    for(int c=0;c<4;c++) {
        float level=max(log2(max(a_position.y,.01)/(sizes[c]/256.0))+.7,0.0)*smoothstep(u_waterLod.x,u_waterLod.y,distanceV);
        vec4 s=textureLod(u_displacement,vec3(a_position.xz/sizes[c],float(c)),level);
        d+=s.xyz*attenuate(c,depth);
        foam+=textureLod(u_displacement,vec3(a_position.xz/sizes[c],float(c)),max(level,1.5)).w*weights[c]*attenuate(c,depth);
    }
    v_lag=a_position.xz;v_foam=foam;
    v_world=vec3(a_position.x,-.13,a_position.z)+d;
    vec4 shore=coastWave(a_position.xz);v_world+=shore.xyz;v_foam+=shore.w;
    v_world.y+=hazard(v_world.xz);
    v_world.y+=textureLod(u_wake,clamp(v_world.xz/204.8+.5,0.0,1.0),0.0).x;
    gl_Position=u_projectionView*vec4(v_world,1);
}
