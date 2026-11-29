#version 430
in vec2 uv;
uniform sampler2D image,depthImage;
uniform mat4 inverseProjection;
uniform float fogDensity;
uniform int foreground;
out vec4 color;

vec2 clampUv(vec2 at,vec2 pixel){
    return clamp(at,pixel*.5,1.-pixel*.5);
}

float sampleDepth(vec2 at,vec2 size){
    vec2 snapped=(floor(at*size)+.5)/size;
    return texture(depthImage,snapped).r;
}

vec3 viewPos(vec2 at,float d,vec2 size){
    vec2 snapped=(floor(at*size)+.5)/size;
    vec4 p=inverseProjection*vec4(snapped*2.-1.,d*2.-1.,1.);
    return p.xyz/p.w;
}

vec3 safeNormal(vec3 a,vec3 b,vec3 toCam,out bool ok){
    vec3 n=cross(a,b);
    float len2=dot(n,n);
    if(len2<1e-12){ok=false;return vec3(0.,0.,1.);}
    n*=inversesqrt(len2);
    if(dot(n,toCam)<0.)n=-n;
    ok=true;
    return n;
}

void main(){
    vec2 size=vec2(textureSize(depthImage,0));
    vec2 pixel=1./size;
    float bgDepth=foreground!=0?.99999:.999935;

    float d0=sampleDepth(uv,size);
    if(d0>=bgDepth)discard;

    vec3 p0=viewPos(uv,d0,size);
    float z0=-p0.z;
    if(z0<=.001)discard;

    vec2 uvL=clampUv(uv-vec2(pixel.x,0.),pixel), uvR=clampUv(uv+vec2(pixel.x,0.),pixel);
    vec2 uvD=clampUv(uv-vec2(0.,pixel.y),pixel), uvU=clampUv(uv+vec2(0.,pixel.y),pixel);
    float dL=sampleDepth(uvL,size), dR=sampleDepth(uvR,size);
    float dD=sampleDepth(uvD,size), dU=sampleDepth(uvU,size);

    vec2 uvLD=clampUv(uv+vec2(-pixel.x,-pixel.y),pixel), uvRU=clampUv(uv+vec2(pixel.x,pixel.y),pixel);
    vec2 uvRD=clampUv(uv+vec2(pixel.x,-pixel.y),pixel), uvLU=clampUv(uv+vec2(-pixel.x,pixel.y),pixel);
    float dLD=sampleDepth(uvLD,size), dRU=sampleDepth(uvRU,size);
    float dRD=sampleDepth(uvRD,size), dLU=sampleDepth(uvLU,size);

    // Inward-biased silhouette: outline lands on the object pixel, never on sky or behind water.
    float skyEdge=0.;
    if(dL>=bgDepth||dR>=bgDepth||dD>=bgDepth||dU>=bgDepth)skyEdge=1.;
    else if(dLD>=bgDepth||dRU>=bgDepth||dRD>=bgDepth||dLU>=bgDepth)skyEdge=.72;

    float thresh=foreground!=0?max(.016,z0*.024):max(.048,z0*.022);
    float depthEdge=0.;

    vec3 pL=dL<bgDepth?viewPos(uvL,dL,size):p0;
    vec3 pR=dR<bgDepth?viewPos(uvR,dR,size):p0;
    vec3 pD=dD<bgDepth?viewPos(uvD,dD,size):p0;
    vec3 pU=dU<bgDepth?viewPos(uvU,dU,size):p0;

    float zL=-pL.z, zR=-pR.z, zD=-pD.z, zU=-pU.z;

    // Subtract expected planar slope so grazing boat decks and beaches never trigger false edges.
    if(dL<bgDepth){
        float slope=dR<bgDepth?max(0.,z0-zR):0.;
        depthEdge=max(depthEdge,smoothstep(thresh,thresh*2.5,(zL-z0)-slope*1.45));
    }
    if(dR<bgDepth){
        float slope=dL<bgDepth?max(0.,z0-zL):0.;
        depthEdge=max(depthEdge,smoothstep(thresh,thresh*2.5,(zR-z0)-slope*1.45));
    }
    if(dD<bgDepth){
        float slope=dU<bgDepth?max(0.,z0-zU):0.;
        depthEdge=max(depthEdge,smoothstep(thresh,thresh*2.5,(zD-z0)-slope*1.45));
    }
    if(dU<bgDepth){
        float slope=dD<bgDepth?max(0.,z0-zD):0.;
        depthEdge=max(depthEdge,smoothstep(thresh,thresh*2.5,(zU-z0)-slope*1.45));
    }

    // Diagonals keep 45-degree hull lines and rails unbroken.
    float dThresh=thresh*1.414;
    if(dLD<bgDepth||dRU<bgDepth){
        float zLD=dLD<bgDepth?-viewPos(uvLD,dLD,size).z:z0;
        float zRU=dRU<bgDepth?-viewPos(uvRU,dRU,size).z:z0;
        if(dLD<bgDepth){
            float slope=dRU<bgDepth?max(0.,z0-zRU):0.;
            depthEdge=max(depthEdge,.85*smoothstep(dThresh,dThresh*2.5,(zLD-z0)-slope*1.45));
        }
        if(dRU<bgDepth){
            float slope=dLD<bgDepth?max(0.,z0-zLD):0.;
            depthEdge=max(depthEdge,.85*smoothstep(dThresh,dThresh*2.5,(zRU-z0)-slope*1.45));
        }
    }
    if(dRD<bgDepth||dLU<bgDepth){
        float zRD=dRD<bgDepth?-viewPos(uvRD,dRD,size).z:z0;
        float zLU=dLU<bgDepth?-viewPos(uvLU,dLU,size).z:z0;
        if(dRD<bgDepth){
            float slope=dLU<bgDepth?max(0.,z0-zLU):0.;
            depthEdge=max(depthEdge,.85*smoothstep(dThresh,dThresh*2.5,(zRD-z0)-slope*1.45));
        }
        if(dLU<bgDepth){
            float slope=dRD<bgDepth?max(0.,z0-zRD):0.;
            depthEdge=max(depthEdge,.85*smoothstep(dThresh,dThresh*2.5,(zLU-z0)-slope*1.45));
        }
    }

    // Subtle interior crease ink from reconstructed view-space surface normals.
    float creaseEdge=0.;
    float creaseFade=foreground!=0?1.:(1.-smoothstep(14.,38.,z0));
    if(creaseFade>.005&&skyEdge<.5&&depthEdge<.9&&dL<bgDepth&&dR<bgDepth&&dD<bgDepth&&dU<bgDepth){
        float zLimit=foreground!=0?max(.04,z0*.045):max(.09,z0*.045);
        if(abs(zL-z0)<zLimit&&abs(zR-z0)<zLimit&&abs(zD-z0)<zLimit&&abs(zU-z0)<zLimit){
            vec3 toCam=normalize(-p0);
            vec3 dxL=p0-pL, dxR=pR-p0, dyD=p0-pD, dyU=pU-p0;
            bool oLD,oRD,oLU,oRU;
            vec3 nLD=safeNormal(dxL,dyD,toCam,oLD);
            vec3 nRD=safeNormal(dxR,dyD,toCam,oRD);
            vec3 nLU=safeNormal(dxL,dyU,toCam,oLU);
            vec3 nRU=safeNormal(dxR,dyU,toCam,oRU);
            if(oLD&&oRD&&oLU&&oRU){
                // Compare opposite quadrants so tiny 1-pixel deck plank grooves do not draw stray lines,
                // while true structural corners (>~55 deg) stay crisp.
                float oppDot=min(dot(nLD,nRU),dot(nRD,nLU));
                float adjDot=min(min(dot(nLD,nRD),dot(nLU,nRU)),min(dot(nLD,nLU),dot(nRD,nRU)));
                float creaseDot=max(oppDot,adjDot*.85);
                creaseEdge=(1.-smoothstep(.24,.54,creaseDot))*creaseFade;
            }
        }
    }

    float edge=max(max(skyEdge*.92,depthEdge),creaseEdge*.46);
    float distFade=foreground!=0?1.:(1.-smoothstep(28.,145.,z0));
    float fog=foreground!=0?0.:min(z0*z0*fogDensity,1.);
    float alpha=clamp(edge*.76*distFade*(1.-fog*.88),0.,.82);
    if(alpha<=.005)discard;

    vec3 base=texture(image,uv).rgb;
    vec3 ink=base*vec3(.18,.21,.27)+vec3(.012,.018,.028);
    color=vec4(ink,alpha);
}
