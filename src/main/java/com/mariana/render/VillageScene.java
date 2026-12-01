package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.Pool;
import com.mariana.model.VillageLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Static, world-space village art. Collision continues to come from VillageLayout. */
public final class VillageScene implements Disposable {
    private static final String PATH="models/trintsera/village";

    /**
     * Screen-coverage LOD constants: coverage = radius / distance.
     * House-sized group (~6m radius):
     * LOD0 active when coverage > 1/3 (~0.333, distance < ~18m).
     * LOD1 active when coverage > 1/9 (~0.111, distance < ~55m).
     * LOD2 active when coverage <= 1/9 (distance >= ~55m).
     */
    public static final float COVERAGE_LOD0 = 1.0f / 3.0f;
    public static final float COVERAGE_LOD1 = 1.0f / 9.0f;
    public static final float HYSTERESIS = 0.10f;

    private final RealisticAssets assets;
    private final boolean ownAssets;
    private final Model model;
    private final ModelInstance instance;
    private final Group[] groups;
    private final boolean hasBakedGroups;
    private final IdentityHashMap<Camera,int[]> cameraLevels=new IdentityHashMap<>();
    private final IdentityHashMap<com.badlogic.gdx.graphics.g3d.Material, com.badlogic.gdx.graphics.g3d.Material> mirroredMaterials=new IdentityHashMap<>();
    private final Counters counters=new Counters();
    private final Vector3 lastLodPosition=new Vector3();
    private float lodDistanceScale=1f;

    private final Pool<Renderable> renderablesPool=new Pool<Renderable>() {
        @Override
        protected Renderable newObject() {
            return new Renderable();
        }
    };
    private final Array<Renderable> activeRenderables=new Array<>();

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

        if(bundled)preloadTextures(manifest,binary);

