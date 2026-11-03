package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.fifthtide.render.vulkan.VulkanRibbonHistory;
import java.util.*;

/** CPU-only correspondence checks against original generated flow geometry. */
public final class FlowHistoryChecks {
    public static void main(String[] args){com.badlogic.gdx.utils.GdxNativesLoader.load();verify();}
    public static void verify() {
        var camera=new PerspectiveCamera(60,256,192);camera.position.set(2,2,3);camera.lookAt(.7f,1.4f,0);camera.update();
        var geometry=new WaterFlowGeometry();var scene=new SceneState();scene.time=5;scene.waveImpact=1;var hull=new Matrix4();
        var slosh=new HullWaterMotion();var ripples=new HullRipples();var wake=new WakeEvents();
        prepare(geometry,scene,camera,hull,slosh,ripples,wake);Object[] first=keys(geometry);var wave=new HashSet<>(List.of(first));
        var history=new VulkanRibbonHistory();var submitted=history.prepare(1,true,first,positions(geometry),first.length);history.submitted(submitted);
        float[] old=positions(geometry);scene.time+=1/60f;prepare(geometry,scene,camera,hull,slosh,ripples,wake);
        require(Arrays.equals(first,keys(geometry)),"Wave cells must retain identities when only time changes");
        float[] current=positions(geometry);require(!Arrays.equals(old,current),"Original wave must actually deform");
        var dropped=history.prepare(2,false,keys(geometry),current,first.length);
        scene.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));scene.time+=1/60f;prepare(geometry,scene,camera,hull,slosh,ripples,wake);
        Object[] changed=keys(geometry);require(new HashSet<>(List.of(changed)).containsAll(wave),"Inserted leak effects renumbered existing wave cells");
        var surviving=history.prepare(3,false,changed,positions(geometry),changed.length);float[] packed=surviving.packed();
        Map<Object,Integer> before=new HashMap<>();for(int i=0;i<first.length;i++)before.put(first[i],i);
        for(int r=0;r<changed.length;r++)if(before.containsKey(changed[r])){int index=before.get(changed[r]);require(packed[r*72+8]==1,"Reordered wave lost its submitted lifetime");for(int k=0;k<3;k++)require(packed[r*72+3+k]==old[index*42+k],"Dropped preparation advanced submitted flow geometry");}
        try{history.submitted(dropped);throw new AssertionError("Dropped flow published");}catch(IllegalStateException expected){}
        scene.leaks.clear();scene.balanceSide=-1;scene.time+=1/60f;prepare(geometry,scene,camera,hull,slosh,ripples,wake);
        require(Collections.disjoint(wave,List.of(keys(geometry))),"A new opposite-side sheet borrowed the retired sheet lifetime");
        System.out.println("PASS CPU original flow identity/deformation, insertion compaction, dropped publication and opposite-side spawn");
    }
    private static void prepare(WaterFlowGeometry geometry,SceneState scene,PerspectiveCamera camera,Matrix4 hull,HullWaterMotion slosh,HullRipples ripples,WakeEvents wake){geometry.prepare(scene,1/60f,0,false,null,hull,slosh,ripples,List.of(),(x,z)->-.13f,wake,camera);}
    private static Object[] keys(WaterFlowGeometry geometry){Object[] keys=Arrays.copyOf(geometry.flowIdentities,geometry.bucketStart/6);require(!Arrays.asList(keys).contains(null)&&new HashSet<>(List.of(keys)).size()==keys.length,"Missing or duplicated flow lifetime");return keys;}
    private static float[] positions(WaterFlowGeometry geometry){int count=geometry.bucketStart;float[] out=new float[count*7];for(int v=0;v<count;v++){System.arraycopy(geometry.vertices,v*12,out,v*7,3);out[v*7+6]=geometry.vertices[v*12+9];}return out;}
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
