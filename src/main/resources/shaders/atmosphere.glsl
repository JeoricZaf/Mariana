// Shared display-space atmosphere for the sky, the bay's haze and the water's reflection.
// SkyLight.java mirrors atmosphereDirection(rd, true) without the sun disc and lightning: change both together.
// u_predawn: the Morning before dawn (1 = dark blue sky, 0 = the 05:00 sky at sea). Unset is 0.
uniform float u_predawn;
// CloudNoise's seamless tile: R billows, G detail, B cirrus streaks, A edge erosion.
uniform sampler2D u_cloudNoise;
#if __VERSION__ >= 130
#define cloudTexture(uv) texture(u_cloudNoise, uv)
#else
#define cloudTexture(uv) texture2D(u_cloudNoise, uv)
#endif

float skyHash(vec2 p) {
    p=fract(p*vec2(.1031,.11369));
    p+=dot(p,p.yx+19.19);
    return fract(p.x*p.y*(p.x+p.y));
}

// 1 at sunrise and sunset, 0 once the sun is high.
float skyWarmth() {
    return 1.0-smoothstep(.08,.65,max(u_sunDirection.y,0.0));
}
// 1 toward the sun's azimuth, 0 opposite it.
float skySunSide(vec3 rd) {
    vec2 sun=normalize(u_sunDirection.xz+vec2(1e-4,0.0));
    vec2 ray=rd.xz/max(length(rd.xz),1e-4);
    float side=dot(ray,sun)*.5+.5;
    return side*side*(3.0-2.0*side);
}
vec3 skySunTint(float warmth) {
    return mix(vec3(1.0,.96,.82),vec3(1.0,.57,.26),warmth);
}
// Low sun: warm Mie glow on the sun's side, the cool slate of Earth's shadow opposite.
vec3 skyHorizon(float warmth, float side) {
    vec3 solar=mix(vec3(.72,.84,.91),vec3(1.0,.60,.32),warmth);
    vec3 shadow=mix(vec3(.70,.82,.90),vec3(.56,.58,.70),warmth);
    vec3 horizon=mix(shadow,solar,side);
    return mix(horizon,vec3(.34,.42,.46),u_storm);
}

// Distance to a curved cloud shell, in shell heights: 1 overhead, about 5 at the horizon.
float cloudShell(float y, float earth) {
    y=max(y,0.0);
    return sqrt(earth*earth*y*y+2.0*earth+1.0)-earth*y;
}
vec2 cloudUv(vec3 rd) {
    return rd.xz*cloudShell(rd.y,12.0)*.21+vec2(u_time*.0012,u_time*.0005);
}
float cloudDensity(vec4 noise) {
    return noise.r*.74+noise.g*.26+.03;
}
float cloudCover(float density, float y) {
    return smoothstep(mix(.48,.22,u_storm),mix(.72,.57,u_storm),density)*smoothstep(.0,.09,y);
}
// Cloud tops in sunlight and their shaded undersides, warm on the sun's side at a low sun.
void cloudPalette(float warmth, float side, out vec3 lit, out vec3 shade) {
    float low=warmth*(1.0-u_storm);
    lit=mix(vec3(.98,.97,.93),vec3(.45,.49,.53),u_storm);
    lit=mix(lit,vec3(1.0,.68,.45),low*mix(.25,.70,side));
    shade=mix(vec3(.64,.73,.81),vec3(.14,.20,.26),u_storm);
    shade=mix(shade,vec3(.52,.50,.62),low*(1.0-side)*.45);
}

// The clear sky: horizon-to-zenith gradient, the Belt of Venus and the sun's glow.
vec3 skyGradient(vec3 rd, float warmth, float side, out vec3 horizon) {
    vec3 zenith=mix(vec3(.16,.43,.72),vec3(.19,.27,.46),warmth);
    zenith=mix(zenith,vec3(.075,.12,.17),u_storm);
    horizon=skyHorizon(warmth,side);
    float y=max(rd.y,0.0);
    vec3 color=mix(horizon,zenith,pow(y,.45));
    float band=(y-.15)/.09;
    color=mix(color,vec3(.80,.62,.66),warmth*(1.0-side)*(1.0-u_storm)*exp(-band*band)*.40);
    float sun=max(dot(rd,u_sunDirection),0.0);
    vec3 sunlight=skySunTint(warmth);
    color+=sunlight*(pow(sun,24.0)*.14+pow(sun,320.0)*.32)*(1.0-u_storm);
    color+=sunlight*pow(sun,5.0)*exp(-y*3.0)*warmth*.16*(1.0-u_storm);
    return color;
}

// Horizon haze, heat, typhoon fog and the pre-dawn night over any sky colour.
vec3 skyAir(vec3 color, vec3 rd, vec3 horizon, float cover) {
    color=mix(color,horizon,exp(-abs(rd.y)*22.0)*.30);
    float heatHaze=u_heat*(1.0-u_storm*.8);
    color=mix(color,color*vec3(1.10,1.035,.88)+vec3(.018,.008,0),heatHaze*.58);
    color=mix(color,vec3(.89,.78,.59),exp(-abs(rd.y)*13.0)*heatHaze*.21);
    color=mix(color,vec3(.43,.51,.53),u_fogAmount*(.42+exp(-abs(rd.y)*4.0)*.48));
    if(u_predawn>0.0) {
        vec3 night=mix(vec3(.075,.10,.18),vec3(.016,.028,.072),pow(max(rd.y,0.0),.5));
        vec2 east=normalize(u_sunDirection.xz+vec2(1e-4));
        float toward=max(dot(normalize(rd.xz+vec2(1e-4)),east),0.0);
        float glow=pow(toward,5.0)*exp(-max(rd.y,0.0)*8.0);
        night+=vec3(.15,.085,.055)*glow;
        // Clouds stay as dark shapes against the eastern glow, their undersides barely warmed.
        vec3 silhouette=night*.38+vec3(.055,.03,.022)*pow(toward,3.0)*exp(-max(rd.y,0.0)*4.0);
        night=mix(night,silhouette,cover*.92);
        color=mix(color,night,u_predawn);
    }
    return color;
}

// The fast path (water reflection, bay haze, horizon fog): one cloud fetch.
vec3 atmosphereDirection(vec3 rd, bool clouds) {
    float warmth=skyWarmth(), side=skySunSide(rd);
    vec3 horizon;
    vec3 color=skyGradient(rd,warmth,side,horizon);
    float cover=0.0;
    if (clouds) {
        float density=cloudDensity(cloudTexture(cloudUv(rd)));
        cover=cloudCover(density,rd.y);
        vec3 lit, shade;
        cloudPalette(warmth,side,lit,shade);
        color=mix(color,mix(shade,lit,smoothstep(.30,.72,density)),cover*.97);
    }
    float sun=max(dot(rd,u_sunDirection),0.0);
    color+=skySunTint(warmth)*smoothstep(.99988,.99995,sun)*1.8*(1.0-u_storm)*(1.0-cover);
    color=skyAir(color,rd,horizon,cover);
    return color+vec3(.58,.67,.76)*u_lightning*.72;
}

vec3 atmosphere(vec3 rd) {
    return atmosphereDirection(rd, true);
}
