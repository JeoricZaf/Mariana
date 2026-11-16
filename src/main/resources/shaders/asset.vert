attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec2 a_texCoord0;
uniform mat4 u_projViewTrans;
uniform mat4 u_worldTrans;
uniform mat3 u_normalMatrix;
#ifdef boneWeight0Flag
attribute vec2 a_boneWeight0;
attribute vec2 a_boneWeight1;
attribute vec2 a_boneWeight2;
attribute vec2 a_boneWeight3;
uniform mat4 u_bones[numBones];
#endif
varying vec3 v_position;
varying vec3 v_normal;
#ifdef villageCentroidUV
// Keep MSAA edge samples inside the primitive's atlas region.
centroid varying vec2 v_uv;
#else
varying vec2 v_uv;
#endif
void main() {
    vec4 position=vec4(a_position,1.0);
    vec3 normal=a_normal;
    #ifdef boneWeight0Flag
        mat4 skin=u_bones[int(a_boneWeight0.x)]*a_boneWeight0.y
                 +u_bones[int(a_boneWeight1.x)]*a_boneWeight1.y
                 +u_bones[int(a_boneWeight2.x)]*a_boneWeight2.y
                 +u_bones[int(a_boneWeight3.x)]*a_boneWeight3.y;
        position=skin*position;
        normal=mat3(skin)*normal;
    #endif
    vec4 world=u_worldTrans*position;
    v_position=world.xyz;
    v_normal=normalize(u_normalMatrix*normal);
    v_uv=a_texCoord0;
    gl_Position=u_projViewTrans*world;
}
