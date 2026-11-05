#version 430
in vec2 uv;
uniform sampler2D depthImage;
uniform mat4 inverseProjection,projection;
uniform int samples;
out float occlusion;
const float radius=.5,bias=.02;

vec3 position(vec2 at){
    vec2 size=vec2(textureSize(depthImage,0));
    at=(floor(at*size)+.5)/size;
    vec4 p=inverseProjection*vec4(at*2.-1.,texture(depthImage,at).r*2.-1.,1.);
    return p.xyz/p.w;
}
void main(){
    occlusion=0.;
    if(texture(depthImage,uv).r>=.999999)return;
    vec3 p=position(uv);
    vec2 pixel=1./vec2(textureSize(depthImage,0));
    if(any(lessThan(uv,pixel))||any(greaterThan(uv,1.-pixel)))return;
    if(texture(depthImage,uv-vec2(pixel.x,0)).r>=.999999||texture(depthImage,uv+vec2(pixel.x,0)).r>=.999999
        ||texture(depthImage,uv-vec2(0,pixel.y)).r>=.999999||texture(depthImage,uv+vec2(0,pixel.y)).r>=.999999)return;
    // Choose the nearer depth derivative to avoid normals crossing a silhouette.
    vec3 left=p-position(uv-vec2(pixel.x,0)),right=position(uv+vec2(pixel.x,0))-p;
    vec3 down=p-position(uv-vec2(0,pixel.y)),up=position(uv+vec2(0,pixel.y))-p;
    // A crease or discontinuity has no reliable depth-only normal at this pixel.
    if(length(left-right)>.5*max(length(left),length(right))||length(down-up)>.5*max(length(down),length(up)))return;
    vec3 normal=cross(abs(left.z)<abs(right.z)?left:right,abs(down.z)<abs(up.z)?down:up);
    if(dot(normal,normal)<1e-12)return;
    normal=normalize(normal);if(dot(normal,-p)<0.)normal=-normal;
    vec3 tangent=normalize(cross(normal,abs(normal.z)<.9?vec3(0,0,1):vec3(0,1,0)));
    vec3 bitangent=cross(normal,tangent);
    // Fixed screen-space rotation and golden-angle hemisphere: no temporal history or random textures.
    float rotation=fract(sin(dot(floor(gl_FragCoord.xy),vec2(12.9898,78.233)))*43758.5453)*6.2831853;
    for(int i=0;i<samples;i++){
        float f=(float(i)+.5)/float(samples),z=.15+.85*f;
        float angle=float(i)*2.3999632+rotation;
        vec3 direction=tangent*cos(angle)*sqrt(1.-z*z)+bitangent*sin(angle)*sqrt(1.-z*z)+normal*z;
        vec3 point=p+direction*radius*(.1+.9*f*f);
        vec4 clip=projection*vec4(point,1.);
        if(clip.w<=0.)continue;
        vec2 at=clip.xy/clip.w*.5+.5;
        if(any(lessThanEqual(at,vec2(0)))||any(greaterThanEqual(at,vec2(1))))continue;
        if(texture(depthImage,at).r>=.999999)continue;
        vec3 surface=position(at);
        float distanceToSurface=length(surface-p);
        float weight=1.-smoothstep(radius*.5,radius,distanceToSurface);
        occlusion+=surface.z>=point.z+bias&&dot(surface-p,normal)>bias?weight:0.;
    }
    occlusion=clamp(occlusion/float(samples),0.,1.);
}
