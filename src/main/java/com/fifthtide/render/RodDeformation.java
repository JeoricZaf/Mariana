package com.fifthtide.render;

import com.badlogic.gdx.math.MathUtils;

/** Authored rod mesh flex, shared by both renderers in mesh-local coordinates. */
public final class RodDeformation {
    private RodDeformation() { }
    public static boolean flexible(float[] vertices,int stride,int position) {
        for(int i=position+2;i<vertices.length;i+=stride)if(vertices[i]<-.30f)return true;
        return false;
    }
    public static void apply(float[] source,float[] target,int stride,int position,int normal,float bend,float sway) {
        for(int i=0;i<source.length;i+=stride) {
            float t=MathUtils.clamp((-source[i+position+2]-.30f)/1.67f,0,1);
            target[i+position]=source[i+position]+sway*t*t;
            target[i+position+1]=source[i+position+1]-bend*t*t;
            float nx=source[i+normal],ny=source[i+normal+1];
            float nz=source[i+normal+2]+2*t/1.67f*(sway*nx-bend*ny);
            float inverseLength=1f/(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            target[i+normal]=nx*inverseLength;target[i+normal+1]=ny*inverseLength;target[i+normal+2]=nz*inverseLength;
        }
    }
}
