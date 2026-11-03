package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import java.awt.image.BufferedImage;
import java.util.List;

/** Focused software-only resolve ordering, including frames without world callbacks. */
public final class VulkanMsaaChecks {
    public static void main(String[] args) {
        VulkanSoftwareChecks.requireCpuDriver();
        try(var context=new VulkanContext(256,192,false)) {
            int errors=context.validationErrors;
            try(var renderer=new VulkanRenderer(context,4)){software(renderer);}
            if(context.validationErrors!=errors)throw new AssertionError("MSAA API/sync errors: "+context.validationMessages);
            System.out.println("PASS software empty/foreground MSAA resolve ordering; validation="+context.validationEnabled+" pre-existing loader errors="+errors);
        }
    }
    static void software(VulkanRenderer renderer) {
        try(var mesh=new VulkanResources.Mesh(renderer.context,new float[]{-.7f,-.6f,0,0,0,1,0,0, .6f,-.6f,0,0,0,1,1,0, 0,.7f,0,0,0,1,.5f,1},new int[]{0,1,2});
            var texture=VulkanResources.texture(renderer.context,new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB))) {
            long set=renderer.texture(texture);
            try {
                var draw=new VulkanRenderer.Draw(mesh,set,new Matrix4(),new Matrix4(),1,1,1,1,false).inForeground();
                try(var atlas=renderer.thumbnailAtlas(List.of(List.of(draw)),32)){if(atlas.samples!=1||atlas.width!=32)throw new AssertionError("MSAA thumbnail pipeline target");}
                int errors=renderer.context.validationErrors;
                for(int i=0;i<3;i++) {
                    renderer.render(List.of(),true);if(renderer.context.validationErrors!=errors)throw new AssertionError("Empty MSAA frame "+i);
                    renderer.render(List.of(draw),true);if(renderer.context.validationErrors!=errors)throw new AssertionError("Foreground MSAA frame "+i);
                }
                for(int width:new int[]{320,256}) {
                    org.lwjgl.glfw.GLFW.glfwSetWindowSize(renderer.context.window,width,width==320?240:192);
                    BufferedImage frame=null;for(int attempt=0;attempt<4&&frame==null;attempt++)frame=renderer.render(List.of(draw),true);
                    if(frame==null||frame.getWidth()!=width||renderer.samples!=4)throw new AssertionError("MSAA resize/target recreation");
                }
            }finally{renderer.releaseTexture(set);}
        }
    }
}
