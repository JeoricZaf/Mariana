package com.fifthtide.render;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import java.util.ArrayList;
import java.util.List;

/** CPU-only checks for the geometry/path operations used by the actual renderer. */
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
        // A centerline misses this fitting but the thick edge must avoid it.
        surfaces.clear(); surfaces.add(box(0,3,.19f,.1f,1,.2f,identity));
        check(WeatherSurfaces.firstHit(surfaces,new Vector3(-2,3,0),new Vector3(2,3,0),0,null)<0,"edge fixture center is clear");
        check(WeatherSurfaces.firstHit(surfaces,new Vector3(-2,3,0),new Vector3(2,3,0),WindPaths.RADIUS,null)>=0,"ribbon edge is protected");
        BoundingBox boat=new BoundingBox(new Vector3(-4,-1,-8),new Vector3(4,7,8));
        WindPaths paths=new WindPaths(); Vector3[] points=new Vector3[240];
        for(int i=0;i<points.length;i++)points[i]=new Vector3();
        for(int frame=0;frame<30;frame++) {
            surfaces.clear();
            Matrix4 moving=new Matrix4().translate(MathUtilsSin(frame*.17f),0,MathUtilsSin(frame*.11f)).rotate(Vector3.Z,frame*2);
            surfaces.add(box(0,3,0,2,5,3,moving));
            // A second wall forms a concavity rather than a single canned obstacle.
            surfaces.add(box(1,3,2,4,5,.3f,moving));
            int n=paths.build(points,surfaces,boat,new Vector3(-12,3,0),30,frame*.03f,.42f,p->0);
            check(n>45,"streamline reaches around moved/tilted concave obstacle; points="+n+" frame="+frame);
            boolean bends=false;
            for(int i=1;i<n;i++) {
                check(WeatherSurfaces.firstHit(surfaces,points[i-1],points[i],WindPaths.RADIUS,null)<0,"entire rebuilt tail clears moving surfaces");
                check(WindPaths.inside(points[i],boat,p->0),"whole ribbon stays in 15m envelope and above water");
                check(points[i].dst(points[i-1])<=WindPaths.STEP+.001f,"continuous path has no teleport");
                bends|=Math.abs(points[i].z)>.4f || Math.abs(points[i].y-3)>.4f;
            }
            check(bends,"wind must steer rather than hide");
            check(points[n-1].x>5,"streamline emerges downstream of obstacle");
            WeatherSurfaces.Index frameIndex=new WeatherSurfaces.Index(surfaces);
            int curved=paths.curve(points,n,10,3.8f,frameIndex);
            check(curved>12,"visible stroke is smoothly subdivided");
            for(int i=1;i<curved;i++)check(WeatherSurfaces.firstHit(surfaces,paths.curve[i-1],paths.curve[i],.09f,null)<0,"rounded ribbon retains full-width surface clearance");
        }
        Vector3[] next=new Vector3[240];
        for(int i=0;i<next.length;i++)next[i]=new Vector3();
        float worst=0;
        for(int k=0;k<200;k++) {
            float z=-.2f+k*.002f;
            List<WeatherSurfaces.Placed> one=List.of(box(0,3,z,2,4,2,identity));
            List<WeatherSurfaces.Placed> two=List.of(box(0,3,z+.002f,2,4,2,identity));
            int n=paths.build(points,one,boat,new Vector3(-12,3,0),30,0,.42f,p->0);
            int m=paths.build(next,two,boat,new Vector3(-12,3,0),30,.001f,.42f,p->0);
            check(n==m,"small obstacle motion preserves path length");
            for(int i=0;i<n;i++)worst=Math.max(worst,points[i].dst(next[i]));
        }
        check(worst<.1f,"small obstacle motion must not flip wind route: "+worst);
        System.out.println("Weather geometry/path checks passed; temporal worst="+worst);
    }
    private static float MathUtilsSin(float n) { return (float)Math.sin(n); }
    public static void main(String[] args) { verify(); }
}
