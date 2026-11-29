#ifdef GL_ES
precision highp float;
#endif
varying vec3 v_position;
varying vec3 v_normal;
#ifdef villageCentroidUV
centroid varying vec2 v_uv;
#else
varying vec2 v_uv;
#endif
uniform sampler2D u_diffuseTexture;
uniform sampler2D u_specularTexture;
uniform sampler2D u_normalTexture;
uniform int u_retro;
#ifdef alphaTestFlag
uniform float u_alphaTest;
#endif
#ifdef blendedFlag
uniform float u_opacity;
#endif
uniform vec4 u_cameraPosition;
#ifdef ambientCubemapFlag
uniform vec3 u_ambientCubemap[6];
#endif
#ifdef fogFlag
uniform vec4 u_fogColor;
#endif
#if numDirectionalLights > 0
struct DirectionalLight { vec3 color; vec3 direction; };
uniform DirectionalLight u_dirLights[numDirectionalLights];
#endif
#if numPointLights > 0
struct PointLight { vec3 color; vec3 position; };
uniform PointLight u_pointLights[numPointLights];
#endif
const float PI=3.14159265;

vec3 surfaceNormal() {
    vec3 n=normalize(v_normal);
    if(!gl_FrontFacing)n=-n;
    // Cotangent frame from derivatives also follows the CPU-flexed fishing rod.
    vec3 qx=dFdx(v_position), qy=dFdy(v_position);
    vec2 tx=dFdx(v_uv), ty=dFdy(v_uv);
    vec3 px=cross(qy,n), py=cross(n,qx);
    vec3 t=px*tx.x+py*ty.x, b=px*tx.y+py*ty.y;
    float magnitude=max(dot(t,t),dot(b,b));
    if(magnitude<1e-15)return n;
    float scale=inversesqrt(magnitude);
    vec3 detail=texture2D(u_normalTexture,v_uv).xyz*2.0-1.0;
    return normalize(mat3(t*scale,b*scale,n)*detail);
}

vec3 directLight(vec3 n,vec3 v,vec3 l,vec3 radiance,vec3 albedo,float rough,float metal) {
    float nl=max(dot(n,l),0.0), nv=max(dot(n,v),0.001);
    vec3 h=normalize(l+v);
    float nh=max(dot(n,h),0.0), vh=max(dot(v,h),0.0);
    float a=rough*rough, a2=a*a;
    float denominator=nh*nh*(a2-1.0)+1.0;
    float distribution=a2/max(PI*denominator*denominator,0.0001);
    float k=(rough+1.0)*(rough+1.0)*0.125;
    float geometry=(nv/(nv*(1.0-k)+k))*(nl/(nl*(1.0-k)+k));
    vec3 fresnel=mix(vec3(0.04),albedo,metal);
    fresnel+=(1.0-fresnel)*pow(1.0-vh,5.0);
    vec3 specular=distribution*geometry*fresnel/max(4.0*nl*nv,0.001);
    vec3 diffuse=(1.0-fresnel)*(1.0-metal)*albedo/PI;
    return (diffuse+specular)*radiance*nl;
}

void main() {
    #ifdef depthFadeFlag
        // The ocean refracts the opaque depth buffer. Remove matching color/depth
        // samples during retreat so a transparent shark cannot leave a solid outline.
        float coverage=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))));
        if(coverage>=u_opacity)discard;
    #endif
    vec4 base=texture2D(u_diffuseTexture,v_uv);
    #ifdef alphaTestFlag
        if(base.a<u_alphaTest)discard;
    #endif
    bool retro=u_retro!=0;
    // Use coarser mip levels for color while keeping cutout silhouettes intact.
    if(retro)base.rgb=texture2D(u_diffuseTexture,v_uv,u_retro==2?2.4:2.0).rgb;
    vec3 albedo=pow(base.rgb,vec3(2.2));
    // Packed channels are roughness, metalness, occlusion (linear data).
    vec3 surface=texture2D(u_specularTexture,v_uv).rgb;
    float rough=clamp(surface.r,.12,.96), metal=surface.g;
    vec3 meshNormal=normalize(gl_FrontFacing?v_normal:-v_normal);
    vec3 n=retro?meshNormal:surfaceNormal();
    vec3 v=normalize(u_cameraPosition.xyz-v_position);
    vec3 ambient=vec3(.28);
    #ifdef ambientCubemapFlag
        vec3 sq=n*n;
        ambient=sq.x*u_ambientCubemap[n.x>=0.0?0:1]
              +sq.y*u_ambientCubemap[n.y>=0.0?2:3]
              +sq.z*u_ambientCubemap[n.z>=0.0?4:5];
    #endif
    vec3 retroFill=u_retro==2?vec3(.27,.29,.33):vec3(.16);
    vec3 color=retro ? max(ambient,retroFill)*albedo : ambient*albedo*(1.0-metal)*surface.b;
    #if numDirectionalLights > 0
        for(int i=0;i<numDirectionalLights;i++) {
            vec3 light=normalize(-u_dirLights[i].direction+vec3(1e-8));
            if(retro)color+=albedo*u_dirLights[i].color*max(dot(n,light),0.0);
            else color+=directLight(n,v,light,u_dirLights[i].color*PI,albedo,rough,metal);
        }
    #endif
    #if numPointLights > 0
        for(int i=0;i<numPointLights;i++) {
            vec3 delta=u_pointLights[i].position-v_position;
            float distance2=dot(delta,delta);
            vec3 light=normalize(delta+vec3(1e-8));
            vec3 radiance=u_pointLights[i].color/(1.0+distance2);
            if(retro)color+=albedo*radiance*max(dot(n,light),0.0);
            else color+=directLight(n,v,light,radiance*PI,albedo,rough,metal);
        }
    #endif
    // Broad sky/deck reflections keep polished metal legible between sun highlights.
    if(!retro) {
        vec3 reflected=reflect(-v,n);
        vec3 sky=mix(vec3(.12,.13,.115),vec3(.56,.66,.70),smoothstep(-.3,.7,reflected.y));
        vec3 f0=mix(vec3(.04),albedo,metal);
        vec3 fresnel=f0+(max(vec3(1.0-rough),f0)-f0)*pow(1.0-max(dot(n,v),0.0),5.0);
        color+=sky*ambient*fresnel*(1.0-.65*rough)*surface.b;
    }
    color=pow(max(color,vec3(0.0)),vec3(1.0/2.2));
    if(u_retro==2) {
        // Step brightness while keeping each material's own hue.
        float value=max(color.r,max(color.g,color.b));
        float stepValue=floor(value*11.0+.5)/11.0;
        color*=stepValue/max(value,.001);
        color+=vec3(.022,.020,.042)*(1.0-smoothstep(.18,.5,value));
    }
    #ifdef fogFlag
        vec3 delta=u_cameraPosition.xyz-v_position;
        float fog=min(dot(delta,delta)*u_cameraPosition.w,1.0);
        color=mix(color,u_fogColor.rgb,fog);
    #endif
    #if defined(blendedFlag) && !defined(depthFadeFlag)
        gl_FragColor=vec4(color,u_opacity);
    #else
        gl_FragColor=vec4(color,1.0);
    #endif
}
