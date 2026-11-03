package com.fifthtide.render;

import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.utils.JsonReader;
import com.fifthtide.render.vulkan.VulkanModel;

/** No device/window: preserve real rod grip/UVs, tip flex, normals and reset from rest. */
public final class RodDeformationChecks {
    public static void main(String[] args) {
        int vertices=0;
        for(int level=0;level<3;level++) {
            var data=new G3dModelLoader(new JsonReader()).loadModelData(VulkanModel.resource("models/realistic/rod-"+level+".g3dj"));
            int flexible=0;
            for(var mesh:data.meshes) {
                float[] rest=mesh.vertices.clone(),target=rest.clone();
                if(!RodDeformation.flexible(rest,8,0))continue;
                flexible++;
                for(float sway:new float[]{-.045f,0,.045f}) {
                    RodDeformation.apply(rest,target,8,0,3,.70f,sway);
                    for(int i=0;i<rest.length;i+=8) {
                        float t=Math.max(0,Math.min(1,(-rest[i+2]-.30f)/1.67f));
                        near(target[i]-rest[i],sway*t*t);near(target[i+1]-rest[i+1],-.70f*t*t);
                        for(int offset:new int[]{2,6,7})near(target[i+offset],rest[i+offset]);
                        near(target[i+3]*target[i+3]+target[i+4]*target[i+4]+target[i+5]*target[i+5],1);
                        vertices++;
                    }
                }
                RodDeformation.apply(rest,target,8,0,3,0,0);
                for(int i=0;i<rest.length;i++)near(target[i],rest[i]);
            }
            if(flexible==0)throw new AssertionError("No flexible geometry in rod "+level);
        }
        float[] tip={.10f,.65f,-1.97f,0,1,0,.4f,.6f};float[] deformed=tip.clone();
        RodDeformation.apply(tip,deformed,8,0,3,.70f,.045f);
        near(deformed[0],.145f);near(deformed[1],-.05f);
        // The derivative of the bend tilts the normal toward negative Z.
        if(deformed[5]>=0)throw new AssertionError("Tip normal did not bend with the mesh");
        System.out.println("PASS CPU original rod deformation levels=3 vertex cases="+vertices);
    }
    private static void near(float actual,float expected) {
        if(!Float.isFinite(actual)||Math.abs(actual-expected)>2e-6f)throw new AssertionError(actual+" != "+expected);
    }
}
