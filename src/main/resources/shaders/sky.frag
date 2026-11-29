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
uniform int u_retro;

#include atmosphere.glsl
vec3 boldSky(vec3 ray) {
    float day=smoothstep(.08,.65,u_sunDirection.y);
    float weather=boldCloudCover();
    float elevation=max(ray.y,0.0);
    vec3 zenith=mix(vec3(.53,.22,.40),vec3(.13,.46,.70),day);
    zenith=mix(zenith,vec3(.21,.29,.37),weather);
    vec3 horizon=boldHorizon();
    float gradient=pow(elevation,.56)*6.0;
    vec2 cell=mod(floor(gl_FragCoord.xy),2.0);
    float dither=fract(cell.x*.5+cell.y*.75+.125);
    float stepWeight=floor(gradient+mix(.5,dither,.42))/6.0;
    vec3 color=mix(horizon,zenith,stepWeight);

    vec2 cloudUv=ray.xz/(elevation+.19)*.69+vec2(u_time*.004,u_time*.001);
    float cloud=skyCloud(cloudUv);
    vec3 cloudShade=mix(vec3(.70,.26,.37),vec3(.38,.58,.73),day);
    vec3 cloudLight=mix(vec3(1.0,.55,.34),vec3(.88,.94,.88),day);
    cloudShade=mix(cloudShade,vec3(.27,.33,.42),weather);
    cloudLight=mix(cloudLight,vec3(.51,.55,.61),weather);
    float cloudMask=step(mix(.51,.34,weather),cloud)*smoothstep(.01,.13,elevation);
    float cloudTone=.38*step(.54,cloud)+.62*step(.62,cloud);
    color=mix(color,mix(cloudShade,cloudLight,cloudTone),cloudMask);

    float towardSun=max(dot(ray,u_sunDirection),0.0);
    float glow=step(.985,towardSun)*.28+step(.9988,towardSun)*.25;
    color=mix(color,vec3(1.0,.76,.33),glow*(1.0-weather));
    float disk=step(.99972,towardSun)*(1.0-weather);
    return mix(color,vec3(1.0,.96,.68),disk)+vec3(.42,.51,.65)*u_lightning;
}

void main() {
    vec4 world=u_invProjectionView*vec4(v_uv*2.0-1.0,1.0,1.0);
    vec3 rd=normalize(world.xyz/world.w-u_cameraPosition);
    vec3 color=u_retro==2?boldSky(rd):atmosphere(rd)+(skyHash(gl_FragCoord.xy)-.5)/280.0;
    gl_FragColor=vec4(color,1.0);
}
