package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.HashMap;

/** Real GPU proof. Args: [bundle directory or .g3db] [evidence directory] [house].
 * Default bundle: build/verification/2026-11-13-new-barangay/gate/runtime/fixture-bundle.
 * The fixture is village_fixture.py plus runtime/prepare_fixture.py (distinct LODs,
 * half-alpha card, single-sided control, and missing optional maps).
 */
public final class VillageSceneGpuChecks extends ApplicationAdapter {
    private static final String ROOT="build/verification/2026-11-13-new-barangay/gate/runtime/";
    private static String bundle=ROOT+"fixture-bundle",output=ROOT;
    private static boolean house;
    private static final int SIZE=512, BACKGROUND=0x102040ff;
    private PerspectiveCamera camera;
    private final Environment environment=new Environment();
    private final DirectionalLight light=new DirectionalLight();
    private ModelBatch batch;
    private FrameBuffer target;

    @Override public void create() {
        System.out.println("GPU "+Gdx.gl.glGetString(GL20.GL_RENDERER)+" / "+Gdx.gl.glGetString(GL20.GL_VERSION));
        camera=new PerspectiveCamera(55,SIZE,SIZE);
        batch=new ModelBatch(new DefaultShaderProvider(RealisticAssets.shaderConfig()));
        target=new FrameBuffer(Pixmap.Format.RGBA8888,SIZE,SIZE,true);
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight,.02f,.02f,.02f,1));
        environment.add(light);camera.near=.05f;camera.far=2000;
        try {
            FileHandle file=Gdx.files.absolute(bundle);
            try(VillageResource resource=new VillageResource(new VillageScene(file))) {
                VillageScene scene=resource.scene;
                check(!scene.isFallback(),"Explicit binary bundle fell back");
                JsonValue manifest=new JsonReader().parse((file.isDirectory()?file.child("village.g3db"):file)
                    .sibling((file.isDirectory()?"village":file.nameWithoutExtension())+".manifest.json"));
                for(var material:scene.instance().materials) {
                    check(material.id.startsWith("real-"),"WorldRenderer shader route");
                    check(!material.has(BlendingAttribute.Type),"Cutout must not blend");
                }
                if(!house)checkCard(scene);
                checkLods(scene,manifest);
                if(!house)checkExplicitDistances(scene,manifest);
                if(house) { checkHouseMaterials(scene,manifest);captureHouse(scene,manifest); }
                if(!house)checkInstancing();
            }
            checkFallback();
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"GL error");
            System.out.println("PASS village scene: "+(house?"house LOD/culling/captures":"cutout, back-face lighting/culling, LOD, hysteresis, pass cameras, culling")+", legacy fallback; GL errors=0");
        } finally {target.dispose();batch.dispose();}
        Gdx.app.exit();
    }

    private void checkCard(VillageScene scene) {
        int frontLight=0;
        for(int side:new int[]{1,-1}) {
            camera.position.set(-3.5f,1,side*5);camera.up.set(Vector3.Y);camera.lookAt(-3.5f,1,0);camera.update();
            light.set(1,1,1,0,0,-side);
            Pixmap pixels=draw(scene,side==1?"front":"back");
            try {
                check(pixel(pixels,-2.85f,1,0)==BACKGROUND,"Transparent half must reveal background, side="+side);
                int lit=pixel(pixels,-2.15f,1,0);
                check(lit!=BACKGROUND&&brightness(lit)>180,"Opaque card must be lit, side="+side+", pixel="+Integer.toHexString(lit));
                int control=pixel(pixels,-4.5f,1,0);
                check(side==1?control!=BACKGROUND:control==BACKGROUND,"Single-sided control culling, side="+side);
                if(side==1)frontLight=brightness(lit);
                else check(Math.abs(frontLight-brightness(lit))<20,"Back-face normal was not flipped");
                check(scene.instance().getMaterial("real-village-material_001").has(FloatAttribute.AlphaTest),"AlphaTest attribute");
            } finally {pixels.dispose();}
        }
        System.out.println("PASS cutout pixels: transparent=background, opaque=lit; double-sided card lit both ways; opaque control culled behind");
    }

    private void checkLods(VillageScene scene,JsonValue manifest) {
        BoundingBox bounds=lodBounds(manifest);
        Vector3 center=bounds.getCenter(new Vector3()),size=bounds.getDimensions(new Vector3());
        float radius=bounds.getDimensions(new Vector3()).len()*0.5f;
        float first=radius/VillageScene.COVERAGE_LOD0,second=radius/VillageScene.COVERAGE_LOD1;
        float[] distances={3,(first+second)*.5f,second*1.3f};
        int previous=Integer.MAX_VALUE;
        for(int level=0;level<3;level++) {
            aim(center,bounds.max.z+distances[level]);
            draw(scene,new String[]{"near","mid","far"}[level]).dispose();
            int selected=validateSelection(scene,manifest);
            check(selected==level,"Expected LOD"+level+", got "+selected);
            int triangles=scene.counters().trianglesSubmitted();
            if(!house)check(triangles<previous,"Fixture triangle count must decrease");
            previous=triangles;
            System.out.printf("LOD%d distanceToBounds=%.3f triangles=%d groups=%d culled=%d%n",level,distances[level],triangles,scene.counters().groupsDrawn(),scene.counters().groupsCulled());
        }
        // Approach LOD1's boundary from both sides and stay within its dead band.
        aim(center,bounds.max.z+3);draw(scene,null).dispose();
        aim(center,bounds.max.z+first*1.05f);draw(scene,null).dispose();
        check(validateSelection(scene,manifest)==0,"Hysteresis promoted too early");
        aim(center,bounds.max.z+first*1.15f);draw(scene,null).dispose();
        check(validateSelection(scene,manifest)==1,"Hysteresis failed to promote");
        aim(center,bounds.max.z+first*.95f);draw(scene,null).dispose();
        check(validateSelection(scene,manifest)==1,"Hysteresis demoted too early");
        // A second render camera must not change the first pass's history.
        var other=new PerspectiveCamera(55,SIZE,SIZE);other.near=.05f;other.far=2000;
        other.position.set(center.x,center.y,bounds.max.z+second*1.4f);other.lookAt(center);other.update();
        batch.begin(other);scene.render(batch,environment,other);batch.end();
        draw(scene,null).dispose();check(validateSelection(scene,manifest)==1,"Pass cameras share LOD history");
        camera.position.set(center.x,center.y,bounds.max.z+100);camera.direction.set(0,0,1);camera.update();
        Pixmap away=draw(scene,"away");
        try {
            check(scene.counters().trianglesSubmitted()==0&&scene.counters().groupsDrawn()==0,"Facing away must cull every group");
            check(away.getPixel(SIZE/2,SIZE/2)==BACKGROUND,"Facing-away pixels");
        } finally {away.dispose();}
        System.out.println("PASS one LOD per group (all selected opaque/cutout nodes), 10% hysteresis, independent pass cameras, facing-away triangles=0");
    }

    private void checkExplicitDistances(VillageScene scene,JsonValue manifest) {
        BoundingBox boundsExp=new BoundingBox().inf(),boundsCtrl=new BoundingBox().inf();
        for(JsonValue entry:manifest.require("nodes")) {
            String g=entry.getString("group_id");
            if(g.equals("explicit")||g.equals("ctrl")) {
                BoundingBox target=g.equals("explicit")?boundsExp:boundsCtrl;
                for(String side:new String[]{"min","max"}) {
                    JsonValue p=entry.require("bounds").require(side);
                    target.ext(p.getFloat(0),p.getFloat(1),p.getFloat(2));
                }
            }
        }
        check(boundsExp.isValid(),"Missing explicit group in fixture");
        check(boundsCtrl.isValid(),"Missing ctrl group in fixture");
        Vector3 centerExp=boundsExp.getCenter(new Vector3());
        Vector3 centerCtrl=boundsCtrl.getCenter(new Vector3());

        // Camera distance 5: explicit group [10, 30] draws level 0 (5 <= 10); control group draws level 2 (5 > ~3.2)
        aim(centerExp,boundsExp.max.z+5f);draw(scene,null).dispose();
        check(scene.instance().getNode("explicit_LOD0",false).parts.first().enabled,"Explicit group must draw LOD0 at 5m");
        check(!scene.instance().getNode("explicit_LOD1",false).parts.first().enabled,"Explicit group LOD1 disabled at 5m");
        check(!scene.instance().getNode("explicit_LOD2",false).parts.first().enabled,"Explicit group LOD2 disabled at 5m");

        aim(centerCtrl,boundsCtrl.max.z+5f);draw(scene,null).dispose();
        check(scene.instance().getNode("ctrl_LOD2",false).parts.first().enabled,"Control group must draw LOD2 at 5m by projected-size rule");

        // Camera distance 20: explicit group draws level 1 (10 < 20 <= 30); control group draws level 2 (20 > ~3.2)
        aim(centerExp,boundsExp.max.z+20f);draw(scene,null).dispose();
        check(scene.instance().getNode("explicit_LOD1",false).parts.first().enabled,"Explicit group must draw LOD1 at 20m");
        check(!scene.instance().getNode("explicit_LOD0",false).parts.first().enabled,"Explicit group LOD0 disabled at 20m");
        check(!scene.instance().getNode("explicit_LOD2",false).parts.first().enabled,"Explicit group LOD2 disabled at 20m");

        aim(centerCtrl,boundsCtrl.max.z+20f);draw(scene,null).dispose();
        check(scene.instance().getNode("ctrl_LOD2",false).parts.first().enabled,"Control group must draw LOD2 at 20m by projected-size rule");

        // Camera distance 50: explicit group draws level 2 (50 > 30); control group draws level 2
        aim(centerExp,boundsExp.max.z+50f);draw(scene,null).dispose();
        check(scene.instance().getNode("explicit_LOD2",false).parts.first().enabled,"Explicit group must draw LOD2 at 50m");
        check(!scene.instance().getNode("explicit_LOD0",false).parts.first().enabled,"Explicit group LOD0 disabled at 50m");
        check(!scene.instance().getNode("explicit_LOD1",false).parts.first().enabled,"Explicit group LOD1 disabled at 50m");

        aim(centerCtrl,boundsCtrl.max.z+50f);draw(scene,null).dispose();
        check(scene.instance().getNode("ctrl_LOD2",false).parts.first().enabled,"Control group must draw LOD2 at 50m by projected-size rule");

        // Verify control group draws LOD0 and LOD1 at close distances (projected size first ~1.06m, second ~3.18m)
        aim(centerCtrl,boundsCtrl.max.z+0.5f);draw(scene,null).dispose();
        check(scene.instance().getNode("ctrl_LOD0",false).parts.first().enabled,"Control group must draw LOD0 at 0.5m by projected-size rule");
        aim(centerCtrl,boundsCtrl.max.z+2.0f);draw(scene,null).dispose();
        check(scene.instance().getNode("ctrl_LOD1",false).parts.first().enabled,"Control group must draw LOD1 at 2.0m by projected-size rule");

        System.out.println("PASS explicit LOD distances: [10, 30] draws LOD0 at 5m, LOD1 at 20m, LOD2 at 50m; control follows projected size");
    }

    private void checkInstancing() {
        FileHandle instFile=Gdx.files.absolute("build/verification/2026-11-13-new-barangay/gate/runtime/instanced-fixture");
        if(!instFile.exists())return;
        try(VillageResource resource=new VillageResource(new VillageScene(instFile))) {
            VillageScene scene=resource.scene;
            check(!scene.isFallback(),"Instanced fixture fell back");

            // Test 1: Camera at (0, 0, 0) looking down +Z towards both instances.
            // Instance 0 is at z=5 (bounds [4, 6], dist 4m -> LOD0, 12 triangles).
            // Instance 1 is at z=60 (bounds [59, 61], dist 59m -> LOD2, 1 triangle).
            camera.position.set(0,0,0);camera.direction.set(0,0,1);camera.up.set(Vector3.Y);camera.update();
            light.set(1,1,1,0,0,-1);
            Pixmap pixels=draw(scene,"instanced-both");
            try {
                check(scene.counters().groupsDrawn()==2,"Both instances must be drawn");
                check(scene.counters().groupsCulled()==0,"No instance culled");
                check(scene.counters().groupsAtLod(0)==1,"Instance 0 must be LOD0");
                check(scene.counters().groupsAtLod(1)==0,"No instance at LOD1");
                check(scene.counters().groupsAtLod(2)==1,"Instance 1 must be LOD2");
                check(scene.counters().trianglesSubmitted()==13,"Expected 12 + 1 = 13 triangles");
                Vector3 p0=camera.project(new Vector3(0,0,4),0,0,SIZE,SIZE);
                int lit0=pixels.getPixel(Math.round(p0.x),Math.round(p0.y));
                check(lit0!=BACKGROUND,"Instance 0 must be visible and lit");
            } finally {pixels.dispose();}

            // Test 2: Frustum culling: far plane at 30m culls Instance 1 at 60m
            camera.position.set(0,0,2);camera.lookAt(0,0,5);camera.far=30;camera.update();
            draw(scene,"instanced-culled").dispose();
            check(scene.counters().groupsDrawn()==1,"Only near instance drawn");
            check(scene.counters().groupsCulled()==1,"Far instance culled past far plane");
            check(scene.counters().trianglesSubmitted()==12,"Only Instance 0 triangles submitted");
            camera.far=2000;camera.update();

            // Test 3: Mirrored instance winding and backface culling (Instance 1 has det < 0, at z=60)
            camera.position.set(0,0,57);camera.direction.set(0,0,1);camera.up.set(Vector3.Y);camera.update();
            light.set(1,1,1,0,0,-1);
            Pixmap frontPix=draw(scene,"instanced-mirrored-front");
            try {
                Vector3 p1=camera.project(new Vector3(0,0,59),0,0,SIZE,SIZE);
                int lit1=frontPix.getPixel(Math.round(p1.x),Math.round(p1.y));
                check(lit1!=BACKGROUND&&brightness(lit1)>100,"Mirrored instance front face must be lit and not culled");
            } finally {frontPix.dispose();}

            System.out.println("PASS instancing: 2 instances of prototype rendered, independent LODs (LOD0 & LOD2), independent culling, correct triangles (12+1=13), mirrored front face lit");
        }
    }

    private int validateSelection(VillageScene scene,JsonValue manifest) {
        var levels=new HashMap<String,Integer>();int triangles=0,chosen=-1;
        for(JsonValue entry:manifest.require("nodes")) {
            var node=scene.instance().getNode(entry.getString("id"),false);
            boolean enabled=node.parts.first().enabled;
            for(var part:node.parts) {
                check(part.enabled==enabled,"Partial node enabled");
                if(enabled)triangles+=part.meshPart.size/3;
            }
            if(enabled&&!entry.require("lod_level").isNull()) {
                int lod=entry.getInt("lod_level");String group=entry.getString("group_id");
                Integer previous=levels.putIfAbsent(group,lod);
                check(previous==null||previous==lod,"Multiple levels drawn for "+group);
                if(group.equals(house?"house_raised":"house"))chosen=lod;
            }
        }
        for(JsonValue entry:manifest.require("nodes")) {
            Integer selected=levels.get(entry.getString("group_id"));
            if(selected!=null)check(scene.instance().getNode(entry.getString("id"),false).parts.first().enabled
                ==(entry.getInt("lod_level")==selected),"Missing node at selected group level");
        }
        check(triangles==scene.counters().trianglesSubmitted(),"Submitted triangle counter mismatch");
        int groups=0;for(int i=0;i<3;i++)groups+=scene.counters().groupsAtLod(i);
        check(groups==scene.counters().groupsDrawn(),"LOD counters mismatch");
        return chosen;
    }

    private static BoundingBox lodBounds(JsonValue manifest) {
        BoundingBox bounds=new BoundingBox();
        for(JsonValue entry:manifest.require("nodes"))if(entry.getString("group_id").equals(house?"house_raised":"house")) {
            for(String side:new String[]{"min","max"}) {
                JsonValue p=entry.require("bounds").require(side);bounds.ext(p.getFloat(0),p.getFloat(1),p.getFloat(2));
            }
        }
        check(bounds.isValid(),"Missing main LOD group");return bounds;
    }
    private void captureHouse(VillageScene scene,JsonValue manifest) {
        BoundingBox bounds=lodBounds(manifest);Vector3 center=bounds.getCenter(new Vector3());
        for(int distance:new int[]{3,10,40,100}) {
            aim(center,bounds.max.z+distance);draw(scene,"house-"+distance+"m").dispose();
            System.out.println("HOUSE distanceToBounds="+distance+"m triangles="+scene.counters().trianglesSubmitted()+" LOD="+validateSelection(scene,manifest));
        }
    }
    private void checkHouseMaterials(VillageScene scene,JsonValue manifest) {
        BoundingBox bounds=lodBounds(manifest);Vector3 center=bounds.getCenter(new Vector3());
        int alphaPixels=0,backPixels=0;
        for(int side:new int[]{1,-1}) {
            aim(center,side==1?bounds.max.z+10:bounds.min.z-10);
            light.set(1,1,1,0,-.3f,-side);
            Pixmap original=draw(scene,side==1?"front":"back");
            var thresholds=new HashMap<com.badlogic.gdx.graphics.g3d.Material,FloatAttribute>();
            for(var material:scene.instance().materials)if(material.has(FloatAttribute.AlphaTest)) {
                thresholds.put(material,(FloatAttribute)material.get(FloatAttribute.AlphaTest));
                material.remove(FloatAttribute.AlphaTest);
            }
            Pixmap solid=draw(scene,null);
            for(var entry:thresholds.entrySet())entry.getKey().set(entry.getValue());
            for(var material:thresholds.keySet())material.set(IntAttribute.createCullFace(GL20.GL_BACK));
            Pixmap culled=draw(scene,null);
            for(var material:thresholds.keySet())material.set(IntAttribute.createCullFace(GL20.GL_NONE));
            try {
                alphaPixels+=differences(original,solid);backPixels+=differences(original,culled);
            } finally {original.dispose();solid.dispose();culled.dispose();}
        }
        check(alphaPixels>10,"House cutout made no rendered difference");
        check(backPixels>10,"House double-sided flag made no rendered difference");
        System.out.println("PASS house material pixel controls: alpha-test differences="+alphaPixels+", double-sided differences="+backPixels);
    }
    private static int differences(Pixmap a,Pixmap b) {
        int count=0;
        for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++)if(a.getPixel(x,y)!=b.getPixel(x,y))count++;
        return count;
    }
    private void checkFallback() {
        try(VillageResource resource=new VillageResource(new VillageScene((FileHandle)null))) {
            var scene=resource.scene;check(scene.isFallback(),"Packaged legacy fallback missing");
            for(var material:scene.instance().materials)check(((IntAttribute)material.get(IntAttribute.CullFace)).value==GL20.GL_BACK,"Legacy cull changed");
            camera.position.set(-3,2,11);camera.up.set(Vector3.Y);camera.lookAt(-8,3,0);camera.update();
            light.set(1,1,1,-1,-1,-1);
            Pixmap pixels=draw(scene,"fallback");int drawn=0;
            try {for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++)if(pixels.getPixel(x,y)!=BACKGROUND)drawn++;}
            finally {pixels.dispose();}
            int triangles=scene.counters().trianglesSubmitted();
            check(triangles>40000&&drawn>1000,"Legacy village did not draw");
            camera.direction.scl(-1);camera.update();draw(scene,null).dispose();
            check(scene.counters().trianglesSubmitted()==triangles,"Legacy fallback must remain always submitted");
            System.out.println("PASS legacy fallback: triangles="+triangles+", pixels="+drawn+", forced GL_BACK, always submitted");
        }
    }
    private void aim(Vector3 center,float z) {
        camera.position.set(center.x,center.y,z);camera.up.set(Vector3.Y);camera.lookAt(center);camera.update();
        light.set(1,1,1,-.3f,-.5f,-1);
    }
    private Pixmap draw(VillageScene scene,String name) {
        target.begin();Gdx.gl.glDepthMask(true);Gdx.gl.glClearColor(16/255f,32/255f,64/255f,1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);scene.render(batch,environment,camera);batch.end();
        Pixmap pixels=Pixmap.createFromFrameBuffer(0,0,SIZE,SIZE);target.end();
        if(name!=null) {
            FileHandle file=Gdx.files.absolute(output).child(name+".png");file.parent().mkdirs();
            PixmapIO.PNG png=new PixmapIO.PNG();png.setFlipY(true);
            try {png.write(file,pixels);}catch(java.io.IOException error){throw new RuntimeException(error);}finally{png.dispose();}
        }
        return pixels;
    }
    private int pixel(Pixmap pixels,float x,float y,float z) {
        Vector3 p=camera.project(new Vector3(x,y,z),0,0,SIZE,SIZE);return pixels.getPixel(Math.round(p.x),Math.round(p.y));
    }
    private static int brightness(int rgba) { return (rgba>>>24)+((rgba>>>16)&255)+((rgba>>>8)&255); }
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
    private record VillageResource(VillageScene scene) implements AutoCloseable { public void close(){scene.dispose();} }
    public static void main(String[] args) {
        bundle=System.getProperty("village.bundle",args.length>0?args[0]:bundle);
        if(args.length>1)output=args[1];house=args.length>2&&args[2].equals("house");
        ShaderProgram.pedantic=false;
        var config=new Lwjgl3ApplicationConfiguration();config.setWindowedMode(SIZE,SIZE);
        config.setInitialVisible(false);config.disableAudio(true);config.useVsync(false);
        new Lwjgl3Application(new VillageSceneGpuChecks(),config);
    }
}
