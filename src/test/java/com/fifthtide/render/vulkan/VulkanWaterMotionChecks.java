package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.SceneState;
import java.util.*;

/** Isolated real spectral/wake/coast motion with a fixed camera; requires explicit CPU ICD. */
public final class VulkanWaterMotionChecks {
    public static void main(String[] args)throws Exception {
        VulkanSoftwareChecks.requireCpuDriver();GdxNativesLoader.load();
        try(var c=new VulkanContext(256,192,false);var renderer=new VulkanRenderer(c)) {
            int errors=c.validationErrors;software(renderer);
            if(c.validationErrors!=errors)throw new AssertionError("Water motion API/sync errors: "+c.validationMessages);
            System.out.println("PASS actual spectral/wake/coast water motion; validation="+c.validationEnabled+" pre-existing loader errors="+errors);
        }
    }
    static void software(VulkanRenderer renderer)throws Exception {
        var draws=new ArrayList<VulkanRenderer.Draw>();var world=new VulkanWorldView(renderer,draws);
        try {
            world.configure(new GameSettings().with(GameSettings.Key.WATER,0).with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.EFFECTS,0));
            var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.08f;camera.far=600;camera.position.set(30,4,30);camera.lookAt(40,-1,40);camera.update();
            var scene=new SceneState();scene.cinematic=true;scene.time=2;scene.dayProgress=.35f;
            float[] last=null;int changed=0;
            for(int step=0;step<6;step++) {
                scene.time+=.05f;world.render(camera,scene,.05f);
                // Suppress only opaque fixture geometry so boat motion cannot masquerade as ocean motion.
                renderer.render(List.of(),true);last=VulkanMotionChecks.read(renderer,renderer.temporalMotion());changed=0;
                for(int i=0;i<last.length;i+=2){if(!Float.isFinite(last[i])||!Float.isFinite(last[i+1]))throw new AssertionError("Non-finite water motion");if(Math.abs(last[i])+Math.abs(last[i+1])>.00001f)changed++;}
            }
            if(changed<100)throw new AssertionError("Real water has no deformation motion under fixed camera: "+changed);
            renderer.render(List.of(),true);if(!Arrays.equals(last,VulkanMotionChecks.read(renderer,renderer.temporalMotion())))throw new AssertionError("Frozen water capture advanced temporal fields");
            world.resetHistory();world.render(camera,scene,0);renderer.render(List.of(),true);
            for(float value:VulkanMotionChecks.read(renderer,renderer.temporalMotion()))if(Math.abs(value)>.00001f)throw new AssertionError("Water history reset retained previous displacement");
            System.out.println("PASS fixed-camera real ocean deformation pixels="+changed+", frozen repeat and reset");
        }finally{world.dispose();}
    }
}
