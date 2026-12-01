// Shared display-space atmosphere for the background and water reflection.
float boldCloudCover() {
    return smoothstep(.16,.70,max(u_storm,u_fogAmount));
}
vec3 boldHorizon() {
    float day=smoothstep(.08,.65,u_sunDirection.y);
    vec3 clear=mix(vec3(1.0,.66,.29),vec3(.69,.86,.86),day);
    vec3 overcast=mix(vec3(.64,.58,.56),vec3(.60,.66,.68),day);
    return mix(clear,overcast,boldCloudCover());
}
// u_predawn: the Morning before dawn (1 = dark blue sky, 0 = the 05:00 sky at sea). Unset is 0.
uniform float u_predawn;
float skyHash(vec2 p) {
    p=fract(p*vec2(.1031,.11369));
    p+=dot(p,p.yx+19.19);
    return fract(p.x*p.y*(p.x+p.y));
}
float skyNoise(vec2 p) {
    vec2 i=floor(p),f=fract(p);
    f=f*f*f*(f*(f*6.0-15.0)+10.0);
    return mix(mix(skyHash(i),skyHash(i+vec2(1,0)),f.x),
               mix(skyHash(i+vec2(0,1)),skyHash(i+vec2(1)),f.x),f.y);
}
float skyCloud(vec2 p) {
    float n=skyNoise(p)*.55;
    p=p*2.03+17.4;n+=skyNoise(p)*.27;
    p=p*2.01-8.2;n+=skyNoise(p)*.12;
    return n+skyNoise(p*2.04+13.1)*.06;
}
vec3 atmosphereDirection(vec3 rd, bool clouds) {
    float elevation=max(u_sunDirection.y,0.0);
    float warmth=1.0-smoothstep(.08,.65,elevation);
    vec3 zenith=mix(vec3(.16,.43,.72),vec3(.19,.27,.46),warmth);
    vec3 horizon=mix(vec3(.72,.84,.91),vec3(.98,.59,.33),warmth);
    zenith=mix(zenith,vec3(.075,.12,.17),u_storm);
    horizon=mix(horizon,vec3(.34,.42,.46),u_storm);
    vec3 color=mix(horizon,zenith,pow(max(rd.y,0.0),.45));
    float sun=max(dot(rd,u_sunDirection),0.0);
    vec3 sunlight=mix(vec3(1.0,.96,.82),vec3(1.0,.57,.26),warmth);
    color+=sunlight*(pow(sun,24.0)*.14+pow(sun,320.0)*.32)*(1.0-u_storm);
    color+=sunlight*smoothstep(.99988,.99995,sun)*1.8*(1.0-u_storm);

    if (clouds && rd.y > 0.0) {
        vec2 uv=rd.xz/(max(rd.y,0.0)+.18)*.85+vec2(u_time*.005,u_time*.002);
        uv+=skyNoise(uv*.6)*.65;
        float density=skyCloud(uv);
        float cover=smoothstep(mix(.48,.22,u_storm),mix(.72,.57,u_storm),density);
        cover*=smoothstep(.0,.09,rd.y);
        float edge=smoothstep(.30,.72,density);
        vec3 lit=mix(vec3(.98,.97,.93),vec3(.45,.49,.53),u_storm);
        lit=mix(lit,vec3(1.0,.68,.45),warmth*(1.0-u_storm)*.55);
        vec3 shade=mix(vec3(.64,.73,.81),vec3(.14,.20,.26),u_storm);
        color=mix(color,mix(shade,lit,edge),cover*.97);
    }
    color=mix(color,horizon,exp(-abs(rd.y)*22.0)*.30);
    float heatHaze=u_heat*(1.0-u_storm*.8);
    color=mix(color,color*vec3(1.10,1.035,.88)+vec3(.018,.008,0),heatHaze*.58);
    color=mix(color,vec3(.89,.78,.59),exp(-abs(rd.y)*13.0)*heatHaze*.21);
    color=mix(color,vec3(.43,.51,.53),u_fogAmount*(.42+exp(-abs(rd.y)*4.0)*.48));
    if(u_predawn>0.0) {
        vec3 night=mix(vec3(.075,.10,.18),vec3(.016,.028,.072),pow(max(rd.y,0.0),.5));
        vec2 east=normalize(u_sunDirection.xz+vec2(1e-4));
        float toward=max(dot(normalize(rd.xz+vec2(1e-4)),east),0.0);
        night+=vec3(.15,.085,.055)*pow(toward,5.0)*exp(-max(rd.y,0.0)*8.0);
        color=mix(color,night,u_predawn);
    }
    return color+vec3(.58,.67,.76)*u_lightning*.72;
}

vec3 atmosphere(vec3 rd) {
    return atmosphereDirection(rd, true);
}
