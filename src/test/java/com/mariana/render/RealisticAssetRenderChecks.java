package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import com.mariana.model.BoatDeck;
import com.mariana.model.Fish;
import com.mariana.model.FishView;
import java.nio.file.Files;
import java.nio.file.Path;

/** All held poses and six catches through the production renderer; hidden and save-free. */
public final class RealisticAssetRenderChecks extends ApplicationAdapter {
    private static final String[] POSES={"bamboo-rod","fiberglass-rod","carbon-rod","bucket","bailing",
        "hammer","repair","spear","thrust","bracing","sardine","round-scad","mackerel",
        "flying-fish","trevally","tuna","storm-bucket","catch-bucket-and-gear","shark",
        "sardine-water","round-scad-water","mackerel-water","flying-fish-water","trevally-water","tuna-water","catch-bucket-late","crowded-water"};
    private final Path output=Path.of(System.getProperty("assets.output","build/verification/2026-11-02-photoreal-assets/game"));
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private int frame;
    private ModelInstance[] rods;
    private final java.util.Map<Mesh,float[]> fixedVertices=new java.util.IdentityHashMap<>();
    private final java.util.Map<MeshPart,WeatherSurfaces> fixedSurfaces=new java.util.IdentityHashMap<>();
    private java.util.Map<MeshPart,WeatherSurfaces> surfaces;
    private final java.util.List<Double> renderTimes=new java.util.ArrayList<>();

