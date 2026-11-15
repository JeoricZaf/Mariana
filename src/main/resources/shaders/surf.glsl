// One Eulerian foam field for the moving water and the sand carrier.
vec4 surfPattern(vec2 p) {
    vec2 uv=(p+vec2(u_time*.35,0.0))*.16;
    vec4 a=texture(u_foamPattern,uv),b=texture(u_foamPattern,mat2(.8,.6,-.6,.8)*uv*2.37+vec2(.31,.77));
    return vec4(a.x*.62+b.x*.38,a.y*.25+.8,a.z,b.w);
}
float surfFoam(vec2 p,vec2 lag) {
    vec4 br;float roller=coastProfile(lag,999.0,br).w,age=fract(coastPhase(lag)+.25)-.25;
    float live=smoothstep(-.16,-.08,age)*(1.0-smoothstep(.45,.65,age));
    float lace=exp(-max(age,0.0)*7.0)*smoothstep(0.0,.035,age)*smoothstep(.55,1.05,br.x);
    float cover=min(.78,roller*1.35+lace*.65)*live;
    vec4 pat=surfPattern(p);float threshold=1.05-cover*1.1;
    return smoothstep(threshold-.09,threshold+.09,pat.x)*pat.y;
}
// A narrow, textured runout continues beyond the instantaneous sea/sand contact.
float surfRunout(vec2 p,float ground,float sea) {
    vec4 pat=surfPattern(p);
    // Preserve full foam through the first 3cm above contact, even in dark texture patches.
    float edge=max(sea+.04,sea+.045+clamp((pat.x-.2)*1.7,0.0,1.0)*.15+(pat.w-.5)*.03);
    return 1.0-smoothstep(edge-.008,edge+.008,ground);
}
