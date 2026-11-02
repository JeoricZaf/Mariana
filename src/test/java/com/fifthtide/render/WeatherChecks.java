package com.fifthtide.render;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import java.util.ArrayList;
import java.util.List;

/** CPU-only checks for rain collision geometry used by the renderer. */
public final class WeatherChecks {
    private static WeatherSurfaces.Placed box(float x,float y,float z,float w,float h,float d,Matrix4 pose) {
        Vector3[] v=new Vector3[8];
        for(int i=0;i<8;i++)v[i]=new Vector3(x+((i&1)==0?-w/2:w/2),y+((i&2)==0?-h/2:h/2),z+((i&4)==0?-d/2:d/2));
        int[] indices={0,2,3,0,3,1,4,5,7,4,7,6,0,1,5,0,5,4,2,6,7,2,7,3,0,4,6,0,6,2,1,3,7,1,7,5};
        List<WeatherSurfaces.Triangle> triangles=new ArrayList<>();
        for(int i=0;i<indices.length;i+=3)triangles.add(new WeatherSurfaces.Triangle(v[indices[i]],v[indices[i+1]],v[indices[i+2]]));
        return new WeatherSurfaces.Placed(new WeatherSurfaces(triangles),pose);
    }
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
    public static void verify() {
        Matrix4 identity=new Matrix4();
        List<WeatherSurfaces.Placed> surfaces=new ArrayList<>();
        surfaces.add(box(0,4,0,4,.2f,5,identity));
        Vector3 sky=new Vector3(0,20,0),below=new Vector3(0,2,0),normal=new Vector3();
        float t=WeatherSurfaces.firstHit(surfaces,sky,below,.04f,normal);
        check(t>0 && sky.cpy().lerp(below,t).y>4,"rain stops above canopy");
        check(WeatherSurfaces.firstHit(surfaces,new Vector3(3,20,0),new Vector3(3,2,0),.04f,null)<0,"open sky remains open");
        check(normal.y>.99f,"contact normal follows approached surface");
        surfaces.add(box(0,8,0,4,.2f,5,identity));
        WeatherSurfaces.Index index=new WeatherSurfaces.Index(surfaces);
        float withoutNormal=index.hit(sky,below,.04f,null);
        float withNormal=index.hit(sky,below,.04f,normal);
        check(Math.abs(withoutNormal-withNormal)<1e-6f && normal.y>.99f,"indexed nearest hit agrees with and without a normal");
        surfaces.clear();
        surfaces.add(box(0,3,0,.08f,2,2,new Matrix4().translate(2,0,1).rotate(Vector3.Z,35).scale(.7f,1.5f,.4f)));
        check(WeatherSurfaces.firstHit(surfaces,new Vector3(-5,3,1),new Vector3(6,3,1),.11f,normal)>=0,"thin scaled tilted surface catches whole width");
        check(normal.len()>.99f,"world-space contact normal is normalized");
        List<WeatherSurfaces.Triangle> diagonal=new ArrayList<>();
        diagonal.add(new WeatherSurfaces.Triangle(new Vector3(-2,2,-2),new Vector3(2,6,-2),new Vector3(-2,2,2)));
        surfaces.clear(); surfaces.add(new WeatherSurfaces.Placed(new WeatherSurfaces(diagonal),identity));
        check(WeatherSurfaces.firstHit(surfaces,new Vector3(1,2,1),new Vector3(1,4,1),.11f,null)<0,"empty portion of triangle AABB remains open");
        check(WeatherSurfaces.firstHit(surfaces,new Vector3(-1,8,-1),new Vector3(-1,1,-1),.11f,null)>=0,"sloping triangle itself stops rain");
        System.out.println("Rain surface geometry checks passed");
    }
    public static void main(String[] args) { verify(); }
}
