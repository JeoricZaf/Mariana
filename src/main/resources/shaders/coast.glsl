// Tidewater ShoreWaves / WaterSurface profile adapted to Fifth Tide's the Malitbog shoreline.
uniform sampler2D u_coast;
uniform float u_roughness;
float coastDepth(vec2 p) { return textureLod(u_coast,clamp(p/1400.0+.5,0.0,1.0),0.0).x; }
float attenuate(int c,float depth) {
    float floorV[4]=float[4](0.0,.05,.25,.5);
    return mix(floorV[c]*smoothstep(0.0,.6,depth),1.0,smoothstep(0.0,min(40.0,sizes[c]*.08),depth));
}
float shoreAmplitude(float m,float along) {
    float waveSet=abs(sin(m*3.14159265359/7.0))*.6+.55;
    float warp=sin(along*.016+m*.9)*1.6;
    float alongV=sin(along*.062+m*1.7+warp)*.6+sin(along*.13+m*4.1+1.3-warp*.7)*.4;
    return (.35+u_roughness*.35)*waveSet*(1.0+alongV*.35);
}
float coastPhase(vec2 p) {
    vec4 sh=textureLod(u_coast,clamp(p/1400.0+.5,0.0,1.0),0.0);
    vec2 dir=sh.yz/max(length(sh.yz),.001);float along=dot(p,vec2(-dir.y,dir.x));
    return (u_time-sh.w)/9.0+sin(along*.029+.7)*.07+sin(along*.083+2.1)*.035;
}
vec4 coastProfile(vec2 p,float phaseOverride,out vec4 breaker) {
    breaker=vec4(0);
    vec4 sh=textureLod(u_coast,clamp(p/1400.0+.5,0.0,1.0),0.0);float d=sh.x;
    if(d>=26.0)return vec4(0);
    vec2 dir=sh.yz/max(length(sh.yz),.001);float along=dot(p,vec2(-dir.y,dir.x));
    float s=(u_time-sh.w)/9.0+sin(along*.029+.7)*.07+sin(along*.083+2.1)*.035;
    float m=floor(s+.5),u=s-m;
    if(phaseOverride<1.0)u=phaseOverride;
    float A=mix(shoreAmplitude(m,along),shoreAmplitude(m+sign(u),along),smoothstep(.32,.5,abs(u))*.5);
    float db=pow(A*3.556/.78,.8),b=(db-d)/(db*.5),Ash=A*pow(10.0/clamp(d,.35,10.0),.25);
    float power=mix(1.0,3.0,smoothstep(-2.5,0.0,b)),mean=1.0/sqrt((power+.25)*3.14159265359),peak=1.0+smoothstep(-1.0,.3,b)*.22;
    float yc=Ash*2.0*(1.0-mean)*peak,yt=Ash*-2.0*mean*peak,H=yc-yt,wBore=smoothstep(.85,1.35,b);
    // Set-down cannot exceed half the local depth, or the shallows drain below the sand.
    float setDown=max(yt*.6,-max(d,0.0)*.5),Hb=min(H*.6,max(d,0.0)*.75)*(smoothstep(0.0,.3,d)*.7+.3),ycB=mix(yc,setDown+Hb,wBore),ytB=mix(yt,setDown,wBore);
    float Xi=H*.8,Xc=(Xi-Hb*.55)*wBore*smoothstep(.03,.3,Hb),Wt=mix(H*mix(.25,.55,smoothstep(.1,.9,b)),Hb*.6+.08,wBore);
    float lam=sqrt(clamp(d,.3,25.0)*9.81)*9.0,phi=u-smoothstep(-3.0,0.0,b)*.55*(1.0-cos(u*6.28318530718))/6.28318530718;
    float yPre=Ash*2.0*(pow(max((cos(phi*6.28318530718)+1.0)*.5,0.0),power)-mean)*peak;
    float xPre=sin(u*6.28318530718)*Ash*(smoothstep(-3.0,0.0,b)*.25+.1);
    float th=clamp(-u/.09,0.0,1.0)*1.57079632679,fx=mix(1.0-cos(th),sin(th),wBore),fy=mix(1.0-sin(th),cos(th),wBore);
    float xFront=(u>-.09?Xc+Wt*fx:mix(Xc+Wt,lam*.5,clamp((-u-.09)/.41,0.0,1.0)))+u*lam;
    float yFront=u>-.09?ytB+(ycB-ytB)*fy:ytB;
    float cb=pow(max((cos(u*(6.28318530718*.85))+1.0)*.5,0.0),power);
    float yBack=ytB+(ycB-ytB)*mix(cb,exp(-u*7.0),wBore);
    float xBack=Xc*exp(-u*6.0)*(1.0-smoothstep(.35,.5,u))+xPre*(1.0-wBore);
    float wC=smoothstep(-.35,.25,b),env=(1.0-smoothstep(13.0,26.0,d))*max(.15,dot(dir,vec2(-.9063,.4226)));
    breaker=vec4(b,H*env,ytB*env,Xi*env);
    float dx=mix(xPre,u<0.0?xFront:xBack,wC),dy=mix(yPre,u<0.0?yFront:yBack,wC);
    float xi=dx-u*lam,landed=smoothstep(.86,.99,b),spread=clamp((b-.9)/.45,0.0,1.0),reach=Xi*.25+spread*(Xi*.9+1.0);
    float impact=landed*(1.0-smoothstep(reach*.6,reach,abs(xi-Xi)))*(1.0-smoothstep(1.4,1.9,b));
    float toe=Xc+Wt,k=(1.0-clamp((xi-Xc)/max(Wt,.05),0.0,1.0))*.45,faceFill=smoothstep(k+.9,k+1.08,b);
    float roller=xi>toe?exp(-(xi-toe)*3.0)*wBore:xi<Xc?exp(-(Xc-xi)/lam*16.0)*wBore:max(faceFill,wBore);
    return vec4(dir.x*dx,dy,dir.y*dx,clamp(max(impact,roller),0.0,1.0))*env;
}
vec4 coastWave(vec2 p) { vec4 breaker;return coastProfile(p,999.0,breaker); }
