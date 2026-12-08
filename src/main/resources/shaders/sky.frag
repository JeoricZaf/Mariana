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
uniform float u_boltSeed;
uniform float u_heat;
uniform float u_fogAmount;
uniform float u_submersion;
uniform int u_retro;

#include atmosphere.glsl
#include underwater.glsl

// The bolt's sideways offset at height y: a seeded zigzag of short straight segments.
float boltOffset(float y, float segments, float salt, float spread) {
    float segment=y*segments;
    float joint=floor(segment);
    return (mix(skyHash(vec2(joint,salt)),skyHash(vec2(joint+1.0,salt)),fract(segment))-.5)*spread;
}

vec3 stormBolt(vec3 rd) {
    float seed=u_boltSeed;
    // Each strike keeps the story's bearing ahead of the bow, turned a few degrees by its seed.
    float yaw=(skyHash(vec2(seed,7.0))-.5)*.30;
    vec2 ahead=mat2(cos(yaw),sin(yaw),-sin(yaw),cos(yaw))*vec2(.42,-.9075);
    float along=dot(rd.xz,ahead);
    float across=dot(rd.xz,vec2(-ahead.y,ahead.x));
    if(along<=0.0 || abs(across)>.14) return vec3(0.0);
    float salt=31.0+seed*13.0;
    float segments=mix(22.0,32.0,skyHash(vec2(seed,3.0)));
    float channel=boltOffset(rd.y,segments,salt,.085);
    float gap=abs(across-channel);
    float taper=smoothstep(.015,.04,rd.y)*(1.0-smoothstep(.37,.46,rd.y));
    float light=taper*(1.6*exp(-gap*420.0)+.20*exp(-gap*65.0));
    // One fork leaves the channel at a seeded height and dies out as it falls.
    float forkTop=mix(.17,.30,skyHash(vec2(seed,5.0)));
    float drop=forkTop-rd.y;
    if(drop>0.0 && drop<.11) {
        float lean=(skyHash(vec2(seed,9.0))<.5?-1.0:1.0)*mix(.22,.42,skyHash(vec2(seed,11.0)));
        float fork=boltOffset(forkTop,segments,salt,.085)+drop*lean+boltOffset(rd.y,segments*1.7,salt+5.0,.035);
        float fade=1.0-drop/.11;
        float forkGap=abs(across-fork);
        light+=fade*fade*(.9*exp(-forkGap*520.0)+.10*exp(-forkGap*80.0));
    }
    return vec3(.78,.88,1.0)*light;
}

// Faint pre-dawn stars, fixed to the sky.
float skyStars(vec3 rd) {
    vec3 p=rd*140.0;
    vec3 cell=floor(p);
    vec2 key=cell.xy+cell.z*vec2(37.1,17.7);
    float h=skyHash(key);
    if(h<.975) return 0.0;
    vec3 offset=vec3(skyHash(key+3.1),skyHash(key+7.3),skyHash(key+1.7))-.5;
    float d=length(fract(p)-.5-offset*.55);
    return smoothstep(.20,.05,d)*mix(.35,1.0,(h-.975)/.025);
}

