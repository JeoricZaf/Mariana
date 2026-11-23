// Crests run in from either rail and collapse at the hull.
uniform vec4 u_wave; // age, strength, first impact time, time between impacts
uniform ivec2 u_wavePattern; // port-side bit mask, crest count

float hazard(vec2 p) {
    if(u_wave.y<=0.0)return 0.0;
    float age=u_wave.x;
    float height=0.0;
    for(int crest=0;crest<u_wavePattern.y;crest++) {
        float n=float(crest);
        float center=2.4+7.0*(u_wave.z+n*u_wave.w-age);
        float side=(u_wavePattern.x & (1 << crest))==0?1.0:-1.0;
        float q=p.x*side-center;
        if(abs(q)>11.0)continue;
        float distance=q/(2.25+n*.38);
        float approach=exp(-distance*distance);
        height+=approach*(2.9-n*.20)*smoothstep(-5.0,.5,center);
    }
    return height*(1.0-smoothstep(13.0,23.0,abs(p.y+2.5)))*u_wave.y;
}
