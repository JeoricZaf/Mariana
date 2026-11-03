package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import java.util.Arrays;
import java.util.List;

/** CPU-only conservation, frozen presentation, silhouette and emission checks. */
public final class LiquidGeometryChecks {
    public static void verify() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        var camera=new PerspectiveCamera(60,256,192);camera.near=.08f;camera.far=100;camera.position.set(0,2,4);camera.lookAt(0,1,0);camera.update();
        var bucket=CpuRig.load("models/realistic/bucket.g3dj");
        try {
            var geometry=new WaterFlowGeometry();var scene=new SceneState();scene.flood=.6f;scene.bailing=true;scene.time=2;
            var hull=new Matrix4();var slosh=new HullWaterMotion();var ripples=new HullRipples();var wake=new WakeEvents();ripples.advance(1/60f,scene.flood);
            bucket.transform.setToTranslation(0,1.5f,0);
            geometry.prepare(scene,1/60f,.30f,true,bucket,hull,slosh,ripples,List.of(),(x,z)->-.13f,wake,camera);
            require(geometry.used>0&&geometry.bucketStart==0,"scoop holds a visible bucket surface");
            float[] frozen=Arrays.copyOf(geometry.vertices,geometry.used);
            geometry.prepare(scene,.1f,.9f,false,bucket,hull,slosh,ripples,List.of(),(x,z)->-.13f,wake,camera);
            require(Arrays.equals(frozen,Arrays.copyOf(geometry.vertices,geometry.used)),"same time retains exact contact and bucket geometry");
            int particles=0;
            bucket.getNode("body").rotation.set(Vector3.X,-105);bucket.calculateTransforms();
            for(int frame=0;frame<60;frame++) {
                scene.time+=1/60f;geometry.prepare(scene,1/60f,.60f,true,bucket,hull,slosh,ripples,List.of(),(x,z)->-.13f,wake,camera);
                particles=Math.max(particles,geometry.fluid.count());
                for(int i=0;i<geometry.used;i++)require(Float.isFinite(geometry.vertices[i]),"finite poured surface");
                for(int i=0;i<geometry.fluid.used;i++)require(Float.isFinite(geometry.fluid.vertices[i]),"finite sphere reconstruction");
            }
            require(particles>0,"tipped rim emits real fluid spheres");
            scene.bailing=false;scene.time+=2;geometry.prepare(scene,0,0,false,bucket,hull,slosh,ripples,List.of(),(x,z)->-.13f,wake,camera);
            require(geometry.used==0&&geometry.fluid.count()==0,"completed pour retires geometry");
            scene.time+=1;scene.waveImpact=1;scene.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));
            geometry.prepare(scene,1/60f,0,false,bucket,hull,slosh,ripples,List.of(),(x,z)->-.13f,wake,camera);
            require(geometry.bucketStart>0&&geometry.fluid.count()>0,"wave sheet and leak jets both contribute");
            require(geometry.hullCount>0,"receiving hull registers leak impacts");
            require(geometry.fluid.visibleRegion(camera,256,192),"visible stream has a screen region");
            float[] original={-1,0,-4,0,1,0,.2f,.3f, 1,0,4.5f,0,1,0,.7f,.8f, 0,0,1.4f,0,1,0,.5f,.5f},vertices=original.clone();
            FloodGeometry.deform(vertices,original,8,.75f,scene.time,slosh,ripples);
            require(vertices[2]==-4&&vertices[10]==4.5f,"high flood reaches authored hull ends");
            for(int i=0;i<vertices.length;i+=8) {
                require(vertices[i+1]>.7f&&vertices[i+1]<1.2f,"pool height bounded by flood");
                require(vertices[i+6]==original[i+6]&&vertices[i+7]==original[i+7],"flood deformation preserves UVs");
                require(Math.abs(new Vector3(vertices[i+3],vertices[i+4],vertices[i+5]).len()-1)<.00001f,"pool normals stay normalized");
            }
            System.out.println("PASS CPU liquid geometry: bucket, pour spheres="+particles+", impact/wave, frozen repeat, retirement and hull contour");
        } finally {bucket.model.dispose();}
    }
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
