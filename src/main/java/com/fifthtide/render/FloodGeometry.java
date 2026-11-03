package com.fifthtide.render;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Original rounded, sloshing hull pool surface in boat-local space. */
final class FloodGeometry {
    static void deform(float[] vertices,float[] original,int stride,float flooding,float time,HullWaterMotion slosh,HullRipples ripples) {
        Vector3 normal=new Vector3();
        for(int i=0;i<vertices.length;i+=stride) {
            float radius=FloodSurface.poolRadius(flooding);
            float z=1.4f+(original[i+2]-1.4f)*radius;
            vertices[i+2]=z;
            float end=(original[i+2]-.25f)/4.25f;
            float round=(float)Math.sqrt(Math.max(.0004f,1-end*end));
            float section=MathUtils.lerp(round,1,MathUtils.clamp(flooding*2,0,1));
            vertices[i]=original[i]*FloodSurface.halfWidth(z,flooding)*radius*section;
            float offset=slosh.slopeX()*vertices[i]+slosh.slopeZ()*(z-1.4f);
            offset=MathUtils.clamp(offset,-.025f,.025f)*Math.min(1,flooding*12);
            float disturbance=ripples.height(vertices[i],z);
            vertices[i+1]=Math.max(.7001f,FloodSurface.height(flooding,time,0,vertices[i],z)+offset+disturbance);
            float dx=(ripples.height(vertices[i]+.025f,z)-ripples.height(vertices[i]-.025f,z))/.05f;
            float dz=(ripples.height(vertices[i],z+.025f)-ripples.height(vertices[i],z-.025f))/.05f;
            normal.set(-dx-slosh.slopeX(),1,-dz-slosh.slopeZ()).nor();
            vertices[i+3]=normal.x;vertices[i+4]=normal.y;vertices[i+5]=normal.z;
        }
    }
}
