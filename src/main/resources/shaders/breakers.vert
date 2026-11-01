#version 430
// Tidewater Breakers.js ballistic curtain profile (MIT © 2026 DRG Software Solutions LLC).
layout(std430,binding=1) readonly buffer Crests {vec4 crests[];};
layout(std430,binding=0) readonly buffer Stations {vec4 stations[];};
uniform mat4 u_projectionView;
uniform int u_count,u_spray;
uniform float u_time;
out vec3 world,normalV;
out vec4 lip;
out float fade;
float hash(float x){return fract(sin(x*127.1)*43758.5453);}
void main() {
    uint st,slot;float k;
    if(u_spray==0) {
        uint quad=uint(gl_VertexID)/6u,corner=uint(gl_VertexID)%6u;
        uint edge=quad/38u;slot=(quad%38u)/19u;k=float(quad%19u);
        bool other=corner==1u||corner==3u||corner==4u;bool nextK=corner>=2u&&corner!=3u;
        st=edge+(other?1u:0u);k+=nextK?1.0:0.0;
        uint opposite=(edge+(other?0u:1u))*6u+slot*3u;
        uint b=st*6u+slot*3u;vec4 a=crests[b],back=crests[b+1u],data=crests[b+2u];
        bool valid=data.w>.5&&abs(crests[opposite+2u].w-data.w)<.5&&a.w<1.25&&crests[opposite].w<1.25&&distance(stations[edge].xy,stations[edge+1u].xy)<2.2;
        float q=clamp(a.w/.9,0.0,1.35),Xi=max(back.w*.8,.05),Yi=max(a.y-data.z,.05);
        float pv=k<.5?-1.0:k<1.5?-.45:(k-2.0)/17.0,xl=Xi*q*max(pv,0.0),yl=-Yi*pow(xl/Xi,2.0);
        vec3 d3=vec3(data.x,0,data.y);
        world=pv<0.0?mix(a.xyz,back.xyz,max(-pv,0.0))+vec3(0,.012,0):a.xyz+d3*xl+vec3(0,yl,0);
        normalV=normalize(vec3(0,1,0)+d3*(Yi*2.0*xl/(Xi*Xi)));
        lip=vec4(pv,a.w,float(st)*2.0,Xi*q+Yi*q*q);
        fade=smoothstep(-1.0,-.1,pv)*smoothstep(.02,.12,q)*(1.0-smoothstep(1.0,1.2,a.w));
        gl_Position=valid?u_projectionView*vec4(world,1):vec4(2,2,2,1);
    } else {
        uint id=uint(gl_VertexID);st=id/24u;slot=(id%24u)/12u;uint p=id%12u,b=st*6u+slot*3u;
        vec4 root=crests[b],height=crests[b+1u],data=crests[b+2u];
        float seed=float(st*73u+p*31u)+data.w*17.0,age=clamp((root.w-.86)*.8,0.0,2.0);
        float angle=hash(seed)*6.2831853,speed=.5+hash(seed+1.0)*1.5;
        vec3 velocity=vec3(cos(angle)*speed,(1.5+hash(seed+2.0)*2.0)*sqrt(max(height.w,.1)),sin(angle)*speed);
        world=vec3(root.x,data.z,root.z)+vec3(data.x,0,data.y)*height.w*.8+velocity*age+vec3(0,-4.905*age*age,0);
        normalV=vec3(0,1,0);lip=vec4(0,root.w,0,0);fade=step(.86,root.w)*(1.0-smoothstep(1.4,2.0,root.w));
        bool valid=data.w>.5&&age>0.0&&world.y>data.z;
        gl_Position=valid?u_projectionView*vec4(world,1):vec4(2,2,2,1);gl_PointSize=clamp(height.w*10.0/max(gl_Position.w,1.0),1.0,9.0);
    }
}
