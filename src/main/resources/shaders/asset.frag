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
#ifdef emissiveColorFlag
uniform vec4 u_emissiveColor;
#endif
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
// Sun shadow: x = tier (0 lit, 1 one tap, 2 four taps, 3 nine taps), y = texel, z = normal offset (m).
uniform vec4 u_shadowParams;
uniform mat4 u_shadowMatrix;
uniform sampler2DShadow u_shadowMap;
uniform float u_celShading;
uniform int u_retro;
// Under the sea: rgb = absorption per metre (red goes first), w = how far under the view is.
uniform vec4 u_underwater;
#ifdef villageBeach
uniform sampler2D u_shoreSim;
uniform sampler2D u_laceTex;
uniform vec4 u_shoreSimBounds;
uniform float u_shoreSimEnabled;
uniform float u_beachEffectsTier;

float beachHash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float beachNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = beachHash(i), b = beachHash(i + vec2(1.0, 0.0));
    float c = beachHash(i + vec2(0.0, 1.0)), d = beachHash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
#endif

float sunShadow(vec3 n,vec3 l) {
    if(u_shadowParams.x<.5)return 1.0;
    // Normal offset grows at grazing light, where acne would otherwise appear.
    float slope=1.0-clamp(dot(n,l),0.0,1.0);
    vec4 p=u_shadowMatrix*vec4(v_position+n*u_shadowParams.z*(.5+slope),1.0);
    if(p.x<=0.0||p.x>=1.0||p.y<=0.0||p.y>=1.0||p.z>=1.0)return 1.0;
    float t=u_shadowParams.y;
    if(u_shadowParams.x<1.5)return shadow2D(u_shadowMap,p.xyz).r;
    if(u_shadowParams.x<2.5) {
        return .25*(shadow2D(u_shadowMap,p.xyz+vec3(-.5*t,-.5*t,0)).r+shadow2D(u_shadowMap,p.xyz+vec3(.5*t,-.5*t,0)).r
                   +shadow2D(u_shadowMap,p.xyz+vec3(-.5*t,.5*t,0)).r+shadow2D(u_shadowMap,p.xyz+vec3(.5*t,.5*t,0)).r);
    }
    float sum=0.0;
    for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)sum+=shadow2D(u_shadowMap,p.xyz+vec3(float(x)*t,float(y)*t,0)).r;
    return sum/9.0;
}