    @Override public void create() {
        try{Files.createDirectories(output);}catch(Exception e){throw new IllegalStateException(e);}
        renderer=new WorldRenderer();renderer.resize(1280,720);
        inspectRods();
        camera=new PerspectiveCamera(75,1280,720);camera.near=.08f;camera.far=700;
        System.out.println("Asset render GPU="+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }

    @Override public void render() {
        int pose=frame/90;
        var scene=new SceneState();
        scene.dayProgress=.40f;scene.time=4.2f+frame/60f;scene.steadyCamera=true;
        scene.playerX=-.35f;scene.playerZ=.4f;
        camera.position.set(-.35f,BoatDeck.EYE_Y,.4f);camera.up.set(0,1,0);camera.lookAt(-7,.8f,.4f);
        scene.rodVisible=pose<3;
        boolean withoutTools=Boolean.getBoolean("assets.withoutTools");
        if(withoutTools)scene.selectedToolAvailable=false;
        scene.rodLevel=Math.min(pose,2);
        if(pose<3){scene.fishing=true;scene.baitX=-7;scene.baitZ=.4f;scene.castKick=Math.max(0,1-(frame%90)/24f);scene.castFlight=1-scene.castKick;}
        if(pose==2){scene.fishOnLine=true;scene.lineTension=.8f;scene.reeling=true;}
        if(pose==3||pose==4||pose==17)scene.equippedTool="BUCKET";
        if(pose==4){scene.bailing=true;scene.flood=.6f;}
        if(pose==5||pose==6)scene.equippedTool="HAMMER";
        if(pose==6)scene.workAmount=.8f;
        if(pose==7||pose==8)scene.equippedTool="SPEAR";
        if(pose==8)scene.spearKick=Math.max(0,1-((frame%90)%35)/24f);
        if(pose==9){scene.braceAmount=1;scene.playerX=0;scene.playerZ=1.4f;camera.position.set(0,1.9f,1.4f);camera.lookAt(0,1.3f,-.6f);}
        if(pose>=10&&pose<=15){scene.catchAmount=.7f;scene.catchSpecies=com.mariana.model.Fish.Species.active().get(pose-10);}
        if(pose==16){scene.storm=1;scene.rain=.8f;scene.wind=.6f;scene.fish=java.util.List.of(new FishView(1,Fish.Species.TUNA,-6.8f,.4f,0,FishView.Activity.SWIMMING));}
        if(pose==17){scene.gearLoose=true;scene.displacedTool=com.mariana.model.Tool.ROD;scene.gearX=-.28f;scene.gearZ=2.65f;scene.catchFish=com.mariana.model.Fish.Species.active().subList(0,5);camera.position.set(.2f,BoatDeck.EYE_Y,2.2f);camera.lookAt(BoatDeck.CATCH_BUCKET_X,BoatDeck.FLOOR_Y,BoatDeck.CATCH_BUCKET_Z);}
        if(pose==18){scene.sharks.add(new SceneState.SharkVisual(-2.0f,.2f,0,5));camera.lookAt(-3,.1f,.2f);}
        if(pose>=19&&pose<=24){scene.fish=java.util.List.of(new FishView(1,Fish.Species.active().get(pose-19),-6.8f,.4f,0,FishView.Activity.SWIMMING));}
        if(pose==25){scene.catchFish=Fish.Species.active().subList(1,6);camera.position.set(.2f,BoatDeck.EYE_Y,2.2f);camera.lookAt(BoatDeck.CATCH_BUCKET_X,BoatDeck.FLOOR_Y,BoatDeck.CATCH_BUCKET_Z);}
        if(pose==26){
            var crowd=new java.util.ArrayList<FishView>();
            for(int i=0;i<6;i++)crowd.add(new FishView(i+1,Fish.Species.active().get(i),-6.8f+(i%2)*.3f,-2.8f+i*1.3f,0,FishView.Activity.SWIMMING));
            scene.fish=crowd;
        }
        camera.update();
        long start=System.nanoTime();
        renderer.render(camera,scene,1/60f);
        if(frame>90)renderTimes.add((System.nanoTime()-start)/1e6);
        if(pose<3&&!withoutTools)checkRodCache(pose);
        int error=Gdx.gl.glGetError();
        if(error!=GL20.GL_NO_ERROR)throw new AssertionError("OpenGL error "+error+" in "+POSES[pose]);
        if(frame%90==89) {
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,1280,720);
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve(POSES[pose]+".png").toAbsolutePath().toString()),image,-1,true);
            image.dispose();
            System.out.println("PASS capture "+POSES[pose]);
        }
        if(++frame==POSES.length*90) {
            renderTimes.sort(Double::compare);
            System.out.printf("Render call median=%.2f ms p95=%.2f ms (%d frames; withoutTools=%s)%n",renderTimes.get(renderTimes.size()/2),renderTimes.get((int)(renderTimes.size()*.95)),renderTimes.size(),withoutTools);
            Gdx.app.exit();
        }
    }

    @SuppressWarnings("unchecked") private void inspectRods() {
        try {
            var rodField=WorldRenderer.class.getDeclaredField("rods");rodField.setAccessible(true);
            rods=(ModelInstance[])rodField.get(renderer);
            var cacheField=WorldRenderer.class.getDeclaredField("weatherSurfaces");cacheField.setAccessible(true);
            surfaces=(java.util.Map<MeshPart,WeatherSurfaces>)cacheField.get(renderer);
            for(var rod:rods)for(var mesh:rod.model.meshes)if(mesh.getNumVertices()>0) {
                boolean fixed=false;
                for(var node:rod.nodes)for(var part:node.parts)
                    if(part.meshPart.mesh==mesh&&part.meshPart.id.contains("-fixed-"))fixed=true;
                if(fixed){float[] vertices=new float[mesh.getNumVertices()*mesh.getVertexSize()/4];mesh.getVertices(vertices);fixedVertices.put(mesh,vertices);}
            }
        }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
    }

    private void checkRodCache(int level) {
        for(var node:rods[level].nodes)for(var part:node.parts)if(part.meshPart.id.contains("-fixed-")) {
            var geometry=surfaces.get(part.meshPart);
            if(geometry==null)throw new AssertionError("Missing physical hand/reel surface");
            var previous=fixedSurfaces.putIfAbsent(part.meshPart,geometry);
            if(previous!=null&&previous!=geometry)throw new AssertionError("Static hand/reel BVH rebuilt during flex");
            float[] expected=fixedVertices.get(part.meshPart.mesh),actual=expected.clone();
            part.meshPart.mesh.getVertices(actual);
            if(!java.util.Arrays.equals(expected,actual))throw new AssertionError("Rod flex moved its hand/reel");
        }
    }

    @Override public void dispose(){if(renderer!=null)renderer.dispose();}
    public static void main(String[] args) {
        var config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Mariana asset verification");config.setWindowedMode(1280,720);
        config.setInitialVisible(false);config.disableAudio(true);config.useVsync(false);config.setForegroundFPS(0);
        config.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new RealisticAssetRenderChecks(),config);
    }
}
