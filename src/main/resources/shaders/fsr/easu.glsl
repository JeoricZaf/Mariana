uniform sampler2D image;
uniform vec2 inputSize;
uniform vec2 outputSize;
layout(location=0) out vec4 color;
AF4 FsrEasuRF(AF2 p){return textureGather(image,p,0);}
AF4 FsrEasuGF(AF2 p){return textureGather(image,p,1);}
AF4 FsrEasuBF(AF2 p){return textureGather(image,p,2);}
void main(){
    AU4 c0,c1,c2,c3;
    FsrEasuCon(c0,c1,c2,c3,inputSize.x,inputSize.y,inputSize.x,inputSize.y,outputSize.x,outputSize.y);
    AF3 rgb;
    FsrEasuF(rgb,AU2(gl_FragCoord.xy),c0,c1,c2,c3);
    color=vec4(rgb,1);
}