vec3 surfaceNormal() {
    vec3 n=normalize(v_normal);
    if(!gl_FrontFacing)n=-n;
    // Cotangent frame from derivatives also follows the CPU-flexed fishing rod.
    vec3 qx=dFdx(v_position), qy=dFdy(v_position);
    vec2 tx=dFdx(v_uv), ty=dFdy(v_uv);
    // Test for collapsed UVs without a cutoff tied to their screen-space size.
    if(tx.x*ty.y==tx.y*ty.x)return n;
    vec3 px=cross(qy,n), py=cross(n,qx);
    vec3 t=px*tx.x+py*ty.x, b=px*tx.y+py*ty.y;
    float magnitude=max(dot(t,t),dot(b,b));
    if(magnitude==0.0)return n;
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

float celBand(float x) {
    float aa=clamp(fwidth(x)*1.15,0.022,0.065);
    return smoothstep(0.18-aa,0.18+aa,x)*0.38+smoothstep(0.58-aa,0.58+aa,x)*0.44;
}

vec3 celDirectLight(vec3 nDiff,vec3 nSpec,vec3 v,vec3 l,vec3 radiance,float lit,vec3 albedo,float rough,float metal,out float band) {
    float raw=max(dot(nDiff,l),0.0)*lit;
    band=celBand(raw);
    vec3 h=normalize(l+v);
    float nh=max(dot(nSpec,h),0.0), vh=max(dot(v,h),0.0);
    vec3 f0=mix(vec3(0.04),albedo,metal);
    vec3 fresnel=f0+(1.0-f0)*pow(1.0-vh,5.0);
    float specExp=mix(68.0,8.0,rough*rough);
    float specRaw=pow(nh,specExp)*(1.0-0.58*rough);
    float specAa=clamp(fwidth(specRaw)*1.2,0.025,0.08);
    float specStep=smoothstep(0.24-specAa,0.24+specAa,specRaw)*lit;
    vec3 bandTint=mix(vec3(0.92,0.97,1.06),vec3(1.04,1.01,0.95),band);
    vec3 diffuse=(1.0-metal)*albedo/PI*band*bandTint;
    vec3 specular=fresnel*specStep*mix(0.45,1.15,metal);
    return (diffuse+specular)*radiance;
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
    vec3 geoN=normalize(gl_FrontFacing?v_normal:-v_normal);
    vec3 n=surfaceNormal(), v=normalize(u_cameraPosition.xyz-v_position);
    #ifdef villageBeach
        float beachFp=length(fwidth(v_position.xz))/3.5*512.0;
        if(u_shoreSimEnabled>0.5&&v_position.x>-7.0&&v_position.y<1.6&&n.y>0.55) {
            vec2 simUV=(v_position.xz-u_shoreSimBounds.xy)*u_shoreSimBounds.zw;
            if(simUV.x>0.0&&simUV.x<1.0&&simUV.y>0.0&&simUV.y<1.0) {
                float inside=smoothstep(0.0,0.02,simUV.x)*(1.0-smoothstep(0.98,1.0,simUV.x))
                            *smoothstep(0.0,0.02,simUV.y)*(1.0-smoothstep(0.98,1.0,simUV.y));
                vec4 sim=texture2D(u_shoreSim,simUV)*inside;
                float hAboveSea=v_position.y+0.13;
                float landW=smoothstep(-0.6,0.12,hAboveSea);
                float wet=clamp(sim.g,0.0,1.0)*landW;
                // Static damp band near the waterline (Tidewater Terrain.js). Sand the swash wetted stays
                // wet as it dries (monotone in the simulated wetness): mottling it by large noise blobs
                // read as dry pockets inside the wet tide. Only a fine grain varies the drying sheen.
                float mottleN=beachNoise(v_position.xz*0.55)*0.65+beachNoise(v_position.xz*1.9)*0.35;
                float damp=(1.0-smoothstep(0.25,1.15,hAboveSea+mottleN*0.25))*mix(0.18,0.42,mottleN)*landW;
                float grain=beachNoise(v_position.xz*7.3)*0.5+beachNoise(v_position.xz*15.1)*0.5;
                float drying=smoothstep(0.0,0.6,wet)*(1.0-smoothstep(0.6,1.0,wet));
                float wetK=clamp(max(wet*(1.0-drying*grain*0.18),damp),0.0,1.0);
                if(wetK>0.005) {
                    float rillMod=1.0;
                    if(u_beachEffectsTier>1.5) {
                        float rillK=smoothstep(0.2,0.9,wet)*smoothstep(0.05,0.55,hAboveSea);
                        if(rillK>0.005) {
                            vec2 slopeDir=normalize(n.xz+vec2(1e-4,0.0));
                            vec2 rillUV=vec2(dot(v_position.xz,slopeDir)/3.2,dot(v_position.xz,vec2(-slopeDir.y,slopeDir.x))/0.3);
                            float rill=beachNoise(rillUV*3.0);
                            rillMod=1.0+(rill-0.5)*0.25*rillK;
                        }
                    }
                    vec3 dark=albedo*0.46;
                    float lum=dot(dark,vec3(0.2126,0.7152,0.0722));
                    vec3 wetAlbedo=mix(vec3(lum),dark,1.15)*vec3(0.97,0.98,1.0)*rillMod;
                    albedo=mix(albedo,wetAlbedo,wetK);
                    rough=mix(rough,mix(0.42,0.16,wet),wetK);
                }
                float r=clamp(sim.b,0.0,1.0)*landW;
                if(u_beachEffectsTier>0.5&&r>0.015) {
                    vec2 laceUV=(v_position.xz+vec2(11.3))/3.5;
                    vec4 lace=texture2D(u_laceTex,laceUV);
                    float cellId=texture2D(u_laceTex,(floor(fract(laceUV)*512.0)+0.5)/512.0).a;
                    float near=1.0-smoothstep(1.2,3.0,beachFp);
                    float keep=smoothstep(cellId*0.55,cellId*0.55+0.08,r);
                    float lw=r*0.1+0.06;
                    float strand=(1.0-smoothstep(lw,lw+0.07,lace.r))*(lace.b*0.5+0.6);
                    float lines=max(strand*smoothstep(0.02,0.25,r)*keep,lace.g*keep*0.8);
                    float sandFoam=mix(smoothstep(0.08,0.6,r)*0.12,lines,near)*0.85;
                    albedo=mix(albedo,vec3(0.755,0.793,0.793),sandFoam);
                    rough=mix(rough,0.70,sandFoam);
                }
            }
        }
    #endif
    vec3 ambient=vec3(.28);
    #ifdef ambientCubemapFlag
        vec3 sq=n*n;
        ambient=sq.x*u_ambientCubemap[n.x>=0.0?0:1]
              +sq.y*u_ambientCubemap[n.y>=0.0?2:3]
              +sq.z*u_ambientCubemap[n.z>=0.0?4:5];
    #endif
    vec3 color;
    bool celLit=u_celShading>0.5;
    #ifdef villageBeach
        // Village ground keeps normal lighting; cel bands looked like blotches on it.
        celLit=false;
    #endif
    if(celLit) {
        // Soften high-frequency bump noise so cel light bands stay clean across planks and foliage.
        vec3 nDiff=normalize(mix(geoN,n,0.32));
        vec3 nSpec=normalize(mix(geoN,n,0.58));
        vec3 celAmbient=ambient;
        #ifdef ambientCubemapFlag
            vec3 avgAmb=(u_ambientCubemap[0]+u_ambientCubemap[1]+u_ambientCubemap[2]
                        +u_ambientCubemap[3]+u_ambientCubemap[4]+u_ambientCubemap[5])/6.0;
            celAmbient=mix(ambient,avgAmb,0.45);
        #endif
        float lum=dot(albedo,vec3(0.2126,0.7152,0.0722));
        vec3 celAlbedo=max(mix(vec3(lum),albedo,1.12),vec3(0.0));
        vec3 direct=vec3(0.0);
        float keyLit=0.0;
        vec3 rimLight=celAmbient;
        #if numDirectionalLights > 0
            for(int i=0;i<numDirectionalLights;i++) {
                vec3 l=normalize(-u_dirLights[i].direction+vec3(1e-8));
                float lit=i==0?sunShadow(geoN,l):1.0;
                float band=0.0;
                direct+=celDirectLight(nDiff,nSpec,v,l,u_dirLights[i].color*PI,lit,celAlbedo,rough,metal,band);
                keyLit=max(keyLit,band);
                if(i==0)rimLight=max(rimLight,u_dirLights[i].color*1.2);
            }
        #endif
        #if numPointLights > 0
            for(int i=0;i<numPointLights;i++) {
                vec3 delta=u_pointLights[i].position-v_position;
                float distance2=dot(delta,delta);
                vec3 light=normalize(delta+vec3(1e-8));
                vec3 radiance=u_pointLights[i].color/(1.0+distance2);
                float band=0.0;
                direct+=celDirectLight(nDiff,nSpec,v,light,radiance*PI,1.0,celAlbedo,rough,metal,band);
                keyLit=max(keyLit,band*min(1.0,1.2/(1.0+distance2)));
            }
        #endif
        // Deep cool-tinted shadows + warm lit lift give unmistakable 3-band Dredge-like contrast.
        float litNorm=clamp(keyLit/0.82,0.0,1.0);
        vec3 shadowTint=mix(vec3(0.58,0.68,0.86),vec3(1.03,1.00,0.95),litNorm);
        color=celAmbient*celAlbedo*(1.0-metal)*surface.b*shadowTint+direct;
        // Banded sky/deck reflection for metals + crisp Fresnel rim for silhouette separation.
        vec3 reflected=reflect(-v,nSpec);
        vec3 sky=mix(vec3(.12,.14,.16),vec3(.58,.68,.74),smoothstep(-.15,.45,reflected.y));
        vec3 f0=mix(vec3(.04),celAlbedo,metal);
        float nv=max(dot(nDiff,v),0.0);
        vec3 fresnel=f0+(max(vec3(1.0-rough),f0)-f0)*pow(1.0-nv,5.0);
        color+=sky*celAmbient*fresnel*(1.0-.65*rough)*surface.b;
        float rim=pow(1.0-nv,3.0);
        float rimBand=smoothstep(0.30,0.46,rim)*(0.18+0.82*litNorm)*(1.0-0.52*rough)*surface.b;
        color+=rimLight*mix(vec3(0.86,0.93,1.0),celAlbedo,metal)*rimBand*0.26;
    } else {
        color=ambient*albedo*(1.0-metal)*surface.b;
        #if numDirectionalLights > 0
            for(int i=0;i<numDirectionalLights;i++) {
                vec3 l=normalize(-u_dirLights[i].direction+vec3(1e-8));
                // Only the sun (light 0) is shadowed; ambient and point lights never are.
                float lit=i==0?sunShadow(geoN,l):1.0;
                color+=directLight(n,v,l,u_dirLights[i].color*PI*lit,albedo,rough,metal);
            }
        #endif
        #if numPointLights > 0
            for(int i=0;i<numPointLights;i++) {
                vec3 delta=u_pointLights[i].position-v_position;
                float distance2=dot(delta,delta);
                vec3 light=normalize(delta+vec3(1e-8));
                vec3 radiance=u_pointLights[i].color/(1.0+distance2);
                color+=directLight(n,v,light,radiance*PI,albedo,rough,metal);
            }
        #endif
        // Broad sky/deck reflections keep polished metal legible between sun highlights.
        vec3 reflected=reflect(-v,n);
        vec3 sky=mix(vec3(.12,.13,.115),vec3(.56,.66,.70),smoothstep(-.3,.7,reflected.y));
        vec3 f0=mix(vec3(.04),albedo,metal);
        vec3 fresnel=f0+(max(vec3(1.0-rough),f0)-f0)*pow(1.0-max(dot(n,v),0.0),5.0);
        color+=sky*ambient*fresnel*(1.0-.65*rough)*surface.b;
    }
    #ifdef emissiveColorFlag
        color=mix(color,albedo,clamp(u_emissiveColor.rgb,0.0,1.0));
    #endif
    color=pow(max(color,vec3(0.0)),vec3(1.0/2.2));
    if(u_retro==2) {
        // Step brightness while keeping each material's own hue.
        float value=max(color.r,max(color.g,color.b));
        float stepValue=floor(value*11.0+.5)/11.0;
        color*=stepValue/max(value,.001);
        color+=vec3(.022,.020,.042)*(1.0-smoothstep(.18,.5,value));
    }
    if(u_underwater.w>0.0) {
        // Light reaching Carlo's eyes has crossed the water from the surface and then from the object.
        float path=length(u_cameraPosition.xyz-v_position)+1.5;
        color=mix(color,color*exp(-u_underwater.rgb*path),u_underwater.w);
    }
    #ifdef fogFlag
        vec3 delta=u_cameraPosition.xyz-v_position;
        float fog=min(dot(delta,delta)*u_cameraPosition.w,1.0);
        color=mix(color,u_fogColor.rgb,fog);
    #endif
    #ifdef blendedFlag
        gl_FragColor=vec4(color,u_opacity);
    #else
        gl_FragColor=vec4(color,1.0);
    #endif
}
