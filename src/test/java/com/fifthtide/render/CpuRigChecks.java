package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.*;
import com.fifthtide.render.vulkan.VulkanModel;

/** GPU-free rig must reproduce the original LibGDX tool animation and transition poses. */
public final class CpuRigChecks {
    public static void main(String[] args) {
        GdxNativesLoader.load();
        var data=new G3dModelLoader(new JsonReader()).loadModelData(VulkanModel.resource("models/realistic/tool-motion.g3dj"));
        var original=new ModelInstance(new Model(data));var nativeRig=CpuRig.from(data);
        try {
            if(nativeRig.model.meshes.size!=0||nativeRig.model.materials.size!=0||nativeRig.animations.size!=10)throw new AssertionError("GPU-free rig structure changed");
            var reference=new Viewmodel(original);var vk=new Viewmodel(nativeRig);var camera=new PerspectiveCamera(75,960,540);camera.position.set(.2f,2,.4f);camera.lookAt(4,0,-5);camera.update();
            var state=new SceneState();int checked=0;
            for(String tool:new String[]{"ROD","BUCKET","HAMMER","SPEAR"})for(int frame=0;frame<90;frame++) {
                state.equippedTool=tool;state.charging=frame<20;state.castCharge=frame/90f;state.reeling=frame>50;state.bailing=true;
                state.spearKick=1-frame/90f;state.workAmount=1;state.toolTarget=true;state.toolTargetX=.4f;state.toolTargetY=.9f;state.toolTargetZ=2;
                state.castKick=frame==25?1:0;state.cameraBob=(float)Math.sin(frame*.3)*.03f;
                reference.update(camera,state,1/60f,frame/90f,new Matrix4());vk.update(camera,state,1/60f,frame/90f,new Matrix4());
                for(String node:new String[]{"tool-anchor"})for(int i=0;i<16;i++) {
                    float a=original.getNode(node).globalTransform.val[i],b=nativeRig.getNode(node).globalTransform.val[i];
                    if(!Float.isFinite(b)||Math.abs(a-b)>1e-6f)throw new AssertionError("Tool pose changed: "+tool+" frame="+frame);checked++;
                }
            }
            System.out.println("PASS native CPU rig original tool poses="+checked+" tools=4 animations=10");
        }finally{original.model.dispose();nativeRig.model.dispose();}
    }
}
