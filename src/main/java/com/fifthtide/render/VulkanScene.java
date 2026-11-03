package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.*;
import com.fifthtide.model.*;
import com.fifthtide.render.vulkan.*;
import java.util.*;

/** Existing authored scene assets and shared viewmodel animation on native meshes. */
public final class VulkanScene implements AutoCloseable {
    private final VulkanRenderer renderer;
    private final VulkanModel.TextureCache textures;
    private final Map<String,VulkanModel> assets=new LinkedHashMap<>();
    private final List<Placed> obstacles=new ArrayList<>();
    public final List<WeatherSurfaces.Placed> weatherSurfaces=new ArrayList<>();
    private record Placed(VulkanModel model,Matrix4 transform){}
    private final ModelInstance motion=CpuRig.load("models/realistic/tool-motion.g3dj");
    private final Viewmodel viewmodel=new Viewmodel(motion);
    private final BucketCycle bucketCycle=new BucketCycle();
    private VulkanShapes shapes;
    private VulkanResources.Mesh line,bobber,stem,bait,hook,ring,alert;
    private VulkanMaterials.Surface lineMaterial,orangeMaterial,creamMaterial,hookMaterial,ringMaterial,alertMaterial;
    private VulkanToolIcons icons;
    private float rodTension,rodBend,rodSway;
    private boolean bucketVisible;
    public VulkanScene(VulkanRenderer renderer) {
        this.renderer=renderer;textures=new VulkanModel.TextureCache(renderer,true);
        try {
            for(String name:RealisticAssets.NAMES)assets.put(name,new VulkanModel(renderer,RealisticAssets.DIRECTORY+name+".g3dj",textures,name.startsWith("rod-")));
            shapes=new VulkanShapes(renderer);
            line=shape(SceneGeometry.Part.LINE);bobber=shape(SceneGeometry.Part.FLOAT_BODY);stem=shape(SceneGeometry.Part.FLOAT_STEM);
            bait=shape(SceneGeometry.Part.BAIT);hook=shape(SceneGeometry.Part.HOOK);ring=shape(SceneGeometry.Part.RING);alert=shape(SceneGeometry.Part.ALERT);
            lineMaterial=shapes.material("dce0c9",0,0);orangeMaterial=shapes.material("db7743",0,0);creamMaterial=shapes.material("ded5b7",0,0);
            hookMaterial=shapes.material("7a9090",18,0);ringMaterial=shapes.material("f6bc69",0,.60f);alertMaterial=shapes.material("ffd483",0,.72f);
            icons=new VulkanToolIcons(renderer,assets.get("rod-0"),assets.get("rod-1"),assets.get("rod-2"),assets.get("bucket"),assets.get("hammer"),assets.get("spear"));
        }catch(RuntimeException|Error e){close();throw e;}
    }
    private VulkanResources.Mesh shape(SceneGeometry.Part part){return shapes.build(b->SceneGeometry.build(part,b));}
    public com.fifthtide.ui.HudCanvas.Image toolIcon(int tool,int rod){return icons.get(tool,rod);}
    public void anisotropy(int value){textures.anisotropy(value);}
    private void object(List<VulkanRenderer.Draw> draws,String name,Matrix4 matrix,Matrix4 projection,boolean physical) {
        object(draws,name,matrix,projection,physical,name);
    }
    private void object(List<VulkanRenderer.Draw> draws,String name,Matrix4 matrix,Matrix4 projection,boolean physical,Object instance) {
        var model=assets.get(name);for(var draw:model.draws(projection,matrix))draws.add(draw.identified(instance));if(physical){obstacles.add(new Placed(model,new Matrix4(matrix)));model.weatherSurfaces(weatherSurfaces,matrix,false);}
    }
    public boolean blocked(Vector3 from,Vector3 to,float radius){for(var placed:obstacles)if(placed.model.blocked(from,to,placed.transform,radius))return true;return false;}
    public void render(List<VulkanRenderer.Draw> draws,BoatPresentation presentation,SceneState state,float dt,VulkanWater water,VulkanModel boat) {
        obstacles.clear();weatherSurfaces.clear();PerspectiveCamera camera=presentation.camera;Matrix4 projection=camera.combined,hull=presentation.boatTransform;
        obstacles.add(new Placed(boat,new Matrix4(hull).rotate(Vector3.Y,180)));
        boat.weatherSurfaces(weatherSurfaces,new Matrix4(hull).rotate(Vector3.Y,180),false);
        object(draws,"islands",new Matrix4(),projection,true);
        float shake=state.crateLoose?MathUtils.sin(state.time*4.7f)*.025f:0;
        object(draws,"crate",new Matrix4(hull).translate(BoatDeck.CRATE_X+shake,BoatDeck.FLOOR_Y,BoatDeck.CRATE_Z).scale(.55f,.55f,.55f),projection,true);
        Matrix4 bag=new Matrix4(hull).translate(state.gearX,BoatDeck.FLOOR_Y,state.gearZ).rotate(Vector3.Y,18).scale(.4f,.4f,.4f);
        if(state.gearLoose){bag.rotate(Vector3.Z,MathUtils.sin(state.time*5.3f)*5);object(draws,"equipment-bag",bag,projection,true);}
        if(state.gearLoose){float pulse=.72f+MathUtils.sin(state.time*4)*.045f;
            warning(draws,projection,new Matrix4(hull).translate(state.gearX,BoatDeck.FLOOR_Y+.01f,state.gearZ).scale(pulse*.3f,1,pulse*.3f),"gear");
            alert(draws,projection,new Matrix4(hull).translate(state.gearX,1.90f+MathUtils.sin(state.time*4)*.04f,state.gearZ),"gear");}
        if(state.crateLoose)warning(draws,projection,new Matrix4(hull).translate(BoatDeck.CRATE_X,BoatDeck.FLOOR_Y+.01f,BoatDeck.CRATE_Z).scale(.4f,1,.4f),"crate");
        for(FishView fish:state.fish) {
            String name="fish-"+fish.species().ordinal();float y=water.height(fish.x(),fish.z())-FishingLine.BAIT_DEPTH;
            if(fish.activity()==FishView.Activity.HOOKED)y+=retrieval(fish.x(),fish.z(),hull,water);
            float heading=fish.heading()+MathUtils.sin(state.time*8+fish.id())*3,nose=-assets.get(name).minimum.z*1.2f;
            object(draws,name,new Matrix4().translate(fish.x()-MathUtils.sinDeg(heading)*nose,y,fish.z()+MathUtils.cosDeg(heading)*nose).rotate(Vector3.Y,-heading).scale(1.2f,1.2f,1.2f),projection,false,"fish:"+fish.id());
        }
        if(state.leaks!=null)for(var leak:state.leaks)warning(draws,projection,new Matrix4(hull).translate(leak.x,1.10f,leak.z).scale(.18f,1,.18f),"leak:"+(leak.id>=0?Integer.toString(leak.id):leak.x+":"+leak.z));
        if(state.sharks!=null)for(var shark:state.sharks) {
            String instance="shark:"+(shark.id>=0?Integer.toString(shark.id):shark.x+":"+shark.z);
            float side=shark.x<0?-1:1,approach=1-MathUtils.clamp(shark.timeRemaining/2,0,1),phase=state.time+shark.z*.21f+side*.5f;
            float facing=side*90+MathUtils.sin(phase*.9f)*5,x=shark.x+side*(.55f-approach*.20f),z=shark.z+MathUtils.sin(phase*.9f)*.22f,y=water.height(x,z)+.12f;
            Matrix4 transform=new Matrix4().translate(x,y,z).rotate(Vector3.Y,facing).scale(1.1f,1.1f,1.1f);
            Matrix4 tail=new Matrix4(transform).translate(0,0,.83f).rotate(Vector3.Y,MathUtils.sin(phase*7)*22);
            object(draws,"shark",transform,projection,false,instance);object(draws,"shark-tail",tail,projection,false,instance);
            assets.get("shark").weatherSurfaces(weatherSurfaces,transform,false);assets.get("shark-tail").weatherSurfaces(weatherSurfaces,tail,false);
            float pulse=.85f+MathUtils.sin(state.time*5)*.035f;warning(draws,projection,new Matrix4().translate(x,y+.12f,z).rotate(Vector3.Y,facing).scale(pulse,1,pulse*1.35f),instance);
            alert(draws,projection,new Matrix4().translate(x,y+1.2f+MathUtils.sin(state.time*5)*.05f,z),instance);
        }
        bucketCycle.advance(dt,state.bailing&&state.flood>0);
        float pull=state.fishOnLine?MathUtils.clamp(state.lineTension,0,1):state.bite?.18f:0,landing=MathUtils.sin(MathUtils.clamp(state.reelKick,0,1)*MathUtils.PI);
        rodTension=MathUtils.lerp(rodTension,Math.max(pull,landing*.85f),1-(float)Math.exp(-dt*12));rodBend=rodTension*.70f;rodSway=rodTension*MathUtils.sin(state.time*8.6f)*.045f;
        assets.get("rod-"+MathUtils.clamp(state.rodLevel,0,2)).flex(rodBend,rodSway);
        viewmodel.update(camera,state,dt,bucketCycle.phase(),hull);
        viewmodel.obstruction(blocked(camera.position,new Vector3(camera.position).mulAdd(camera.direction,.85f),.07f)?0:-1);
        bucketVisible=false;
        var flowObstacles=new ArrayList<>(weatherSurfaces);
        renderTools(draws,camera,projection,hull,state,water,flowObstacles);
        water.liquids(camera,state,dt,bucketCycle.phase(),bucketVisible,assets.get("bucket").pose,hull,flowObstacles);
    }
    private void renderTools(List<VulkanRenderer.Draw> draws,PerspectiveCamera camera,Matrix4 projection,Matrix4 hull,SceneState state,VulkanWater water,List<WeatherSurfaces.Placed> flowObstacles) {
        if(state.cinematic)return;
        String tool=viewmodel.tool();boolean available=state.braceAmount<.5f&&state.selectedToolAvailable;
        bucketVisible=available&&tool.equals("BUCKET");
        if(available&&(!tool.equals("ROD")||state.rodVisible)) {
        String name=switch(tool){case "BUCKET"->"bucket";case "HAMMER"->"hammer";case "SPEAR"->"spear";default->"rod-"+MathUtils.clamp(state.rodLevel,0,2);};
        var asset=assets.get(name);viewmodel.place(asset.pose);
        if(tool.equals("BUCKET")&&state.bailing&&state.flood>.0001f) {
            float phase=bucketCycle.phase(),side=state.playerX<0?-1:1;
            float lift=BucketCycle.ramp(phase,.20f,.36f)*(1-BucketCycle.ramp(phase,.96f,1)),reach=BucketCycle.ramp(phase,.38f,.52f)*(1-BucketCycle.ramp(phase,.84f,.94f));
            float tip=BucketCycle.ramp(phase,.52f,.66f)*(1-BucketCycle.ramp(phase,.72f,.82f)),grip=MathUtils.lerp(MathUtils.clamp(state.playerX+side*.12f,-.42f,.42f),side*1.65f,reach);
            float scoop=Math.max(1.20f,FloodSurface.height(state.flood,state.time,0,state.playerX,state.playerZ)+.441f),lower=BucketCycle.ramp(phase,.52f,.60f)*(1-BucketCycle.ramp(phase,.74f,.84f));
            asset.pose.transform.set(hull).translate(grip,MathUtils.lerp(scoop,1.94f,lift)-.18f*lower,state.playerZ+.25f+.15f*reach).rotate(Vector3.Y,-side*65).translate(-.025f,-.584f,0);
            asset.pose.getNode("body").rotation.set(Vector3.X,-85*(1-BucketCycle.ramp(phase,.05f,.28f))-105*tip);asset.pose.calculateTransforms();draws.addAll(asset.posedDraws(projection));
        }else {
            if(bucketVisible){asset.pose.getNode("body").rotation.idt();asset.pose.calculateTransforms();}
            for(var draw:asset.posedDraws(projection))draws.add(draw.inForeground());
        }
        asset.weatherSurfaces(weatherSurfaces,asset.pose.transform,true);
        if(tool.equals("ROD")&&state.fishing) {
            int start=weatherSurfaces.size();fishing(draws,asset.pose.transform,projection,hull,state,water);
            flowObstacles.addAll(weatherSurfaces.subList(start,weatherSurfaces.size()));
        }
        }
        if(state.catchAmount>0&&!state.fishing) {
            float lift=MathUtils.sin(MathUtils.clamp((1-state.catchAmount)*3,0,1)*MathUtils.PI)*.22f;
            Matrix4 transform=new Matrix4(camera.view).inv().translate(-.22f,-.18f+lift,-1.05f).rotate(Vector3.Y,90+MathUtils.sin(state.time*15)*12).rotate(Vector3.Z,MathUtils.sin(state.time*19)*9);
            for(var draw:assets.get("fish-"+MathUtils.clamp(state.catchSpecies,0,6)).draws(projection,transform))draws.add(draw.identified("catch").inForeground());
            assets.get("fish-"+MathUtils.clamp(state.catchSpecies,0,6)).weatherSurfaces(weatherSurfaces,transform,false);
        }
    }
    private float retrieval(float x,float z,Matrix4 hull,VulkanWater water){Vector3 local=new Vector3(x,water.height(x,z),z).mul(new Matrix4(hull).inv());return BoatDeck.retrievalLift(local.x,local.z);}
    private void warning(List<VulkanRenderer.Draw> draws,Matrix4 projection,Matrix4 matrix,Object instance){draws.add(shapes.draw(ring,projection,matrix,ringMaterial).identified(instance));}
    private void alert(List<VulkanRenderer.Draw> draws,Matrix4 projection,Matrix4 matrix,Object instance){draws.add(shapes.draw(alert,projection,matrix,alertMaterial).identified(instance));}
    private void fishing(List<VulkanRenderer.Draw> draws,Matrix4 rod,Matrix4 projection,Matrix4 hull,SceneState state,VulkanWater water) {
        Vector3 tip=new Vector3(.10f+rodSway,.65f-rodBend,-1.97f).mul(rod);float flight=MathUtils.clamp(state.castFlight,0,1),lift=state.fishOnLine?retrieval(state.baitX,state.baitZ,hull,water):0,dip=state.bite?.04f:0;
        Vector3 end=new Vector3(state.baitX,water.height(state.baitX,state.baitZ)+lift+.32f-dip,state.baitZ).lerp(tip,1-flight);end.y+=MathUtils.sin(flight*MathUtils.PI)*2;
        Vector3 start=new Vector3(tip);
        for(int i=1;i<=5;i++){float fraction=i/5f;Vector3 next=new Vector3(tip).lerp(end,fraction);next.y-=MathUtils.sin(fraction*MathUtils.PI)*.20f*(1-MathUtils.clamp(rodTension,0,1));beam(draws,projection,start,next,true,i);start.set(next);}
        Matrix4 floating=new Matrix4().translate(end.x,end.y-.31f,end.z);
        draws.add(shapes.draw(bobber,projection,floating,orangeMaterial).identified("float"));draws.add(shapes.draw(stem,projection,floating,creamMaterial).identified("float"));
        shapes.weather(weatherSurfaces,bobber,floating);shapes.weather(weatherSurfaces,stem,floating);
        Vector3 hooked=new Vector3(end.x,end.y-.32f+dip-FishingLine.BAIT_DEPTH,end.z);Matrix4 dangling=new Matrix4().translate(hooked);
        draws.add(shapes.draw(bait,projection,dangling,orangeMaterial).identified("bait"));draws.add(shapes.draw(hook,projection,dangling,hookMaterial).identified("hook"));
        beam(draws,projection,new Vector3(end).add(0,-.31f,0),hooked,false,6);
    }
    private void beam(List<VulkanRenderer.Draw> draws,Matrix4 projection,Vector3 start,Vector3 end,boolean weather,int segment) {
        Vector3 direction=new Vector3(end).sub(start);float length=direction.len();if(length<.000001f)return;
        Matrix4 transform=new Matrix4().set(new Vector3(start).add(end).scl(.5f),new Quaternion().setFromCross(Vector3.Y,direction.nor()),new Vector3(1,length,1));draws.add(shapes.draw(line,projection,transform,lineMaterial).identified(segment));
        if(weather)shapes.weather(weatherSurfaces,line,transform);
    }
    public void close(){renderer.awaitDisposal();if(icons!=null)icons.close();if(shapes!=null)shapes.close();for(var asset:assets.values())asset.close();textures.close();motion.model.dispose();}
}
