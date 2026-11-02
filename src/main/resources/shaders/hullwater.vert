#version 130
// Hull-local surface; water lighting is shared with ocean.frag.
attribute vec3 a_position,a_normal;
uniform mat4 u_projectionView,u_hullTransform;
varying vec3 v_world;
varying vec2 v_lag;
varying float v_foam;
varying vec3 v_surfaceNormal;
void main() {
    v_lag=a_position.xz;
    v_foam=0.0;
    v_world=(u_hullTransform*vec4(a_position,1.0)).xyz;
    v_surfaceNormal=normalize(mat3(u_hullTransform)*a_normal);
    gl_Position=u_projectionView*vec4(v_world,1.0);
}
