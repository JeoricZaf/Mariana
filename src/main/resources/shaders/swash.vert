#version 430
// Thin water sheet draped over the Malitbog beach; timed by the same phase as the breakers.
in vec3 a_position;
in vec2 a_shore;
in float a_dist;
uniform mat4 u_projectionView;
uniform float u_time;
uniform sampler2DArray u_displacement;
const float sizes[4]=float[4](733.0,157.0,33.3,7.1);
#include coast.glsl
out vec3 world;
out float phase,dist,fade,sea;
out vec2 lag;
vec3 surface(vec2 p) {
    vec3 d=coastWave(p).xyz;float depth=coastDepth(p);
    for(int c=0;c<4;c++)d+=textureLod(u_displacement,vec3(p/sizes[c],c),0.0).xyz*attenuate(c,depth);
    return d;
}
void main() {
    world=a_position;dist=a_dist;
    phase=coastPhase(a_shore);
    lag=world.xz;
    for(int i=0;i<4;i++){vec3 d=surface(lag);lag=mix(lag,world.xz-d.xz,.75);}
    sea=-.13+surface(lag).y;
    fade=1.0-smoothstep(70.0,82.0,abs(a_position.z));
    gl_Position=u_projectionView*vec4(world,1);
}
