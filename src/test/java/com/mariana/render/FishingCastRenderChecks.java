package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import com.mariana.model.BoatDeck;
import com.mariana.model.Fish;
import com.mariana.model.FishView;

/** Real-OpenGL regression for the collapsed line on the first frame of a cast.
 * Runs in a hidden window, without desktop input or campaign save access. */
public final class FishingCastRenderChecks extends ApplicationAdapter {
    private static final float[] CAST_KICKS={1f,Math.nextDown(1f),.99f,.75f,.5f,.25f,.01f,0f};
    private final SceneState scene=new SceneState();
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private Field obstaclesField,surfacesField,lineField;
    private int frames=Boolean.getBoolean("fishing.landingOnly")?96:0;

    @Override public void create() {
        renderer=new WorldRenderer();
        renderer.resize(960,540);
        camera=new PerspectiveCamera(75,960,540);
        camera.near=.08f;camera.far=180;
        camera.position.set(-.35f,BoatDeck.EYE_Y,.4f);
        camera.lookAt(-6,0,0);camera.update();
        scene.fishing=true;scene.baitX=-6;scene.baitZ=0;scene.dayProgress=.4f;
        scene.catchAmount=.7f; // A previous catch must not obscure the next fish and bite.
        scene.fish=List.of(new FishView(7,Fish.Species.SARDINE,-6,0,90,FishView.Activity.APPROACHING));
        scene.sharks.add(new SceneState.SharkVisual(-1.95f,0,0,5));
        try {
            obstaclesField=WorldRenderer.class.getDeclaredField("weatherObstacles");
            obstaclesField.setAccessible(true);
            surfacesField=WorldRenderer.class.getDeclaredField("weatherSurfaces");
            surfacesField.setAccessible(true);
            lineField=WorldRenderer.class.getDeclaredField("line");
            lineField.setAccessible(true);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        System.out.println("Fishing cast renderer: "+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }

    @SuppressWarnings("unchecked") @Override public void render() {
        int pose=frames%CAST_KICKS.length;
        int weather=(frames/CAST_KICKS.length)%4;
        scene.rodLevel=frames/(CAST_KICKS.length*4);
        scene.castKick=CAST_KICKS[pose];
        scene.castFlight=1-scene.castKick;
        scene.flood=.05f+scene.rodLevel*.45f;
        scene.fish=List.of(new FishView(7,Fish.Species.SARDINE,-8+pose*2f/7,0,90,
            pose==7?FishView.Activity.BITING:FishView.Activity.APPROACHING));
        scene.bite=pose==7;
        scene.rain=(weather&1)!=0?.65f:0;
        scene.wind=(weather&2)!=0?.65f:0;
        scene.time=frames/60f;
        if(frames>=96) {
            scene.rodLevel=2;scene.castFlight=1;scene.castKick=0;scene.fishOnLine=true;scene.lineTension=.65f;
            scene.hookedFishId=7;
            scene.balanceSide=frames<108?1:-1;scene.boatTilt=(frames-96)/23f*.9f;scene.storm=1;
            scene.counterbalanceLean=frames<108?-18f:18f;
            scene.baitX=-6;scene.bite=false;scene.reelDistance=Math.max(1.35f,6-(frames-96)*.43f);
            scene.fightSeconds=Math.min(12,frames-96)*.10f;
            scene.fish=List.of(new FishView(7,Fish.Species.SARDINE,scene.baitX,0,90,FishView.Activity.HOOKED));
            if (frames>=108) {
                scene.fishing=false;scene.fishOnLine=false;scene.fish=List.of();
                scene.catchAmount=1-(frames-108)/11f*.9f;scene.catchSerial=1;
                if(frames==108) {Vector3 origin=renderer.catchOrigin(scene.baitX,scene.baitZ,new Vector3());scene.catchX=origin.x;scene.catchY=origin.y;scene.catchZ=origin.z;}
            }
        }
        System.out.println("Render cast: rod="+scene.rodLevel+" weather="+weather+" kick="+scene.castKick);
        renderer.render(camera,scene,1/60f);
        if(frames>=96&&frames<108)verifyHookedFish();
        if(frames>=108) {
            verifyCatchPose();
            try {
                Field pickupField=WorldRenderer.class.getDeclaredField("fishPickupPose");pickupField.setAccessible(true);
                Vector3 position=((Matrix4)pickupField.get(renderer)).getTranslation(new Vector3());
                if(frames==108&&position.dst(new Vector3(scene.catchX,scene.catchY,scene.catchZ))>.001f)
                    throw new AssertionError("Catch teleported away from the water at landing start");
                if(frames==119&&position.dst(camera.position)>2.5f)
                    throw new AssertionError("Reeled catch never reached the hand for its display linger");
            }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        }
        if(frames==111)verifySurfaceSplash();
        if(frames==0)try {
            Field cameraField=WorldRenderer.class.getDeclaredField("renderCamera");cameraField.setAccessible(true);
            Field matrixField=WorldRenderer.class.getDeclaredField("boatTransform");matrixField.setAccessible(true);
            var actualCamera=(PerspectiveCamera)cameraField.get(renderer);
            var transform=(com.badlogic.gdx.math.Matrix4)matrixField.get(renderer);
            var expectedEye=new com.badlogic.gdx.math.Vector3(camera.position).mul(transform);
            var expectedDirection=new com.badlogic.gdx.math.Vector3(camera.direction).rot(transform).nor();
            var expectedUp=new com.badlogic.gdx.math.Vector3(camera.up).rot(transform).nor();
            if(!actualCamera.position.epsilonEquals(expectedEye,.0001f)
                || !actualCamera.direction.epsilonEquals(expectedDirection,.0001f)
                || !actualCamera.up.epsilonEquals(expectedUp,.0001f))
                throw new AssertionError("Eye and view must follow boat pose: eye="+actualCamera.position+" expected="+expectedEye+" direction="+actualCamera.direction+" expected="+expectedDirection);
            Field sharkField=WorldRenderer.class.getDeclaredField("shark");sharkField.setAccessible(true);
            var shark=(ModelInstance)sharkField.get(renderer);
            var bounds=shark.calculateBoundingBox(new com.badlogic.gdx.math.collision.BoundingBox()).mul(shark.transform);
            if(bounds.max.x> -1)throw new AssertionError("Shark body penetrates measured hull: "+bounds);
            System.out.println("PASS shark mesh clears measured hull "+bounds);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        if(pose==7&&weather==0&&scene.rodLevel==0) {
            var withFish=com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0,0,960,540);
            var fish=scene.fish;scene.fish=List.of();renderer.render(camera,scene,0);
            var withoutFish=com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0,0,960,540);
            int changed=0;
            try {
                Field eyeField=WorldRenderer.class.getDeclaredField("renderCamera");eyeField.setAccessible(true);
                var height=WorldRenderer.class.getDeclaredMethod("seaHeight",float.class,float.class,float.class);height.setAccessible(true);
                float y=(float)height.invoke(renderer,-6f,0f,scene.time)-.035f;
                var pixel=((PerspectiveCamera)eyeField.get(renderer)).project(new com.badlogic.gdx.math.Vector3(-6,y,0));
                for(int py=Math.max(0,(int)pixel.y-40);py<Math.min(540,(int)pixel.y+40);py++)
                    for(int px=Math.max(0,(int)pixel.x-40);px<Math.min(960,(int)pixel.x+40);px++)
                        if(withFish.getPixel(px,py)!=withoutFish.getPixel(px,py))changed++;
            }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            withFish.dispose();withoutFish.dispose();scene.fish=fish;
            if(changed<20)throw new AssertionError("Living fish has no legible GPU silhouette: "+changed+" pixels");
            System.out.println("PASS living-fish GPU visibility changed pixels="+changed);
            renderer.render(camera,scene,0);
            try {
                Field baitField=WorldRenderer.class.getDeclaredField("bait");baitField.setAccessible(true);
                var visibleBait=(ModelInstance)baitField.get(renderer);
                var height=WorldRenderer.class.getDeclaredMethod("seaHeight",float.class,float.class,float.class);height.setAccessible(true);
                float water=(float)height.invoke(renderer,scene.baitX,scene.baitZ,scene.time);
                var expected=new com.badlogic.gdx.math.Vector3(scene.baitX,water-com.mariana.model.FishingLine.BAIT_DEPTH,scene.baitZ);
                if(visibleBait.transform.getTranslation(new com.badlogic.gdx.math.Vector3()).dst(expected)>.0001f)
                    throw new AssertionError("Visible hook/bait must coincide with the model fish contact point");
                Field fishField=WorldRenderer.class.getDeclaredField("caughtFish");fishField.setAccessible(true);
                var fishModel=((java.util.Map<Fish.Species,ModelInstance>)fishField.get(renderer)).get(Fish.Species.SARDINE);
                if(Math.abs(fishModel.transform.getTranslation(new com.badlogic.gdx.math.Vector3()).y-expected.y)>.0001f)
                    throw new AssertionError("Biting fish and actual bait must share contact depth");
            }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            var original=new com.badlogic.gdx.math.Vector3(camera.direction);
            var waterDirection=new com.badlogic.gdx.math.Vector3();renderer.aimAtWater(camera,-6,0,0,waterDirection);
            try {
                Field transformField=WorldRenderer.class.getDeclaredField("boatTransform");transformField.setAccessible(true);
                var inverse=new com.badlogic.gdx.math.Matrix4((com.badlogic.gdx.math.Matrix4)transformField.get(renderer)).inv();
                camera.direction.set(waterDirection).rot(inverse).nor();camera.update();
            }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            if(!renderer.clearCastAim(camera)) {
                StringBuilder clear=new StringBuilder();
                for(int pitch=-35;pitch<=-5;pitch+=5) {
                    camera.direction.set(-com.badlogic.gdx.math.MathUtils.cosDeg(pitch),com.badlogic.gdx.math.MathUtils.sinDeg(pitch),0);camera.update();
                    if(renderer.clearCastAim(camera))clear.append(pitch).append(' ');
                }
                throw new AssertionError("Direct fish aim obstructed; clear outboard pitches="+clear+" sampled aim="+waterDirection);
            }
            camera.direction.set(0,1,0);camera.update();
            if(!renderer.clearCastAim(camera))throw new AssertionError("Sky aim must allow an arcing cast");
            camera.direction.set(0,-1,0);camera.update();
            if(renderer.clearCastAim(camera))throw new AssertionError("Cast through floor accepted");
            camera.direction.set(original);camera.update();
            System.out.println("PASS first-person water/sky/physical-obstruction aim");
        }
        if(pose==7) {
            java.nio.file.Path output=java.nio.file.Path.of(System.getProperty("fishing.output","build/verification/fishing-render"));
            try {java.nio.file.Files.createDirectories(output);}catch(java.io.IOException e){throw new IllegalStateException(e);}
            var pixels=com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0,0,960,540);
            String name=frames>=96?"catch-"+(frames-96):"rod-"+scene.rodLevel+"-weather-"+weather;
            com.badlogic.gdx.graphics.PixmapIO.writePNG(new com.badlogic.gdx.files.FileHandle(output.resolve(name+".png").toFile()),pixels,-1,true);
            pixels.dispose();
        }
        try {
            List<WeatherSurfaces.Placed> obstacles=(List<WeatherSurfaces.Placed>)obstaclesField.get(renderer);
            if(obstacles.isEmpty())throw new AssertionError("physical weather surfaces were removed");
            ModelInstance line=(ModelInstance)lineField.get(renderer);
            Map<MeshPart,WeatherSurfaces> surfaces=(Map<MeshPart,WeatherSurfaces>)surfacesField.get(renderer);
            WeatherSurfaces lineSurface=surfaces.get(line.nodes.first().parts.first().meshPart);
            long segments=obstacles.stream().filter(p->p.surfaces==lineSurface).count();
            if(frames<96&&pose==0&&(segments<1||segments>=5))
                throw new AssertionError("collapsed cast start must omit singular segments: "+segments);
            if(scene.fishing&&pose==CAST_KICKS.length-1&&segments!=5)
                throw new AssertionError("fully cast line must keep all five physical segments: "+segments);
            if(!scene.fishing&&segments!=(scene.catchAmount>SceneState.CATCH_DISPLAY_START?1:0))
                throw new AssertionError("Landing keeps one taut line during travel and clears it for the display linger");
            if(frames==108) {
                Field wakeField=WorldRenderer.class.getDeclaredField("wake");wakeField.setAccessible(true);
                float[] splashes=((WaterWake)wakeField.get(renderer)).splashes;
                int fresh=0;
                for(int i=2;i<splashes.length;i+=3)if(splashes[i]==scene.time)fresh++;
                if(fresh!=0)throw new AssertionError("Fishing must not emit a wake or a 3D splash: "+fresh);
            }
            for(WeatherSurfaces.Placed obstacle:obstacles) {
                float determinant=obstacle.transform.det();
                if(!Float.isFinite(determinant)||determinant==0)
                    throw new AssertionError("cast submitted a singular weather transform");
            }
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        try {
            Field cameraField=WorldRenderer.class.getDeclaredField("renderCamera");cameraField.setAccessible(true);
            Field transformField=WorldRenderer.class.getDeclaredField("boatTransform");transformField.setAccessible(true);
            var rendered=(PerspectiveCamera)cameraField.get(renderer);
            var transform=(com.badlogic.gdx.math.Matrix4)transformField.get(renderer);
            var expectedEye=new com.badlogic.gdx.math.Vector3(camera.position).mul(transform);
            var expectedDirection=new com.badlogic.gdx.math.Vector3(camera.direction).rot(transform).nor();
            var expectedUp=new com.badlogic.gdx.math.Vector3(camera.up).rot(transform).nor();
            if(!rendered.position.epsilonEquals(expectedEye,.0001f)||!rendered.direction.epsilonEquals(expectedDirection,.0001f)
                    ||!rendered.up.epsilonEquals(expectedUp,.0001f)
                    ||!renderer.worldViewDirection(camera,new com.badlogic.gdx.math.Vector3()).epsilonEquals(rendered.direction,.0001f))
                throw new AssertionError("Camera or gameplay aim diverged from rocking boat at frame "+frames);
            if(frames==119) {
                scene.braceAmount=1;
                renderer.render(camera,scene,0);
                expectedEye.set(camera.position).mul(transform);
                expectedDirection.set(camera.direction);
                expectedUp.set(camera.up).rotate(expectedDirection,scene.counterbalanceLean);
                if(!rendered.position.epsilonEquals(expectedEye,.0001f)||!rendered.direction.epsilonEquals(expectedDirection,.0001f)
                        ||!rendered.up.epsilonEquals(expectedUp,.0001f)
                        ||!renderer.worldViewDirection(camera,new com.badlogic.gdx.math.Vector3()).epsilonEquals(expectedDirection,.0001f))
                    throw new AssertionError("Braced camera keeps its heading and leans with balance input");
                scene.braceAmount=0;
                scene.balanceSide=0;
                scene.strafeRoll=1.8f;
                renderer.render(camera,scene,0);
                expectedEye.set(camera.position).mul(transform);
                expectedDirection.set(camera.direction).rot(transform).nor();
                expectedUp.set(camera.up).rot(transform).nor().rotate(expectedDirection,scene.strafeRoll);
                if(!rendered.position.epsilonEquals(expectedEye,.0001f)||!rendered.direction.epsilonEquals(expectedDirection,.0001f)
                        ||!rendered.up.epsilonEquals(expectedUp,.0001f)
                        ||!renderer.worldViewDirection(camera,new com.badlogic.gdx.math.Vector3()).epsilonEquals(expectedDirection,.0001f))
                    throw new AssertionError("Walking view follows the hull and retains the same cast aim");
                scene.steadyCamera=true;renderer.render(camera,scene,0);
                if(!rendered.direction.epsilonEquals(camera.direction,.0001f)||!rendered.up.epsilonEquals(camera.up,.0001f)
                        ||!renderer.worldViewDirection(camera,new com.badlogic.gdx.math.Vector3()).epsilonEquals(camera.direction,.0001f))
                    throw new AssertionError("Steady camera must keep view level and aim aligned");
                System.out.println("PASS synced eye/view/aim across 120 poses, player-directed wave lean and steady-camera fallback");
            }
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        frames++;
        if(frames==120) {
            System.out.println("PASS: 96 casting frames across all three rods and four weather states; 12 submerged fight and 12 traveling and lingering catch frames");
            Gdx.app.exit();
        }
    }

    @SuppressWarnings("unchecked") private void verifyHookedFish() {
        try {
            Field fishField=WorldRenderer.class.getDeclaredField("caughtFish");fishField.setAccessible(true);
            var fish=((Map<Fish.Species,ModelInstance>)fishField.get(renderer)).get(Fish.Species.SARDINE);
            Field baitField=WorldRenderer.class.getDeclaredField("bait");baitField.setAccessible(true);
            var bait=(ModelInstance)baitField.get(renderer);
            BoundingBox localBounds=fish.calculateBoundingBox(new BoundingBox());
            Vector3 hook=new Vector3(0,0,localBounds.min.z).mul(fish.transform);
            if(!hook.epsilonEquals(bait.transform.getTranslation(new Vector3()),.0001f))
                throw new AssertionError("Bait separated from hooked fish at frame "+frames);
            Vector3 body=fish.transform.getTranslation(new Vector3());
            var sea=WorldRenderer.class.getDeclaredMethod("seaHeight",float.class,float.class,float.class);
            sea.setAccessible(true);
            float water=(float)sea.invoke(renderer,body.x,body.z,scene.time);
            if(body.y+localBounds.max.y*1.2f>=water)
                throw new AssertionError("Hooked fish broke the surface before success");
            if(frames==107&&Math.abs(hook.x)>=5.3f)
                throw new AssertionError("Hooked fish did not move closer as the line reeled in");
        } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
    }

    @SuppressWarnings("unchecked") private void verifyCatchPose() {
        try {
            Field fishField=WorldRenderer.class.getDeclaredField("caughtFish");fishField.setAccessible(true);
            var fish=((Map<Fish.Species,ModelInstance>)fishField.get(renderer)).get(Fish.Species.SARDINE);
            Field pickupField=WorldRenderer.class.getDeclaredField("fishPickupPose");pickupField.setAccessible(true);
            var pickup=(Matrix4)pickupField.get(renderer);
            if(!fish.transform.getTranslation(new Vector3()).epsilonEquals(pickup.getTranslation(new Vector3()),.0001f))
                throw new AssertionError("Catch did not follow its animated pickup pose");
        } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
    }

    private void verifySurfaceSplash() {
        try {
            Field splashesField=WorldRenderer.class.getDeclaredField("fishingSplashes");splashesField.setAccessible(true);
            Object splashes=splashesField.get(renderer);
            Field countField=FishingSplashes.class.getDeclaredField("count");countField.setAccessible(true);
            int count=countField.getInt(splashes);
            if(count<5)throw new AssertionError("Catch should add five foam marks");
            var withFoam=com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0,0,960,540);
            countField.setInt(splashes,0);
            renderer.render(camera,scene,0);
            var withoutFoam=com.badlogic.gdx.graphics.Pixmap.createFromFrameBuffer(0,0,960,540);
            countField.setInt(splashes,count);
            int changed=0;
            for(int y=0;y<540;y++)for(int x=0;x<960;x++) {
                if(withFoam.getPixel(x,y)!=withoutFoam.getPixel(x,y))changed++;
            }
            withFoam.dispose();withoutFoam.dispose();
            if(changed<12)throw new AssertionError("Catch foam did not appear on the water: "+changed+" pixels");
            System.out.println("PASS catch foam changes "+changed+" surface pixels without wake impulses");
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    @Override public void dispose() { if(renderer!=null)renderer.dispose(); }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Mariana - fishing cast regression");
        config.setWindowedMode(960,540);config.setInitialVisible(false);
        config.disableAudio(true);config.useVsync(false);config.setForegroundFPS(0);
        config.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new FishingCastRenderChecks(),config);
    }
}
