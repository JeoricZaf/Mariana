#version 430
// Each breaker that lands runs up the beach, drains back and leaves the sand dark.
uniform sampler2D u_foamPattern,u_sceneColor;
uniform vec2 u_resolution;
uniform vec3 u_cameraPosition,u_sunDirection;
uniform float u_storm,u_time,u_dayProgress;
const float sizes[4]=float[4](733.0,157.0,33.3,7.1);
const float SEA=-.13,PEAK_TAU=.313;
#include coast.glsl
#include surf.glsl
in vec3 world;
in float phase,dist,fade,sea;
in vec2 lag;
out vec4 color;
float sat(float x) { return clamp(x,0.0,1.0); }
vec3 tone(vec3 c) { c*=.6;return pow(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0.0,1.0),vec3(1.0/2.2)); }
// Height above sea level this wave climbs to.
float reach(float m) { return min(.43,.20+shoreAmplitude(m,world.z)*.4); }
// Fast uprush, slower drain that overlaps the next wave by .35 of a cycle.
float climb(float tau) { return smoothstep(0.0,PEAK_TAU,tau)*(1.0-smoothstep(PEAK_TAU,1.35,tau)); }
float fringe(float m) {
    vec4 cusp=texture(u_foamPattern,vec2(world.z/14.0,m*.37));
    vec4 fine=texture(u_foamPattern,vec2(world.z/4.3,m*.61));
    vec4 detail=surfPattern(world.xz);
    return (cusp.z-.5)*.068+(cusp.w-.5)*.036+(fine.w-.5)*.016+(detail.x-.45)*.10+(detail.w-.5)*.04;
}
void main() {
    // Fade every layer at the beach lip, including joined sea foam and lingering dampness.
    float inland=smoothstep(-.5,0.0,dist);
    if(inland==0.0)discard;
    vec2 screen=gl_FragCoord.xy/u_resolution;
    float m=floor(phase),tau=phase-m,ground=world.y;
    // Low-frequency cusps so each wave's edge wanders along the beach instead of a straight line.
    float ragged=fringe(m),previousRagged=fringe(m-1.0);
    float current=SEA+(reach(m)+ragged)*climb(tau),previous=SEA+(reach(m-1.0)+previousRagged)*climb(tau+1.0);
    float level=max(current,previous),thick=level-ground;
    float wet=smoothstep(.002,.006,thick);

    vec4 pat=surfPattern(world.xz);
    float rush=1.0-smoothstep(.18,.55,tau),edge=exp(-max(thick,0.0)*22.0)*wet;
    float cover=edge*mix(.65,.9,rush)+wet*(rush*.3+.08);
    float threshold=1.05-cover*1.1;
    float foam=smoothstep(threshold-.07,threshold+.07,pat.x)*pat.y*wet;
    float joined=surfFoam(world.xz,lag)*surfRunout(world.xz,ground,sea);
    foam=max(foam*smoothstep(.08,.2,ground-sea),joined);
    wet=max(wet,surfRunout(world.xz,ground,sea)*.75);

    // Sand stays dark where the last two waves reached, drying between them.
    float reached=max(smoothstep(0.0,.05,SEA+reach(m)+ragged-ground)*step(PEAK_TAU,tau)*exp(-(tau-PEAK_TAU)*1.4),
        smoothstep(0.0,.05,SEA+reach(m-1.0)+previousRagged-ground)*exp(-(1.0+tau-PEAK_TAU)*1.4));

    float warmth=1.0-sin(.055+u_dayProgress*3.03159);
    vec3 sun=mix(vec3(3.2,3.0,2.7),vec3(3.2,1.75,.9),warmth)*(1.0-u_storm*.94),amb=mix(vec3(.28,.36,.5),vec3(.12,.17,.22),u_storm);
    vec3 sheetColor=amb*.16+sun*.012;
    vec3 foamColor=(sun*(max(u_sunDirection.y,0.0)*.75+.25)/3.14159265+amb*.95)*.85;
    float aFoam=sat(foam),aSheet=wet*mix(.22,.4,sat(thick/.12))*(1.0-aFoam)*smoothstep(.02,.08,ground-sea),aDamp=reached*.34*(1.0-wet);
    float alpha=aFoam+aSheet+aDamp;
    if(alpha*inland<.002)discard;
    vec3 c=(tone(foamColor)*aFoam+tone(sheetColor)*aSheet)/alpha;
    float fog=1.0-exp(-length(u_cameraPosition-world)*mix(.0016,.0145,u_storm*u_storm));
    c=mix(c,mix(vec3(.75,.79,.74),vec3(.34,.42,.46),u_storm),fog);
    color=vec4(mix(texture(u_sceneColor,screen).rgb,c,alpha*inland),fade);
}
