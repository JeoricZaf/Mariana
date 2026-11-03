package com.fifthtide.render.vulkan;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;
import com.fifthtide.render.*;
import com.fifthtide.model.GameSettings;
import com.fifthtide.ui.HudCanvas;
import org.lwjgl.vulkan.VkCommandBuffer;
import java.util.*;

/** Native scene presentation using the production FFT, water material and shared camera math. */
public final class VulkanWorldView implements WorldView,VulkanRenderer.WorldPass {
    private final VulkanModel boat;
    private final VulkanRenderer renderer;
    public final VulkanWater water;
    private final VulkanScene objects;
    private final VulkanFrameHistory history=new VulkanFrameHistory();
    private final VulkanObjectHistory objectHistory=new VulkanObjectHistory();
    private VulkanObjectHistory.Frame objectFrame;
    public VulkanObjectHistory.Frame objectFrame(){return objectFrame;}
    private VulkanFrameHistory.Frame temporalFrame;
    private long frameRevision,historyEpoch;
    private int temporalDay;
    private boolean temporalCinematic,temporalSteady;
    public VulkanFrameHistory.Frame temporalFrame(){return temporalFrame;}
    private float previousSeaTime,seaRoughness=-1,boatHeel,waterWarning,waterActive;
    private int waterSide;
    private boolean initialized;
    private boolean debugEnabled,debugSpatial,debugWater,debugFishing;
    private long debugFrame;
    private Diagnostics diagnostics;
    private VulkanDebugOverlay debugOverlay;
    private Boolean lastCastClear;
    private List<Float> lastCastOrigin,lastCastDirection,lastCastEnd;
    private final List<VulkanRenderer.Draw> draws;
    public final BoatPresentation presentation=new BoatPresentation();
    public VulkanWorldView(VulkanRenderer renderer,List<VulkanRenderer.Draw> draws){
        this.renderer=renderer;this.draws=draws;boat=new VulkanModel(renderer,"models/boat/boat.g3dj");
        VulkanWater createdWater=null;
        try{createdWater=new VulkanWater(renderer);objects=new VulkanScene(renderer);water=createdWater;renderer.worldPass=this;}
        catch(RuntimeException|Error e){if(createdWater!=null)createdWater.close();boat.close();throw e;}
    }
    public void render(PerspectiveCamera camera,SceneState state,float dt){
        renderer.awaitFrame();water.ocean.collectSamples();water.wake.collectSamples();
        float storm=MathUtils.clamp(Math.max(state.storm,state.rain*.65f),0,1);
        float target=MathUtils.clamp(Math.max(storm,Math.max(state.balanceSide!=0?1:0,state.waveImpact)),0,1);
        float seaDt=MathUtils.clamp(state.time-previousSeaTime,0,.1f);previousSeaTime=state.time;
        if(seaRoughness<0)seaRoughness=target;
        seaRoughness=MathUtils.lerp(seaRoughness,target,1-(float)Math.exp(-seaDt*.65f));
        if(!initialized){water.initializeSamples(state,seaRoughness);initialized=true;}
        if(state.balanceSide!=0){waterWarning=state.waveWarning;waterSide=state.balanceSide;}
        waterActive=MathUtils.lerp(waterActive,state.balanceSide!=0?1:0,1-(float)Math.exp(-seaDt*2));
        water.waveState(waterWarning,waterSide,waterActive);
        boatHeel=state.balanceSide!=0?-MathUtils.clamp(state.boatTilt,-1,1)*com.fifthtide.model.WaveHazard.CAPSIZE_DEGREES
            :MathUtils.lerp(boatHeel,-MathUtils.clamp(state.boatTilt,-1,1)*com.fifthtide.model.WaveHazard.CAPSIZE_DEGREES,1-(float)Math.exp(-seaDt*7));
        presentation.update(camera,state,water.height(-4,0),water.height(4,0),water.height(0,6.5f),water.height(0,-6.5f),boatHeel);
        renderer.materials.update(presentation.camera,state,presentation.boatTransform);
        water.update(presentation.camera,state,seaDt,seaRoughness,waterWarning,waterSide,waterActive,presentation.boatTransform);
        draws.clear();draws.addAll(boat.draws(presentation.camera.combined,new Matrix4(presentation.boatTransform).rotate(Vector3.Y,180)));
        objects.render(draws,presentation,state,seaDt,water,boat);
        water.weatherSurfaces(objects.weatherSurfaces);
        if(temporalDay!=state.day||temporalCinematic!=state.cinematic||temporalSteady!=state.steadyCamera)history.invalidate();
        temporalDay=state.day;temporalCinematic=state.cinematic;temporalSteady=state.steadyCamera;
        temporalFrame=history.prepare(++frameRevision,historyEpoch,state.time,dt,presentation.camera,renderer.worldWidth(),renderer.worldHeight(),renderer.width,renderer.height,renderer.generation);
        var inputs=new ArrayList<VulkanObjectHistory.Input>(draws.size());
        for(var draw:draws)if(!draw.overlay())inputs.add(new VulkanObjectHistory.Input(draw.historyKey(),draw.mvp(),draw.foreground()));
        for(var draw:water.temporalDraws())inputs.add(new VulkanObjectHistory.Input(draw.historyKey(),draw.mvp(),draw.foreground()));
        objectFrame=objectHistory.prepare(frameRevision,temporalFrame.reset(),inputs);
        if(debugEnabled) {
            List<Float> matrix=new ArrayList<>(16);for(float value:presentation.boatTransform.val)matrix.add(value);
            diagnostics=new Diagnostics(++debugFrame,state.time,matrix,List.of(
                new WaterSample("left",-4,0,water.height(-4,0)),new WaterSample("right",4,0,water.height(4,0)),
                new WaterSample("stern",0,6.5f,water.height(0,6.5f)),new WaterSample("bow",0,-6.5f,water.height(0,-6.5f)),new WaterSample("center",0,0,water.height(0,0))),
                vector(presentation.camera.position),vector(presentation.camera.direction),lastCastClear,lastCastOrigin,lastCastDirection,lastCastEnd);
            if(debugSpatial||debugWater||debugFishing) {
                if(debugOverlay==null)debugOverlay=new VulkanDebugOverlay(renderer);
                debugOverlay.update(presentation.camera.combined,DebugWorldOverlay.geometry(presentation.boatTransform,state,diagnostics,debugSpatial,debugWater,debugFishing));
            }
        }
    }
    private static List<Float> vector(Vector3 v){return List.of(v.x,v.y,v.z);}
    public boolean ready(){return water.ready();}
    public List<VulkanRenderer.Draw> temporalDraws(){return water.temporalDraws();}
    public void prepare(VkCommandBuffer command){water.prepare(command);}
    public void sky(VkCommandBuffer command){water.sky(command);}
    public void capture(VkCommandBuffer command,long color,long depth,int w,int h){water.capture(command,color,depth,w,h);}
    public void water(VkCommandBuffer command){water.water(command);}
    public int liquidPasses(){return water.liquidPasses();}
    public void prepareLiquid(VkCommandBuffer command,int pass,long color,long depth,int w,int h){water.prepareLiquid(command,pass,color,depth,w,h);}
    public void liquid(VkCommandBuffer command,int pass){water.liquid(command,pass);}
    public void weather(VkCommandBuffer command){water.weather(command);}
    public void overlay(VkCommandBuffer command){if(debugEnabled&&(debugSpatial||debugWater||debugFishing)&&debugOverlay!=null)debugOverlay.draw(command);}
    public void finish(VkCommandBuffer command){water.finish(command);}
    public void prepareMotion(VkCommandBuffer command,long pass,VulkanResources.Image depth,VulkanFrameHistory.Frame frame){water.prepareMotion(command,pass,depth,frame);}
    public void motion(VkCommandBuffer command){water.motion(command);}
    public void transparentMotion(VkCommandBuffer command){water.transparentMotion(command);}
    public void materialMasks(VkCommandBuffer command){water.materialMasks(command);}
    public void motionComplete(VkCommandBuffer command){water.motionComplete(command);}
    public void submitted(){history.submitted(temporalFrame);objectHistory.submitted(objectFrame);water.submitted();}
    public void resetHistory(){historyEpoch++;history.invalidate();}
    public void resize(int w,int h){if(w<=0||h<=0)return;presentation.camera.viewportWidth=w;presentation.camera.viewportHeight=h;}
    public void configure(GameSettings s){water.configure(java.util.Objects.requireNonNull(s));renderer.scale(s.get(GameSettings.Key.SCALE));boat.anisotropy(s.get(GameSettings.Key.ANISOTROPY));objects.anisotropy(s.get(GameSettings.Key.ANISOTROPY));}
    public void setDebugEnabled(boolean value){debugEnabled=value;if(!value)diagnostics=null;}
    public void setDebugOverlays(boolean a,boolean b,boolean c){debugSpatial=a;debugWater=b;debugFishing=c;}
    public Diagnostics diagnostics(){return diagnostics;}
    public boolean waterQueriesAvailable(){return initialized;}
    public Vector3 worldViewDirection(PerspectiveCamera camera,Vector3 out){return presentation.worldViewDirection(camera,out);}
    public void aimAtWater(PerspectiveCamera camera,float x,float z,float above,Vector3 out){presentation.aimAtWater(camera,x,z,above,previousSeaTime,(px,pz,t)->water.height(px,pz),out);}
    public boolean clearCastAim(PerspectiveCamera camera){
        Vector3 eye=presentation.worldEye(camera,new Vector3()),direction=presentation.worldViewDirection(camera,new Vector3());
        Vector3 end=presentation.castEnd(camera,previousSeaTime,(px,pz,t)->water.height(px,pz));boolean clear=end!=null&&!objects.blocked(eye,end,.012f);
        if(debugEnabled){lastCastClear=clear;lastCastOrigin=vector(eye);lastCastDirection=vector(direction);lastCastEnd=end==null?null:vector(end);}return clear;
    }
    public HudCanvas.Image toolIcon(int tool,int rod){return objects.toolIcon(tool,rod);}
    public void dispose(){renderer.worldPass=null;if(debugOverlay!=null)debugOverlay.close();objects.close();water.close();boat.close();}
}
