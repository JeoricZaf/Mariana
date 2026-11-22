#version 130
uniform sampler2D u_sceneColor,u_sceneDepth,u_foamPattern;
uniform mat4 u_invProjectionView,u_projectionView;
uniform vec3 u_cameraPosition,u_sunDirection;
uniform vec2 u_resolution;
uniform float u_time,u_storm,u_dayProgress,u_lightning;
varying vec3 v_world,v_normal;
varying vec2 v_uv;
varying vec4 v_water;
vec3 worldAt(vec2 uv,float depth) {
    vec4 p=u_invProjectionView*vec4(uv*2.0-1.0,depth*2.0-1.0,1);return p.xyz/p.w;
}
vec3 tone(vec3 c) { c*=.6;return pow(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0.0,1.0),vec3(1.0/2.2)); }
void main() {
    vec2 uv=gl_FragCoord.xy/u_resolution;
    vec3 V=normalize(u_cameraPosition-v_world),N=normalize(v_normal);
    if(dot(N,V)<0.0)N=-N;
    float type=v_water.x,mask=1.0;
    if(type>1.5&&type<2.5) {
        vec2 p=v_uv*2.0-1.0;float r=dot(p,p);
        mask=1.0-smoothstep(.55,1.0,r);if(mask<.01)discard;
        vec3 right=normalize(dFdx(v_world)),up=normalize(dFdy(v_world));
        N=normalize(V*sqrt(max(.001,1.0-r))+right*p.x+up*p.y);
    } else {
        // Advected small-scale corrugations; geometry carries the large fluid silhouette.
        vec2 flow=type<.5?vec2((v_world.x+v_world.z)*3.0,v_world.y*6.0-u_time*7.0)
            :vec2(v_uv.x*4.0,v_uv.y-u_time*7.0+v_water.z);
        vec2 noise=texture(u_foamPattern,flow*(type<.5?1.8:.13)).rb-.5;
        N=normalize(N+vec3(noise.x,noise.y,-noise.x)*(type<.5?.38:.09));
        if(type>.5)mask=1.0-smoothstep(.58,1.0,v_uv.y);
        if(type>2.5)mask*=smoothstep(0.0,.22,v_uv.y);
        // Keep the connected liquid skin intact; detached drops carry breakup.
    }
    float F=.02037+.97963*pow(1.0-max(dot(N,V),0.0),5.0);
    vec3 reflected=reflect(-V,N);
    float warmth=1.0-sin(.055+u_dayProgress*3.03159);
    vec3 horizon=mix(vec3(.72,.79,.81),vec3(.82,.62,.43),warmth);
    vec3 environment=mix(horizon,vec3(.22,.42,.58),clamp(reflected.y,0.0,1.0));
    environment=mix(environment,vec3(.20,.28,.32),u_storm);
    vec3 reflection=pow(environment,vec3(2.2))*1.6;
    for(int i=0;i<8;i++) {
        vec3 point=v_world+reflected*(.035*pow(1.65,float(i)));
        vec4 clip=u_projectionView*vec4(point,1);if(clip.w<=0.0)break;
        vec2 sampleUV=clip.xy/clip.w*.5+.5;
        if(any(lessThan(sampleUV,vec2(.005)))||any(greaterThan(sampleUV,vec2(.995))))break;
        float depth=texture(u_sceneDepth,sampleUV).r;
        float difference=length(point-u_cameraPosition)-length(worldAt(sampleUV,depth)-u_cameraPosition);
        if(depth<.99999&&difference>0.0&&difference<.08) {
            reflection=pow(texture(u_sceneColor,sampleUV).rgb,vec3(2.2))*1.6;break;
        }
    }
    vec2 offset=(u_projectionView*vec4(N,0)).xy*v_water.w*.35;
    vec2 refractedUV=clamp(uv+offset,.001,.999);
    float dep=texture(u_sceneDepth,refractedUV).r;
    if(dep<.99999&&length(worldAt(refractedUV,dep)-u_cameraPosition)<length(v_world-u_cameraPosition))refractedUV=uv;
    vec3 background=texture(u_sceneColor,refractedUV).rgb;
    vec3 transmitted=pow(background,vec3(2.2));
    transmitted*=exp(-vec3(.18,.045,.025)*v_water.w*2.0);
    vec3 sun=mix(vec3(3.2,3.0,2.7),vec3(3.2,1.75,.9),warmth)*(1.0-u_storm*.94)+vec3(.8,1,1.2)*u_lightning;
    float highlight=pow(max(dot(N,normalize(V+u_sunDirection)),0.0),90.0)*F*12.0;
    float aeration=type>2.5?.32:type>.5&&type<1.5?.14:type>=0.0&&type<.5?.09:0.0;
    float surfaceReflection=type>=0.0&&type<.5?min(1.0,F+.055):F;
    vec3 col=mix(transmitted,reflection,surfaceReflection)+sun*highlight;
    col=mix(col,(sun*.20+vec3(.14,.20,.24))*.75,aeration);
    float gap=length(worldAt(uv,texture(u_sceneDepth,uv).r)-u_cameraPosition)-length(v_world-u_cameraPosition);
    mask*=smoothstep(0.0,type>1.5?.015:.003,gap);
    // Scene color is already tone mapped: preserve its exposure through clear water.
    gl_FragColor=vec4(clamp(background+tone(col)-tone(transmitted),0.0,1.0),mask*v_water.y);
}


