#version 330
// Tidewater Caustics.js photon splatting, MIT © 2026 DRG Software Solutions LLC.
uniform sampler2DArray u_derivatives;
uniform int u_grid,u_cascade;
uniform float u_tile,u_depth,u_slopeLevel;
uniform vec3 u_sunDirection;
out vec2 oldPosition,newPosition;
void main() {
    int cx=gl_VertexID%(u_grid+1),cy=gl_VertexID/(u_grid+1);
    vec2 uv=vec2(cx,cy)/float(u_grid)*1.7-.35;
    vec4 d=textureLod(u_derivatives,vec3(uv,u_cascade),u_slopeLevel);
    vec2 s=d.xy/max(d.zw+1.0,vec2(.3));vec3 n=normalize(vec3(-s.x,1,-s.y));
    vec3 T=refract(-u_sunDirection,n,1.0/1.333),T0=refract(-u_sunDirection,vec3(0,1,0),1.0/1.333);
    vec2 off=(T.xz/max(-T.y,.15)-T0.xz/max(-T0.y,.15))*u_depth;
    oldPosition=uv*u_tile;newPosition=oldPosition+off;
    gl_Position=vec4(newPosition/u_tile*2.0-1.0,0,1);
}
