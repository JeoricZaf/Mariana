#version 430
// Each breaker that lands runs up the beach, drains back and leaves the sand dark.
uniform sampler2D u_pattern;
uniform vec3 u_cameraPosition,u_sunDirection;
uniform float u_storm,u_time,u_dayProgress;
const float sizes[4]=float[4](733.0,157.0,33.3,7.1);
const float SEA=-.13,PEAK_TAU=.313;
#include coast.glsl
in vec3 world;
in float phase,dist,fade;
out vec4 color;
float sat(float x) { return clamp(x,0.0,1.0); }
vec3 tone(vec3 c) { c*=.6;return pow(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0.0,1.0),vec3(1.0/2.2)); }
// Height above sea level this wave climbs to.
// TODO(human): choose how wave size maps to runup. The working default is below.
float reach(float m) { return min(.66,.24+shoreAmplitude(m,world.z)*.7); }
// Fast uprush, slower drain that overlaps the next wave by .35 of a cycle.
float climb(float tau) { return smoothstep(0.0,PEAK_TAU,tau)*(1.0-smoothstep(PEAK_TAU,1.35,tau)); }
float fringe(float m) {
    vec4 cusp=texture(u_pattern,vec2(world.z/14.0,m*.37));
    vec4 fine=texture(u_pattern,vec2(world.z/4.3,m*.61));
    return (cusp.z-.5)*.068+(cusp.w-.5)*.036+(fine.w-.5)*.016;
}
void main() {
    float m=floor(phase),tau=phase-m,ground=world.y-.03;
    // Low-frequency cusps so each wave's edge wanders along the beach instead of a straight line.
    float ragged=fringe(m),previousRagged=fringe(m-1.0);
    float current=SEA+(reach(m)+ragged)*climb(tau),previous=SEA+(reach(m-1.0)+previousRagged)*climb(tau+1.0);
    float level=max(current,previous),thick=level-ground;
    float wet=smoothstep(0.0,.012,thick);

    // Foam rides with the sheet: its texture coordinate follows the moving front.
    vec2 uv=vec2(world.z,dist+(level-SEA)/.10)*.31;
    vec4 a=texture(u_pattern,uv),b=texture(u_pattern,mat2(.8,.6,-.6,.8)*uv*2.37+vec2(.31,.77));
    float rush=1.0-smoothstep(.18,.55,tau),edge=exp(-max(thick,0.0)*22.0)*wet;
    float cover=edge*mix(.8,1.25,rush)+wet*(rush*.3+.08);
    float threshold=1.05-cover*1.1,foam=smoothstep(threshold-.07,threshold+.07,a.x*.62+b.x*.38)*(a.y*.25+.8)*wet;
    foam+=edge*rush*smoothstep(0.0,.02,previous-SEA)*exp(-abs(current-previous)*70.0)*.65;

    // Sand stays dark where the last two waves reached, drying between them.
    float reached=max(smoothstep(0.0,.05,SEA+reach(m)+ragged-ground)*step(PEAK_TAU,tau)*exp(-(tau-PEAK_TAU)*1.4),
        smoothstep(0.0,.05,SEA+reach(m-1.0)+previousRagged-ground)*exp(-(1.0+tau-PEAK_TAU)*1.4));

    float warmth=1.0-sin(.055+u_dayProgress*3.03159);
    vec3 sun=mix(vec3(3.2,3.0,2.7),vec3(3.2,1.75,.9),warmth)*(1.0-u_storm*.94),amb=mix(vec3(.28,.36,.5),vec3(.12,.17,.22),u_storm);
    vec3 sheetColor=amb*.16+sun*.012;
    vec3 foamColor=(sun*(max(u_sunDirection.y,0.0)*.75+.25)/3.14159265+amb*.95)*.85;
    float aFoam=sat(foam),aSheet=wet*mix(.22,.4,sat(thick/.12))*(1.0-aFoam),aDamp=reached*.34*(1.0-wet);
    float alpha=aFoam+aSheet+aDamp;
    if(alpha<.002)discard;
    vec3 c=tone((foamColor*aFoam+sheetColor*aSheet)/alpha);
    float fog=1.0-exp(-length(u_cameraPosition-world)*mix(.0016,.0145,u_storm*u_storm));
    color=vec4(mix(c,mix(vec3(.75,.79,.74),vec3(.34,.42,.46),u_storm),fog),alpha*fade);
}
