package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.vulkan.*;
import java.util.*;
import org.lwjgl.vulkan.VkCommandBuffer;

/** Isolated original overtopping sheet; no ocean/flood/camera motion can satisfy deformation. */
public final class VulkanFlowMotionChecks {
    public static void main(String[] args)throws Exception {
        VulkanSoftwareChecks.requireCpuDriver();com.badlogic.gdx.utils.GdxNativesLoader.load();
        try(var context=new VulkanContext(256,192,false);var renderer=new VulkanRenderer(context,0)){int errors=context.validationErrors;software(renderer);if(context.validationErrors!=errors)throw new AssertionError(context.validationMessages);}
    }
    public static void software(VulkanRenderer renderer)throws Exception {
        int subpixelBits;
        try(var stack=org.lwjgl.system.MemoryStack.stackPush()){var properties=org.lwjgl.vulkan.VkPhysicalDeviceProperties.calloc(stack);org.lwjgl.vulkan.VK10.vkGetPhysicalDeviceProperties(renderer.context.physical,properties);subpixelBits=properties.limits().subPixelPrecisionBits();}
        var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.05f;camera.far=100;
        camera.position.set(2,2,3);camera.lookAt(.7f,1.4f,0);camera.update();
        var frames=new VulkanFrameHistory();var objects=new VulkanObjectHistory();var scene=new SceneState();scene.waveImpact=1;scene.dayProgress=.5f;
        var hull=new Matrix4();
        try(var water=new VulkanWater(renderer);var shapes=new VulkanShapes(renderer)) {
            water.configure(new GameSettings().with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.WATER,0));water.initializeSamples(scene,0);
            var wall=shapes.build(b->b.rect(new Vector3(-1,-1,.9999f),new Vector3(1,-1,.9999f),new Vector3(1,1,.9999f),new Vector3(-1,1,.9999f),Vector3.Z));
            var held=shapes.draw(wall,new Matrix4(),new Matrix4(),.3f,.4f,.5f).inForeground().identified("sheet-held-coverage");
            var opaque=shapes.draw(wall,new Matrix4(),new Matrix4().translate(0,0,-1.9899f),.3f,.4f,.5f).identified("sheet-opaque-occlusion");
            class Pass implements VulkanRenderer.WorldPass {
                VulkanFrameHistory.Frame frame;VulkanObjectHistory.Frame poses;
                public void prepare(VkCommandBuffer cmd){water.prepare(cmd);}public void sky(VkCommandBuffer cmd){}
                public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){water.capture(cmd,color,depth,w,h);}public void water(VkCommandBuffer cmd){}
                public int liquidPasses(){return water.liquidPasses();}
                public void prepareLiquid(VkCommandBuffer cmd,int i,long color,long depth,int w,int h){water.prepareLiquid(cmd,i,color,depth,w,h);}
                public void liquid(VkCommandBuffer cmd,int i){water.liquid(cmd,i);}
                public VulkanFrameHistory.Frame temporalFrame(){return frame;}public VulkanObjectHistory.Frame objectFrame(){return poses;}
                public void prepareMotion(VkCommandBuffer cmd,long pass,VulkanResources.Image depth,VulkanFrameHistory.Frame f){water.prepareMotion(cmd,pass,depth,f);}
                public void transparentMotion(VkCommandBuffer cmd){water.transparentMotion(cmd);}
                public void materialMasks(VkCommandBuffer cmd){water.materialMasks(cmd);}
                public void motionComplete(VkCommandBuffer cmd){water.motionComplete(cmd);}
                public void submitted(){frames.submitted(frame);objects.submitted(poses);water.submitted();}
            }
            var pass=new Pass();renderer.worldPass=pass;
            try {
                for(int step=1;step<=13;step++) {
                    renderer.awaitFrame();if(step==3)hull.setToTranslation(.06f,0,0);if(step==4)frames.invalidate();if(step==5)scene.waveImpact=0;if(step==6)scene.waveImpact=1;
                    if(step==9){camera.position.x+=.05f;camera.update();}
                    scene.time=5+step/60f;
                    water.update(camera,scene,1/60f,0,0,0,0,hull);water.liquids(camera,scene,1/60f,0,false,null,hull,List.of());
                    pass.frame=frames.prepare(step,0,scene.time,1/60f,camera,renderer.worldWidth(),renderer.worldHeight(),renderer.width,renderer.height,renderer.generation);
                    List<VulkanRenderer.Draw> draws=step==7?List.of(held):step==10?List.of(opaque):List.of();
                    pass.poses=objects.prepare(step,pass.frame.reset(),draws.stream().map(draw->new VulkanObjectHistory.Input(draw.historyKey(),draw.mvp(),draw.foreground())).toList());
                    if(step==12)continue; // An updated but unsubmitted world must not publish ribbon state.
                    renderer.render(draws,true);float[] motion=VulkanMotionChecks.read(renderer,renderer.temporalMotion());int moving=0;
                    for(int p=0;p<motion.length;p+=2){if(!Float.isFinite(motion[p])||!Float.isFinite(motion[p+1]))throw new AssertionError("Non-finite sheet motion");if(Math.abs(motion[p])+Math.abs(motion[p+1])>.000001f)moving++;}
                    if((step==1||step==4||step==5||step==6||step==7||step==10)&&moving!=0)throw new AssertionError("Sheet reset/dry/respawn/held/occluded retained history step="+step+" moving="+moving);
                    if((step==2||step==3||step==8||step==9||step==11||step==13)&&moving<20)throw new AssertionError("Original transparent sheet deformation/rigid motion missing step="+step+" moving="+moving);
                    float[] reactive=VulkanTemporalMaskChecks.read(renderer,"temporalReactive"),composition=VulkanTemporalMaskChecks.read(renderer,"temporalComposition");
                    VulkanResources.Image coverage=renderer.temporalMaterialCoverage();
                    float[] opacity=VulkanMotionChecks.read(renderer,coverage);float maximum=0;
                    for(int p=0;p<reactive.length;p++) {
                        float authored=opacity[p*2];maximum=Math.max(maximum,authored);
                        if(authored<0||authored>1||!Float.isFinite(authored)||opacity[p*2+1]!=authored)throw new AssertionError("Invalid authored sheet masks");
                        if(step!=7&&(reactive[p]+.00001f<Math.min(.9f,authored)||composition[p]+.00001f<authored))throw new AssertionError("Material opacity disappeared in final masks");
                    }
                    if(step==5||step==10) {if(maximum!=0)throw new AssertionError("Retired/occluded sheet retained authored opacity");}
                    else {
                        // The sheet folds over itself: union alpha can exceed .65. Compare actual
                        // material UV/fade and all overlapping triangles, not a single-layer maximum.
                        var reference=new WaterFlowGeometry();reference.prepare(scene,0,0,false,null,hull,new HullWaterMotion(),new HullRipples(),List.of(),(x,z)->-.13f,new WakeEvents(),camera);
                        verifyOpacity(camera,renderer.worldWidth(),renderer.worldHeight(),reference,opacity,subpixelBits);
                        if(maximum<.649f)throw new AssertionError("Sheet lost its original opacity");
                    }
                    if(step==5||step==7||step==10){for(float f:reactive)if(f!=0)throw new AssertionError("Dry/held/occluded sheet retained reactive mask");for(float f:composition)if(f!=0)throw new AssertionError("Dry/held/occluded sheet retained composition mask");}
                    else VulkanTemporalMaskChecks.scene(renderer,"isolated sheet",20);
                    renderer.render(draws,true);
                    if(!Arrays.equals(motion,VulkanMotionChecks.read(renderer,renderer.temporalMotion())))throw new AssertionError("Frozen sheet advanced history");
                    if(!Arrays.equals(opacity,VulkanMotionChecks.read(renderer,coverage)))throw new AssertionError("Frozen sheet changed authored opacity");
                    if(!Arrays.equals(reactive,VulkanTemporalMaskChecks.read(renderer,"temporalReactive"))||!Arrays.equals(composition,VulkanTemporalMaskChecks.read(renderer,"temporalComposition")))throw new AssertionError("Frozen sheet changed masks");
                    System.out.println("PASS original sheet temporal step="+step+" moving="+moving);
                }
            }finally{renderer.awaitFrame();renderer.worldPass=null;}
        }
    }
    private static void verifyOpacity(PerspectiveCamera camera,int width,int height,WaterFlowGeometry geometry,float[] opacity,int bits) {
        // Use the device's advertised fixed-point raster grid, homogeneous clipping and
        // perspective-correct UVs. Analytic ray intersections alone do not model that grid.
        var triangles=new ArrayList<double[][]>();float[] m=camera.combined.val,g=geometry.vertices;double scale=Math.scalb(1.0,bits);
        for(int n=0;n<geometry.bucketStart*12;n+=36) {
            List<double[]> polygon=new ArrayList<>();
            for(int v=0;v<3;v++){int o=n+v*12;double x=g[o],y=g[o+1],z=g[o+2];polygon.add(new double[]{m[0]*x+m[4]*y+m[8]*z+m[12],m[1]*x+m[5]*y+m[9]*z+m[13],m[2]*x+m[6]*y+m[10]*z+m[14],m[3]*x+m[7]*y+m[11]*z+m[15],g[o+7]});}
            // The guarded CPU ICD uses guard-band rasterization at viewport edges.
            for(int plane=4;plane<6&&!polygon.isEmpty();plane++) {
                var clipped=new ArrayList<double[]>();double[] a=polygon.get(polygon.size()-1);double da=distance(a,plane);
                for(double[] b:polygon){double db=distance(b,plane);if((da<0)!=(db<0)){double t=da/(da-db);double[] p=new double[5];for(int k=0;k<5;k++)p[k]=a[k]+t*(b[k]-a[k]);clipped.add(p);}if(db>=0)clipped.add(b);a=b;da=db;}
                polygon=clipped;
            }
            for(int v=1;v+1<polygon.size();v++){double[][] t={polygon.get(0),polygon.get(v),polygon.get(v+1)};double[][] projected=new double[3][4];for(int k=0;k<3;k++){double[] p=t[k];projected[k]=new double[]{Math.rint((p[0]/p[3]*.5+.5)*width*scale)/scale,Math.rint((-p[1]/p[3]*.5+.5)*height*scale)/scale,1/p[3],p[4]/p[3]};}triangles.add(projected);}
        }
        int checked=0,visible=0;double error=0;
        for(int p=0;p<width*height;p+=97) {
            double x=p%width+.5,y=p/width+.5,expected=0;boolean edge=false;
            for(double[][] t:triangles) {
                double[] a=t[0],b=t[1],c=t[2];double det=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1]);if(Math.abs(det)<1e-12)continue;
                double wa=((b[1]-c[1])*(x-c[0])+(c[0]-b[0])*(y-c[1]))/det,wb=((c[1]-a[1])*(x-c[0])+(a[0]-c[0])*(y-c[1]))/det,wc=1-wa-wb;
                if(wa<0||wb<0||wc<0)continue;if(Math.min(wa,Math.min(wb,wc))<.000001){edge=true;break;}
                double uv=(wa*a[3]+wb*b[3]+wc*c[3])/(wa*a[2]+wb*b[2]+wc*c[2]),q=Math.max(0,Math.min(1,(uv-.58)/.42)),alpha=(1-q*q*(3-2*q))*.65;
                expected=alpha+(1-alpha)*expected;
            }
            if(edge)continue;error=Math.max(error,Math.abs(opacity[p*2]-expected));
            if(Math.abs(opacity[p*2]-expected)>.00001)throw new AssertionError("Authored sheet opacity differs from quantized material reference p="+p+" actual="+opacity[p*2]+" expected="+expected);
            checked++;if(expected>0)visible++;
        }
        if(checked<100||visible<10)throw new AssertionError("Sheet opacity reference lacks coverage: "+checked+"/"+visible);
        System.out.println("PASS authored sheet quantized opacity samples="+checked+" visible="+visible+" max error="+error+" subpixel bits="+bits);
    }
    private static double distance(double[] p,int plane){return p[3]+(plane%2==0?1:-1)*p[plane/2];}
}
