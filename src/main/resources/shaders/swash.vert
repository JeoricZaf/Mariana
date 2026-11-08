#version 430
// Thin water sheet draped over the Malitbog beach; timed by the same phase as the breakers.
in vec3 a_position;
in vec2 a_shore;
in float a_dist;
uniform mat4 u_projectionView;
uniform float u_time;
const float sizes[4]=float[4](733.0,157.0,33.3,7.1);
#include coast.glsl
out vec3 world;
out float phase,dist,fade;
void main() {
    world=a_position;dist=a_dist;
    phase=coastPhase(a_shore);
    fade=1.0-smoothstep(70.0,82.0,abs(a_position.z));
    gl_Position=u_projectionView*vec4(world,1);
}
