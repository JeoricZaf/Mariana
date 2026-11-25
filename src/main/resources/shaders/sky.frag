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
uniform float u_stormBolt;
uniform float u_heat;
uniform float u_fogAmount;

#include atmosphere.glsl
void main() {
    vec4 world=u_invProjectionView*vec4(v_uv*2.0-1.0,1.0,1.0);
    vec3 rd=normalize(world.xyz/world.w-u_cameraPosition);
    vec3 color=atmosphere(rd);
    if(u_stormBolt>0.0 && rd.y>.015 && rd.y<.46) {
        vec2 ahead=vec2(.42,-.9075);
        float along=dot(rd.xz,ahead);
        float across=dot(rd.xz,vec2(-ahead.y,ahead.x));
        if(along>0.0 && abs(across)<.1) {
            float segment=rd.y*27.0;
            float joint=floor(segment);
            float zig=mix(skyHash(vec2(joint,31.0)),skyHash(vec2(joint+1.0,31.0)),fract(segment));
            float gap=abs(across-(zig-.5)*.085);
            float taper=smoothstep(.015,.04,rd.y)*(1.0-smoothstep(.37,.46,rd.y));
            color+=vec3(.78,.88,1.0)*taper*(1.6*exp(-gap*420.0)+.20*exp(-gap*65.0));
        }
    }
    color+=(skyHash(gl_FragCoord.xy)-.5)/280.0;
    gl_FragColor=vec4(color,1.0);
}
