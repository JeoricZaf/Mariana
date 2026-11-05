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

#include atmosphere.glsl
void main() {
    vec4 world=u_invProjectionView*vec4(v_uv*2.0-1.0,1.0,1.0);
    vec3 rd=normalize(world.xyz/world.w-u_cameraPosition);
    vec3 color=atmosphere(rd);
    color+=(skyHash(gl_FragCoord.xy)-.5)/280.0;
    gl_FragColor=vec4(color,1.0);
}
