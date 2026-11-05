#version 330
in vec2 oldPosition,newPosition;
uniform int u_channel;
out vec4 color;
void main() {
    vec2 ox=dFdx(oldPosition),oy=dFdy(oldPosition),nx=dFdx(newPosition),ny=dFdy(newPosition);
    float ao=abs(ox.x*oy.y-ox.y*oy.x),an=abs(nx.x*ny.y-nx.y*ny.x);
    float I=ao/max(an+ao*.125,1e-9);
    color=vec4(u_channel==0?I:0.0,u_channel==1?I:0.0,0,1);
}
