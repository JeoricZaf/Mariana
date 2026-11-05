#version 430
in vec2 uv;
uniform sampler2D image,depthImage,occlusion;
uniform mat4 inverseProjection;
out vec4 color;
float viewZ(vec2 at){
    vec2 size=vec2(textureSize(depthImage,0));
    at=(floor(at*size)+.5)/size;
    vec4 p=inverseProjection*vec4(at*2.-1.,texture(depthImage,at).r*2.-1.,1.);
    return p.z/p.w;
}
void main(){
    color=texture(image,uv);
    if(texture(depthImage,uv).r>=.999999)return;
    float z=viewZ(uv),sum=0.,weightSum=0.;
    vec2 size=vec2(textureSize(occlusion,0));
    vec2 center=floor(uv*size);
    // Bilateral smoothing also upsamples Low without bleeding across depth edges.
    for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){
        vec2 at=(center+vec2(x,y)+.5)/size;
        if(any(lessThanEqual(at,vec2(0)))||any(greaterThanEqual(at,vec2(1))))continue;
        if(texture(depthImage,at).r>=.999999)continue;
        vec2 delta=(at-uv)*size;
        float weight=exp(-dot(delta,delta)*.8-abs(viewZ(at)-z)/.04);
        sum+=texture(occlusion,at).r*weight;weightSum+=weight;
    }
    float ao=weightSum>1e-6?sum/weightSum:0.;
    color.rgb*=1.-.35*clamp(ao,0.,1.);
}
