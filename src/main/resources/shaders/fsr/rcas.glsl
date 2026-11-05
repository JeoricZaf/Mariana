uniform sampler2D image;
layout(location=0) out vec4 color;
AF4 FsrRcasLoadF(ASU2 p){return texelFetch(image,clamp(p,ivec2(0),textureSize(image,0)-1),0);}
void FsrRcasInputF(inout AF1 r,inout AF1 g,inout AF1 b){}
void main(){
    AU4 c;
    FsrRcasCon(c,0.2);
    AF3 rgb;
    FsrRcasF(rgb.r,rgb.g,rgb.b,AU2(gl_FragCoord.xy),c);
    color=vec4(rgb,1);
}
