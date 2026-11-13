package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;

/** Static, world-space village art. Collision continues to come from VillageLayout. */
public final class VillageScene implements Disposable {
    private static final String PATH="models/malitbog/village";
    private static final float NEAR=15, HOUSE_SIZE=6, LOD1=35, LOD2=80, HYSTERESIS=.10f;
    private final RealisticAssets assets;
    private final boolean ownAssets;
    private final Model model;
    private final ModelInstance instance;
    private final Group[] groups;
    private final IdentityHashMap<Camera,int[]> cameraLevels=new IdentityHashMap<>();
    private final Counters counters=new Counters();

    /** Null selects packaged art; an explicit directory selects its village.g3db. */
    public VillageScene(FileHandle bundle) { this(new RealisticAssets(),bundle,true); }
    VillageScene(RealisticAssets assets) { this(assets,null,false); }

    private VillageScene(RealisticAssets assets,FileHandle bundle,boolean ownAssets) {
        this.assets=assets;this.ownAssets=ownAssets;
        FileHandle binary=bundle==null?Gdx.files.internal(PATH+".g3db"):
            bundle.isDirectory()?bundle.child("village.g3db"):bundle;
        FileHandle manifest=binary.sibling(binary.nameWithoutExtension()+".manifest.json");
        boolean bundled=binary.exists()&&manifest.exists();
        if(bundle!=null&&!bundled)throw new IllegalArgumentException("Incomplete village bundle: "+binary);
        model=assets.load(bundled?binary:Gdx.files.internal(PATH+".g3dj"));
        try {
            JsonValue data=bundled?new JsonReader().parse(manifest):null;
            if(bundled)configureMaterials(data);
            instance=new ModelInstance(model);
            groups=bundled?readGroups(data):null;
            int triangles=0;
            if(!bundled)for(int i=0;i<model.meshParts.size;i++)triangles+=model.meshParts.get(i).size/3;
            fallbackTriangles=triangles;
        } catch(RuntimeException|Error error) {
            model.dispose();if(ownAssets)assets.dispose();throw error;
        }
    }

    private final int fallbackTriangles;
    public boolean isFallback() { return groups==null; }
    public Counters counters() { return counters; }
    ModelInstance instance() { return instance; }

    private void configureMaterials(JsonValue manifest) {
        require(manifest.getInt("schema")==1,"Unsupported village manifest schema");
        var seen=new HashSet<String>();
        for(JsonValue entry:manifest.require("materials")) {
            String id=entry.getString("id");
            var material=model.getMaterial(id);
            require(material!=null&&seen.add(id),"Unknown/duplicate material: "+id);
            float threshold=entry.getFloat("cutout_threshold");
            require(Float.isFinite(threshold)&&threshold>=0&&threshold<=1,"Invalid cutout: "+id);
            material.remove(BlendingAttribute.Type);
            if(threshold>0)material.set(FloatAttribute.createAlphaTest(threshold));
            material.set(IntAttribute.createCullFace(entry.getBoolean("double_sided")?GL20.GL_NONE:GL20.GL_BACK));
            require(material.has(TextureAttribute.Diffuse),"Missing village albedo: "+id);
            if(!material.has(TextureAttribute.Normal))material.set(TextureAttribute.createNormal(assets.neutral(true)));
            if(!material.has(TextureAttribute.Specular))material.set(TextureAttribute.createSpecular(assets.neutral(false)));
        }
        require(seen.size()==model.materials.size,"Manifest does not cover model materials");
    }

    private Group[] readGroups(JsonValue manifest) {
        var byId=new LinkedHashMap<String,Group>();
        var seen=new HashSet<String>();
        for(JsonValue entry:manifest.require("nodes")) {
            String id=entry.getString("id");
            Node node=instance.getNode(id,false);
            require(node!=null&&seen.add(id)&&!node.hasChildren(),"Unknown/duplicate/non-flat village node: "+id);
            JsonValue level=entry.require("lod_level");
            int lod=level.isNull()?-1:level.asInt();
            require(lod>=-1&&lod<=2,"Invalid village LOD: "+id);
            Group group=byId.computeIfAbsent(entry.getString("group_id"),key -> new Group());
            require(group.entries.isEmpty()||group.single==(lod==-1),"Mixed fixed/LOD group: "+id);
            group.single=lod==-1;
            Vector3 min=point(entry.require("bounds").require("min"));
            Vector3 max=point(entry.require("bounds").require("max"));
            require(min.x<=max.x&&min.y<=max.y&&min.z<=max.z,"Inverted village bounds: "+id);
            group.bounds.ext(min).ext(max);
            int triangles=0;
            for(int p=0;p<node.parts.size;p++) {
                var part=node.parts.get(p);
                require(part.material.id.equals(entry.getString("material_id")),"Node material mismatch: "+id);
                triangles+=part.meshPart.size/3;
            }
            require(triangles==entry.getInt("triangles"),"Node triangle mismatch: "+id);
            group.entries.add(new Entry(node,Math.max(0,lod),triangles));
            group.available[Math.max(0,lod)]=true;
        }
        require(seen.size()==instance.nodes.size,"Manifest does not cover model nodes");
        // WorldRenderer routes real-* materials through the packed-map asset shader.
        for(int i=0;i<instance.materials.size;i++)instance.materials.get(i).id="real-village-"+instance.materials.get(i).id;
        Group[] result=byId.values().toArray(Group[]::new);
        for(Group group:result) {
            Vector3 size=group.bounds.getDimensions(new Vector3());
            float scale=Math.max(size.x,Math.max(size.y,size.z))/HOUSE_SIZE;
            group.first=Math.max(NEAR,LOD1*scale);group.second=Math.max(NEAR,LOD2*scale);
        }
        return result;
    }

