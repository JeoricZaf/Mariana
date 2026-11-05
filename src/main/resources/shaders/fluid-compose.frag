#version 130
// Modified from Babylon.js fluidRenderingRender (Apache-2.0); Fifth Tide scene lighting/exposure.
uniform sampler2D u_fluidDepth,u_thickness,u_sceneColor,u_sceneDepth;
uniform sampler2D u_foamPattern;
uniform mat4 u_projection,u_inverseProjection,u_inverseView,u_projectionView,u_invProjectionView;
uniform vec2 u_fluidResolution;
uniform int u_reflectionSteps;
uniform vec3 u_cameraPosition,u_sunDirection;
uniform float u_storm,u_dayProgress,u_lightning,u_time;
uniform int u_debug;
varying vec2 v_uv;
vec3 positionAt(vec2 uv,float depth) {
    vec4 ray=u_inverseProjection*vec4(uv*2.0-1.0,1,1);
    return ray.xyz*(-depth/ray.z);
}
vec3 neighbor(vec2 uv,vec3 center) {
    float d=texture(u_fluidDepth,uv).r;
    return positionAt(uv,d);
}
vec3 worldAt(vec2 uv,float depth){vec4 p=u_invProjectionView*vec4(uv*2.0-1.0,depth*2.0-1.0,1);return p.xyz/p.w;}
vec3 tone(vec3 c){c*=.6;return pow(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0.0,1.0),vec3(1.0/2.2));}
void main() {
    float depth=texture(u_fluidDepth,v_uv).r,thickness=texture(u_thickness,v_uv).r;
    if(depth>=9999.0||depth<=0.0||thickness<.0001)discard;
    vec3 p=positionAt(v_uv,depth);vec4 clip=u_projection*vec4(p,1);
    gl_FragDepth=clip.z/clip.w*.5+.5;
    if(gl_FragDepth>=texture(u_sceneDepth,v_uv).r)discard;
    vec2 pixel=1.0/u_fluidResolution;
    vec3 right=neighbor(v_uv+vec2(pixel.x,0),p)-p,left=p-neighbor(v_uv-vec2(pixel.x,0),p);
    vec3 up=neighbor(v_uv+vec2(0,pixel.y),p)-p,down=p-neighbor(v_uv-vec2(0,pixel.y),p);
    if(abs(right.z)>abs(left.z))right=left;
    if(abs(up.z)>abs(down.z))up=down;
    vec3 N=normalize(mat3(u_inverseView)*normalize(cross(right,up)));
    vec3 world=(u_inverseView*vec4(p,1)).xyz,V=normalize(u_cameraPosition-world);
    if(dot(N,V)<0.0)N=-N;
    if(u_debug>0){gl_FragColor=vec4(u_debug==1?N*.5+.5:vec3(thickness*15.0),1);return;}
    vec2 micro=texture(u_foamPattern,world.xy*2.0+vec2(u_time*.6,-u_time*1.7)).rg-.5;
    N=normalize(N+vec3(micro.x,micro.y,-micro.x)*.08);
    float F=.02037+.97963*pow(1.0-max(dot(N,V),0.0),5.0);
    vec3 T=refract(normalize(p),normalize(cross(right,up)),1.0/1.333);
    vec2 offset=T.xy*min(thickness,.12)*.14;
    vec2 ruv=clamp(v_uv+offset,.001,.999);
    if(length(worldAt(ruv,texture(u_sceneDepth,ruv).r)-u_cameraPosition)<length(world-u_cameraPosition))ruv=v_uv;
    vec3 background=texture(u_sceneColor,ruv).rgb,transmitted=pow(background,vec3(2.2));
    transmitted*=exp(-vec3(.42,.075,.035)*min(thickness,.25));
    vec3 R=reflect(-V,N);float warmth=1.0-sin(.055+u_dayProgress*3.03159);
    vec3 environment=mix(mix(vec3(.72,.79,.81),vec3(.82,.62,.43),warmth),vec3(.22,.42,.58),clamp(R.y,0.0,1.0));
    environment=mix(environment,vec3(.20,.28,.32),u_storm);
    vec3 reflection=pow(environment,vec3(2.2))*1.6;
    for(int i=0;i<16;i++) {
        if(i>=u_reflectionSteps)break;
        vec3 q=world+R*(.025*pow(1.5,float(i)));vec4 projected=u_projectionView*vec4(q,1);
        if(projected.w<=0.0)break;vec2 uv=projected.xy/projected.w*.5+.5;
        if(any(lessThan(uv,vec2(.005)))||any(greaterThan(uv,vec2(.995))))break;
        float dep=texture(u_sceneDepth,uv).r;
        float delta=length(q-u_cameraPosition)-length(worldAt(uv,dep)-u_cameraPosition);
        if(dep<.99999&&delta>0.0&&delta<.10){reflection=pow(texture(u_sceneColor,uv).rgb,vec3(2.2))*1.6;break;}
    }
    vec3 sun=mix(vec3(3.2,3.0,2.7),vec3(3.2,1.75,.9),warmth)*(1.0-u_storm*.94)+vec3(.8,1,1.2)*u_lightning;
    float glint=pow(max(dot(N,normalize(V+u_sunDirection)),0.0),110.0)*F*9.0;
    vec3 lit=mix(transmitted,reflection,F)+sun*glint;
    // Entrained air scatters light through the measured liquid chord.
    lit=mix(lit,(sun*.18+vec3(.12,.17,.20))*.8,min(.10,thickness*2.5));
    vec3 color=clamp(background+tone(lit)-tone(pow(background,vec3(2.2))),0.0,1.0);
    float coverage=smoothstep(.0001,.002,thickness);
    gl_FragColor=vec4(mix(texture(u_sceneColor,v_uv).rgb,color,coverage),1);
}