void main() {
    vec4 world=u_invProjectionView*vec4(v_uv*2.0-1.0,1.0,1.0);
    vec3 rd=normalize(world.xyz/world.w-u_cameraPosition);
    float warmth=skyWarmth(), side=skySunSide(rd);
    vec3 sunlight=skySunTint(warmth);
    float sunCos=dot(rd,u_sunDirection);
    float daylight=smoothstep(-.02,.06,u_sunDirection.y)*(1.0-u_storm);
    vec3 horizon;
    vec3 color=skyGradient(rd,warmth,side,horizon);

    // Cumulus: the shared fetch, eroded edges, and a second fetch toward the sun for lit tops.
    vec2 uv=cloudUv(rd);
    float density=cloudDensity(cloudTexture(uv));
    vec4 fine=cloudTexture(mat2(.8,-.6,.6,.8)*uv*2.7+vec2(.37,.71));
    // Storm decks stay smooth: detail and erosion are fair-weather edges.
    density+=((fine.g-.5)*.08-(fine.a-.5)*.10*(1.0-smoothstep(.45,.75,density)))*(1.0-.75*u_storm);
    float cover=cloudCover(density,rd.y);
    vec2 toSun=normalize(u_sunDirection.xz+vec2(1e-4,0.0))*.035;
    float sunward=cloudDensity(cloudTexture(uv+toSun));
    float sunlit=clamp(.5+(density-sunward)*4.5,0.0,1.0);
    vec3 lit, shade;
    cloudPalette(warmth,side,lit,shade);
    float edge=smoothstep(.30,.72,density);
    float tone=edge*mix(1.0,.50+.65*sunlit,.75*daylight);
    // Henyey-Greenstein forward scattering: thin cloud near the sun glows at its rim.
    float g=.72;
    float phase=(1.0-g*g)/pow(1.0+g*g-2.0*g*sunCos,1.5)*.045;
    float thin=1.0-smoothstep(.42,.80,density);
    vec3 cloud=mix(shade,lit,clamp(tone,0.0,1.0))+sunlight*phase*thin*daylight;
    color=mix(color,cloud,cover*.97);

    // Cirrus: a higher, flatter shell drifting across the cumulus.
    vec2 cirrusUv=mat2(.6,.8,-.8,.6)*rd.xz*cloudShell(rd.y,4.0)*.07+vec2(u_time*.0021,-u_time*.0009);
    float streak=cloudTexture(cirrusUv).b;
    float cirrus=smoothstep(.60,.90,streak)*smoothstep(.08,.40,rd.y)*(1.0-u_storm)*(1.0-cover)*.26;
    vec3 cirrusColor=mix(vec3(.95,.97,1.0),vec3(1.0,.72,.55),warmth*mix(.35,1.0,side));
    color=mix(color,cirrusColor,cirrus);

    // Storm scud: dark low rags racing under the deck of cloud.
    if(u_storm>.5) {
        vec2 scudUv=rd.xz*cloudShell(rd.y,30.0)*.33+vec2(u_time*.011,u_time*.006);
        vec4 rag=cloudTexture(scudUv);
        float scud=smoothstep(.50,.72,rag.r*.7+rag.a*.3)*smoothstep(.5,.95,u_storm)*smoothstep(.0,.06,rd.y)*.72;
        color=mix(color,vec3(.085,.11,.135),scud);
        cover=max(cover,scud);
    }

    // The sun disc, hidden by the cloud in front of it.
    float open=(1.0-cover)*(1.0-cover);
    color+=sunlight*smoothstep(.99988,.99995,sunCos)*1.8*(1.0-u_storm)*open;
    color=skyAir(color,rd,horizon,cover);

    if(u_predawn>0.0 && rd.y>0.0) {
        vec2 east=normalize(u_sunDirection.xz+vec2(1e-4));
        float toward=max(dot(normalize(rd.xz+vec2(1e-4)),east),0.0);
        float dawn=pow(toward,3.0)*exp(-rd.y*3.0);
        color+=vec3(.82,.88,1.0)*skyStars(rd)*(1.0-cover)*smoothstep(.05,.30,rd.y)*(1.0-dawn)*u_predawn*.85;
    }

    // Sheet lightning lights the cloud from inside; clear gaps get a milder flash.
    float sheet=.22+cover*(.30+.45*density);
    color+=vec3(.58,.67,.76)*u_lightning*sheet;
    if(u_stormBolt>0.0 && rd.y>.015 && rd.y<.46) color+=stormBolt(rd);
    // Below the surface, rays that miss the ocean mesh look into the water column.
    color=mix(color,underwaterHaze(rd),u_submersion);
    color+=(skyHash(gl_FragCoord.xy)-.5)/280.0;
    gl_FragColor=vec4(color,1.0);
}
