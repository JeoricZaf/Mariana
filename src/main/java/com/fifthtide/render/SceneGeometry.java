package com.fifthtide.render;

import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.math.*;

/** Original small scene meshes, tessellated by either backend without a second shape definition. */
public final class SceneGeometry {
    public enum Part { LINE, FLOAT_BODY, FLOAT_STEM, BAIT, HOOK, RING, ALERT }
    private SceneGeometry(){}
    public static void build(Part part,MeshPartBuilder b) {
        switch(part) {
            case LINE -> beam(b,0,-.5f,0,0,.5f,0,.008f,5);
            case FLOAT_BODY -> sphere(b,0,.03f,0,.10f,.13f,.10f,8);
            case FLOAT_STEM -> beam(b,0,.08f,0,0,.31f,0,.014f,5);
            case BAIT -> sphere(b,0,0,0,.022f,.026f,.042f,6);
            case HOOK -> {
                beam(b,0,.025f,0,0,-.020f,0,.004f,5);
                beam(b,0,-.020f,0,.014f,-.028f,0,.004f,5);
                beam(b,.014f,-.028f,0,.024f,-.012f,0,.004f,5);
            }
            case ALERT -> {
                beam(b,0,.12f,0,0,.33f,0,.027f,7);
                sphere(b,0,.04f,0,.068f,.068f,.068f,7);
            }
            case RING -> {
                b.setVertexTransform(new Matrix4());
                for(int k=0;k<48;k++) {
                    float a=k*MathUtils.PI2/48f,c=(k+1)*MathUtils.PI2/48f;
                    b.rect(new Vector3(MathUtils.cos(a)*.80f,0,MathUtils.sin(a)*.80f),
                        new Vector3(MathUtils.cos(c)*.80f,0,MathUtils.sin(c)*.80f),
                        new Vector3(MathUtils.cos(c)*.91f,0,MathUtils.sin(c)*.91f),
                        new Vector3(MathUtils.cos(a)*.91f,0,MathUtils.sin(a)*.91f),Vector3.Y);
                }
            }
        }
    }
    private static void beam(MeshPartBuilder b,float ax,float ay,float az,float bx,float by,float bz,float radius,int sides) {
        Vector3 direction=new Vector3(bx-ax,by-ay,bz-az);float length=direction.len();
        b.setVertexTransform(new Matrix4().set(new Vector3((ax+bx)*.5f,(ay+by)*.5f,(az+bz)*.5f),
            new Quaternion().setFromCross(Vector3.Y,direction.nor()),new Vector3(1,1,1)));
        b.cylinder(radius*2,length,radius*2,sides);
    }
    private static void sphere(MeshPartBuilder b,float x,float y,float z,float w,float h,float d,int sides) {
        b.setVertexTransform(new Matrix4().setToTranslation(x,y,z));b.sphere(w,h,d,sides,Math.max(4,sides/2));
    }
}
