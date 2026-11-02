#version 130
// Modified from Babylon.js fluidRenderingBilateralBlur (Apache-2.0).
uniform sampler2D u_depth;
uniform vec2 u_direction;
uniform float u_projectedRadius;
varying vec2 v_uv;
void main() {
    float depth=texture(u_depth,v_uv).r;
    if(depth>=9999.0||depth<=0.0){gl_FragColor=vec4(depth);return;}
    float radius=clamp(ceil(u_projectedRadius/depth),1.0,6.0),sigma=max(radius/2.0,1.0);
    float sum=0.0,weights=0.0;
    for(int i=-8;i<=8;i++) {
        if(abs(float(i))>radius)continue;
        float sampleDepth=texture(u_depth,v_uv+float(i)*u_direction).r,delta=sampleDepth-depth;
        float w=exp(-float(i*i)/(2.0*sigma*sigma)-delta*delta/(2.0*.020*.020));
        sum+=sampleDepth*w;weights+=w;
    }
    gl_FragColor=vec4(sum/max(weights,.000001));
}
