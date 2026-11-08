#version 430
uniform sampler2D u_pattern;
uniform vec3 u_cameraPosition,u_sunDirection;
uniform float u_storm,u_time,u_dayProgress,u_heat,u_fogAmount,u_lightning;
#include atmosphere.glsl
uniform int u_spray;
in vec3 world,normalV;
in vec4 lip;
in float fade;
out vec4 color;
void main() {
    if(fade<.001)discard;
    vec3 V=normalize(u_cameraPosition-world),N=normalize(cross(dFdx(world),dFdy(world)));if(dot(N,V)<0.0)N=-N;
    float warmth=1.0-sin(.055+u_dayProgress*3.03159);
    vec3 sun=mix(vec3(3.2,3.0,2.7),vec3(3.2,1.75,.9),warmth)*(1.0-u_storm*.94),amb=mix(vec3(.28,.36,.5),vec3(.12,.17,.22),u_storm);
    if(u_spray!=0) {float a=1.0-smoothstep(.15,.5,length(gl_PointCoord-.5));if(a<.01)discard;color=vec4((sun*.15+amb)*.85,a*fade*.65);return;}
    float v=lip.x,b=lip.y,along=lip.z+sin(lip.z*.23+1.7)*1.6+sin(lip.z*.61+4.2)*.4;
    vec4 sv=texture(u_pattern,vec2(along/.83,(v*lip.w-u_time*1.1)/3.0)),broad=texture(u_pattern,vec2(along/2.9,(v*lip.w-u_time*1.1)/9.0)+vec2(.37,.61));
    float cosI=clamp(dot(N,V),.001,1.0),g=sqrt(1.333*1.333-1.0+cosI*cosI),a=(g-cosI)/(g+cosI),bb=(cosI*(g+cosI)-1.0)/(cosI*(g-cosI)+1.0),F=.5*a*a*(bb*bb+1.0);
    float back=pow(clamp(dot(-V,u_sunDirection)*.5+.5,0.0,1.0),4.0);
    vec3 glow=(sun*vec3(.16,.62,.56)*(back*.9+.08)+amb*vec3(.16,.62,.56)*1.4)*mix(1.5,.7,v)*(sv.z*.3+.8)*(broad.z*.8+.6);
    float wh=smoothstep((1.0-v)*.18+.9-sv.w*.25,(1.0-v)*.18+1.0-sv.w*.25,b),rim=smoothstep(.90,.96,v)*(sv.z*.2+.2)*smoothstep(.35,.8,b);
    vec3 foam=(sun*(max(dot(N,u_sunDirection),0.0)*.5+.5+back*1.2)/3.14159265+amb)*.9;
    vec3 R=reflect(-V,N);
    vec3 reflection=pow(max(atmosphere(vec3(R.x,max(R.y,.004),R.z)),vec3(0)),vec3(2.2))*1.6;
    vec3 c=reflection*F+glow*(1.0-F)*.42+sun*pow(max(dot(N,normalize(V+u_sunDirection)),0.0),180.0)*12.0*F;
    c=mix(c,foam,max(wh,rim));c*=.6;c=pow(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0,1),vec3(1.0/2.2));
    float alpha=mix(F+(1.0-F)*mix(.42,.16,v)*(sv.x*.5+.75)*(broad.z*.7+.65),.9,max(wh,rim))*fade;
    float fog=1.0-exp(-length(u_cameraPosition-world)*mix(.0016,.0145,u_storm*u_storm));
    color=vec4(mix(c,mix(vec3(.75,.79,.74),vec3(.34,.42,.46),u_storm),fog),alpha);
}