    private static Vector3 point(JsonValue value) {
        require(value.size==3,"Expected village bounds vec3");
        Vector3 result=new Vector3(value.getFloat(0),value.getFloat(1),value.getFloat(2));
        require(Float.isFinite(result.x)&&Float.isFinite(result.y)&&Float.isFinite(result.z),"Nonfinite village bounds");
        return result;
    }

    /** Call within batch.begin(camera)/end(), with that pass's actual camera. */
    public void render(ModelBatch batch,Environment environment,Camera camera) {
        counters.drawn=0;counters.culled=0;counters.triangles=0;
        for(int i=0;i<3;i++)counters.lods[i]=0;
        if(groups==null) {
            counters.drawn=1;counters.lods[0]=1;counters.triangles=fallbackTriangles;
            batch.render(instance,environment);return;
        }
        // Each pass retains its own hysteresis history; allocate only on first use of a camera.
        int[] levels=cameraLevels.get(camera);
        if(levels==null) {levels=new int[groups.length];java.util.Arrays.fill(levels,-1);cameraLevels.put(camera,levels);}
        for(int g=0;g<groups.length;g++) {
            Group group=groups[g];
            boolean visible=camera.frustum.boundsInFrustum(group.bounds);
            int lod=0;
            if(visible) {
                if(!group.single) {
                    float distance=distance(camera.position,group.bounds);
                    lod=levels[g];
                    if(lod<0)lod=distance>group.second?2:distance>group.first?1:0;
                    if(distance<=NEAR)lod=0;
                    else {
                        while(lod<2&&distance>(lod==0?group.first:group.second)*(1+HYSTERESIS))lod++;
                        while(lod>0&&distance<(lod==1?group.first:group.second)*(1-HYSTERESIS))lod--;
                    }
                    levels[g]=lod;
                    while(lod>0&&!group.available[lod])lod--;
                    while(!group.available[lod])lod++;
                }
                counters.drawn++;counters.lods[lod]++;
            } else counters.culled++;
            for(int e=0;e<group.entries.size();e++) {
                Entry entry=group.entries.get(e);
                boolean enabled=visible&&entry.lod==lod;
                for(int p=0;p<entry.node.parts.size;p++)entry.node.parts.get(p).enabled=enabled;
                if(enabled)counters.triangles+=entry.triangles;
            }
        }
        batch.render(instance,environment);
    }

    private static float distance(Vector3 eye,BoundingBox box) {
        float x=Math.max(box.min.x-eye.x,Math.max(0,eye.x-box.max.x));
        float y=Math.max(box.min.y-eye.y,Math.max(0,eye.y-box.max.y));
        float z=Math.max(box.min.z-eye.z,Math.max(0,eye.z-box.max.z));
        return (float)Math.sqrt(x*x+y*y+z*z);
    }
    private static void require(boolean condition,String message) {
        if(!condition)throw new IllegalArgumentException(message);
    }
    private record Entry(Node node,int lod,int triangles) {}
    private static final class Group {
        final BoundingBox bounds=new BoundingBox();
        final ArrayList<Entry> entries=new ArrayList<>();
        final boolean[] available=new boolean[3];
        boolean single;
        float first,second;
    }
    /** Last submission's counters, reused each pass. Read-only to callers. */
    public static final class Counters {
        private int drawn,culled,triangles;
        private final int[] lods=new int[3];
        public int groupsDrawn() { return drawn; }
        public int groupsCulled() { return culled; }
        public int trianglesSubmitted() { return triangles; }
        public int groupsAtLod(int level) { return lods[level]; }
    }
    @Override public void dispose() { model.dispose();if(ownAssets)assets.dispose(); }
}
