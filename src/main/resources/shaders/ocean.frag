#version 130
// Tidewater WaterMaterial / WaterSurface adaptation (MIT © 2026 DRG Software Solutions LLC).
uniform vec3 u_cameraPosition,u_sunDirection;
uniform float u_time,u_storm,u_dayProgress,u_lightning,u_heat,u_fogAmount;
uniform sampler2DArray u_derivatives;
uniform sampler2D u_sceneColor,u_sceneDepth,u_foamPattern;
uniform mat4 u_invProjectionView,u_projectionView;
uniform mat4 u_hullTransform,u_inverseHullTransform;
uniform float u_travelWake;
uniform int u_hull;
uniform vec2 u_resolution;
uniform int u_flowCount;
uniform vec4 u_flowImpacts[8];
uniform int u_fishingSplashCount;
uniform vec4 u_fishingSplashes[8];
uniform float u_windSpeed;
uniform sampler2D u_wake;
uniform sampler2DArray u_caustics;
uniform int u_reflectionSteps,u_causticsEnabled;
uniform int u_retro;
varying vec3 v_world;
varying vec2 v_lag;
varying float v_foam;
varying vec3 v_surfaceNormal;
const float PI=3.14159265359;
const float sizes[4]=float[4](733.0,157.0,33.3,7.1);
#include coast.glsl
#include surf.glsl
float sat(float x) { return clamp(x,0.0,1.0); }
#include balance-waves.glsl
float hash(vec2 p) { return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453); }
float noise(vec2 p) {
    vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1)),f.x),f.y);
}
float fbm(vec2 p) { float v=noise(p)*.55;p=p*2.03+17.4;v+=noise(p)*.26;p=p*2.01-8.2;v+=noise(p)*.13;p=p*2.04+13.1;return v+noise(p)*.06; }
float fishingFoam(vec2 position) {
    float result=0.0;
    for(int i=0;i<u_fishingSplashCount;i++) {
        vec4 mark=u_fishingSplashes[i];
        float age=u_time-mark.z;
        if(age<0.0||age>=.7)continue;
        vec2 offset=position-mark.xy;
        float radius=.08+age*(.68+mark.w*.38);
        if(dot(offset,offset)>pow(radius+.18,2.0))continue;
        float broken=noise(position*21.0+mark.xy*2.0);
        float band=abs(length(offset)-radius-(broken-.5)*.065);
        float ring=1.0-smoothstep(.018,.075,band);
        float flecks=smoothstep(.40,.75,noise(position*53.0-mark.xy*3.0));
        result=max(result,ring*flecks*mark.w*(1.0-smoothstep(.05,.7,age)));
    }
    return result;
}
float fresnel(float c,float eta) {
    c=sat(c);float g2=eta*eta-1.0+c*c;if(g2<0.0)return 1.0;
    float g=sqrt(g2),a=(g-c)/(g+c),b=(c*(g+c)-1.0)/(c*(g-c)+1.0);
    return .5*a*a*(b*b+1.0);
}
#include atmosphere.glsl
vec3 sky(vec3 rd) {
    return pow(max(atmosphere(rd),vec3(0)),vec3(2.2))*1.6;
}
vec3 worldAt(vec2 uv,float depth) { vec4 p=u_invProjectionView*vec4(uv*2.0-1.0,depth*2.0-1.0,1);return p.xyz/p.w; }
vec2 screenAt(vec3 p) { vec4 q=u_projectionView*vec4(p,1);return q.xy/q.w*.5+.5; }
vec3 tone(vec3 c) { c*=.6;return pow(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0.0,1.0),vec3(1.0/2.2)); }
// Main hull mesh 0103, measured horizontal sections in asset coordinates.
// The asset is rotated 180 degrees relative to the shared boat transform.
// Keep the cut slightly inside the shell so surrounding water is not removed.
bool insideMainHull(vec3 world) {
    vec3 p=(u_inverseHullTransform*vec4(world,1.0)).xyz;
    float z=-p.z;
    if(p.y<.68 || p.y>1.45 || z< -6.0 || z>6.0) return false;
    const float low[13]=float[13](.077,.317,.477,.581,.641,.666,.665,.642,.595,.517,.401,.221,0.0);
    const float mid[13]=float[13](.175,.427,.595,.708,.777,.811,.815,.793,.743,.661,.539,.366,.112);
    const float high[13]=float[13](.235,.511,.690,.805,.870,.930,.938,.916,.863,.775,.644,.461,.190);
    float section=z+6.0;
    int i=min(int(floor(section)),11);
    float t=section-float(i);
    float a=mix(low[i],low[i+1],t), b=mix(mid[i],mid[i+1],t), c=mix(high[i],high[i+1],t);
    float width=p.y<1.0?mix(a,b,clamp((p.y-.7)/.3,0.0,1.0)):mix(b,c,clamp((p.y-1.0)/.3,0.0,1.0));
    return abs(p.x)<max(width-.015,0.0);
}
void main() {
    if(u_hull==0 && insideMainHull(v_world)) discard;
    bool retro=u_retro!=0&&u_hull==0;
    vec3 V=normalize(u_cameraPosition-v_world),L=u_sunDirection;
    float footprint=max(length(fwidth(v_lag)),.0001);
    vec2 wind=vec2(.9063,.4226),p=v_lag-wind*u_time*u_windSpeed*.7;
    float gust=sat((fbm(p/155.0)*.62+fbm(p/46.0+u_time*.0009)*.38-.5)*2.4+.5);
    float across=dot(v_lag,vec2(-wind.y,wind.x))+(noise(p/50.0)-.5)*26.0;
    float slick=smoothstep(.64,.76,noise(vec2(dot(v_lag,wind)/275.0,across/17.5)))*(1.0-gust*.8)*(1.0-u_storm);
    float streak=smoothstep(.68,.82,noise(vec2(dot(v_lag,wind)/95.0,across/2.75)))*u_storm*.3;
    float rough=mix(.5,1.5,gust)*(1.0-slick*.8)*(1.0-streak*1.5);
    vec4 d=vec4(0);
    float seaDepth=coastDepth(v_lag);
    for(int c=0;c<4;c++) {
        float detail=retro&&c>=2?(c==2?.65:.25):1.0;
        d+=texture(u_derivatives,vec3(v_lag/sizes[c],float(c)))*(c>=2?rough:c==1?mix(1.0,rough,.4):1.0)
            *(u_hull==1?.035:attenuate(c,seaDepth))*detail;
    }
    vec2 slopes=d.xy/max(d.zw+1.0,vec2(.2));
    float nearV=(1.0-smoothstep(.01,.04,footprint))*rough;
    mat2 r1=mat2(.808,.589,-.589,.808),r2=mat2(-.539,.843,-.843,-.539);
    vec2 g1=texture(u_derivatives,vec3(r1*v_lag*7.3/7.1,3)).xy,g2=texture(u_derivatives,vec3(r2*v_lag*3.1/7.1,3)).xy;
    slopes+=(transpose(r1)*g1*.55+transpose(r2)*g2*.35)*nearV*(u_hull==1?.035:retro?.22:1.0);
    if(u_hull==0&&seaDepth<26.0)slopes+=vec2(coastWave(v_lag+vec2(.15,0)).y-coastWave(v_lag-vec2(.15,0)).y,coastWave(v_lag+vec2(0,.15)).y-coastWave(v_lag-vec2(0,.15)).y)/.3;
    vec4 wake=u_hull==1?vec4(0):texture(u_wake,clamp(v_world.xz/204.8+.5,0.0,1.0));slopes+=wake.yz;
    float hazardH=u_hull==1?0.0:hazard(v_world.xz);
    if(u_hull==0)slopes+=vec2(hazard(v_world.xz+vec2(.12,0))-hazard(v_world.xz-vec2(.12,0)),hazard(v_world.xz+vec2(0,.12))-hazard(v_world.xz-vec2(0,.12)))/.24;
    vec3 N=normalize(vec3(-slopes.x,1,-slopes.y));
    if(u_hull==1) {
        vec3 up=normalize(mat3(u_hullTransform)*vec3(0,1,0));
        vec3 geometric=normalize(v_surfaceNormal);
        if(dot(geometric,up)<0.0)geometric=-geometric;
        N=normalize(geometric+mat3(u_hullTransform)*vec3(-slopes.x,0,-slopes.y));
    }
    N=normalize(N+V*max(-dot(N,V)+.03,0.0));
    float jac=(d.z+1.0)*(d.w+1.0);
    float movingFoam=0.0;
    if(u_hull==0&&u_travelWake>0.0) {
        vec3 local=(u_inverseHullTransform*vec4(v_world,1.0)).xyz;
        float aft=local.z-2.0;
        float rim=abs(abs(local.x)-(.8+.22*aft));
        movingFoam=u_travelWake*smoothstep(0.0,3.0,aft)*(1.0-smoothstep(9.0,29.0,aft))
            *max(.95*(1.0-smoothstep(.18,1.4,rim)),.6*exp(-local.x*local.x*.6));
    }
    float foamBias=.5+.16*(.2+u_roughness*.8)+.01*clamp(u_windSpeed-7.0,-5.0,12.0);
    float coverage=sat((v_foam+sat((foamBias-.15-jac)*2.0))*mix(.5,1.5,gust)+streak*.5);
    coverage=max(coverage,movingFoam);
    coverage=max(coverage,smoothstep(1.0,1.7,hazardH)*(.65+noise(v_world.xz*3.0)*.35));
    float flowFoam=0.0;
    for(int i=0;i<u_flowCount;i++) {
        float distance=length((u_hull==1?v_lag:v_world.xz)-u_flowImpacts[i].xy);
        flowFoam+=u_flowImpacts[i].z*exp(-distance*distance/ .014)
            *(.65+.35*noise((u_hull==1?v_lag:v_world.xz)*55.0-u_time*1.8));
    }
    coverage=u_hull==1?sat(flowFoam):sat(coverage+wake.w+flowFoam);
    float foam=u_hull==1?coverage*smoothstep(.25,.70,noise(v_lag*90.0-u_time*2.0)):0.0;
    float turbid=u_hull==1?0.0:1.0-smoothstep(.5,6.0,seaDepth);
    if(u_hull==0&&seaDepth<9.0)foam=surfFoam(v_world.xz,v_lag);
    float NdV=max(dot(N,V),.0001),F=fresnel(NdV,1.333);
    if(u_hull==1)F=mix(F,1.0,.08);
    float mss=.003+u_windSpeed*.00512,unresolved=sat(log2(110.0/(PI/footprint))/9.0);
    float alpha2=.035*.035+mss*2.0*unresolved*rough*rough+foam*.2;
    vec3 Rraw=reflect(-V,N),R=normalize(vec3(Rraw.x,max(Rraw.y,.004)+sqrt(mss*unresolved)*1.3*(1.0-max(Rraw.y,0.0)),Rraw.z));
    vec3 refl=mix(sky(vec3(R.x,.01,R.z))*.35,sky(R),smoothstep(-.12,.08,Rraw.y));
    if(Rraw.y<.45&&F>.05) {
        float prev=0.0;
        for(int i=0;i<24;i++) {
            if(i>=u_reflectionSteps)break;
            float len=.3*pow(1.25,float(i));vec3 q=v_world+Rraw*len;vec2 uv=screenAt(q);
            if(any(lessThan(uv,vec2(.005)))||any(greaterThan(uv,vec2(.995))))break;
            float dep=texture(u_sceneDepth,uv).r;vec3 hit=worldAt(uv,dep);
            float delta=length(q-u_cameraPosition)-length(hit-u_cameraPosition);
            if(dep<.99999&&delta>0.0&&delta<max(.5,len*.12)&&prev<0.0&&hit.y>-.15) {
                float edge=smoothstep(0.0,.10,min(min(uv.x,uv.y),min(1.0-uv.x,1.0-uv.y)));
                refl=mix(refl,pow(texture(u_sceneColor,uv).rgb,vec3(2.2))*1.6,edge);break;
            }prev=delta;
        }
    }
    vec3 H=normalize(V+L);float NdL=max(dot(N,L),0.0),NdH=max(dot(N,H),0.0),den=NdH*NdH*(alpha2-1.0)+1.0;
    float D=alpha2/(PI*den*den);
    float visibility=.5/max(NdL*sqrt(NdV*NdV*(1.0-alpha2)+alpha2)+NdV*sqrt(NdL*NdL*(1.0-alpha2)+alpha2),.0001);
    float warmth=1.0-sin(.055+u_dayProgress*(PI-.11));
    vec3 sun=mix(vec3(3.2,3.0,2.7),vec3(3.2,1.75,.9),warmth)*(1.0-u_storm*.94)+vec3(.8,1,1.2)*u_lightning;
    vec3 sunSpec=sun*min(D*visibility*fresnel(max(dot(V,H),0.0),1.333)*NdL,400.0);
    if(retro) {
        // Emphasize broad reflected sky and sun bands over subpixel glints.
        F=mix(.28,1.0,F);
        refl*=1.12;
        vec2 towardSun=normalize(L.xz);
        vec2 fromEye=v_lag-u_cameraPosition.xz;
        float along=dot(fromEye,towardSun)*.72;
        float acrossSun=dot(fromEye,vec2(-towardSun.y,towardSun.x))*.18;
        float ripple=smoothstep(.38,.65,noise(vec2(along-u_time*.65,acrossSun)));
        float banding=mix(1.0,mix(.24,1.0,ripple),1.0-smoothstep(.3,1.6,fwidth(along)));
        float sunBand=pow(NdH,43.0)*smoothstep(.0,.12,NdL);
        sunSpec=sun*vec3(1.1,1.0,.82)*(.8*sunBand*banding)+min(sunSpec,vec3(1.0))*.12;
    }
    vec3 Tv=refract(-V,N,1.0/1.333);Tv.y=min(Tv.y,-.15);Tv=normalize(Tv);
    vec2 uv=gl_FragCoord.xy/u_resolution;float dep=texture(u_sceneDepth,uv).r;vec3 ground=worldAt(uv,dep);
    float depthV=dep<.99999?max(v_world.y-ground.y,0.0):500.0,path=min(depthV/max(-Tv.y,.15),500.0);
    // At the hull rim the resolved depth can belong to a wall above the water;
    // preserve that opaque scene color instead of turning those pixels black.
    // The last two centimetres also need the sand color when refraction is rejected.
    vec3 scene=(u_hull==1||depthV<=.02)?pow(texture(u_sceneColor,uv).rgb,vec3(2.2)):vec3(0);
    if(depthV<40.0&&ground.y<v_world.y-.02) {
        vec2 ruv=screenAt(v_world+Tv*path);float rd=texture(u_sceneDepth,clamp(ruv,.001,.999)).r;vec3 rg=worldAt(ruv,rd);
        if(rd<.99999&&rg.y<v_world.y-.02&&all(greaterThan(ruv,vec2(0)))&&all(lessThan(ruv,vec2(1))))scene=pow(texture(u_sceneColor,ruv).rgb,vec3(2.2));
        else scene=pow(texture(u_sceneColor,uv).rgb,vec3(2.2));
    }
    vec3 shoreScene=scene;
    vec3 sigA=vec3(.42,.075,.035)*(u_hull==1?.45:1.0),sigS=vec3(.012,.018,.024)+coverage*.03,sigT=sigA+sigS;
    vec3 Ls=-refract(-L,vec3(0,1,0),1.0/1.333);
    float muS=max(Ls.y,.1),muV=max(-Tv.y,.15),cosPh=dot(Tv,Ls),g=.86;
    float phase=(1.0-g*g)/(4.0*PI*pow(max(1.0+g*g-2.0*g*cosPh,.0001),1.5))*.7+.3/(4.0*PI);
    vec3 bb=sigS*.035,albedo=bb*1.32/(sigA+bb),kSun=sigT*(1.0+muV/muS),kAmb=sigT*(1.0+muV/.75);
    vec3 sunIn=sun*(1.0-fresnel(max(L.y,.02),1.333)),amb=mix(vec3(.28,.36,.5),vec3(.12,.17,.22),u_storm);
    vec3 inSun=sunIn*(sigS*phase+albedo*sigT/PI)*(1.0-exp(-kSun*path))/kSun;
    vec3 inAmb=amb*(sigS*.25+albedo*sigT)*(1.0-exp(-kAmb*path))/kAmb;
    float back=pow(sat(dot(normalize(V.xz+vec2(.00001)),-normalize(L.xz+vec2(.00001)))*.6+.4),2.5);
    float crest=sat((v_world.y+.13)*.9+.1)*(sat((1.0-N.y)*4.0)+.25);
    vec3 sss=sun*vec3(.12,.55,.45)*.06*back*crest*smoothstep(0.0,.25,L.y);
    vec3 flatT=refract(-L,vec3(0,1,0),1.0/1.333);
    vec2 cauPos=ground.xz-flatT.xz/max(-flatT.y,.15)*depthV;
    vec2 cf=texture(u_caustics,vec3(cauPos/7.1,0),1.0).xy,cb=texture(u_caustics,vec3(cauPos/33.3,1),1.0).xy;
    float cau=u_causticsEnabled==0?1.0:mix(cf.x,cf.y,sat((depthV-1.2)/2.8))*mix(cb.x,cb.y,sat((depthV-3.0)/6.0));
    // Focal planes start at 1.2 m; unattenuated offshore caustics do not fit the thin shore film.
    scene*=max(.1,1.0+(cau-1.0)*.7*(1.0-u_storm)*(1.0-coverage)*exp(-depthV*.08)*smoothstep(1.2,3.0,depthV)*(u_hull==1?1.0:attenuate(3,seaDepth)));
    vec3 transmitted=scene*exp(-sigT*path)+inSun+inAmb+sss+(sun*.06+amb)*vec3(.02,.2,.18)*turbid*smoothstep(.02,.12,depthV),foamCol=(sun*(mix(max(L.y,0.0),NdL,smoothstep(.05,.35,depthV))*.75+.25)/PI+amb*.95)*.85;
    // Resolve only the clear film to sand; foam keeps its broken edge at contact.
    vec3 litFoam=tone(foamCol+sunSpec*.05*smoothstep(.05,.35,depthV));
    vec3 water=tone(mix(transmitted,refl,F)+sunSpec);
    water=mix(water,litFoam,sat(foam));
    if(u_hull==0&&depthV<.02)water=mix(mix(pow(shoreScene,vec3(1.0/2.2)),litFoam,sat(foam)),water,smoothstep(0.0,.02,depthV));
    if(u_hull==0&&u_fishingSplashCount>0)
        water=mix(water,max(litFoam,vec3(.63,.72,.74)),fishingFoam(v_world.xz));
    float distanceV=length(v_world.xz-u_cameraPosition.xz);
    vec3 horizon=pow(sky(normalize(vec3(v_world.x-u_cameraPosition.x,.00001,v_world.z-u_cameraPosition.z)))/1.6,vec3(1.0/2.2));
    float fog=1.0-exp(-distanceV*(mix(.0016,.0145,u_storm*u_storm)+u_fogAmount*.14+(retro?.0035:0.0)));
    water=mix(water,horizon,fog);water=mix(water,water*vec3(1.08,1.025,.89),u_heat*(1.0-u_storm)*.5);
    vec3 color=water+vec3(.25,.33,.39)*u_lightning;
    gl_FragColor=vec4(color,1);
}
