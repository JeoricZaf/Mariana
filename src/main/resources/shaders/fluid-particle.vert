#version 130
// Modified from Babylon.js fluidRenderingParticleDepth (Apache-2.0, The Babylon.js team).
attribute vec3 a_position;
attribute vec2 a_texCoord0,a_fluid;
uniform mat4 u_view,u_projection;
varying vec2 v_uv;
varying vec3 v_center;
varying vec2 v_fluid;
void main() {
    v_uv=a_texCoord0*2.0-1.0;v_fluid=a_fluid;
    v_center=(u_view*vec4(a_position,1)).xyz;
    gl_Position=u_projection*vec4(v_center+vec3(v_uv*a_fluid.x,0),1);
}
