#version 130
attribute vec3 a_position,a_normal;
attribute vec2 a_texCoord0;
attribute vec4 a_water;
uniform mat4 u_projectionView;
varying vec3 v_world,v_normal;
varying vec2 v_uv;
varying vec4 v_water;
void main() {
    v_world=a_position;v_normal=a_normal;v_uv=a_texCoord0;v_water=a_water;
    gl_Position=u_projectionView*vec4(a_position,1.0);
}
