// Three crests run in from the chosen side and collapse at the hull.
float hazard(vec2 p) {
    if(u_wave.z<=0.0)return 0.0;
    float age=u_wave.x;
    float height=0.0;
    for(int crest=0;crest<3;crest++) {
        float n=float(crest);
        float center=2.4+7.0*(3.5+n*4.0-age);
        float q=p.x*u_wave.y-center;
        if(abs(q)>11.0)continue;
        float approach=exp(-pow(q/(2.25+n*.38),2.0));
        height+=approach*(2.9-n*.20)*smoothstep(-5.0,.5,center);
    }
    return height*(1.0-smoothstep(13.0,23.0,abs(p.y+2.5)))*u_wave.z;
}
