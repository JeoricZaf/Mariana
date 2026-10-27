attribute vec3 a_position;
uniform mat4 u_projectionView;
uniform float u_time;
uniform float u_roughness;
uniform vec3 u_cameraPosition;
varying vec3 v_world;
varying vec3 v_normal;
varying float v_crest;
// Matches OceanSwell.height; weather changes amplitude, never the phase clock.
float surface(vec2 p) {
    float offshore = smoothstep(4.0,16.0,length(vec2(p.x,p.y*0.52)));
    float amp = (0.16+u_roughness*1.05)*(0.20+offshore*0.80);
    float a = p.x*0.18+p.y*0.09+u_time*0.72;
    float b = -p.x*0.10+p.y*0.20+u_time*0.89+1.7;
    float c = p.x*0.67-p.y*0.42+u_time*1.23;
    return -0.13+amp*(sin(a)+u_roughness*0.16*sin(2.0*a)+0.48*sin(b))
        +(0.025+u_roughness*0.035)*sin(c);
}
void main() {
    vec3 p = a_position;
    float distanceToEye = length(p.xz-u_cameraPosition.xz);
    float meshDetail = 1.0-smoothstep(38.0,150.0,distanceToEye);
    p.y = mix(-0.13,surface(p.xz),meshDetail);
    // Sample the complete height field so lighting also follows the coastal amplitude envelope.
    float dx = (surface(p.xz+vec2(0.12,0.0))-surface(p.xz-vec2(0.12,0.0)))/0.24*meshDetail;
    float dz = (surface(p.xz+vec2(0.0,0.12))-surface(p.xz-vec2(0.0,0.12)))/0.24*meshDetail;
    v_world = p;
    v_normal = normalize(vec3(-dx,1.0,-dz));
    float a = p.x*0.18+p.z*0.09+u_time*0.72;
    float b = -p.x*0.10+p.z*0.20+u_time*0.89+1.7;
    v_crest = (sin(a)*0.7+sin(b)*0.3)*meshDetail;
    gl_Position = u_projectionView * vec4(p,1.0);
}
