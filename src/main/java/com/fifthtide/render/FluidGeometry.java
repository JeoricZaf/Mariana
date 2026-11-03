package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/** Original fluid sphere tessellation and conservative screen bounds; no graphics resources. */
final class FluidGeometry {
    static final int LIMIT=16000, STRIDE=7;
    private static final int[] CORNERS={0,1,2,2,3,0};
    final float[] vertices=new float[LIMIT*6*STRIDE];
    final int[] region=new int[4];
    private final Vector3 point=new Vector3();
    int used;
    void clear(){used=0;}
    int count(){return used/(STRIDE*6);}
    void particle(Vector3 p,float radius,float weight) {
        if(radius<.0008f||weight<=0)return;
        if(used+STRIDE*6>vertices.length)throw new IllegalStateException("Fluid particle budget exceeded");
        for(int corner:CORNERS) {
            vertices[used++]=p.x;vertices[used++]=p.y;vertices[used++]=p.z;
            vertices[used++]=corner==1||corner==2?1:0;vertices[used++]=corner>=2?1:0;
            vertices[used++]=radius;vertices[used++]=weight;
        }
    }
    void segment(Vector3 start,Vector3 end,float radius,float endRadius) {
        float distance=start.dst(end);
        int steps=Math.max(1,(int)Math.ceil(distance/Math.max(.002f,Math.min(radius,endRadius)*.65f)));
        for(int i=0;i<steps;i++) {
            float t=i/(float)steps,r=radius+(endRadius-radius)*t;
            point.set(start).lerp(end,t);particle(point,r,.32f);
        }
    }
    boolean visibleRegion(PerspectiveCamera camera,int w,int h) {
        float minX=w,minY=h,maxX=0,maxY=0;
        for(int i=0;i<used;i+=STRIDE*6) {
            float r=vertices[i+5];point.set(vertices[i],vertices[i+1],vertices[i+2]).mul(camera.view);
            float z=-point.z;if(z+r<camera.near)continue;
            if(z-r<=camera.near){minX=minY=0;maxX=w;maxY=h;break;}
            float rx=camera.projection.val[Matrix4.M00]*r/(z-r)*w*.5f,ry=camera.projection.val[Matrix4.M11]*r/(z-r)*h*.5f;
            point.prj(camera.projection);float x=(point.x*.5f+.5f)*w,y=(point.y*.5f+.5f)*h;
            minX=Math.min(minX,x-rx);maxX=Math.max(maxX,x+rx);minY=Math.min(minY,y-ry);maxY=Math.max(maxY,y+ry);
        }
        int x=Math.max(0,(int)Math.floor(minX)-20),y=Math.max(0,(int)Math.floor(minY)-20);
        int right=Math.min(w,(int)Math.ceil(maxX)+20),top=Math.min(h,(int)Math.ceil(maxY)+20);
        region[0]=x;region[1]=y;region[2]=right-x;region[3]=top-y;return right>x&&top>y;
    }
}