        model=assets.load(bundled?binary:Gdx.files.internal(PATH+".g3dj"));
        try {
            JsonValue data=bundled?new JsonReader().parse(manifest):null;
            if(bundled)configureMaterials(data);
            instance=new ModelInstance(model);
            if(bundled) {
                boolean[] hasBaked=new boolean[1];
                groups=readGroups(data,hasBaked,bundle==null);
                hasBakedGroups=hasBaked[0];
            } else {
                groups=null;
                hasBakedGroups=false;
            }
            int triangles=0;
            if(!bundled)for(int i=0;i<model.meshParts.size;i++)triangles+=model.meshParts.get(i).size/3;
            fallbackTriangles=triangles;
        } catch(RuntimeException|Error error) {
            model.dispose();if(ownAssets)assets.dispose();throw error;
        }
    }

    private void preloadTextures(FileHandle manifest,FileHandle binary) {
        try {
            JsonValue data=new JsonReader().parse(manifest);
            if(data.has("materials")) {
                var unique=new HashSet<String>();
                for(JsonValue mat:data.get("materials")) {
                    if(mat.has("textures")) {
                        for(JsonValue tex:mat.get("textures")) {
                            unique.add(tex.asString());
                        }
                    }
                }
                var handles=new ArrayList<FileHandle>();
                for(String rel:unique) {
                    FileHandle th=binary.parent().child(rel);
                    if(th.exists())handles.add(th);
                }
                handles.parallelStream().forEach(fh -> {
                    try {
                        Pixmap p=new Pixmap(fh);
                        assets.preloadedPixmaps.put(fh.path(),p);
                        assets.preloadedPixmaps.put(fh.path().replace('\\','/'),p);
                    } catch(Exception ignored) {}
                });
            }
        } catch(Exception ignored) {}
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
        for(var material:model.materials) {
            var cullAttr=(IntAttribute)material.get(IntAttribute.CullFace);
            if(cullAttr!=null&&cullAttr.value==GL20.GL_BACK) {
                var mirrored=material.copy();
                mirrored.set(IntAttribute.createCullFace(GL20.GL_FRONT));
                mirroredMaterials.put(material,mirrored);
            }
        }
    }

    private static final class Prototype {
        final ArrayList<Entry> entries=new ArrayList<>();
        final boolean[] available=new boolean[3];
        boolean single;
    }

    private Group[] readGroups(JsonValue manifest,boolean[] hasBaked,boolean packaged) {
        var prototypes=new HashMap<String,Prototype>();
        var byId=new LinkedHashMap<String,Group>();
        var seen=new HashSet<String>();
        for(JsonValue entry:manifest.require("nodes")) {
            String id=entry.getString("id");
            Node node=instance.getNode(id,false);
            require(node!=null&&seen.add(id)&&!node.hasChildren(),"Unknown/duplicate/non-flat village node: "+id);
            JsonValue level=entry.require("lod_level");
            int lod=level.isNull()?-1:level.asInt();
            require(lod>=-1&&lod<=2,"Invalid village LOD: "+id);
            int triangles=0;
            for(int p=0;p<node.parts.size;p++) {
                var part=node.parts.get(p);
                require(part.material.id.equals(entry.getString("material_id")),"Node material mismatch: "+id);
                triangles+=part.meshPart.size/3;
            }
            require(triangles==entry.getInt("triangles"),"Node triangle mismatch: "+id);
            String protoId=entry.has("prototype_id")?entry.getString("prototype_id"):null;
            if(protoId!=null) {
                for(int p=0;p<node.parts.size;p++)node.parts.get(p).enabled=false;
                Prototype proto=prototypes.computeIfAbsent(protoId,key -> new Prototype());
                require(proto.entries.isEmpty()||proto.single==(lod==-1),"Mixed fixed/LOD prototype: "+id);
                proto.single=lod==-1;
                proto.entries.add(new Entry(node,Math.max(0,lod),triangles));
                proto.available[Math.max(0,lod)]=true;
            } else {
                hasBaked[0]=true;
                Group group=byId.computeIfAbsent(entry.getString("group_id"),Group::new);
                require(group.entries.isEmpty()||group.single==(lod==-1),"Mixed fixed/LOD group: "+id);
                group.single=lod==-1;
                Vector3 min=point(entry.require("bounds").require("min"));
                Vector3 max=point(entry.require("bounds").require("max"));
                require(min.x<=max.x&&min.y<=max.y&&min.z<=max.z,"Inverted village bounds: "+id);
                if(packaged&&group.id.equals("shelter_nipa")) {
                    float shift=VillageLayout.NIPA_SHELTER_SHIFT_Z;
                    node.translation.z+=shift;
                    node.calculateTransforms(false);
                    min.z+=shift;
                    max.z+=shift;
                }
                group.bounds.ext(min).ext(max);
                group.entries.add(new Entry(node,Math.max(0,lod),triangles));
                group.available[Math.max(0,lod)]=true;
                if(entry.has("min_lod"))group.minLod=entry.getInt("min_lod");
                if(entry.has("cull_distance"))group.cullDistance=entry.getFloat("cull_distance");
                if(entry.has("lod_distances")) {
                    JsonValue arr=entry.require("lod_distances");
                    require(arr.size==2,"Expected 2 lod_distances: "+id);
                    group.lod0Max=arr.getFloat(0);
                    group.lod1Max=arr.getFloat(1);
                    require(group.lod0Max>0&&group.lod1Max>group.lod0Max,"Invalid lod_distances: "+id);
                }
            }
        }
        require(seen.size()==instance.nodes.size,"Manifest does not cover model nodes");
        if(manifest.has("instances")) {
            for(JsonValue instEntry:manifest.require("instances")) {
                String gid=instEntry.getString("group_id");
                String protoId=instEntry.getString("prototype_id");
                Prototype proto=prototypes.get(protoId);
                require(proto!=null,"Unknown prototype: "+protoId);
                Group group=new Group(gid);
                group.prototypeId=protoId;
                group.isInstance=true;
                group.single=proto.single;
                group.entries.addAll(proto.entries);
                System.arraycopy(proto.available,0,group.available,0,3);
                JsonValue tArr=instEntry.require("transform");
                require(tArr.size==16,"Expected 16 transform floats: "+gid);
                for(int i=0;i<16;i++)group.transform.val[i]=tArr.getFloat(i);
                group.mirrored=group.transform.det()<0;
                Vector3 min=point(instEntry.require("bounds").require("min"));
                Vector3 max=point(instEntry.require("bounds").require("max"));
                require(min.x<=max.x&&min.y<=max.y&&min.z<=max.z,"Inverted instance bounds: "+gid);
                if(packaged&&gid.equals("boat_moored_a")) {
                    var mooring=VillageLayout.NEARBY_BOAT_MOORING;
                    float dx=mooring.x()-group.transform.val[Matrix4.M03];
                    float dz=mooring.z()-group.transform.val[Matrix4.M23];
                    group.transform.trn(dx,0,dz);
                    min.add(dx,0,dz);
                    max.add(dx,0,dz);
                }
                group.bounds.set(min,max);
                if(instEntry.has("min_lod"))group.minLod=instEntry.getInt("min_lod");
                if(instEntry.has("cull_distance"))group.cullDistance=instEntry.getFloat("cull_distance");
                if(instEntry.has("lod_distances")) {
                    JsonValue arr=instEntry.require("lod_distances");
                    require(arr.size==2,"Expected 2 lod_distances: "+gid);
                    group.lod0Max=arr.getFloat(0);
                    group.lod1Max=arr.getFloat(1);
                    require(group.lod0Max>0&&group.lod1Max>group.lod0Max,"Invalid lod_distances: "+gid);
                }
                require(!byId.containsKey(gid),"Duplicate group: "+gid);
                byId.put(gid,group);
            }
        }
        // WorldRenderer routes real-* materials through the packed-map asset shader.
        for(int i=0;i<instance.materials.size;i++) {
            Material material=instance.materials.get(i);
            String prefix=material.id.equals("material_036")||material.id.equals("material_037")
                ||material.id.equals("material_038")||material.id.equals("material_013")
                ?"real-village-beach-":"real-village-";
            material.id=prefix+material.id;
        }
        Group[] result=byId.values().toArray(Group[]::new);
        Vector3 tmp=new Vector3();
        for(Group group:result) {
            group.drawn.set(group.transform);
            // ponytail: "afloat" = instance wholly seaward of the shore line; add a manifest flag if art ever disagrees.
            group.floats=group.isInstance&&group.bounds.min.x>com.mariana.model.VillageLayout.shoreX(group.bounds.getCenterZ());
            if(group.lod0Max>0) {
                group.first=group.lod0Max;
                group.second=group.lod1Max;
            } else {
                float radius=group.bounds.getDimensions(tmp).len()*0.5f;
                if(radius<0.001f)radius=0.001f;
                group.first=radius/COVERAGE_LOD0;
                group.second=radius/COVERAGE_LOD1;
            }
        }
        return result;
    }

    private static Vector3 point(JsonValue value) {
        require(value.size==3,"Expected village bounds vec3");
        Vector3 result=new Vector3(value.getFloat(0),value.getFloat(1),value.getFloat(2));
        require(Float.isFinite(result.x)&&Float.isFinite(result.y)&&Float.isFinite(result.z),"Nonfinite village bounds");
        return result;
    }

    void setLodDistanceScale(float scale) {
        if(!Float.isFinite(scale)||scale<=0)throw new IllegalArgumentException("LOD distance scale must be positive");
        if(lodDistanceScale==scale)return;
        lodDistanceScale=scale;
        cameraLevels.clear();
    }

    /** Sea surface offset from rest at world x,z. */
    interface Sea { float height(float x,float z); }

    /** Re-poses boats moored in the sea on this frame's waves; call once per frame before render. */
    void ride(Sea sea) {
        if(groups==null)return;
        for(Group group:groups)if(group.floats)
            afloat(group.transform,group.bounds.getCenterX(),group.bounds.getCenterZ(),
                group.bounds.getWidth()*.5f,group.bounds.getDepth()*.5f,sea,group.drawn);
    }

    /** Heave plus world-axis tilt from four sea samples at the boat's half-extents, pivoting at its waterline. */
    static Matrix4 afloat(Matrix4 base,float cx,float cz,float hx,float hz,Sea sea,Matrix4 out) {
        float west=sea.height(cx-hx,cz),east=sea.height(cx+hx,cz);
        float north=sea.height(cx,cz-hz),south=sea.height(cx,cz+hz);
        float heave=(west+east+north+south)*.25f;
        // Same ±10° cap as the player's bangka roll.
        float tiltZ=com.badlogic.gdx.math.MathUtils.clamp((float)Math.toDegrees(Math.atan2(east-west,2*hx)),-10,10);
        float tiltX=com.badlogic.gdx.math.MathUtils.clamp(-(float)Math.toDegrees(Math.atan2(south-north,2*hz)),-10,10);
        return out.setToTranslation(cx,heave,cz).rotate(Vector3.Z,tiltZ).rotate(Vector3.X,tiltX)
            .translate(-cx,0,-cz).mul(base);
    }

    /** Call within batch.begin(camera)/end(), with that pass's actual camera. */
    public void render(ModelBatch batch,Environment environment,Camera camera) {
        render(batch,environment,camera,camera.position);
    }
    public void render(ModelBatch batch,Environment environment,Camera camera,Vector3 lodPosition) {
        lastLodPosition.set(lodPosition);
        counters.drawn=0;counters.culled=0;counters.triangles=0;counters.renderables=0;
        for(int i=0;i<3;i++)counters.lods[i]=0;
        renderablesPool.freeAll(activeRenderables);
        activeRenderables.clear();
        if(groups==null) {
            counters.drawn=1;counters.lods[0]=1;counters.triangles=fallbackTriangles;
            counters.renderables=model.meshParts.size;
            batch.render(instance,environment);return;
        }
        // Each pass retains its own hysteresis history; allocate only on first use of a camera.
        int[] levels=cameraLevels.get(camera);
        if(levels==null) {levels=new int[groups.length];java.util.Arrays.fill(levels,-1);cameraLevels.put(camera,levels);}
        for(int g=0;g<groups.length;g++) {
            Group group=groups[g];
            boolean visible=camera.frustum.boundsInFrustum(group.bounds);
            float distance=0;
            if(visible) {
                distance=distance(lodPosition,group.bounds)/lodDistanceScale;
                if(group.cullDistance>0&&distance>group.cullDistance)visible=false;
            }
            int lod=0;
            if(visible) {
                if(!group.single) {
                    lod=levels[g];
                    if(lod<0)lod=distance>group.second?2:distance>group.first?1:0;
                    else {
                        while(lod<2&&distance>(lod==0?group.first:group.second)*(1+HYSTERESIS))lod++;
                        while(lod>0&&distance<(lod==1?group.first:group.second)*(1-HYSTERESIS))lod--;
                    }
                    if(lod<group.minLod)lod=group.minLod;
                    levels[g]=lod;
                    while(lod>group.minLod&&!group.available[lod])lod--;
                    while(lod<2&&!group.available[lod])lod++;
                }
                counters.drawn++;counters.lods[lod]++;
            } else counters.culled++;

            group.visible=visible;
            group.submittedLod=visible?lod:-1;
            if(group.isInstance) {
                if(visible) {
                    for(int e=0;e<group.entries.size();e++) {
                        Entry entry=group.entries.get(e);
                        if(group.single||entry.lod==lod) {
                            for(int p=0;p<entry.node.parts.size;p++) {
                                NodePart part=entry.node.parts.get(p);
                                Renderable r=renderablesPool.obtain();
                                part.setRenderable(r);
                                r.worldTransform.set(group.drawn);
                                r.environment=environment;
                                if(group.mirrored&&mirroredMaterials.containsKey(part.material)) {
                                    r.material=mirroredMaterials.get(part.material);
                                }
                                batch.render(r);
                                activeRenderables.add(r);
                                counters.renderables++;
                            }
                            counters.triangles+=entry.triangles;
                        }
                    }
                }
            } else {
                for(int e=0;e<group.entries.size();e++) {
                    Entry entry=group.entries.get(e);
                    boolean enabled=visible&&(group.single||entry.lod==lod);
                    for(int p=0;p<entry.node.parts.size;p++) {
                        entry.node.parts.get(p).enabled=enabled;
                        if(enabled)counters.renderables++;
                    }
                    if(enabled)counters.triangles+=entry.triangles;
                }
            }
        }
        if(hasBakedGroups)batch.render(instance,environment);
    }

    /** Union of all group bounds (or the model's), for the static ashore shadow box. */
    public BoundingBox bounds(BoundingBox out) {
        out.inf();
        if(groups==null)return instance.calculateBoundingBox(out);
        for(Group group:groups)out.ext(group.bounds);
        return out;
    }

    /**
     * Shadow casters at full detail, independent of any camera. Touches no LOD history, counters,
     * node enable flags or the main pass's renderable pool; renderables come from the caller's pool.
     */
    void shadowCasters(Pool<Renderable> pool,java.util.function.Consumer<Renderable> out) {
        if(groups==null) {
            Array<Renderable> all=new Array<>();
            instance.getRenderables(all,pool);
            for(Renderable r:all)out.accept(r);
            return;
        }
        for(Group group:groups) {
            int lod=group.single?0:Math.max(group.minLod,0);
            while(lod<2&&!group.available[lod])lod++;
            for(Entry entry:group.entries) {
                if(!group.single&&entry.lod!=lod)continue;
                for(int p=0;p<entry.node.parts.size;p++) {
                    NodePart part=entry.node.parts.get(p);
                    Renderable r=pool.obtain();
                    part.setRenderable(r);
                    if(group.isInstance)r.worldTransform.set(group.transform);
                    else r.worldTransform.set(instance.transform).mul(entry.node.globalTransform);
                    out.accept(r);
                }
            }
        }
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
        final String id;
        String prototypeId="";
        final BoundingBox bounds=new BoundingBox().inf();
        final ArrayList<Entry> entries=new ArrayList<>();
        final boolean[] available=new boolean[3];
        final Matrix4 transform=new Matrix4();
        /** Transform submitted this frame: the base, or the base riding the sea. */
        final Matrix4 drawn=new Matrix4();
        boolean floats;
        boolean single;
        boolean isInstance;
        boolean mirrored;
        int minLod;
        float cullDistance;
        float first,second;
        float lod0Max=-1f,lod1Max=-1f;
        boolean visible;
        int submittedLod=-1;
        Group(String id) { this.id=id; }
    }
    /** Bounded value-only inspection; model nodes, materials and mutable bounds never escape. */
    public List<Map<String,Object>> debugGroups(String prefix,int limit,boolean visibleOnly) {
        if(limit<1||limit>32)throw new IllegalArgumentException("Village inspection limit must be 1..32");
        var result=new ArrayList<Map<String,Object>>();
        if(groups==null)return List.of();
        for(Group group:groups) {
            if(!group.id.startsWith(prefix)||(visibleOnly&&!group.visible))continue;
            result.add(debugGroup(group));
            if(result.size()==limit)break;
        }
        return List.copyOf(result);
    }
    public Map<String,Object> debugGroup(String id) {
        if(groups!=null)for(Group group:groups)if(group.id.equals(id))return debugGroup(group);
        return Map.of();
    }
    public Map<String,Object> debugPick(Ray ray) {
        Group nearest=null;
        float nearestDistance=Float.POSITIVE_INFINITY;
        Vector3 hit=new Vector3();
        if(groups!=null)for(Group group:groups) {
            if(group.visible&&Intersector.intersectRayBounds(ray,group.bounds,hit)) {
                float distance=ray.origin.dst2(hit);
                if(distance<nearestDistance){nearest=group;nearestDistance=distance;}
            }
        }
        return nearest==null?Map.of():debugGroup(nearest);
    }
    private Map<String,Object> debugGroup(Group group) {
        Vector3 center=group.bounds.getCenter(new Vector3());
        var levels=new ArrayList<Integer>();
        int triangles=0;
        for(int level=0;level<3;level++)if(group.available[level])levels.add(level);
        if(group.visible)for(Entry entry:group.entries)
            if(group.single||entry.lod==group.submittedLod)triangles+=entry.triangles;
        float bodyDistance=distance(lastLodPosition,group.bounds);
        return Map.ofEntries(
            Map.entry("id","village:"+group.id),
            Map.entry("prototypeId",group.prototypeId),
            Map.entry("position",List.of(center.x,center.y,center.z)),
            Map.entry("bounds",Map.of("min",vector(group.bounds.min),"max",vector(group.bounds.max))),
            Map.entry("boundsRadius",group.bounds.getDimensions(new Vector3()).len()*.5f),
            Map.entry("availableLods",List.copyOf(levels)),
            Map.entry("submittedLod",group.submittedLod),
            Map.entry("submittedTriangles",triangles),
            Map.entry("rendered",group.visible),
            Map.entry("bodyDistance",bodyDistance),
            Map.entry("restriction","Static scenery; inspect only. "+(group.visible?"Submitted to renderer":group.cullDistance>0&&bodyDistance>group.cullDistance?"Culled by body distance":"Outside camera frustum")));
    }
    private static List<Float> vector(Vector3 value) { return List.of(value.x,value.y,value.z); }
    /** Last submission's counters, reused each pass. Read-only to callers. */
    public static final class Counters {
        private int drawn,culled,triangles,renderables;
        private final int[] lods=new int[3];
        public int groupsDrawn() { return drawn; }
        public int groupsCulled() { return culled; }
        public int trianglesSubmitted() { return triangles; }
        public int renderablesSubmitted() { return renderables; }
        public int groupsAtLod(int level) { return lods[level]; }
    }
    @Override public void dispose() {
        renderablesPool.freeAll(activeRenderables);
        activeRenderables.clear();
        mirroredMaterials.clear();
        model.dispose();
        if(ownAssets)assets.dispose();
    }
}
