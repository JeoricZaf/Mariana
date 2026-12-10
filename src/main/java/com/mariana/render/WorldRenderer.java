package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.mariana.model.VillageLayout;
import com.mariana.model.WaveHazard;
import com.mariana.model.BoatDeck;
import com.mariana.model.CapsizeMotion;
import com.mariana.model.AugustinVoice;
import com.mariana.model.FishView;
import com.mariana.model.Fish;
import com.mariana.model.BirdHazard;
import com.mariana.model.FishingLine;
import com.mariana.model.NpcStaging;
import com.mariana.model.StoryRunner;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.g3d.utils.DefaultTextureBinder;
import com.badlogic.gdx.graphics.g3d.utils.RenderContext;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.environment.PointLight;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

public final class WorldRenderer implements Disposable {
    private static final long VERTICES = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
    private static final float SWIMMING_FISH_SCALE=1.2f;
    private static final float FISHING_GROUND_X = 2706, FISHING_GROUND_Z = 597;
    private static final int RAIN_LIMIT = 850, WEATHER_SEGMENTS = RAIN_LIMIT;

    private final List<Model> ownedModels = new ArrayList<>();
    private final RealisticAssets assets = new RealisticAssets();
    private final Viewmodel viewmodel;
    private ToolIcons toolIcons;
    private final ModelInstance bay;
    private final PerspectiveCamera bayCamera = new PerspectiveCamera();
    private final Map<MeshPart,WeatherSurfaces> weatherSurfaces = new java.util.IdentityHashMap<>();
    private final List<WeatherSurfaces.Placed> weatherObstacles = new ArrayList<>();

    private WeatherSurfaces.Index weatherIndex;
    private float typhoonFog;
    private int retroStyle;
    private boolean skinnedWeather;
    /** Light/shadow elevation ashore, where the visible sun is pinned ~3 deg up and ground shadows would vanish. */
    static final float ASHORE_LIGHT_DEGREES = 38f;
    /** Ashore, shadows on: sun brightness gain and how much of the sunset orange the sun keeps (1 = all). */
    static final float ASHORE_SUN_GAIN = 1.7f, ASHORE_SUN_WARMTH = .5f;
    private final SunShadow shadows = new SunShadow();
    private final Vector3 lightDirection = new Vector3();
    private final java.util.Set<Material> boatMaterials = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final com.badlogic.gdx.utils.Pool<Renderable> shadowPool = new com.badlogic.gdx.utils.Pool<>() {
        @Override protected Renderable newObject() { return new Renderable(); }
    };
    private final com.badlogic.gdx.utils.Array<Renderable> shadowCasters = new com.badlogic.gdx.utils.Array<>();
    private BoundingBox villageBounds;
    /** Set just before the main opaque pass at sea: its flush draws the map from the exact submitted transforms. */
    private boolean seaShadowPending;
    private boolean currentShore, wasShore, houseInterior;
    private SceneState bayState;
    private float bayStorm;
    private int currentEffectsTier = 2;
    private final RenderContext batchContext = new RenderContext(new DefaultTextureBinder(DefaultTextureBinder.LRU, 1, 13));
    private final ModelBatch batch = new ModelBatch(
        batchContext,
        new DefaultShaderProvider() {
            @Override protected Shader createShader(Renderable renderable) {
                if(renderable.environment==bayEnvironment)return bayShader(renderable);
                return new RealisticAssets.AssetShader(renderable,config) {
                    @Override public boolean canRender(Renderable candidate) {
                        return candidate.environment!=bayEnvironment&&super.canRender(candidate);
                    }
                    @Override public void begin(Camera camera, RenderContext context) {
                        super.begin(camera,context);
                        // DefaultShader encodes fog range in this component. Override its
                        // density without clipping geometry or changing gameplay targeting.
                        float clearAir = camera==bayCamera ? 1.4e-9f : 1.1881f/(camera.far*camera.far);
                        if(retroStyle>0)clearAir=camera==bayCamera ? clearAir*1.65f : clearAir+.000035f;
                        float density = clearAir+typhoonFog*typhoonFog*.006f;
                        if(underAmount>0)density=MathUtils.lerp(density,underFogDensity(),underAmount);
                        set(u_cameraPosition,camera.position.x,camera.position.y,camera.position.z,density);
                        shadows.bindAsset(program,!houseInterior);
                        if(program.hasUniform("u_retro"))program.setUniformi("u_retro",retroStyle);
                        if(program.hasUniform("u_underwater"))program.setUniformf("u_underwater",.42f,.085f,.06f,underAmount);
                        if(program.hasUniform("u_celShading"))program.setUniformf("u_celShading",celShading?1f:0f);
                    }
                    @Override protected void bindBeachTextures(Renderable renderable) {
                        if(shoreSim!=null)shoreSim.bindBeach(program,currentShore,currentEffectsTier);
                    }
                };
            }
        }) {
        @Override public void begin(Camera cam) {
            super.begin(cam);
            batchContext.begin();
        }
        @Override public void flush() {
            if(seaShadowPending) { seaShadowPending=false; drawSeaShadow(renderables); }
            super.flush();
        }
        @Override public void end() {
            super.end();
            batchContext.end();
        }
    };
    private final Environment environment = new Environment();
    private final Environment bayEnvironment = new Environment();
    private final DirectionalLight sunlight = new DirectionalLight();
    private final PointLight porchLight = new PointLight();
    private final PointLight shedLight = new PointLight();
    private final ColorAttribute ambient = new ColorAttribute(ColorAttribute.AmbientLight, Color.WHITE);
    /** Current scene ambient light; HUD overlays tint by it so they sit in the scene's lighting. */
    public Color ambientLight() { return ambient.color; }
    private final ColorAttribute fog = new ColorAttribute(ColorAttribute.Fog, Color.WHITE);
    private final Mesh skyMesh, horizonMesh, rainMesh;
    private final Texture cloudNoise;
    private Mesh oceanMesh, shoreOceanMesh;
    private final ShaderProgram skyShader, oceanShader, openOceanShader, underOceanShader, shoreOceanShader, shoreHullOceanShader, hullWaterShader, rainShader;
    /** Light below the surface when the boat goes under (a sink or the Day 5 capsize); idle otherwise. */
    private final UnderwaterLight underwater = new UnderwaterLight();
    /** Metres the eye is below the sea above it while submerged (negative above), and how far under the view is (0..1). */
    private float eyeDepth = -1, underAmount;
    private final Color underFog = new Color();
    /** Rest-grid half-width of the ocean quads drawn with the hull cut-out; the rest skip its discard. */
    private static final float HULL_BLOCK=16, HULL_REACH=7.5f;
    private int hullBlockIndices;
    private int shoreHullStart, shoreHullCount, shoreSurfStart, shoreSurfCount, shoreOuterStart, shoreOuterCount;
    private final SpectralOcean ocean;
    private final OceanMaterial waterMaterial;
    private final FishingSplashes fishingSplashes = new FishingSplashes();
    private final WaterWake wake;
    private final VillageScene village;
    private WaterCaustics caustics;
    private com.mariana.model.GameSettings quality=new com.mariana.model.GameSettings();
    private final WorldTarget worldTarget=new WorldTarget();
    private int causticFrame;
    private final WaterCoast coast;
    private final ShoreSim shoreSim;
    private final float[] rainVertices = new float[WEATHER_SEGMENTS * 6 * 7];
    private final float[] rainSeeds = new float[RAIN_LIMIT * 4];
    private final Vector3 sunDirection = new Vector3(), skyLight = new Vector3();
    private static final Color PREDAWN_FOG = new Color(.07f,.10f,.17f,1);
    private final Vector3 rodTip = new Vector3();
    private final Vector3 lineStart = new Vector3(), lineEnd = new Vector3();
    private final Matrix4 rodTransform = new Matrix4();
    private final Matrix4 boatTransform = new Matrix4(), inverseBoatTransform = new Matrix4(), localTransform = new Matrix4();
    private boolean steadyView;
    private final Vector3 lodPosition=new Vector3();
    public java.util.List<Float> debugLodPosition(){return java.util.List.of(lodPosition.x,lodPosition.y,lodPosition.z);}
    private com.mariana.debug.FreeCamera freeCamera;
    public void debugCamera(com.mariana.debug.FreeCamera value){freeCamera=value;}
    public Vector3 debugWorldPoint(float x,float y,float z){return new Vector3(x,y,z).mul(boatTransform);}
    public Vector3 debugProject(Vector3 point){return renderCamera.project(point);}
    public Vector3 debugEye(){return new Vector3(renderCamera.position);}
    public Vector3 debugDirection(){return new Vector3(renderCamera.direction);}
    public java.util.List<java.util.Map<String,Object>> debugVillageGroups(String prefix,boolean visibleOnly){return village.debugGroups(prefix,32,visibleOnly);}
    public java.util.Map<String,Object> debugVillageGroup(String id){return village.debugGroup(id);}
    public java.util.Map<String,Object> debugVillagePick(){return village.debugPick(renderCamera.getPickRay(Gdx.graphics.getWidth()/2f,Gdx.graphics.getHeight()/2f));}
    private final PerspectiveCamera renderCamera = new PerspectiveCamera();
    private final ModelInstance boat;
    private float seaRoughness = -1, previousSeaTime, boatHeel;
    private float waterAge,waterActive;
    private int waterPortMask, waterCrestCount=WaveHazard.CREST_COUNT;
    private final Vector3 temporary = new Vector3();

    private final ModelInstance[] rods = new ModelInstance[3];
    private final Map<Fish.Species,ModelInstance> caughtFish=new EnumMap<>(Fish.Species.class);
    private final Map<Fish.Species,ModelInstance> lowFish=new EnumMap<>(Fish.Species.class);
    private record FishSize(float nose,float length,float top) { }
    private final Map<Fish.Species,FishSize> fishSizes=new EnumMap<>(Fish.Species.class);
    private final Vector3 fishHook=new Vector3(),fishBody=new Vector3();
    private final Matrix4 fishPickupPose=new Matrix4();
    private final Quaternion fishHeading=new Quaternion();
    private boolean hookVisible, balanceView;
    private final ModelInstance[] catchContents=new ModelInstance[12];
    private final Fish.Species[] catchContentSpecies=new Fish.Species[12];
    private ModelInstance tern;
    private final com.badlogic.gdx.math.Quaternion ternWingFold=new com.badlogic.gdx.math.Quaternion();
    private final RodFlex[] rodFlex = new RodFlex[3];
    private float rodTension, rodBend, rodSway;
    private final ModelInstance hammer, spear, shark, sharkTail, retreatingShark, retreatingSharkTail;
    private final ModelInstance catchBucket, radioHatch, sharkBlood;
    private BangkaGear gear;
    private final ModelInstance warningRing, floodPlane, line, bobber, bait;
    private final ModelInstance alertSignal, bucket;
    private AugustinActor augustin; // ponytail: loaded on Day 1's first frame (behind the black title card), kept after.
    private EndingActors endingActors;
    private AshoreScene ashoreScene;
    private ArtifactInspector artifactInspector;

    private final Map<Mesh,float[]> floodVertices=new java.util.IdentityHashMap<>();
    private final Map<Mesh,float[]> floodOriginalVertices=new java.util.IdentityHashMap<>();
    private final HullWaterMotion hullWaterMotion=new HullWaterMotion();
    private final HullRipples hullRipples=new HullRipples();
    private final BucketCycle bucketCycle=new BucketCycle();
    private float strokeX, strokeZ, strokeSide=1, strokeAlong=-1;
    private float hammerEngage, hammerDt;
    private boolean hammerAimed;
    private final float[] hammerOffset=new float[3];
    private final Vector3 hammerHead=new Vector3(), hammerTarget=new Vector3();
    private final WaterFlows flows;
    private int width = 1280, height = 720;
    private boolean disposed;
    public record WaterSample(String name, float x, float z, float height) { }
    public record Diagnostics(long frame, float time, List<Float> matrix, List<WaterSample> samples,
                              List<Float> cameraPosition, List<Float> cameraDirection,
                              Boolean castClear, List<Float> castOrigin, List<Float> castDirection, List<Float> castEnd) {
        public Diagnostics {
            matrix=List.copyOf(matrix);samples=List.copyOf(samples);
            cameraPosition=List.copyOf(cameraPosition);cameraDirection=List.copyOf(cameraDirection);
            if(castOrigin!=null)castOrigin=List.copyOf(castOrigin);
            if(castDirection!=null)castDirection=List.copyOf(castDirection);
            if(castEnd!=null)castEnd=List.copyOf(castEnd);
        }
    }
    private boolean debugEnabled, debugSpatial, debugWater, debugFishing;
    private DebugWorldOverlay debugOverlay;
    private Diagnostics diagnostics;
    private long debugFrame;
    private Boolean lastCastClear;
    private List<Float> lastCastEnd;
    private List<Float> lastCastOrigin, lastCastDirection;
    private float sampleLeft, sampleRight, sampleStern, sampleBow, sampleCenter;

    public void setDebugEnabled(boolean enabled) { debugEnabled=enabled; if(!enabled) diagnostics=null; }
    public void setDebugOverlays(boolean spatial, boolean water, boolean fishing) {
        debugSpatial=spatial; debugWater=water; debugFishing=fishing;
    }
    public Diagnostics diagnostics() { return diagnostics; }
    /** Papa's boat-space feet for debug state; empty before he loads. */
    public java.util.List<Float> augustinFeet() {
        java.util.List<Float> feet = new java.util.ArrayList<>();
        if (augustin != null) for (float v : augustin.feet()) feet.add(v);
        return feet;
    }
    private static List<Float> vector(Vector3 v) { return List.of(v.x,v.y,v.z); }

    private final Material hullBlue = matte("hull", "284c56");
    private final Material hullShadow = matte("hull-shadow", "16343e");
    private final Material hullRed = matte("waterline", "9d4c3a");
    private final Material cream = matte("ivory-paint", "ded5b7");
    private final Material creamShade = matte("ivory-shade", "b5af96");
    private final Material wood = matte("teak", "a77c4e");
    private final Material woodLight = matte("light-teak", "ba9460");
    private final Material woodDark = matte("dark-teak", "755333");
    private final Material woodGrey = matte("worn-teak", "9b8970");
    private final Material metal = metal("weathered-steel", "7a9090", 18f);
    private final Material darkMetal = metal("iron", "28383e", 13f);
    private final Material brass = metal("brass", "b28c48", 32f);
    private final Material rope = matte("rope", "b0a078");
    private final Material rubber = matte("rubber", "18272d");
    private final Material orange = matte("safety-orange", "db7743");
    private final Material glass = metal("blue-glass", "254e5b", 80f);
    private final Material glassGlint = matte("glass-reflection", "66858a");
    private final Material lamp = emissive("lamplight", "ffda8b", 0.65f);

    public WorldRenderer() {
        if(!org.lwjgl.opengl.GL.getCapabilities().OpenGL43)
            throw new IllegalStateException("Mariana's spectral water requires OpenGL 4.3 compute shader support.");
        coast = new WaterCoast();
        ocean = new SpectralOcean(coast);
        waterMaterial = new OceanMaterial();
        wake = new WaterWake();
        caustics = new WaterCaustics();
        shoreSim = new ShoreSim(coast, waterMaterial.lace());
        currentEffectsTier = quality.get(com.mariana.model.GameSettings.Key.EFFECTS);
        shoreSim.setQuality(currentEffectsTier);
        if(org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS)<=CloudNoise.UNIT)
            throw new IllegalStateException("Mariana's sky needs more than "+CloudNoise.UNIT+" texture units.");
        cloudNoise = CloudNoise.texture();
        skyShader = shader("sky");
        oceanShader = shader("ocean","#define OPEN_WATER\n#define HULL_MASK\n");
        openOceanShader = shader("ocean","#define OPEN_WATER\n");
        // Only bound while Carlo is under the sea, so normal play never pays for the underside.
        underOceanShader = shader("ocean","#define OPEN_WATER\n#define UNDERWATER\n");
        shoreOceanShader = shader("ocean","#define SHORE_WATER\n");
        shoreHullOceanShader = shader("ocean","#define SHORE_WATER\n#define SHORE_HULL_MASK\n");
        hullWaterShader = shader("hullwater","#define HULL_WATER\n");
        rainShader = shader("rain");
        flows = new WaterFlows();
        skyMesh = new Mesh(true, 4, 6, new VertexAttribute(VertexAttributes.Usage.Position, 2, "a_position"));
        skyMesh.setVertices(new float[]{-1,-1, 1,-1, 1,1, -1,1});
        skyMesh.setIndices(new short[]{0,1,2, 2,3,0});
        oceanMesh = buildOceanMesh();
        shoreOceanMesh = buildShoreOceanMesh();
        horizonMesh = buildHorizonMesh();
        rainMesh = new Mesh(false, WEATHER_SEGMENTS * 6, 0,
                new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                new VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"));

        Random random = new Random(41873);
        for (int i=0; i<rainSeeds.length; i++) rainSeeds[i] = random.nextFloat();

        environment.set(ambient);
        environment.set(fog);
        environment.add(sunlight);
        // The model shader owns depth state, so put the far band on the pass itself.
        bayEnvironment.set(new DepthTestAttribute(GL20.GL_LEQUAL,.99994f,.999995f,true));
        porchLight.set(1f,.65f,.28f,0,3.65f,2.9f,8f);
        environment.add(porchLight);
        var lampPosition=VillageLayout.SHED_LIGHT;
        shedLight.set(1f,.68f,.36f,lampPosition.x(),lampPosition.y(),lampPosition.z(),0);
        environment.add(shedLight);

        boat = instance(keep(BoatAsset.load()));
        for(Material material:boat.materials)boatMaterials.add(material);
        bay=instance(keep(assets.loadPath("models/realistic/islands-sogod-bay.g3db")));
        String bundleOverride=System.getProperty("mariana.villageBundle");
        village=bundleOverride!=null&&!bundleOverride.isBlank()?
            new VillageScene(Gdx.files.absolute(new java.io.File(bundleOverride).getAbsolutePath())):
            new VillageScene(assets);
        for(int level=0;level<3;level++) {
            rods[level]=instance(keep(assets.load("rod-"+level)));
            rodFlex[level]=new RodFlex(rods[level].model);
        }
        for(Fish.Species species:Fish.Species.active()) {
            ModelInstance model=instance(keep(assets.load(RealisticAssets.fishName(species))));
            caughtFish.put(species,model);
            lowFish.put(species,instance(keep(assets.load(RealisticAssets.lowFishName(species)))));
            BoundingBox bounds=model.calculateBoundingBox(new BoundingBox());
            fishSizes.put(species,new FishSize(-bounds.min.z,bounds.getDepth(),bounds.max.y));
        }
        caughtFish.put(Fish.Species.UNIDENTIFIED,instance(caughtFish.get(Fish.Species.TREVALLY).model));
        lowFish.put(Fish.Species.UNIDENTIFIED,instance(lowFish.get(Fish.Species.TREVALLY).model));
        fishSizes.put(Fish.Species.UNIDENTIFIED,fishSizes.get(Fish.Species.TREVALLY));
        // Cut from the deck planks themselves and knocked a little loose, so the misfit gives it away.
        radioHatch=instance(keep(RadioHatchLid.build(boat)));
        for(Material material:radioHatch.materials)boatMaterials.add(material);
        viewmodel=new Viewmodel(instance(keep(assets.load("tool-motion"))));
        hammer=instance(keep(assets.load("hammer")));
        spear=instance(keep(assets.load("spear")));
        shark=instance(keep(assets.load("shark")));
        sharkTail=instance(keep(assets.load("shark-tail")));
        retreatingShark=fadingSharkPart(shark);
        retreatingSharkTail=fadingSharkPart(sharkTail);
        alertSignal = instance(buildAlertSignal());
        bucket = instance(keep(assets.load("bucket")));
        for(Mesh mesh:bucket.model.meshes) {
            int stride=mesh.getVertexSize()/4;
            int uv=mesh.getVertexAttribute(VertexAttributes.Usage.TextureCoordinates).offset/4;
            float[] data=new float[mesh.getNumVertices()*stride];mesh.getVertices(data);
            // Planar base UVs avoid a pinched radial reflection at the fan's centre.
            for(int i=0;i<data.length;i+=stride)if(data[i+1]<-.26f&&Math.abs(data[i+4])>.95f) {
                data[i+uv]=.5f+data[i]/.44f;data[i+uv+1]=.5f+data[i+2]/.44f;
            }
            mesh.setVertices(data);
        }
        catchBucket=new ModelInstance(bucket.model);
        sharkBlood=instance(buildDisc(transparent("shark-blood", "ad1328", .66f)));
        warningRing = instance(buildRing(emissive("warning", "f6bc69", .60f), .80f, .91f));
        Material floodMaterial = transparent("deck-water", "598a96", .2f);
        floodMaterial.set(ColorAttribute.createSpecular(.45f,.60f,.65f,1),FloatAttribute.createShininess(28),
                ColorAttribute.createEmissive(.055f,.15f,.19f,1));
        floodPlane = instance(buildFlood(floodMaterial));

        Shapes lineShapes = new Shapes();
        lineShapes.beam(matte("fishing-line", "dce0c9"),0,-.5f,0,0,.5f,0,.008f,5);
        line = instance(keep(lineShapes.end()));
        Shapes baitShapes=new Shapes();
        baitShapes.beam(metal,0,.025f,0,0,-.020f,0,.004f,5);
        baitShapes.beam(metal,0,-.020f,0,.014f,-.028f,0,.004f,5);
        baitShapes.beam(metal,.014f,-.028f,0,.024f,-.012f,0,.004f,5);
        baitShapes.sphere(orange,0,0,0,.022f,.026f,.042f,6);
        bait=instance(keep(baitShapes.end()));
        Shapes floatShapes = new Shapes();
        floatShapes.sphere(orange,0,.03f,0,.10f,.13f,.10f,8);
        floatShapes.beam(cream,0,.08f,0,0,.31f,0,.014f,5);
        bobber = instance(keep(floatShapes.end()));
        toolIcons=new ToolIcons(rods[0].model,rods[1].model,rods[2].model,bucket.model,hammer.model,spear.model);
    }

    public com.badlogic.gdx.graphics.g2d.TextureRegion toolIcon(int tool,int rodLevel) {
        return toolIcons.get(tool,rodLevel);
    }

    public void resize(int width, int height) {
        this.width = Math.max(1,width);
        this.height = Math.max(1,height);
    }

    public void configure(com.mariana.model.GameSettings next) {
        if(quality.get(com.mariana.model.GameSettings.Key.CAUSTICS)!=next.get(com.mariana.model.GameSettings.Key.CAUSTICS)) {
            caustics.dispose();int level=next.get(com.mariana.model.GameSettings.Key.CAUSTICS);
            caustics=level==2?new WaterCaustics():new WaterCaustics(80,40);
        }
        int nextEffects=next.get(com.mariana.model.GameSettings.Key.EFFECTS);
        if(nextEffects!=currentEffectsTier) {
            currentEffectsTier=nextEffects;
            shoreSim.setQuality(nextEffects);
        }
        village.setLodDistanceScale(next.lodDistanceScale());
        shadows.configure(next.get(com.mariana.model.GameSettings.Key.SHADOWS));
        quality=next;setWaterLod(WaterLod.values()[next.get(com.mariana.model.GameSettings.Key.WATER)]);
        java.util.Set<com.badlogic.gdx.graphics.Texture> textures=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for(Model model:ownedModels)for(Material material:model.materials)for(var attr:material)if(attr instanceof com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute t)textures.add(t.textureDescription.texture);
        for(var texture:textures)texture.setAnisotropicFilter(next.get(com.mariana.model.GameSettings.Key.ANISOTROPY));
        flows.configure(next);
    }
    private boolean celShading = true;
    public void setCelShading(boolean enabled) { celShading=enabled; }
    public boolean celShading() { return celShading; }
    public void render(PerspectiveCamera gameplayCamera, SceneState state, float dt) {
        if(disposed)return;
        boolean capsize=state.endingBeat==com.mariana.model.EndingDirector.Beat.CAPSIZE;
        float wetness=capsize?com.mariana.model.EndingDirector.capsizeWetness(state.endingProgress):0;
        boolean scaled=worldTarget.begin(quality,celShading,wetness>0||state.submersion()>0),rendered=false;
        retroStyle=scaled&&quality.pixelScale()>0 ? (quality.boldPixels()?2:1) : 0;
        try {renderWorld(gameplayCamera,state,dt);rendered=true;}
        finally {if(scaled){if(rendered)worldTarget.end(state.submersion(),wetness,state.endingProgress,quality);else worldTarget.abort();}}
    }
    /**
     * While Carlo hammers a leak or the bow planks, carry the hammer out so its head lands on that spot
     * at every strike of the work loop, then ease it back to his hand. The spot is boat-local.
     */
    private void aimHammer(SceneState state) {
        boolean striking=state.toolTarget&&!state.cinematic&&(state.workAmount>0||state.swingKick>0);
        if(state.toolTarget) {
            hammerTarget.set(state.toolTargetX,state.toolTargetY,state.toolTargetZ).mul(boatTransform);
            hammerAimed=true;
        }
        hammerEngage=HammerStrike.engage(hammerEngage,striking,hammerDt);
        var impact=hammer.getNode("impact");
        if(hammerEngage<=0||!hammerAimed||impact==null)return;
        impact.globalTransform.getTranslation(hammerHead).mul(hammer.transform);
        float phase="hammer-work".equals(viewmodel.clip())?viewmodel.phase():0;
        HammerStrike.offset(hammerOffset,hammerHead.x,hammerHead.y,hammerHead.z,
            hammerTarget.x,hammerTarget.y,hammerTarget.z,phase,hammerEngage);
        hammer.transform.trn(hammerOffset[0],hammerOffset[1],hammerOffset[2]);
    }

    public boolean bucketScoopStarted() { return bucketCycle.scoopStarted(); }
    public boolean bucketPourStarted() { return bucketCycle.pourStarted(); }

    /** Draws the Artifact Carlo is holding up close over the dimmed world frame. */
    public void renderArtifactInspection(com.mariana.model.ArtifactInspection inspection) {
        if (disposed || inspection == null || !inspection.active()) return;
        if (artifactInspector == null) artifactInspector = new ArtifactInspector(assets, bucket.model);
        artifactInspector.style(retroStyle, celShading);
        artifactInspector.render(inspection, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
    }

    private EndingActors endingActors() {
        if (endingActors==null) endingActors=new EndingActors(path -> keep(assets.loadPath(path)));
        return endingActors;
    }

    private AshoreScene shoreStory() {
        if (ashoreScene==null) ashoreScene=new AshoreScene(endingActors(),assets,bucket.model);
        return ashoreScene;
    }

    /** Each step creates GL resources on the render thread. The village itself is already resident. */
    public Iterator<Runnable> prepareReturn(int day, StoryRunner story, boolean landing, boolean withPapa) {
        List<Runnable> steps = new ArrayList<>();
        if (withPapa && augustin == null) steps.add(this::warmAugustin);
        if (landing) {
            if (ashoreScene == null) steps.add(this::shoreStory);
            List<NpcStaging.Pose> cast = new ArrayList<>(NpcStaging.bystanders(day, true));
            NpcStaging.Pose mechanic = NpcStaging.boatMechanic(day, VillageLayout.LANDING);
            if (mechanic != null) cast.add(mechanic);
            cast.addAll(story.landingCast());
            for (NpcStaging.Pose pose : cast) {
                if (endingActors == null || !endingActors.prepared("village", pose))
                    steps.add(() -> endingActors().prepare("village", pose));
            }
        } else if (day == 5 && endingActors == null) {
            steps.add(this::endingActors);
        }
        return steps.iterator();
    }

    static boolean showsViewmodel(SceneState state, boolean firstPerson) {
        return firstPerson && !state.cinematic && !state.shore && state.endingBeat == null
            && (state.ashore == null || !state.ashore.filming()) && state.braceAmount < .5f;
    }
    private void renderWorld(PerspectiveCamera gameplayCamera, SceneState state, float dt) {
        if (disposed) return;
        if (state.indoors || state.ashore!=null && state.ashore.filming()) {
            seaShadowPending=false;
            houseInterior=true;
            try { shoreStory().interior(batch,gameplayCamera,state,dt,village); }
            finally { houseInterior=false; }
            worldTarget.outline(gameplayCamera,0f,false);
            return;
        }
        typhoonFog=MathUtils.clamp(state.fogAmount,0,1);
        currentShore=state.shore;
        coast.nearShore=state.shore;
        boolean idleAshore=state.shore&&state.travelWake==0f;
        float storm = MathUtils.clamp(Math.max(state.storm,state.rain*.65f),0,1);
        skinnedWeather=state.rain>.03f||state.wind>.03f||state.storm>.7f;
        float targetRoughness = MathUtils.clamp(Math.max(storm,Math.max(state.balanceSide!=0?1f:0f,state.waveImpact)),0,1);
        float seaDt = MathUtils.clamp(state.time-previousSeaTime,0,.1f);
        previousSeaTime = state.time;
        // Arriving ashore starts the village sea at its settled state instead of easing out of the open-sea weather.
        if(seaRoughness<0||state.shore&&!wasShore)seaRoughness=targetRoughness;
        seaRoughness = MathUtils.lerp(seaRoughness,targetRoughness,1-(float)Math.exp(-seaDt*.65f));
        coast.advanceSurf(seaDt,seaRoughness);
        ocean.update(state.time,seaDt,seaRoughness);
        if(state.shore) {
            if(!wasShore) {
                shoreSim.warmStart(state.time,seaRoughness);
                wasShore=true;
            }
            shoreSim.update(seaDt,state.time,seaRoughness);
        } else if(wasShore) {
            wasShore=false;
        }
        if(state.capsizeMotion!=null) {
            waterAge=state.capsizeMotion.crestAge();
            waterActive=state.capsizeMotion.crestStrength();
            waterPortMask=0;
            waterCrestCount=1;
        } else {
            if(state.balanceSide!=0){waterAge=state.waveAge;waterPortMask=state.wavePortMask;}
            else waterAge+=seaDt;
            waterActive=MathUtils.lerp(waterActive,state.balanceSide!=0?1:0,1-(float)Math.exp(-seaDt*2));
            waterCrestCount=state.waveCrestCount;
        }
        if(!idleAshore) {
            float hullAverage=(ocean.height(-4,0)+ocean.height(4,0)+ocean.height(0,6.5f)+ocean.height(0,-6.5f))*.25f;
            wake.update(state,seaDt,ocean.height(0,0)-hullAverage);
        }
        float heelTarget = -MathUtils.clamp(state.boatTilt,-1,1)*WaveHazard.CAPSIZE_DEGREES;
        // The player's weight lowers that rail, but the hull follows more slowly than the player.
        if (state.braceAmount>0) heelTarget -= state.counterbalanceLean*.30f;
        float heelRate = state.balanceSide!=0 ? 2.8f : 7f;
        boatHeel = MathUtils.lerp(boatHeel,heelTarget,1-(float)Math.exp(-seaDt*heelRate));
        updateBoatPresentation(gameplayCamera,state,seaDt);
        inverseBoatTransform.set(boatTransform).inv();
        float[] boatMatrix=boatTransform.val;
        hullWaterMotion.advance(seaDt,boatMatrix[Matrix4.M10]/Math.max(.1f,boatMatrix[Matrix4.M11]),
                boatMatrix[Matrix4.M12]/Math.max(.1f,boatMatrix[Matrix4.M11]));
        hullRipples.advance(seaDt,state.flood);
        boolean strokeWasRunning=bucketCycle.running();
        if(state.cinematic||!"BUCKET".equals(state.equippedTool)||state.braceAmount>0)bucketCycle.reset();
        else bucketCycle.advance(seaDt,state.bailing);
        state.bucketCycling=bucketCycle.running();
        if(state.bucketCycling&&(!strokeWasRunning||bucketCycle.scoopStarted())) {
            // Each stroke keeps the rail, side and direction it started from, even if Carlo steps away mid-throw.
            strokeX=state.playerX;strokeZ=state.playerZ;strokeSide=state.playerX<0?-1:1;
            float reachAft=strokeZ+BucketCycle.STROKE_LENGTH;
            strokeAlong=state.bailAft&&reachAft<BoatDeck.ENGINE_Z-BoatDeck.ENGINE_HALF_Z?1:-1; // aft strokes stay clear of the engine
        }
        hammerDt=seaDt;
        float pull=state.fishOnLine?MathUtils.clamp(state.lineTension,0,1):state.bite?.18f:0;
        float landing=MathUtils.sin(MathUtils.clamp(state.reelKick,0,1)*MathUtils.PI);
        rodTension=MathUtils.lerp(rodTension,Math.max(pull,landing*.85f),1-(float)Math.exp(-seaDt*12f));
        rodBend=rodTension*.70f;
        rodSway=rodTension*MathUtils.sin(state.time*8.6f)*.045f;
        RodFlex flex=rodFlex[MathUtils.clamp(state.rodLevel,0,2)];
        flex.apply(rodBend,rodSway);
        PerspectiveCamera camera = renderCamera;
        viewmodel.update(camera,state,seaDt,bucketCycle.phase(),boatTransform);
        viewmodel.obstruction(WeatherSurfaces.firstHit(castObstacles,camera.position,
                new Vector3(camera.position).mulAdd(camera.direction,.85f),.07f,null));
        ModelInstance rod=rods[MathUtils.clamp(state.rodLevel,0,2)];
        boolean firstPerson=freeCamera==null||!freeCamera.enabled();
        boolean freeHands=showsViewmodel(state,firstPerson);
        boolean showBucket=freeHands&&"BUCKET".equals(viewmodel.tool());
        boolean showSpear=freeHands&&"SPEAR".equals(viewmodel.tool());
        boolean showHammer=freeHands&&"HAMMER".equals(viewmodel.tool());
        boolean showRod=freeHands&&state.rodVisible&&"ROD".equals(viewmodel.tool());
        boolean bucketAction=showBucket&&state.bucketCycling;
        if(showBucket) {
            viewmodel.place(bucket);
            if(bucketAction) {
                float phase=bucketCycle.phase();
                float side=strokeSide;
                // One boat-relative grip path owns the action, including clearance and the return.
                float gripX=BucketCycle.gripX(phase,MathUtils.clamp(strokeX+side*.12f,-.42f,.42f),side);
                float scoopY=BucketCycle.scoopY(FloodSurface.height(state.flood,state.time,0,strokeX,strokeZ));
                bucket.transform.set(boatTransform).translate(gripX,BucketCycle.gripY(phase,scoopY),BucketCycle.gripZ(phase,strokeZ,strokeAlong))
                    .rotate(Vector3.Y,-side*90).translate(-.025f,-.584f,0);
                bucket.getNode("body").rotation.set(Vector3.X,-BucketCycle.tilt(phase));
                bucket.calculateTransforms();
            } else {bucket.getNode("body").rotation.idt();bucket.calculateTransforms();}
        }
        float progress = MathUtils.clamp(state.dayProgress,0,1);
        float flash = MathUtils.clamp(state.lightning,0,1);
        float heat = presentationHeat(state)*(1-storm*.70f);
        float sunAngle=.055f+progress*(MathUtils.PI-.11f);
        sunDirection.set(MathUtils.cos(sunAngle),MathUtils.sin(sunAngle),-.35f).nor();
        float daylight=.40f+.60f*MathUtils.sin(sunAngle);
        SkyLight.irradiance(sunDirection,storm,typhoonFog,presentationHeat(state),state.time,skyLight);
        float solarFade=MathUtils.clamp((sunDirection.y-.08f)/.57f,0,1);
        float warmth=1-solarFade*solarFade*(3-2*solarFade);
        ambient.color.set(.53f-storm*.30f+flash*.25f+heat*.07f,.58f-storm*.31f+flash*.25f+heat*.025f,.58f-storm*.25f+flash*.25f-heat*.035f,1);
        // Ashore the light and shadow rise to a readable angle on the same azimuth; the sky, water
        // and colour keep the real sun. Off keeps today's light exactly.
        lightDirection.set(sunDirection);
        boolean shoreLift=state.shore&&shadows.active();
        if(shoreLift) {
            float horizontal=(float)Math.sqrt(sunDirection.x*sunDirection.x+sunDirection.z*sunDirection.z);
            float elevation=Math.max(MathUtils.atan2(sunDirection.y,horizontal),ASHORE_LIGHT_DEGREES*MathUtils.degreesToRadians);
            float scale=MathUtils.cos(elevation)/Math.max(horizontal,1e-6f);
            lightDirection.set(sunDirection.x*scale,MathUtils.sin(elevation),sunDirection.z*scale).nor();
        }
        sunlight.set(1.02f-storm*.84f+flash*.55f+heat*.10f,.88f-storm*.66f+flash*.58f+heat*.035f,.66f-storm*.37f+flash*.65f-heat*.06f,
                -lightDirection.x,-lightDirection.y,-lightDirection.z);
        ambient.color.mul(daylight,daylight,daylight,1);
        float sunWarmth=shoreLift?warmth*ASHORE_SUN_WARMTH:warmth;
        sunlight.color.mul(1,.94f-sunWarmth*.18f,.92f-sunWarmth*.30f,1);
        sunlight.color.mul(daylight,daylight,daylight,1);
        // Shadows only read if the light they remove is strong; sky and water keep the real sun.
        if(shoreLift)sunlight.color.mul(ASHORE_SUN_GAIN,ASHORE_SUN_GAIN,ASHORE_SUN_GAIN,1);
        porchLight.intensity=.65f+storm*2.25f+warmth*.75f;
        shedLight.intensity=state.shore?13f:0;
        if(state.shore) {
            // The sky still sets dusk and storm color. Diffuse fill keeps unlit paths readable.
            ambient.color.add(.13f,.14f,.16f,0);
        }
        fog.color.set(.75f-storm*.41f,.79f-storm*.37f,.74f-storm*.28f,1);
        fog.color.lerp(new Color(.98f,.59f,.33f,1),warmth*(1-storm)*.45f);
        fog.color.lerp(new Color(.43f,.51f,.53f,1),typhoonFog);
        // The Morning before dawn: a dark blue sky and dim, cool light, easing to exactly this 05:00 light at zero.
        float predawn=MathUtils.clamp(state.predawn,0,1);
        if(predawn>0) {
            ambient.color.mul(1-predawn*.62f,1-predawn*.58f,1-predawn*.42f,1);
            sunlight.color.mul(1-predawn*.85f,1-predawn*.84f,1-predawn*.76f,1);
            skyLight.scl(1-predawn*.75f);
            fog.color.lerp(PREDAWN_FOG,predawn*.85f);
        }
        // Carlo's eyes under the sea: one light and haze for the sky, the surface, every asset and the lens.
        eyeDepth=-1;underAmount=0;
        if(state.submersion()>0&&!state.shore) {
            underwater.update(sunDirection,storm,typhoonFog,predawn);
            eyeDepth=seaHeight(camera.position.x,camera.position.z,state.time)-camera.position.y;
            underAmount=MathUtils.clamp(eyeDepth/.10f+.5f,0,1);
            Vector3 deep=underwater.deep,haze=underwater.haze;
            underFog.set(MathUtils.lerp(deep.x,haze.x,.48f),MathUtils.lerp(deep.y,haze.y,.48f),MathUtils.lerp(deep.z,haze.z,.48f),1);
            fog.color.lerp(underFog,underAmount);
        }
        if(storm<.995f&&quality.get(com.mariana.model.GameSettings.Key.CAUSTICS)>0) {
            int causticCadence=idleAshore?4:(quality.get(com.mariana.model.GameSettings.Key.CAUSTICS)==2?1:2);
            if(causticFrame++%causticCadence==0)caustics.update(ocean,sunDirection);
        }

        // WorldTarget established the actual bound target's physical pixel viewport.
        Gdx.gl.glClearColor(.31f,.41f,.46f,1);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT|GL20.GL_STENCIL_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);

        if(state.shore) {
            village.ride((x,z)->seaHeight(x,z,state.time));
            drawShoreShadow(state);
        }
        // From under the sea the surface hides the distant bay and islands.
        if(underAmount<1)drawBay(camera,state,storm);
        weatherObstacles.clear();
        seaShadowPending=!state.shore&&shadows.active();
        batch.begin(camera);
        // The boat source's +Z bow faces -Z in the scene; the 180 turn is shared by every on-boat object.
        boat.transform.set(boatTransform).rotate(Vector3.Y,180);
        renderSurface(boat);
        if(state.shore) {
            village.render(batch,environment,camera,lodPosition);
            collectSurface(village.instance());
            // The family home stands every day; the endings keep their own staging.
            if(state.endingBeat==null)shoreStory().village(batch,environment,state,dt);
        }
        drawCatchBucket(state);
        drawGear(state,seaDt);
        if(state.endingBeat!=null)endingActors().draw(batch,environment,state,boatTransform,dt);
        if(state.radioHatch&&!state.shore)renderOnBoat(radioHatch);
        drawAugustin(state,seaDt);
        castObstacles.clear();castObstacles.addAll(weatherObstacles);
        drawFish(state);
        drawBirds(state);
        drawLeaks(state);
        drawSharks(state);
        // Bailing is a world-space action: retain boat/bucket depth for liquid occlusion.
        if(bucketAction)batch.render(bucket,environment);
        if (state.flood > .0001f) {
            float flooding = MathUtils.clamp(state.flood,0,1);

            for(Mesh mesh:floodPlane.model.meshes) {
                float[] vertices=floodVertices.computeIfAbsent(mesh,m->{float[] v=new float[m.getNumVertices()*m.getVertexSize()/4];m.getVertices(v);return v;});
                float[] original=floodOriginalVertices.computeIfAbsent(mesh,m->vertices.clone());
                int stride=mesh.getVertexSize()/4;
                for(int i=0;i<vertices.length;i+=stride) {
                    float radius=FloodSurface.poolRadius(flooding);
                    float z=1.4f+(original[i+2]-1.4f)*radius;
                    vertices[i+2]=z;
                    float end=(original[i+2]-.25f)/4.25f;
                    float round=(float)Math.sqrt(Math.max(.0004f,1-end*end));
                    float section=MathUtils.lerp(round,1,MathUtils.clamp(flooding*2,0,1));
                    vertices[i]=original[i]*FloodSurface.halfWidth(z,flooding)*radius*section;
                    float slosh=hullWaterMotion.slopeX()*vertices[i]+hullWaterMotion.slopeZ()*(z-1.4f);
                    slosh=MathUtils.clamp(slosh,-.025f,.025f)*Math.min(1,flooding*12);
                    float disturbance=hullRipples.height(vertices[i],z);
                    vertices[i+1]=Math.max(.7001f,FloodSurface.height(flooding,state.time,0,vertices[i],z)+slosh+disturbance);
                    float dx=(hullRipples.height(vertices[i]+.025f,z)-hullRipples.height(vertices[i]-.025f,z))/.05f;
                    float dz=(hullRipples.height(vertices[i],z+.025f)-hullRipples.height(vertices[i],z-.025f))/.05f;
                    temporary.set(-dx-hullWaterMotion.slopeX(),1,-dz-hullWaterMotion.slopeZ()).nor();
                    vertices[i+3]=temporary.x;vertices[i+4]=temporary.y;vertices[i+5]=temporary.z;
                }
                mesh.setVertices(vertices);
            }
            for(Node node:floodPlane.nodes)invalidateSurfaces(node);

        }

        if (!state.cinematic && showRod) {
            viewmodel.place(rod);
            rodTransform.set(rod.transform);
            rodTip.set(.10f+rodSway,.65f-rodBend,-1.97f).mul(rodTransform);
            if(state.fishing)drawFishingLine(state);
            else if(state.catchAmount>SceneState.CATCH_DISPLAY_START) {
                lineStart.set(rodTip);fishPickupPose.getTranslation(lineEnd);
                if(placeBeam(line,lineStart,lineEnd))renderSurface(line);
            }
        }
        batch.end();
        drawSky(camera,state,storm);
        // Fading sharks blend without writing depth, so they go over the sky, not under it.
        if(!state.sharkStrikes.isEmpty()) {
            batch.begin(camera);
            drawRetreatingSharks(state);
            batch.end();
        }

        worldTarget.occlude(camera);
        float worldFogDensity=1.1881f/(camera.far*camera.far)+typhoonFog*typhoonFog*.006f;
        if(underAmount>0)worldFogDensity=MathUtils.lerp(worldFogDensity,underFogDensity(),underAmount);
        worldTarget.outline(camera,worldFogDensity,false);

        flows.prepare(state,seaDt,bucketCycle.phase(),showBucket,bucket,boatTransform,hullWaterMotion,hullRipples,
            weatherObstacles,(x,z)->seaHeight(x,z,state.time),wake,camera);

        // The water sees the opaque hull / islands through depth and color, before weather and held tools.
        fishingSplashes.update(state);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        // Extend only the sea to its horizon, retaining the gameplay/opaque camera's far plane.
        org.lwjgl.opengl.GL32.glEnable(org.lwjgl.opengl.GL32.GL_DEPTH_CLAMP);
        if(state.shore) {
            boolean boatAtMooring=Math.abs(state.boatX-VillageLayout.MOORING.x())<=3f
                &&Math.abs(state.boatZ-VillageLayout.MOORING.z())<=3f;
            shoreHullOceanShader.bind();
            waterMaterial.capture(shoreHullOceanShader);
            configureOcean(shoreHullOceanShader,camera,state,storm);
            if(boatAtMooring) {
                if(shoreHullCount>0)shoreOceanMesh.render(shoreHullOceanShader,GL20.GL_TRIANGLES,shoreHullStart,shoreHullCount);
                if(shoreSurfCount>0) {
                    shoreOceanShader.bind();waterMaterial.bindScene(shoreOceanShader);
                    configureOcean(shoreOceanShader,camera,state,storm);
                    shoreOceanMesh.render(shoreOceanShader,GL20.GL_TRIANGLES,shoreSurfStart,shoreSurfCount);
                }
            } else if(shoreHullCount+shoreSurfCount>0) {
                shoreOceanMesh.render(shoreHullOceanShader,GL20.GL_TRIANGLES,shoreHullStart,shoreHullCount+shoreSurfCount);
            }
            ShaderProgram outerShader=boatAtMooring?openOceanShader:oceanShader;
            outerShader.bind();waterMaterial.bindScene(outerShader);
            configureOcean(outerShader,camera,state,storm);
            if(shoreOuterCount>0)shoreOceanMesh.render(outerShader,GL20.GL_TRIANGLES,shoreOuterStart,shoreOuterCount);
            horizonMesh.render(outerShader,GL20.GL_TRIANGLES);
        } else {
            // The cut-out describes an upright cockpit. An inverted boat keeps the sea outside its shell.
            ShaderProgram nearOcean=state.submersion()>0?underOceanShader
                :state.endingRoll>90||Math.abs(state.deathRoll)>70?openOceanShader:oceanShader;
            nearOcean.bind();
            waterMaterial.capture(nearOcean);
            configureOcean(nearOcean,camera,state,storm);
            // The hull cut-out's discard disables early depth testing for the whole draw. At sea, only the
            // quads near the hull can reach it, so the rest of the sea draws with an identical shader without it.
            float boatOffset=Math.max(Math.abs(boatTransform.val[Matrix4.M03]),Math.abs(boatTransform.val[Matrix4.M23]));
            boolean split=nearOcean==oceanShader&&boatOffset+HULL_REACH+ocean.maximumDrift<HULL_BLOCK;
            oceanMesh.render(nearOcean,GL20.GL_TRIANGLES,0,split?hullBlockIndices:oceanMesh.getNumIndices());
            ShaderProgram open=nearOcean;
            if(split) {
                open=openOceanShader;open.bind();waterMaterial.bindScene(open);configureOcean(open,camera,state,storm);
                oceanMesh.render(open,GL20.GL_TRIANGLES,hullBlockIndices,oceanMesh.getNumIndices()-hullBlockIndices);
            }
            horizonMesh.render(open,GL20.GL_TRIANGLES);
        }
        org.lwjgl.opengl.GL32.glDisable(org.lwjgl.opengl.GL32.GL_DEPTH_CLAMP);
        if(state.submersion()>0)worldTarget.underwater(underAmount,underwater,camera,camera.position.y+eyeDepth,waterMaterial.depthTexture(),state.time);
        // A sunk cockpit is full: there is no inner water surface to see from below.
        if(state.flood>.0001f&&underAmount<1) {
            // Resolve the opaque scene plus exterior sea: interior refraction must see the floor,
            // but must never sample the hull-water surface that is currently being drawn.
            hullWaterShader.bind();
            waterMaterial.capture(hullWaterShader);
            hullWaterShader.setUniformMatrix("u_projectionView",camera.combined);
            hullWaterShader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
            hullWaterShader.setUniformMatrix("u_hullTransform",boatTransform);
            common(hullWaterShader,camera,state,storm);
            flows.bindImpacts(hullWaterShader,true);
            ocean.bindDerivatives(hullWaterShader);wake.bind(hullWaterShader);caustics.bind(hullWaterShader);coast.bind(hullWaterShader);
            hullWaterShader.setUniformf("u_roughness",seaRoughness);
            hullWaterShader.setUniformf("u_windSpeed",OceanSpectrum.wind(seaRoughness));
            hullWaterShader.setUniformi("u_hull",1);
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
            for(Mesh mesh:floodPlane.model.meshes)mesh.render(hullWaterShader,GL20.GL_TRIANGLES);
        }
        if(bucketAction) {
            hullWaterShader.bind();waterMaterial.capture(hullWaterShader);
            hullWaterShader.setUniformMatrix("u_projectionView",camera.combined);
            hullWaterShader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
            hullWaterShader.setUniformMatrix("u_hullTransform",localTransform.idt());
            common(hullWaterShader,camera,state,storm);
            ocean.bindDerivatives(hullWaterShader);caustics.bind(hullWaterShader);coast.bind(hullWaterShader);
            hullWaterShader.setUniformf("u_roughness",seaRoughness);
            hullWaterShader.setUniformf("u_windSpeed",OceanSpectrum.wind(seaRoughness));
            hullWaterShader.setUniformi("u_hull",1);hullWaterShader.setUniformi("u_flowCount",0);
            flows.drawBucket(hullWaterShader);
        }
        flows.draw(camera,state,sunDirection,waterMaterial);
        if (!state.cinematic && !state.sharkStrikes.isEmpty()) {
            batch.begin(camera);
            drawRetreatingSharks(state);
            drawSharkBlood(state);
            batch.end();
        }

        List<ModelInstance> foreground=new ArrayList<>();
        if (freeHands && (showRod || showBucket || showHammer || showSpear
                || state.workAmount>0 || state.catchAmount>0)) {

            if(showBucket&&!bucketAction) {
                foreground.add(bucket);
            } else if (showHammer) {
                viewmodel.place(hammer);
                aimHammer(state);
                foreground.add(hammer);
            } else if (showSpear) {
                viewmodel.place(spear);
                foreground.add(spear);
            } else if(showRod)foreground.add(rod);
            if(!state.cinematic&&state.catchAmount>0&&state.catchAmount<=SceneState.CATCH_DISPLAY_START&&!state.fishing) {
                ModelInstance fish=caughtFish.get(state.catchSpecies);
                fish.transform.set(fishPickupPose);
                foreground.add(fish);
            }

        }
        for (ModelInstance object:foreground) {
            if(object==rod) {
                // The rod only enters the rain index, whose sweeps need the hit time without a normal.
                flex.refitWeather();
                collectSurface(rod,flex);
            } else collectSurface(object);
        }
        if(bucketAction)collectSurface(bucket);
        weatherIndex=new WeatherSurfaces.Index(weatherObstacles);
        if (state.rain>.03f) drawRain(camera,state,state.rain);
        if (!foreground.isEmpty()) {
            // Keep the existing comfortable held-tool depth layer after weather collision collection.
            Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
            batch.begin(camera);
            for (ModelInstance object:foreground) batch.render(object,environment);
            batch.end();
            worldTarget.outline(camera,0f,true);
        }
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        if(debugEnabled) {
            List<Float> matrix=new ArrayList<>(16);
            for(float value:boatTransform.val) matrix.add(value);
            diagnostics=new Diagnostics(++debugFrame,state.time,List.copyOf(matrix),List.of(
                new WaterSample("left",-4,0,sampleLeft), new WaterSample("right",4,0,sampleRight),
                new WaterSample("stern",0,6.5f,sampleStern), new WaterSample("bow",0,-6.5f,sampleBow),
                new WaterSample("center",0,0,sampleCenter)),vector(renderCamera.position),
                vector(renderCamera.direction),lastCastClear,lastCastOrigin,lastCastDirection,lastCastEnd);
            if(debugSpatial||debugWater||debugFishing) {
                if(debugOverlay==null)debugOverlay=new DebugWorldOverlay();
                debugOverlay.draw(renderCamera,boatTransform,state,diagnostics,debugSpatial,debugWater,debugFishing);
            }
        }
    }

    /**
     * The sky goes after the opaque world: on the far plane with LEQUAL and no depth write, early depth
     * testing skips every pixel the boat, bay, village or a character already covers.
     */
    private void drawSky(PerspectiveCamera camera, SceneState state, float storm) {
        org.lwjgl.opengl.GL11.glDepthRange(0,1);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        Gdx.gl.glDepthMask(false);
        Gdx.gl.glDisable(GL20.GL_BLEND);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        skyShader.bind();
        skyShader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
        skyShader.setUniformf("u_stormBolt",state.stormBolt?1f:0f);
        skyShader.setUniformf("u_boltSeed",state.boltSeed%64);
        skyShader.setUniformf("u_submersion",underAmount);
        common(skyShader,camera,state,storm);
        skyMesh.render(skyShader,GL20.GL_TRIANGLES);
        Gdx.gl.glDepthMask(true);
    }

    private void configureOcean(ShaderProgram shader, PerspectiveCamera camera, SceneState state, float storm) {
        shader.setUniformMatrix("u_projectionView",camera.combined);
        shader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
        common(shader,camera,state,storm);
        fishingSplashes.bind(shader);
        flows.bindImpacts(shader,false);
        ocean.bind(shader);
        wake.bind(shader);
        caustics.bind(shader);
        coast.bind(shader);
        shader.setUniformf("u_lodPosition",lodPosition);
        shader.setUniformf("u_waterLod",WaterLod.NEAR*quality.lodDistanceScale(),WaterLod.FAR*quality.lodDistanceScale());
        shader.setUniformf("u_roughness",seaRoughness);
        shader.setUniformf("u_windSpeed",OceanSpectrum.wind(seaRoughness));
        shader.setUniformf("u_wave",waterAge,waterActive,WaveHazard.FIRST_IMPACT,WaveHazard.IMPACT_SPACING);
        shader.setUniformi("u_wavePattern",waterPortMask,waterCrestCount);
        shader.setUniformi("u_hull",0);
        shader.setUniformf("u_travelWake",state.travelWake);
        shader.setUniformf("u_capsize",MathUtils.clamp((state.endingRoll-70)/65,0,1));
        if(shader.hasUniform("u_eyeDepth"))shader.setUniformf("u_eyeDepth",eyeDepth);
        if(shader.hasUniform("u_hullTransform"))shader.setUniformMatrix("u_hullTransform",boatTransform);
        if(shader.hasUniform("u_inverseHullTransform"))shader.setUniformMatrix("u_inverseHullTransform",inverseBoatTransform.set(boatTransform).inv());
    }

    private float seaHeight(float x, float z, float time) {
        return ocean.height(x,z)+wake.height(x,z)+(waterActive>.0001f?WaterHazard.height(x,z,waterAge,waterPortMask,waterCrestCount)*waterActive:0);
    }

    private void updateBoatPresentation(PerspectiveCamera source, SceneState state, float dt) {
        // Broad same-frame samples follow the swell without reacting to every short ripple.
        // Only this render camera moves: input, range checks, collision and saves use source.
        float t = state.time;
        float sin=MathUtils.sinDeg(state.boatYaw), cos=MathUtils.cosDeg(state.boatYaw);
        float x=state.boatX, z=state.boatZ;
        float left=seaHeight(x-4*cos,z+4*sin,t), right=seaHeight(x+4*cos,z-4*sin,t);
        float stern=seaHeight(x+6.5f*sin,z+6.5f*cos,t), bow=seaHeight(x-6.5f*sin,z-6.5f*cos,t);
        if(debugEnabled) {
            sampleLeft=left; sampleRight=right; sampleStern=stern; sampleBow=bow;
            sampleCenter=seaHeight(0,0,t);
        }
        float heave=(left+right+stern+bow)*.25f+.13f;
        float roll=MathUtils.atan2(right-left,8)*MathUtils.radiansToDegrees;
        float pitch=-MathUtils.atan2(stern-bow,13)*MathUtils.radiansToDegrees;
        roll=MathUtils.clamp(roll,-10,10);
        pitch=MathUtils.clamp(pitch,-6,6);
        // Steady camera suppresses ambient rocking and keeps the horizon level; hazard banking remains visible.
        boolean deckView=!state.cinematic||state.deckCamera;
        float motion=state.steadyCamera&&deckView?0:1;
        // Imported floats span y=.13..67: their .40 centre is the model's physical waterline.
        // Shift the complete presentation (including feet/props), retaining deck-local domain coordinates.
        if(state.shore&&state.travelWake==0)motion*=.2f;
        float heel = boatHeel;
        if(state.shore&&state.endingBeat!=null) {
            // The landed bangka keeps the docked pose through the final walk ashore.
            motion = heel = 0;
        }
        poseBoat(boatTransform,state,heave*motion,roll*motion,pitch*motion,state.deathPose?state.deathRoll:heel);
        renderCamera.fieldOfView=source.fieldOfView;
        renderCamera.viewportWidth=source.viewportWidth;
        renderCamera.viewportHeight=source.viewportHeight;
        renderCamera.near=source.near;
        renderCamera.far=source.far;
        renderCamera.position.set(source.position);
        renderCamera.direction.set(source.direction);
        renderCamera.up.set(source.up);
        steadyView=state.steadyCamera;
        balanceView=state.braceAmount>0&&!state.cinematic;
        if(deckView) {
            worldEye(source,renderCamera.position);
            if(balanceView) {
                renderCamera.up.rotate(renderCamera.direction,state.counterbalanceLean);
            } else {
                worldViewDirection(source,renderCamera.direction);
                if(!steadyView)renderCamera.up.rot(boatTransform).nor();
            }
        }
        if(state.catchAmount>0&&!state.fishing) {
            float age=(1-state.catchAmount)*SceneState.CATCH_SECONDS;
            float travel=FishingMotion.ease(age/SceneState.CATCH_REEL_SECONDS);
            float lift=MathUtils.sin(MathUtils.clamp((1-state.catchAmount)*3f,0,1)*MathUtils.PI)*.22f;
            fishPickupPose.setToLookAt(renderCamera.direction,renderCamera.up).inv().trn(renderCamera.position)
                .translate(-.22f,-.18f+lift,-1.05f)
                .rotate(Vector3.Y,90+MathUtils.sin(state.time*15f)*12f)
                .rotate(Vector3.Z,MathUtils.sin(state.time*19f)*9f);
            fishPickupPose.getTranslation(temporary);
            FishingMotion.landing(state.catchX,state.catchY,state.catchZ,temporary,age,fishBody);
            fishPickupPose.setTranslation(fishBody).scale(MathUtils.lerp(SWIMMING_FISH_SCALE,1,travel),
                MathUtils.lerp(SWIMMING_FISH_SCALE,1,travel),MathUtils.lerp(SWIMMING_FISH_SCALE,1,travel));
        if(!steadyView&&!balanceView&&state.strafeRoll!=0) {
            renderCamera.up.rotate(renderCamera.direction,state.strafeRoll);
        }
        }
        lodPosition.set(renderCamera.position);
        if(freeCamera!=null&&freeCamera.enabled()){renderCamera.position.set(freeCamera.position);renderCamera.direction.set(freeCamera.direction);renderCamera.up.set(Vector3.Y);}
        else {
            if (state.capsizeMotion == null && (state.aboardFilm || state.endingBeat != null && state.endingAboard)) {
                renderCamera.position.sub(state.boatX,BoatDeck.DRAFT,state.boatZ)
                    .rotate(Vector3.Y,-state.boatYaw).mul(boatTransform);
                if (!steadyView) {
                    renderCamera.direction.rotate(Vector3.Y,-state.boatYaw).rot(boatTransform).nor();
                    renderCamera.up.rotate(Vector3.Y,-state.boatYaw).rot(boatTransform).nor();
                }
            }
            if (!deckView && (!state.shore || renderCamera.position.x > VillageLayout.shoreX(renderCamera.position.z))) {
                floatFilmCamera(renderCamera,state,boatTransform,(wx,wz) -> seaHeight(wx,wz,t));
            }
            lodPosition.set(renderCamera.position);
        }
        if(state.deathPose) {
            float waterY=seaHeight(renderCamera.position.x,renderCamera.position.z,t);
            // Only a sinking or rolled-over boat puts Carlo in the sea; a collapse stays inside the dry hull.
            boolean overboard=state.deathSink>0||Math.abs(state.deathRoll)>45;
            state.deathSubmersion=overboard?MathUtils.clamp((waterY+.10f-renderCamera.position.y)/.28f,0,1):0;
        }
        renderCamera.update();
        porchLight.position.set(0,3.65f,2.9f).mul(boatTransform);
    }

    static void poseBoat(Matrix4 boatTransform, SceneState state, float heave, float roll, float pitch, float heel) {
        float draft = BoatDeck.DRAFT - BoatDeck.floodDraft(state.flood) - state.deathSink;
        // As the flooded cockpit turns under, the bottom becomes the new buoyant surface.
        draft += 1.31f*state.endingRoll/178;
        var beat = state.endingBeat;
        boolean capsize = beat == com.mariana.model.EndingDirector.Beat.CAPSIZE;
        boatTransform.idt().translate(state.boatX,draft+heave,state.boatZ).rotate(Vector3.Y,state.boatYaw);
        if (state.capsizeMotion != null) {
            // Roll around the port bilge so the hull turns over in the sea, then restore the prayer placement under black.
            float angle = state.endingRoll;
            float settle = capsize ? 1-HomecomingDirector.ease((state.endingProgress-.98f)/.02f) : 1;
            float sinRoll = MathUtils.sinDeg(angle), cosRoll = MathUtils.cosDeg(angle);
            float pivotX = CapsizeMotion.PIVOT_X, pivotY = CapsizeMotion.PIVOT_Y;
            boatTransform.translate(settle*(pivotX*(1-cosRoll)+pivotY*sinRoll),
                settle*(pivotY*(1-cosRoll)-pivotX*sinRoll-1.31f*angle/178),0);
        }
        float swellDamp = state.capsizeMotion != null ? 1-HomecomingDirector.ease(state.endingRoll/45f) : 1;
        boatTransform.rotate(Vector3.Z,state.endingRoll+MathUtils.clamp(roll*swellDamp*(state.balanceSide!=0?0:1-Math.abs(state.boatTilt))+heel,-WaveHazard.CAPSIZE_DEGREES,WaveHazard.CAPSIZE_DEGREES)).rotate(Vector3.X,pitch*swellDamp);
    }

    static void floatFilmCamera(PerspectiveCamera camera, SceneState state, Matrix4 boatTransform,
                                WaterFlows.Surface surface) {
        var beat = state.endingBeat;
        float submerged = state.submersion();
        if (state.capsizeMotion != null) {
            var motion = state.capsizeMotion;
            var eye = camera.position.set(motion.x(),motion.footY()+motion.eyeHeight(),motion.z()).mul(boatTransform);
            float waterY = surface.height(eye.x,eye.z);
            float dryY = Math.max(eye.y,waterY+.18f);
            float wetY = Math.min(eye.y,waterY-.58f);
            eye.y = MathUtils.lerp(dryY,wetY,submerged);
            return;
        }
        if (beat == com.mariana.model.EndingDirector.Beat.PRAYER || beat == com.mariana.model.EndingDirector.Beat.CLIMB
                || beat == com.mariana.model.EndingDirector.Beat.FADE && !state.shore)
            camera.position.y += boatTransform.val[Matrix4.M13] - .78f;
        camera.position.y = HomecomingDirector.waterEyeY(camera,surface,submerged);
    }

    private Vector3 worldEye(PerspectiveCamera source,Vector3 out) {
        if(!steadyView)return out.set(source.position).mul(boatTransform);
        out.set(source.position.x,BoatDeck.FLOOR_Y,source.position.z).mul(boatTransform);
        return out.add(0,source.position.y-BoatDeck.FLOOR_Y,0);
    }

    /** Convert deck-local mouse look to the world-space direction actually rendered. */
    public Vector3 worldViewDirection(PerspectiveCamera source,Vector3 out) {
        if (balanceView) return out.set(source.direction);
        out.set(source.direction);
        return steadyView?out:out.rot(boatTransform).nor();
    }

    private final List<WeatherSurfaces.Placed> castObstacles=new java.util.ArrayList<>();
    /** The first water intersection must be unobstructed by measured boat/prop triangles. */
    public boolean clearCastAim(PerspectiveCamera source) {
        Vector3 eye=worldEye(source,new Vector3());
        Vector3 view=worldViewDirection(source,new Vector3());
        if(debugEnabled){lastCastOrigin=vector(eye);lastCastDirection=vector(view);}
        // Upward throws arc out over the water; do not require a downward sight ray.
        if(view.y>=-.035f) { if(debugEnabled){lastCastClear=true;lastCastEnd=null;} return true; }
        Vector3 end=new Vector3();
        for(float t=.2f;t<=65;t+=.2f) {
            end.set(eye).mulAdd(view,t);
            if(end.y<=seaHeight(end.x,end.z,previousSeaTime)) {
                boolean clear=WeatherSurfaces.firstHit(castObstacles,eye,end,.012f,null)<0;
                if(debugEnabled){lastCastClear=clear;lastCastEnd=vector(end);}
                return clear;
            }
        }
        if(debugEnabled){lastCastClear=false;lastCastEnd=null;}
        return false;
    }

    /** Input-side projection only: use the same eye and water as the rendered aim cone. */
    public void aimAtWater(PerspectiveCamera source,float x,float z,float aboveSurface,Vector3 direction) {
        worldEye(source,direction);
        direction.scl(-1).add(x,seaHeight(x,z,previousSeaTime)+aboveSurface,z).nor();
    }

    private Shader bayShader(Renderable renderable) {
        String vertex=Gdx.files.internal("shaders/asset.vert").readString();
        String fragment=Gdx.files.internal("shaders/bay.frag").readString()
            .replace("#include atmosphere.glsl",Gdx.files.internal("shaders/atmosphere.glsl").readString());
        return new DefaultShader(renderable,new DefaultShader.Config(vertex,fragment)) {
            @Override public boolean canRender(Renderable candidate) {
                return candidate.environment==bayEnvironment&&super.canRender(candidate);
            }

            @Override public void begin(Camera camera, RenderContext context) {
                super.begin(camera,context);
                program.setUniformf("u_chartEye",camera.position);
                program.setUniformf("u_bayExtinction",.105f+.22f*bayState.rain+.10f*bayStorm+1.1f*typhoonFog);
                bindAtmosphere(program,bayState,bayStorm);
            }
        };
    }

    private void drawBay(PerspectiveCamera localCamera, SceneState state, float storm) {
        // Model coordinates retain the chart scale. Only the far pass sees the
        // chart origin and an extended far plane, leaving deck aiming unchanged.
        bayCamera.fieldOfView=localCamera.fieldOfView;
        bayCamera.viewportWidth=localCamera.viewportWidth;
        bayCamera.viewportHeight=localCamera.viewportHeight;
        bayCamera.near=25;
        bayCamera.far=68000;
        bayCamera.position.set(localCamera.position);
        // Ride-home shots already follow the local approach, even before the shore mesh appears.
        boolean nearVillage=state.shore||state.aboardFilm||state.cinematic&&state.travelWake>0;
        if(!nearVillage)bayCamera.position.add(FISHING_GROUND_X,0,FISHING_GROUND_Z);
        bayCamera.direction.set(localCamera.direction);
        bayCamera.up.set(localCamera.up);
        bayCamera.update();
        bayState=state;
        bayStorm=storm;
        try {
            batch.begin(bayCamera);
            batch.render(bay,bayEnvironment);
            batch.end();
        } finally {
            bayState=null;
            org.lwjgl.opengl.GL11.glDepthRange(0,1);
        }
    }

    public VillageScene.Counters villageCounters() { return village.counters(); }

    /** Ashore: one map over the whole static village, redrawn only when tier or light changes. */
    private void drawShoreShadow(SceneState state) {
        if(!shadows.active())return;
        if(villageBounds==null)villageBounds=village.bounds(new BoundingBox());
        Vector3 center=villageBounds.getCenter(new Vector3());
        float radius=Math.max(villageBounds.getWidth(),villageBounds.getDepth())*.5f+2;
        if(shadows.reusable(lightDirection,radius))return;
        if(!shadows.begin(lightDirection,center,radius,true))return;
        shadowCasters.clear();
        village.shadowCasters(shadowPool,shadowCasters::add);
        if(state.endingBeat==null)shoreStory().exterior(state).getRenderables(shadowCasters,shadowPool);
        try { shadows.draw(shadowCasters); }
        finally { shadowPool.freeAll(shadowCasters);shadowCasters.clear(); }
    }

    /** At sea: a tight box around the boat, redrawn every frame from the main pass's submissions. */
    private void drawSeaShadow(com.badlogic.gdx.utils.Array<Renderable> submitted) {
        temporary.set(boatTransform.val[Matrix4.M03],boatTransform.val[Matrix4.M13],boatTransform.val[Matrix4.M23]);
        if(!shadows.begin(lightDirection,temporary,shadows.seaRadius(),false))return;
        shadowCasters.clear();
        // Held tools use a later batch. The bailing bucket enters this batch for liquid occlusion.
        // Low keeps its static casters; Medium and High also use Augustin's submitted pose.
        for(Renderable r:submitted) {
            if(!bucket.materials.contains(r.material,true)
                    &&(shadows.allCasters()||boatMaterials.contains(r.material)))shadowCasters.add(r);
        }
        try { shadows.draw(shadowCasters); } finally { shadowCasters.clear(); }
    }

    private void renderSurface(ModelInstance object) {
        batch.render(object,environment);
        collectSurface(object);
    }

    private void collectSurface(ModelInstance object) {
        collectSurface(object,null);
    }

    private void collectSurface(ModelInstance object,RodFlex flex) {
        for (Node node:object.nodes) collectSurface(node,object.transform,flex);
    }

    private void collectSurface(Node node,Matrix4 transform,RodFlex flex) {
        for (NodePart part:node.parts) if(part.enabled) {
            if(part.bones!=null&&!skinnedWeather)continue;
            WeatherSurfaces surface;
            if(part.bones!=null)surface=WeatherSurfaces.from(part.meshPart,part.bones);
            else {
                surface=flex==null?null:flex.weather(part.meshPart);
                if(surface==null)surface=weatherSurfaces.computeIfAbsent(part.meshPart,WeatherSurfaces::from);
            }
            weatherObstacles.add(new WeatherSurfaces.Placed(surface,new Matrix4(transform).mul(node.globalTransform)));
        }
        for (Node child:node.getChildren()) collectSurface(child,transform,flex);
    }

    private void invalidateSurfaces(Node node) {
        for (NodePart part:node.parts) weatherSurfaces.remove(part.meshPart);
        for (Node child:node.getChildren()) invalidateSurfaces(child);
    }

    /** Submit a deck-local object and restore its local pose for subsequent animation work. */
    private void renderOnBoat(ModelInstance object) { renderOnBoat(object,true); }

    private void renderOnBoat(ModelInstance object, boolean physical) {
        localTransform.set(object.transform);
        object.transform.mulLeft(boatTransform);
        if(physical) renderSurface(object); else batch.render(object,environment);
        object.transform.set(localTransform);
    }

    private void common(ShaderProgram shader, PerspectiveCamera camera, SceneState s, float storm) {
        if(shader.hasUniform("u_retro"))shader.setUniformi("u_retro",retroStyle);
        if(shader.hasUniform("u_reflectionSteps"))shader.setUniformi("u_reflectionSteps",new int[]{0,12,24}[quality.get(com.mariana.model.GameSettings.Key.REFLECTIONS)]);
        if(shader.hasUniform("u_causticsEnabled"))shader.setUniformi("u_causticsEnabled",quality.get(com.mariana.model.GameSettings.Key.CAUSTICS)>0?1:0);
        shader.setUniformf("u_cameraPosition",camera.position);
        shadows.bindWater(shader);
        bindAtmosphere(shader,s,storm);
        if(shader.hasUniform("u_skyIrradiance"))shader.setUniformf("u_skyIrradiance",skyLight);
    }

    private void bindAtmosphere(ShaderProgram shader, SceneState s, float storm) {
        shader.setUniformf("u_sunDirection",sunDirection);
        if(shader.hasUniform("u_cloudNoise")) {
            cloudNoise.bind(CloudNoise.UNIT);
            shader.setUniformi("u_cloudNoise",CloudNoise.UNIT);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        }
        shader.setUniformf("u_time",s.time);
        shader.setUniformf("u_storm",storm);
        if(shader.hasUniform("u_dayProgress"))shader.setUniformf("u_dayProgress",MathUtils.clamp(s.dayProgress,0,1));
        shader.setUniformf("u_lightning",MathUtils.clamp(s.lightning,0,1));
        shader.setUniformf("u_heat",presentationHeat(s));
        shader.setUniformf("u_fogAmount",typhoonFog);
        if(shader.hasUniform("u_predawn"))shader.setUniformf("u_predawn",MathUtils.clamp(s.predawn,0,1));
        if(shader.hasUniform("u_waterHaze"))shader.setUniformf("u_waterHaze",underwater.haze);
        if(shader.hasUniform("u_waterDeep"))shader.setUniformf("u_waterDeep",underwater.deep);
        if(shader.hasUniform("u_underSun"))shader.setUniformf("u_underSun",underwater.towardSun.x,underwater.towardSun.y,underwater.towardSun.z,underwater.shafts);
        if(shader.hasUniform("u_waterMurk"))shader.setUniformf("u_waterMurk",underwater.murk);
    }

    /** Asset fog density under the sea: matches the surface haze near ten metres. */
    private float underFogDensity() { return underwater.murk*.07f; }

    private float presentationHeat(SceneState s) {
        return MathUtils.clamp(s.heatwave ? Math.max(.55f,s.heat) : s.heat*.38f,0,1);
    }

    private void drawCatchBucket(SceneState s) {
        float x=BoatDeck.CATCH_BUCKET_X,y=BoatDeck.CATCH_BUCKET_Y,z=BoatDeck.CATCH_BUCKET_Z;
        catchBucket.transform.setToTranslation(x,y,z).rotate(Vector3.X,BoatDeck.CATCH_BUCKET_PITCH).scale(1.6f,1.6f,1.6f);
        renderOnBoat(catchBucket);
        for(int i=0;i<Math.min(catchContents.length,s.catchFish.size());i++) {
            Fish.Species species=s.catchFish.get(i);
            if(catchContentSpecies[i]!=species) {
                catchContents[i]=new ModelInstance(caughtFish.get(species).model);
                catchContentSpecies[i]=species;
            }
            ModelInstance fish=catchContents[i];
            float size=Math.min(.48f,.55f/fishSizes.get(species).length());
            float angle=i*137.5f;
            fish.transform.setToTranslation(x,y,z).rotate(Vector3.X,BoatDeck.CATCH_BUCKET_PITCH)
                .translate(MathUtils.cosDeg(angle)*.095f,.12f+i*.035f,MathUtils.sinDeg(angle)*.095f)
                .rotate(Vector3.Y,angle).rotate(Vector3.Z,i%2==0?12f:-12f).scale(size,size,size);
            renderOnBoat(fish,false);
        }
    }

    /** Loads Papa ahead of time (about half a second): call while the screen is black. */
    public void warmAugustin() {if(augustin==null)augustin=new AugustinActor(keep(assets.loadPath(AugustinActor.PATH)),keep(assets.loadPath(AugustinActor.HAT_PATH)));}

    private void drawAugustin(SceneState s,float dt) {
        if(!s.augustin||s.shore&&!s.aboardFilm)return;
        warmAugustin();
        if(s.dayOneRideHome()) {
            augustin.placeAtEngine(boatTransform);
            augustin.sit(dt,temporary.set(.15f,1.7f,1f).mul(boatTransform));
            augustin.draw(batch,environment);
            return;
        }
        var pose=s.augustinPose;
        Vector3 look;
        if(pose.ownGaze()) {
            // Where he walks, or out over the water he faces: eye height on the horizon, a little down on the move.
            float reach=pose.clip()==com.mariana.model.AugustinRoutine.Clip.WALK?3f:8f;
            look=temporary.set(pose.x()+MathUtils.sinDeg(pose.heading())*reach,
                BoatDeck.FLOOR_Y+(pose.clip()==com.mariana.model.AugustinRoutine.Clip.WALK?.6f:1.5f),
                pose.z()+MathUtils.cosDeg(pose.heading())*reach).mul(boatTransform);
        } else look=switch(s.augustinGaze) {
            case FLOAT -> temporary.set(s.baitX,seaHeight(s.baitX,s.baitZ,s.time),s.baitZ);
            case LEAK -> s.leaks.isEmpty()?childEye(s):temporary.set(s.leaks.get(0).x,BoatDeck.FLOOR_Y,s.leaks.get(0).z).mul(boatTransform);
            case SEA -> temporary.set(6,1.2f,3).mul(boatTransform);
            case CHILD -> childEye(s);
        };
        augustin.update(dt,boatTransform,pose,look,s.augustinWinks);
        augustin.draw(batch,environment); // ponytail: no rain/cast collision; add a proxy if it shows.
    }

    private Vector3 childEye(SceneState s) {return temporary.set(s.playerX,BoatDeck.CHILD_EYE_Y,s.playerZ).mul(boatTransform);}

    private void drawBirds(SceneState state) {
        if(state.birds.isEmpty()||underAmount>=1)return;
        if(tern==null)tern=instance(keep(assets.loadPath("models/birds/black-naped-tern.g3dj")));
        for(BirdHazard.View bird:state.birds) {
            boolean perched=bird.phase()==BirdHazard.Phase.LANDED;
            float cycle=state.time*30f+bird.id()*1.73f;
            float flap=perched?24f:MathUtils.sin(cycle)*51f;
            float fold=perched?80f:0f;
            tern.getNode("wing_left",true).rotation.setFromAxis(Vector3.Y,fold)
                .mul(ternWingFold.setFromAxis(Vector3.Z,-flap));
            tern.getNode("wing_right",true).rotation.setFromAxis(Vector3.Y,-fold)
                .mul(ternWingFold.setFromAxis(Vector3.Z,flap));
            tern.calculateTransforms();
            float peck=perched?-12f*Math.max(0f,MathUtils.sin(state.time*9f+bird.id())):5f;
            tern.transform.set(boatTransform).translate(bird.x(),bird.y(),bird.z())
                .rotate(Vector3.Y,-bird.yaw()).rotate(Vector3.X,peck);
            batch.render(tern,environment);
            for(int i=0;i<bird.stolenFish().size();i++) {
                Fish.Species species=bird.stolenFish().get(i);
                if(!lowFish.containsKey(species))species=Fish.Species.SARDINE;
                ModelInstance fish=lowFish.get(species);
                float scale=.19f/fishSizes.get(species).length();
                fish.transform.set(tern.transform).translate((i-.5f*(bird.stolenFish().size()-1))*.045f,-.07f,-.20f)
                    .rotate(Vector3.X,74f+MathUtils.sin(cycle*.4f)*9f)
                    .rotate(Vector3.Z,i==0?10f:-18f).scale(scale,scale,scale);
                batch.render(fish,environment);
            }
        }

    }

    /** The engine, its drive line, propeller and jerrycan: on the bangka every day, still while the engine is off. */
    private void drawGear(SceneState s,float dt) {
        if(gear==null)gear=new BangkaGear(path->keep(assets.loadPath(path)));
        gear.update(s.engineThrottle,dt);
        renderOnBoat(gear.driveLine());
        renderOnBoat(gear.propeller());
        renderOnBoat(gear.engine(s.engineThrottle,s.time));
        renderOnBoat(gear.jerrycan());
    }

    private void drawFishingLine(SceneState state) {
        float flight=MathUtils.clamp(state.castFlight,0,1);
        float x=hookVisible?fishHook.x:state.baitX,z=hookVisible?fishHook.z:state.baitZ;
        float biteDip=state.bite?.04f:0;
        Vector3 end=temporary.set(x,seaHeight(x,z,state.time)+.32f-biteDip,z);
        end.lerp(rodTip,1-flight);end.y+=MathUtils.sin(flight*MathUtils.PI)*2f;
        lineStart.set(rodTip);
        for(int segment=1;segment<=5;segment++) {
            float fraction=segment/5f;
            lineEnd.set(rodTip).lerp(end,fraction);
            lineEnd.y-=MathUtils.sin(fraction*MathUtils.PI)*.20f*(1-MathUtils.clamp(rodTension,0,1));
            if(placeBeam(line,lineStart,lineEnd)) {
                if(retroStyle==2) {
                    float distance=renderCamera.position.dst(lineStart);
                    float lowHeight=Math.max(1,quality.worldPixels(Gdx.graphics.getBackBufferHeight()));
                    float pixelWidth=2*distance*MathUtils.tan(renderCamera.fieldOfView*MathUtils.degreesToRadians*.5f)/lowHeight;
                    float thickness=MathUtils.clamp(pixelWidth*.72f/.016f,1,6);
                    localTransform.set(line.transform);line.transform.scale(thickness,1,thickness);
                    batch.render(line,environment);line.transform.set(localTransform);collectSurface(line);
                } else renderSurface(line);
            }
            lineStart.set(lineEnd);
        }
        bobber.transform.setToTranslation(end.x,end.y-.31f,end.z);renderSurface(bobber);
        if(hookVisible)lineEnd.set(fishHook);else lineEnd.set(end.x,end.y-.32f+biteDip-FishingLine.BAIT_DEPTH,end.z);
        bait.transform.setToTranslation(lineEnd);batch.render(bait,environment);
        lineStart.set(end).add(0,-.31f,0);
        if(placeBeam(line,lineStart,lineEnd))batch.render(line,environment);
    }

    private void drawFish(SceneState s) {
        hookVisible=false;
        if(s.catchAmount>SceneState.CATCH_DISPLAY_START&&!s.fishing) {
            ModelInstance caught=caughtFish.get(s.catchSpecies);caught.transform.set(fishPickupPose);
            batch.render(caught,environment);
        }
        for(FishView fish:s.fish) {
            FishSize size=fishSizes.get(fish.species());
            ModelInstance model=(RealisticAssets.detailedFish(fish.activity())?caughtFish:lowFish).get(fish.species());
            if(s.fishOnLine&&fish.id()==s.hookedFishId)poseHookedFish(s,fish,model,size);
            else {
                float y=seaHeight(fish.x(),fish.z(),s.time)-FishingLine.BAIT_DEPTH;
                float heading=fish.heading()+MathUtils.sin(s.time*8+fish.id())*3f;
                float nose=size.nose()*SWIMMING_FISH_SCALE;
                model.transform.setToTranslation(fish.x()-MathUtils.sinDeg(heading)*nose,
                    y,fish.z()+MathUtils.cosDeg(heading)*nose)
                    .rotate(Vector3.Y,-heading).scale(SWIMMING_FISH_SCALE,SWIMMING_FISH_SCALE,SWIMMING_FISH_SCALE);
            }
            batch.render(model,environment);
        }
    }

    public Vector3 catchOrigin(float baitX,float baitZ,Vector3 out) {
        return hookVisible?out.set(fishBody):out.set(baitX,seaHeight(baitX,baitZ,0)-FishingLine.BAIT_DEPTH,baitZ);
    }

    private void poseHookedFish(SceneState s,FishView fish,ModelInstance model,FishSize size) {
        FishingMotion.struggle(s.baitX,s.baitZ,s.fightSeconds,fishHook);
        float castDistance=(float)Math.hypot(s.baitX-s.playerX,s.baitZ-s.playerZ);
        if(s.reelDistance>0&&castDistance>4.5f) {
            float fraction=MathUtils.clamp((s.reelDistance-1.35f)/(castDistance-1.35f),0,1);
            float dx=s.baitX-s.playerX,dz=s.baitZ-s.playerZ;
            float railX=(4.8f-Math.signum(dx)*s.playerX)/Math.max(.001f,Math.abs(dx));
            float railZ=(7.4f-Math.signum(dz)*s.playerZ)/Math.max(.001f,Math.abs(dz));
            float nearFraction=MathUtils.clamp(Math.min(railX,railZ),0,1);
            float remaining=nearFraction+(1-nearFraction)*fraction;
            fishHook.x=s.playerX+(fishHook.x-s.playerX)*remaining;
            fishHook.z=s.playerZ+(fishHook.z-s.playerZ)*remaining;
        }
        float heading=fish.heading()+MathUtils.sin(s.fightSeconds*6f)*31f;
        float sin=MathUtils.sinDeg(heading),cos=MathUtils.cosDeg(heading);
        float nose=size.nose()*SWIMMING_FISH_SCALE,length=size.length()*SWIMMING_FISH_SCALE;
        fishBody.set(fishHook.x-sin*nose,0,fishHook.z+cos*nose);
        // Use the lowest water level along the body so the back stays submerged while fighting.
        float surface=Math.min(seaHeight(fishHook.x,fishHook.z,s.time),seaHeight(fishBody.x,fishBody.z,s.time));
        surface=Math.min(surface,seaHeight(fishHook.x-sin*length,fishHook.z+cos*length,s.time));
        fishBody.y=surface-size.top()*SWIMMING_FISH_SCALE-.05f-.025f*MathUtils.sin(s.fightSeconds*6.8f);
        fishHeading.setFromAxis(Vector3.Y,-heading);
        model.transform.set(fishBody,fishHeading).scale(SWIMMING_FISH_SCALE,SWIMMING_FISH_SCALE,SWIMMING_FISH_SCALE);
        fishHook.set(0,0,-size.nose()).mul(model.transform);
        hookVisible=true;
    }

    private void drawLeaks(SceneState s) {
        if (s.leaks == null) return;
        for (SceneState.LeakVisual leak : s.leaks) {
            float severity = MathUtils.clamp(leak.severity,0,1);
            warningRing.transform.setToTranslation(leak.x,1.10f,leak.z).scale(.18f,1,.18f);
            renderOnBoat(warningRing,false);
        }
    }

    private void drawSharks(SceneState s) {
        if (s.cinematic || s.sharks == null) return;
        for (SceneState.SharkVisual hazard : s.sharks) {
            float side=hazard.x<0?-1f:1f;
            float approach=1f-MathUtils.clamp(hazard.timeRemaining/2f,0,1);
            float phase=s.time+hazard.z*.21f+side*.5f;
            // The mesh nose points along local -Z; +/-90 degrees points it into the hull.
            float facing=side*90f+MathUtils.sin(phase*.9f)*5f;
            // Stay beside the interaction point so the visible fin and spear target agree.
            float x=hazard.x+side*(.55f-approach*.20f);
            float z=hazard.z+MathUtils.sin(phase*.9f)*.22f;
            float y=seaHeight(x,z,s.time)+.12f;
            poseShark(shark,sharkTail,x,y,z,facing,phase*7f,0);
            renderSurface(shark);
            renderSurface(sharkTail);
            alertSignal.transform.setToTranslation(x,y+1.2f+MathUtils.sin(s.time*5f)*.05f,z);
            batch.render(alertSignal,environment);
        }
    }

    private void drawRetreatingSharks(SceneState s) {
        for (var hit:s.sharkStrikes) {
            if (!hit.repelled() || hit.expired(s.time)) continue;
            float age=s.time-hit.start(),side=Math.signum(hit.x());
            float distance=hit.outboardDistance(s.time);
            float opacity=hit.retreatOpacity(distance);
            float x=hit.x()+side*(.37f+distance),z=hit.z()+distance*.46f;
            float y=seaHeight(x,z,s.time)+.12f-1.25f*FishingMotion.ease(distance/1.8f);
            float facing=side*(90-180*FishingMotion.ease(age/.58f));
            float dive=-18f*(1f-FishingMotion.ease(distance/4f));
            poseShark(retreatingShark,retreatingSharkTail,x,y,z,facing,s.time*15f,dive);
            drawFadingSharkPart(retreatingShark,opacity);
            drawFadingSharkPart(retreatingSharkTail,opacity);
            // The next retreat can reuse these materials at a different opacity.
            batch.flush();
        }
    }

    private void drawFadingSharkPart(ModelInstance part,float opacity) {
        for (Material material : part.materials)
            material.get(BlendingAttribute.class,BlendingAttribute.Type).opacity=opacity;
        batch.render(part,environment);
    }

    private static void poseShark(ModelInstance body,ModelInstance tail,float x,float y,float z,float facing,float tailPhase,float dive) {
        body.transform.setToTranslation(x,y,z).rotate(Vector3.Y,facing).rotate(Vector3.X,dive).scale(1.1f,1.1f,1.1f);
        tail.transform.set(body.transform).translate(0,0,.83f).rotate(Vector3.Y,MathUtils.sin(tailPhase)*24f);
    }

    private static ModelInstance fadingSharkPart(ModelInstance part) {
        ModelInstance fading=instance(part.model);
        for (Material material : fading.materials) {
            material.id="real-shark-retreat";
            material.set(new BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,1f),
                new DepthTestAttribute(GL20.GL_LEQUAL,false),IntAttribute.createCullFace(GL20.GL_BACK));
        }
        return fading;
    }

    private void drawSharkBlood(SceneState s) {
        for (var hit:s.sharkStrikes) {
            float age=s.time-hit.start(),side=Math.signum(hit.x());
            float fade=Math.max(0,1-age/SceneState.SharkStrikeVisual.BLOOD_SECONDS);
            if(fade==0)continue;
            for(int i=0;i<8;i++) {
                float angle=i*137.5f;
                float spread=(.10f+age*.48f)*(i%3+1)/3f;
                float x=hit.x()+side*.42f+MathUtils.cosDeg(angle)*spread;
                float z=hit.z()+MathUtils.sinDeg(angle)*spread;
                float radius=(.12f+(i%3)*.04f+age*.10f)*fade;
                float rise=i<4&&age<.45f?MathUtils.sin(age/.45f*MathUtils.PI)*(.18f+i*.08f):0;
                sharkBlood.transform.setToTranslation(x,seaHeight(x,z,s.time)+.042f+rise,z)
                    .rotate(Vector3.Y,angle).scale(radius,1,radius*.63f);
                batch.render(sharkBlood,environment);
            }
        }
    }

    private void drawRain(PerspectiveCamera camera, SceneState s, float intensity) {
        int offset=0;
        float wind=s.day==5?Math.max(intensity,s.wind):intensity;
        Vector3 start=new Vector3(),end=new Vector3(),upstream=new Vector3(),fall=new Vector3(-wind*.58f,-1,.12f);
            int count=Math.min(RAIN_LIMIT,(int)(intensity*RAIN_LIMIT))*(quality.get(com.mariana.model.GameSettings.Key.WEATHER)+1)/3;
            for (int i=0;i<count;i++) {
                int seed=i*4;
                float y=.3f+fract(rainSeeds[seed+2]-s.time*(9f+intensity*15f)/24f)*24f;
                float length=.40f+rainSeeds[seed+3]*.85f+intensity*.45f;
                upstream.set((rainSeeds[seed]-.5f)*48f,35,(rainSeeds[seed+1]-.5f)*48f);
                start.set(upstream).mulAdd(fall,35-y);
                end.set(start).mulAdd(fall,length);
                // Follow the entire sky-to-drop trajectory: a roof hit cannot respawn underneath it.
                float contact=weatherIndex.hit(upstream,end,.04f,null);
                float visible=(35-y)/(35-y+length);
                if (contact>=0 && contact<=visible) continue;
                if (contact>=0) end.set(upstream).lerp(end,Math.max(visible,contact-.0001f));
                if (start.y<ocean.maximumHeight+3.5f&&start.y<seaHeight(start.x,start.z,s.time)+.08f) continue;
                int samples=end.y>ocean.maximumHeight+3.5f?0:Math.max(1,(int)Math.ceil(start.dst(end)/.05f));
                for (int j=1;j<=samples;j++) {
                    temporary.set(start).lerp(end,j/(float)samples);
                    if (temporary.y<seaHeight(temporary.x,temporary.z,s.time)+.08f) {
                        end.set(start).lerp(end,(j-1)/(float)samples); break;
                    }
                }
                offset=weatherRibbon(camera,offset,start,end,.025f,.08f*intensity,.22f*intensity);
            }
        rainMesh.setVertices(rainVertices,0,offset);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthMask(false);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA);
        rainShader.bind();
        rainShader.setUniformMatrix("u_projectionView",camera.combined);
        rainMesh.render(rainShader,GL20.GL_TRIANGLES,0,offset/7);
        Gdx.gl.glDepthMask(true);
    }

    private int weatherRibbon(PerspectiveCamera camera,int offset,Vector3 start,Vector3 end,float width,float a,float b) {
        Vector3 side=new Vector3(end).sub(start).crs(temporary.set(camera.position).sub(start)).nor().scl(width);
        return weatherQuad(offset,start,end,side,side,a,b);
    }

    private int weatherQuad(int offset,Vector3 start,Vector3 end,Vector3 left,Vector3 right,float a,float b) {
        offset=weatherVertex(offset,start.x-left.x,start.y-left.y,start.z-left.z,a);
        offset=weatherVertex(offset,start.x+left.x,start.y+left.y,start.z+left.z,a);
        offset=weatherVertex(offset,end.x+right.x,end.y+right.y,end.z+right.z,b);
        offset=weatherVertex(offset,start.x-left.x,start.y-left.y,start.z-left.z,a);
        offset=weatherVertex(offset,end.x+right.x,end.y+right.y,end.z+right.z,b);
        return weatherVertex(offset,end.x-right.x,end.y-right.y,end.z-right.z,b);
    }

    private int weatherVertex(int o,float x,float y,float z,float a) {
        rainVertices[o++]=x; rainVertices[o++]=y; rainVertices[o++]=z;
        rainVertices[o++]=.73f; rainVertices[o++]=.84f; rainVertices[o++]=.86f; rainVertices[o++]=a;
        return o;
    }

    private Model buildBoat() {
        Shapes b = new Shapes();
        float[][] edge={{0,-8.65f},{4.2f,-7.2f},{4.2f,6.8f},{3.5f,8f},{-3.5f,8f},{-4.2f,6.8f},{-4.2f,-7.2f}};
        for (int i=0;i<edge.length;i++) {
            float[] a=edge[i], c=edge[(i+1)%edge.length];
            b.quad(hullBlue,new Vector3(a[0],1.03f,a[1]),new Vector3(c[0],1.03f,c[1]),
                    new Vector3(c[0]*.92f,-.10f,c[1]*.96f),new Vector3(a[0]*.92f,-.10f,a[1]*.96f));
            b.quad(hullRed,new Vector3(a[0]*.92f,-.10f,a[1]*.96f),new Vector3(c[0]*.92f,-.10f,c[1]*.96f),
                    new Vector3(c[0]*.79f,-.72f,c[1]*.92f),new Vector3(a[0]*.79f,-.72f,a[1]*.92f));
            b.beam(cream,a[0],.93f,a[1],c[0],.93f,c[1],.07f,6);
            b.beam(woodDark,a[0],1.10f,a[1],c[0],1.10f,c[1],.105f,8);
        }
        b.box(hullShadow,7.9f,.25f,14.9f,0,.81f,0);
        Material[] plank={wood,woodLight,woodGrey,wood,woodLight};
        for (int i=0;i<17;i++) {
            float x=-3.82f+i*.4775f;
            for(int j=0;j<3;j++) {
                float z=-4.98f+j*4.98f;
                b.box(plank[(i+j*2)%plank.length],.455f,.12f,4.94f,x,.94f,z);
                for(int k=0;k<2;k++) {
                    float zz=z+(k==0?-2.35f:2.35f);
                    b.box(darkMetal,.027f,.009f,.027f,x-.13f,1.005f,zz);
                    b.box(darkMetal,.027f,.009f,.027f,x+.13f,1.005f,zz);
                }
            }
        }
        b.triangle(woodDark,new Vector3(-4.05f,1.005f,-7.46f),new Vector3(4.05f,1.005f,-7.46f),new Vector3(0,1.005f,-8.58f));
        b.box(woodDark,6.9f,.14f,.58f,0,.94f,7.68f);
        Material contactShadow=transparent("deck-shadows","1f3339",.22f);
        b.quad(contactShadow,new Vector3(-1.88f,1.012f,2.58f),new Vector3(1.88f,1.012f,2.58f),new Vector3(1.88f,1.012f,3.46f),new Vector3(-1.88f,1.012f,3.46f));
        b.quad(contactShadow,new Vector3(1.67f,1.012f,3.50f),new Vector3(2.40f,1.012f,4.2f),new Vector3(2.40f,1.012f,6.90f),new Vector3(1.67f,1.012f,6.50f));
        b.quad(contactShadow,new Vector3(-3.49f,1.012f,-4.80f),new Vector3(-3.30f,1.012f,-4.80f),new Vector3(-1.35f,1.012f,-2.55f),new Vector3(-1.50f,1.012f,-2.55f));

        // Thin railings preserve the view of the fishing grounds from eye level.
        for (int side : new int[]{-1,1}) {
            float x=side*4.07f;
            for (int k=0;k<7;k++) {
                float z=-7.05f+k*2.25f;
                b.beam(metal,x,1.08f,z,x,1.93f,z,.041f,8);
                b.box(darkMetal,.17f,.035f,.17f,x,1.10f,z);
            }
            b.beam(woodDark,x,1.95f,-7.05f,x,1.95f,6.55f,.055f,8);
            b.beam(metal,x,1.47f,-7.05f,x,1.47f,6.55f,.024f,6);
            b.beam(woodDark,x,1.95f,-7.05f,0,1.95f,-8.43f,.055f,8);
            b.beam(metal,x,1.47f,-7.05f,0,1.47f,-8.43f,.024f,6);
            b.beam(woodDark,x,1.95f,6.55f,side*3.4f,1.95f,7.72f,.055f,8);
            b.beam(metal,x,1.08f,6.55f,side*3.4f,1.95f,7.72f,.038f,8);
        }
        b.beam(metal,0,1.08f,-8.43f,0,1.97f,-8.43f,.047f,8);
        b.beam(woodDark,-3.4f,1.95f,7.72f,3.4f,1.95f,7.72f,.055f,8);
        for(int i=-1;i<=1;i++) b.beam(metal,i*2.7f,1.06f,7.72f,i*2.7f,1.95f,7.72f,.038f,6);

        b.box(hullBlue,3.30f,1.12f,3f,0,1.56f,5f);
        b.box(cream,3.30f,2.05f,3f,0,3.10f,5f);
        for(int side : new int[]{-1,1}) {
            b.box(creamShade,.09f,3.12f,.09f,side*1.62f,2.57f,3.53f);
            b.box(glass,.06f,1.12f,2.60f,side*1.68f,3.12f,5f);
            for(int j=0;j<3;j++) b.box(cream,.095f,1.23f,.07f,side*1.725f,3.12f,3.75f+j*1.25f);
            b.box(cream,.095f,.07f,2.66f,side*1.725f,3.72f,5f);
            b.box(creamShade,.095f,.09f,2.66f,side*1.725f,2.53f,5f);
            b.box(glass,.93f,1.08f,.06f,side*1.05f,3.12f,3.47f);
            b.box(cream,.99f,.07f,.10f,side*1.05f,3.70f,3.445f);
            b.box(creamShade,.99f,.07f,.10f,side*1.05f,2.54f,3.445f);
            for(int j=0;j<2;j++) b.box(glassGlint,.021f,.78f,.012f,side*1.05f-.20f+j*.35f,3.14f,3.425f,0,0,-18f);
        }
        b.box(woodDark,.96f,2.20f,.09f,0,2.12f,3.435f);
        b.box(hullBlue,.82f,2.04f,.055f,0,2.12f,3.375f);
        b.box(glass,.60f,.70f,.05f,0,2.64f,3.335f);
        b.box(brass,.055f,.20f,.07f,.29f,2.04f,3.315f);
        b.box(creamShade,3.44f,.13f,3.16f,0,4.18f,5f);
        b.box(hullBlue,4.18f,.18f,4.12f,0,4.33f,4.68f);
        b.box(woodDark,4.30f,.09f,.09f,0,4.25f,2.60f);
        b.box(creamShade,4.19f,.06f,4.08f,0,4.215f,4.68f);
        for(int side : new int[]{-1,1}) {
            b.beam(metal,side*1.88f,1.03f,2.70f,side*1.88f,4.25f,2.70f,.039f,8);
            b.box(woodDark,.10f,.10f,4.15f,side*2.07f,4.30f,4.68f);
        }
        b.box(darkMetal,.50f,.17f,.14f,0,3.98f,3.35f);
        b.box(lamp,.37f,.10f,.03f,0,3.965f,3.265f);
        b.box(woodDark,1.27f,.09f,.52f,0,1.045f,3.12f);
        b.box(darkMetal,.60f,.17f,.75f,1.10f,4.48f,5.35f);
        b.beam(metal,1.10f,4.5f,5.35f,1.10f,6.45f,5.35f,.025f,6);
        b.beam(darkMetal,.7f,5.76f,5.35f,1.50f,5.76f,5.35f,.018f,6);
        b.box(cream,.38f,.34f,.44f,-1f,4.53f,5.5f);

        for(int side : new int[]{-1,1}) b.beam(metal,side*.45f,1.15f,6.63f,side*.45f,4.58f,6.63f,.029f,6);
        for(int k=0;k<8;k++) b.beam(metal,-.45f,1.40f+k*.40f,6.63f,.45f,1.40f+k*.40f,6.63f,.025f,6);
        for(int k=0;k<20;k++) {
            float a=k*MathUtils.PI2/20f, a2=(k+1)*MathUtils.PI2/20f;
            b.beam(k%5<2?cream:orange,1.76f,2.0f+MathUtils.cos(a)*.49f,5.45f+MathUtils.sin(a)*.49f,
                    1.76f,2.0f+MathUtils.cos(a2)*.49f,5.45f+MathUtils.sin(a2)*.49f,.105f,6);
        }
        for(int k=0;k<5;k++) b.box(darkMetal,.035f,.045f,.53f,-1.68f,1.35f+k*.09f,4.55f);
        b.beam(darkMetal,-1.15f,4.40f,6.0f,-1.15f,5.15f,6.0f,.075f,8);
        b.beam(darkMetal,-1.15f,5.15f,6.0f,-.93f,5.15f,6.0f,.075f,8);

        b.beam(woodDark,-3.4f,1.02f,-4.8f,-3.4f,6.30f,-4.8f,.095f,10);
        b.beam(cream,-3.4f,5.18f,-4.8f,.4f,5.18f,-4.8f,.06f,8);
        b.beam(rope,-3.4f,6.22f,-4.8f,.35f,5.18f,-4.8f,.018f,5);
        b.beam(rope,-3.4f,6.25f,-4.8f,0,1.98f,-8.4f,.021f,5);
        b.beam(rope,-3.4f,6.25f,-4.8f,-3.8f,1.2f,2.0f,.021f,5);
        b.triangle(orange,new Vector3(-3.4f,6.18f,-4.8f),new Vector3(-2.37f,5.99f,-4.80f),new Vector3(-3.4f,5.83f,-4.8f));
        b.beam(darkMetal,.16f,4.9f,-4.8f,.16f,5.2f,-4.8f,.020f,6);
        b.box(darkMetal,.22f,.12f,.22f,.16f,4.92f,-4.8f);
        b.box(lamp,.15f,.17f,.15f,.16f,4.78f,-4.8f);
        b.box(darkMetal,.22f,.08f,.22f,.16f,4.67f,-4.8f);

        for(int j=0;j<4;j++) {
            float radius=.24f+j*.05f;
            for(int k=0;k<20;k++) {
                float a=k*MathUtils.PI2/20, c=(k+1)*MathUtils.PI2/20;
                b.beam(rope,-2.96f+MathUtils.cos(a)*radius,1.052f+j*.017f,-2.35f+MathUtils.sin(a)*radius,
                        -2.96f+MathUtils.cos(c)*radius,1.052f+j*.017f,-2.35f+MathUtils.sin(c)*radius,.026f,5);
            }
        }
        for(int side : new int[]{-1,1}) {
            for(int k=0;k<2;k++) {
                float z=k==0?-6.25f:6.75f;
                b.box(darkMetal,.38f,.055f,.38f,side*3.4f,1.045f,z);
                b.beam(darkMetal,side*3.4f,1.07f,z,side*3.4f,1.36f,z,.068f,8);
                b.beam(metal,side*3.60f,1.32f,z,side*3.2f,1.32f,z,.039f,8);
            }
            for(int k=0;k<3;k++) {
                float z=-4.7f+k*4.5f;
                b.beam(rope,side*4.04f,1.92f,z,side*4.38f,.47f,z,.018f,5);
                b.sphere(k==1?creamShade:rubber,side*4.36f,.30f,z,.36f,.95f,.36f,10);
            }
        }
        b.box(woodDark,.95f,.56f,1.08f,-2.85f,1.28f,6.23f);
        b.box(woodLight,1.02f,.09f,1.15f,-2.85f,1.61f,6.23f);
        b.box(darkMetal,.10f,.08f,1.16f,-3.15f,1.65f,6.23f);
        b.box(darkMetal,.10f,.08f,1.16f,-2.55f,1.65f,6.23f);
        b.beam(hullShadow,3.35f,1.24f,-3.0f,3.35f,1.24f,-1.45f,.22f,10);
        for(int k=0;k<7;k++) b.beam(rope,3.10f,1.12f,-2.94f+k*.21f,3.60f,1.36f,-2.94f+k*.21f,.018f,5);
        b.box(woodDark,.63f,.41f,.70f,3.15f,1.20f,1.48f);
        b.box(creamShade,.58f,.085f,.65f,3.15f,1.45f,1.48f);
        b.box(hullBlue,.81f,.93f,.55f,0,.62f,8.04f);
        b.beam(darkMetal,0,.63f,8.1f,0,-.8f,8.3f,.11f,8);
        addBangkaOutriggers(b);
        addFabricCanopy(b);
        return keep(b.end());
    }

    private void addBangkaOutriggers(Shapes b) {
        Material bamboo=matte("bamboo-outrigger","c2b17c");
        Material bambooJoint=matte("bamboo-joints","8e8a54");
        Material bambooPale=matte("bamboo-pale","dbcb94");
        for(int side:new int[]{-1,1}) {
            for(int pole=0;pole<2;pole++) {
                float x=side*(6.04f+pole*.31f);
                float radius=pole==0?.17f:.135f;
                b.beam(pole==0?bamboo:bambooPale,x,.075f,-6.36f,x,.075f,6.48f,radius,9);
                b.sphere(bamboo,x,.075f,-6.36f,radius*1.85f,radius*1.85f,radius*2.4f,8);
                b.sphere(bamboo,x,.075f,6.48f,radius*1.85f,radius*1.85f,radius*2.4f,8);
                for(int j=0;j<13;j++) {
                    float z=-6.0f+j*1.02f;
                    b.beam(bambooJoint,x,.075f,z-.022f,x,.075f,z+.022f,radius*1.07f,9);
                }
            }
            for(float z:new float[]{-4.2f,4.7f}) {
                b.beam(bambooPale,side*3.35f,1.12f,z,side*4.75f,1.15f,z,.080f,9);
                b.beam(bambooPale,side*4.75f,1.15f,z,side*5.55f,.77f,z,.080f,9);
                b.beam(bamboo,side*5.55f,.77f,z,side*6.16f,.25f,z,.080f,9);
                b.beam(bambooJoint,side*5.89f,.26f,z,side*6.51f,.26f,z,.058f,8);
                for(int j=0;j<5;j++) {
                    float zz=z-.095f+j*.043f;
                    b.beam(rope,side*5.89f,.31f,zz,side*6.51f,.31f,zz,.018f,5);
                    b.beam(rope,side*3.92f,1.18f,zz,side*4.26f,1.18f,zz,.018f,5);
                }
                b.beam(rope,side*3.66f,1.18f,z-.37f,side*5.55f,.81f,z,.020f,5);
                b.beam(rope,side*3.66f,1.18f,z+.37f,side*5.55f,.81f,z,.020f,5);
            }
        }
    }

    private void addFabricCanopy(Shapes b) {
        Material fabric=matte("weathered-canvas","d9c79b");
        Material fabricShade=matte("canvas-seam","baac87");
        Material stripe=matte("canvas-teal-stripe","6d9290");
        float front=2.39f,back=6.83f;
        for(int j=0;j<8;j++) {
            float x1=-2.14f+j*.535f,x2=x1+.535f;
            float y1=4.53f+(1-Math.abs(x1)/2.14f)*.34f;
            float y2=4.53f+(1-Math.abs(x2)/2.14f)*.34f;
            Material cloth=j==3||j==4?stripe:fabric;
            b.quad(cloth,new Vector3(x1,y1,front),new Vector3(x2,y2,front),new Vector3(x2,y2,back),new Vector3(x1,y1,back));
            b.quad(j%2==0?fabric:fabricShade,new Vector3(x1,y1,front),new Vector3(x2,y2,front),
                    new Vector3(x2,y2-.18f,front+.035f),new Vector3(x1,y1-.18f,front+.035f));
            b.beam(fabricShade,x1,y1+.008f,front,x1,y1+.008f,back,.009f,4);
        }
        b.beam(woodDark,0,4.86f,front,0,4.86f,back,.035f,7);
        for(int side:new int[]{-1,1}) {
            b.beam(woodDark,side*2.08f,4.51f,front,side*2.08f,4.51f,back,.035f,7);
            b.beam(wood,side*1.88f,4.23f,2.7f,side*1.88f,4.58f,2.7f,.040f,7);
            b.beam(rope,side*2.11f,4.53f,front,side*3.1f,2.00f,2.32f,.014f,5);
            b.beam(rope,side*2.11f,4.53f,back,side*3.35f,1.99f,7.15f,.014f,5);
        }
    }

    private Model buildDogBody() {
        Shapes b=new Shapes();
        Material tan=matte("dog-tan","bf8f57");
        Material honey=matte("dog-back","9f6c3e");
        Material white=matte("dog-white","e4d8bc");
        b.sphere(tan,0,.58f,0,.39f,.45f,.77f,8);
        b.sphere(honey,0,.69f,.06f,.32f,.26f,.66f,7);
        b.sphere(white,0,.59f,-.27f,.33f,.39f,.31f,7);
        b.sphere(tan,0,.76f,-.29f,.28f,.34f,.31f,7);
        for(int side:new int[]{-1,1}) {
            b.beam(tan,side*.135f,.54f,-.24f,side*.145f,.21f,-.24f,.059f,6);
            b.beam(white,side*.145f,.23f,-.24f,side*.145f,.085f,-.28f,.047f,6);
            b.sphere(white,side*.145f,.075f,-.31f,.12f,.11f,.19f,6);
            b.beam(tan,side*.14f,.53f,.26f,side*.17f,.28f,.35f,.064f,6);
            b.beam(tan,side*.17f,.28f,.35f,side*.15f,.085f,.27f,.044f,6);
            b.sphere(white,side*.15f,.075f,.23f,.12f,.11f,.18f,6);
        }
        b.beam(hullBlue,0,.76f,-.255f,0,.76f,-.355f,.16f,9);
        b.sphere(brass,0,.67f,-.43f,.065f,.084f,.025f,7);
        return keep(b.end());
    }

    private Model buildDogHead() {
        Shapes b=new Shapes();
        Material tan=matte("dog-head-tan","c99a61");
        Material white=matte("dog-muzzle-white","e9dcc1");
        Material dark=matte("dog-nose-eyes","252829");
        Material ear=matte("dog-inner-ear","8a5c41");
        b.sphere(tan,0,.025f,-.015f,.31f,.31f,.34f,8);
        b.sphere(white,0,-.042f,-.20f,.21f,.16f,.25f,7);
        b.sphere(dark,0,-.01f,-.329f,.13f,.085f,.069f,7);
        b.box(white,.050f,.17f,.020f,0,.093f,-.162f);
        b.box(dark,.10f,.012f,.015f,0,-.10f,-.28f);
        for(int side:new int[]{-1,1}) {
            b.sphere(dark,side*.109f,.073f,-.139f,.045f,.048f,.027f,7);
            b.sphere(white,side*.107f,.083f,-.152f,.012f,.014f,.009f,5);
            Vector3 a=new Vector3(side*.055f,.13f,-.055f);
            Vector3 c=new Vector3(side*.194f,.12f,.03f);
            Vector3 tip=new Vector3(side*.173f,.36f,.015f);
            Vector3 back=new Vector3(side*.12f,.11f,.125f);
            b.triangle(tan,a,c,tip);b.triangle(tan,c,back,tip);b.triangle(tan,back,a,tip);
            b.triangle(ear,new Vector3(side*.083f,.145f,-.060f),new Vector3(side*.165f,.145f,-.007f),new Vector3(side*.164f,.295f,.001f));
        }
        return keep(b.end());
    }

    private Model buildDogTail() {
        Shapes b=new Shapes();
        Material tan=matte("dog-tail-tan","b5834e");
        Material white=matte("dog-tail-white","eadfc6");
        b.beam(tan,0,0,0,0,.19f,.18f,.055f,7);
        b.beam(tan,0,.19f,.18f,0,.36f,.26f,.047f,7);
        b.beam(white,0,.36f,.26f,0,.46f,.17f,.039f,7);
        return keep(b.end());
    }

    private Model buildAlertSignal() {
        Shapes b=new Shapes();
        Material alert=emissive("companion-alert","ff3030",.72f);
        b.beam(alert,0,.12f,0,0,.33f,0,.027f,7);
        b.sphere(alert,0,.04f,0,.068f,.068f,.068f,7);
        return keep(b.end());
    }

    private static final class RodFlex {
        private final List<Mesh> meshes = new ArrayList<>();
        private final List<float[]> rest = new ArrayList<>(), deformed = new ArrayList<>();
        private final Map<MeshPart,WeatherSurfaces.Refittable> collisionSurfaces=new java.util.IdentityHashMap<>();
        private boolean weatherDirty;
        private float lastBend=Float.NaN,lastSway=Float.NaN;
        RodFlex(Model model) {
            for(Mesh mesh:model.meshes) {
                float[] vertices=new float[mesh.getNumVertices()*mesh.getVertexSize()/4];
                mesh.getVertices(vertices);
                int stride=mesh.getVertexSize()/4;
                int position=mesh.getVertexAttribute(VertexAttributes.Usage.Position).offset/4;
                boolean flexible=false;
                for(int i=position+2;i<vertices.length;i+=stride)if(vertices[i]<-.30f){flexible=true;break;}
                if(!flexible)continue;
                meshes.add(mesh);rest.add(vertices);deformed.add(vertices.clone());
            }
        }
        void apply(float bend,float sway) {
            if(bend==lastBend&&sway==lastSway)return;
            lastBend=bend;lastSway=sway;
            weatherDirty=true;
            for(int m=0;m<meshes.size();m++) {
                Mesh mesh=meshes.get(m);
                float[] source=rest.get(m),target=deformed.get(m);
                int stride=mesh.getVertexSize()/4;
                int position=mesh.getVertexAttribute(VertexAttributes.Usage.Position).offset/4;
                int normal=mesh.getVertexAttribute(VertexAttributes.Usage.Normal).offset/4;
                for(int i=0;i<source.length;i+=stride) {
                    float t=MathUtils.clamp((-source[i+position+2]-.30f)/1.67f,0,1);
                    target[i+position]=source[i+position]+sway*t*t;
                    target[i+position+1]=source[i+position+1]-bend*t*t;
                    float nx=source[i+normal],ny=source[i+normal+1];
                    float nz=source[i+normal+2]+2*t/1.67f*(sway*nx-bend*ny);
                    float inverseLength=1f/(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
                    target[i+normal]=nx*inverseLength;target[i+normal+1]=ny*inverseLength;target[i+normal+2]=nz*inverseLength;
                }
                mesh.setVertices(target);
            }
        }

        void refitWeather() {
            if(!weatherDirty)return;
            for(WeatherSurfaces.Refittable collision:collisionSurfaces.values())collision.refit();
            weatherDirty=false;
        }

        WeatherSurfaces weather(MeshPart part) {
            WeatherSurfaces.Refittable collision=collisionSurfaces.get(part);
            if(collision==null) {
                int mesh=meshes.indexOf(part.mesh);
                if(mesh<0)return null;
                collision=new WeatherSurfaces.Refittable(part,deformed.get(mesh));
                collisionSurfaces.put(part,collision);
            }
            return collision.surface;
        }
    }

    private Model buildRing(Material material,float inner,float outer) {
        Shapes b=new Shapes();
        for(int k=0;k<48;k++) {
            float a=k*MathUtils.PI2/48f,c=(k+1)*MathUtils.PI2/48f;
            b.quad(material,new Vector3(MathUtils.cos(a)*inner,0,MathUtils.sin(a)*inner),
                    new Vector3(MathUtils.cos(c)*inner,0,MathUtils.sin(c)*inner),
                    new Vector3(MathUtils.cos(c)*outer,0,MathUtils.sin(c)*outer),
                    new Vector3(MathUtils.cos(a)*outer,0,MathUtils.sin(a)*outer));
        }
        return keep(b.end());
    }

    private Model buildDisc(Material material) {
        Shapes b=new Shapes();
        for(int k=0;k<24;k++) {
            float a=k*MathUtils.PI2/24f,c=(k+1)*MathUtils.PI2/24f;
            b.triangle(material,Vector3.Zero,new Vector3(MathUtils.cos(a),0,MathUtils.sin(a)),new Vector3(MathUtils.cos(c),0,MathUtils.sin(c)));
        }
        return keep(b.end());
    }

    private Model buildSparkle() {
        Shapes b=new Shapes();
        Material light=emissive("sparkle","f1f9d9",.95f);
        Vector3 top=new Vector3(0,.105f,0),bottom=new Vector3(0,-.105f,0);
        Vector3[] sides={new Vector3(.047f,0,0),new Vector3(0,0,.047f),new Vector3(-.047f,0,0),new Vector3(0,0,-.047f)};
        for(int i=0;i<4;i++) {
            b.triangle(light,top,sides[i],sides[(i+1)%4]);
            b.triangle(light,bottom,sides[(i+1)%4],sides[i]);
        }
        return keep(b.end());
    }

    private Model buildFlood(Material material) {
        Shapes b=new Shapes();
        for(int iz=0;iz<68;iz++) for(int ix=0;ix<16;ix++) {
            float z=FloodSurface.MIN_Z+iz*.125f, x=-1+ix*.125f;
            b.quad(material,new Vector3(x,0,z),new Vector3(x,0,z+.125f),
                new Vector3(x+.125f,0,z+.125f),new Vector3(x+.125f,0,z));
        }
        return keep(b.end());
    }

    private WaterLod waterLod = WaterLod.NORMAL;

    public void setWaterLod(WaterLod detail) {
        if (detail == null) throw new IllegalArgumentException("Water detail is required");
        if (waterLod == detail) return;
        WaterLod previous = waterLod;
        waterLod = detail;
        Mesh replacement = null, shoreReplacement = null;
        try {
            replacement = buildOceanMesh();
            shoreReplacement = buildShoreOceanMesh();
        } catch (RuntimeException e) {
            if (replacement != null) replacement.dispose();
            if (shoreReplacement != null) shoreReplacement.dispose();
            waterLod = previous;
            throw e;
        }
        oceanMesh.dispose();
        oceanMesh = replacement;
        shoreOceanMesh.dispose();
        shoreOceanMesh = shoreReplacement;
    }

    private Mesh buildOceanMesh() {
        int n=waterLod.segments;
        int side=n+1;
        float[] vertices=new float[side*side*3];
        short[] indices=new short[n*n*6];
        int v=0;
        for(int z=0;z<=n;z++) for(int x=0;x<=n;x++) {
            float u=x/(float)n*2-1, w=z/(float)n*2-1;
            vertices[v++]=Math.signum(u)*(float)Math.pow(Math.abs(u),2.35f)*700f;
            vertices[v++]=Math.max(.03f,700f*2.35f*(float)Math.pow(Math.max(Math.abs(u),Math.abs(w)),1.35f)*2/n);
            vertices[v++]=Math.signum(w)*(float)Math.pow(Math.abs(w),2.35f)*700f;
        }
        int t=0,block=0;
        // Quads inside the hull block come first so they can be drawn alone with the hull cut-out.
        for(int pass=0;pass<2;pass++) {
            for(int z=0;z<n;z++) for(int x=0;x<n;x++) {
                short a=(short)(z*side+x),b=(short)(a+1),c=(short)(a+side),d=(short)(c+1);
                // Any quad touching the block counts, so every outer fragment rests beyond HULL_BLOCK on some axis.
                int first=(z*side+x)*3,last=first+(side+1)*3;
                boolean inner=vertices[first]<=HULL_BLOCK&&vertices[last]>=-HULL_BLOCK
                    &&vertices[first+2]<=HULL_BLOCK&&vertices[last+2]>=-HULL_BLOCK;
                if(inner!=(pass==0))continue;
                indices[t++]=a;indices[t++]=c;indices[t++]=b;
                indices[t++]=b;indices[t++]=c;indices[t++]=d;
            }
            if(pass==0)block=t;
        }
        Mesh mesh=new Mesh(true,side*side,indices.length,new VertexAttribute(VertexAttributes.Usage.Position,3,"a_position"));
        mesh.setVertices(vertices);mesh.setIndices(indices);
        hullBlockIndices=block;
        return mesh;
    }

    /**
     * Single unified shore-following graded grid spanning +/-700 m to meet horizonMesh seamlessly.
     * Strictly under 65,535 vertices (16-bit index safe), partitioned into 3 contiguous draw ranges:
     * (0) moored-hull cutout block, (1) Early-Z surf/swash corridor, (2) open-water outer ocean.
     */
    private Mesh buildShoreOceanMesh() {
        int outerZ, transZ, coreZ, backX, surfX, shoalX, farX;
        switch (waterLod) {
            case LOW ->    { outerZ = 8;  transZ = 10; coreZ = 114; backX = 4; surfX = 43; shoalX = 13; farX = 8; }
            case HIGH ->   { outerZ = 14; transZ = 24; coreZ = 206; backX = 6; surfX = 81; shoalX = 17; farX = 10; }
            default ->     { outerZ = 12; transZ = 14; coreZ = 168; backX = 5; surfX = 64; shoalX = 16; farX = 9; }
        }
        int nz = outerZ * 2 + transZ * 2 + coreZ;
        int nx = backX + surfX + shoalX + farX;
        int cols = nx + 1, rows = nz + 1;
        int vertexCount = cols * rows;
        if (vertexCount > 65535) throw new IllegalStateException("Shore ocean mesh exceeds 16-bit vertex limit: " + vertexCount);

        float[] zCoords = new float[rows];
        int k = 0;
        for (int i = 0; i < outerZ; i++) zCoords[k++] = -76f - 624f * (float) Math.pow((outerZ - i) / (float) outerZ, 2.3f);
        for (int i = 0; i < transZ; i++) zCoords[k++] = -46f - 30f * (float) Math.pow((transZ - i) / (float) transZ, 1.55f);
        for (int i = 0; i <= coreZ; i++) zCoords[k++] = -46f + 92f * i / coreZ;
        for (int i = 1; i <= transZ; i++) zCoords[k++] = 46f + 30f * (float) Math.pow(i / (float) transZ, 1.55f);
        for (int i = 1; i <= outerZ; i++) zCoords[k++] = 76f + 624f * (float) Math.pow(i / (float) outerZ, 2.3f);
        zCoords[0] = -700f;
        zCoords[nz] = 700f;

        float[] dCoords = new float[cols];
        k = 0;
        for (int i = 0; i < backX; i++) dCoords[k++] = -4f - 696f * (float) Math.pow((backX - i) / (float) backX, 2.5f);
        for (int i = 0; i <= surfX; i++) dCoords[k++] = -4f + 26f * i / surfX;
        for (int i = 1; i <= shoalX; i++) dCoords[k++] = 22f + 38f * (float) Math.pow(i / (float) shoalX, 1.65f);
        for (int i = 1; i <= farX; i++) dCoords[k++] = 60f + 640f * (float) Math.pow(i / (float) farX, 2.3f);
        dCoords[0] = -700f;
        dCoords[nx] = 700f;

        float[] vertices = new float[vertexCount * 3];
        for (int iz = 0; iz <= nz; iz++) {
            float z = zCoords[iz];
            float dz = Math.max(iz > 0 ? z - zCoords[iz - 1] : 0f, iz < nz ? zCoords[iz + 1] - z : 0f);
            float sx = VillageLayout.shoreX(z) * (1f - smoothstep(76f, 160f, Math.abs(z)));
            for (int ix = 0; ix <= nx; ix++) {
                float d = dCoords[ix];
                float dx = Math.max(ix > 0 ? d - dCoords[ix - 1] : 0f, ix < nx ? dCoords[ix + 1] - d : 0f);
                float x = (ix == 0 || ix == nx) ? d : d + sx * (1f - smoothstep(60f, 140f, Math.abs(d)));
                int o = (iz * cols + ix) * 3;
                vertices[o] = x;
                vertices[o + 1] = Math.max(.03f, Math.max(dx, dz));
                vertices[o + 2] = z;
            }
        }

        short[] indices = new short[nx * nz * 6];
        float mooringX = VillageLayout.MOORING.x(), mooringZ = VillageLayout.MOORING.z();
        int t = 0;
        int hullStart = 0, hullEnd = 0, surfEnd = 0;
        for (int pass = 0; pass < 3; pass++) {
            for (int iz = 0; iz < nz; iz++) {
                for (int ix = 0; ix < nx; ix++) {
                    // Inland vertices outside the terrain field sample deep water. Keep their waves off the village.
                    if (dCoords[ix + 1] <= 0f && zCoords[iz] >= -WaterCoast.END_FADE_Z
                        && zCoords[iz + 1] <= WaterCoast.END_FADE_Z) continue;
                    int ia = iz * cols + ix, ib = ia + 1, ic = ia + cols, id = ic + 1;
                    float ax = vertices[ia * 3], bx = vertices[ib * 3], cx = vertices[ic * 3], dx = vertices[id * 3];
                    float az = vertices[ia * 3 + 2], cz = vertices[ic * 3 + 2];
                    float minX = Math.min(Math.min(ax, bx), Math.min(cx, dx));
                    float maxX = Math.max(Math.max(ax, bx), Math.max(cx, dx));
                    boolean isHull = maxX >= mooringX - 10.5f && minX <= mooringX + 10.5f
                        && cz >= mooringZ - 10.5f && az <= mooringZ + 10.5f;
                    boolean isSurf = !isHull && maxX >= WaterCoast.FIELD_X0 && minX <= WaterCoast.FIELD_X0 + WaterCoast.FIELD_SX
                        && cz >= WaterCoast.FIELD_Z0 && az <= WaterCoast.FIELD_Z0 + WaterCoast.FIELD_SZ;
                    int bucket = isHull ? 0 : (isSurf ? 1 : 2);
                    if (bucket != pass) continue;
                    indices[t++] = (short) ia; indices[t++] = (short) ic; indices[t++] = (short) ib;
                    indices[t++] = (short) ib; indices[t++] = (short) ic; indices[t++] = (short) id;
                }
            }
            if (pass == 0) hullEnd = t;
            else if (pass == 1) surfEnd = t;
        }
        Mesh mesh = new Mesh(true, vertexCount, indices.length, new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"));
        mesh.setVertices(vertices);
        mesh.setIndices(indices);
        shoreHullStart = hullStart;
        shoreHullCount = hullEnd - hullStart;
        shoreSurfStart = hullEnd;
        shoreSurfCount = surfEnd - hullEnd;
        shoreOuterStart = surfEnd;
        shoreOuterCount = t - surfEnd;
        return mesh;
    }

    private static float smoothstep(float a, float b, float x) {
        float t = MathUtils.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private Mesh buildHorizonMesh() {
        float[] vertices=new float[16*3];short[] indices=new short[24];int v=0,t=0;
        float[][] quads={{-20000,-20000,20000,-700},{-20000,700,20000,20000},{-20000,-700,-700,700},{700,-700,20000,700}};
        for(int i=0;i<4;i++) {
            float[] q=quads[i];float[] p={q[0],q[1],q[2],q[1],q[2],q[3],q[0],q[3]};
            for(int j=0;j<4;j++){vertices[v++]=p[j*2];vertices[v++]=200;vertices[v++]=p[j*2+1];}
            short a=(short)(i*4);for(int index:new int[]{0,1,2,2,3,0})indices[t++]=(short)(a+index);
        }
        Mesh mesh=new Mesh(true,16,24,new VertexAttribute(VertexAttributes.Usage.Position,3,"a_position"));mesh.setVertices(vertices);mesh.setIndices(indices);return mesh;
    }

    private boolean placeBeam(ModelInstance object,Vector3 from,Vector3 to) {
        Vector3 direction=new Vector3(to).sub(from);
        float length=direction.len();
        // At cast start, adjacent sag points can coincide. Do not submit a zero-scale surface.
        if(length<.000001f)return false;
        Vector3 center=new Vector3(from).add(to).scl(.5f);
        Quaternion rotation=new Quaternion().setFromCross(Vector3.Y,direction.nor());
        object.transform.set(center,rotation,new Vector3(1,length,1));
        return true;
    }

    private static ShaderProgram shader(String name) { return shader(name,""); }
    private static ShaderProgram shader(String name, String defines) {
        String vertex=Gdx.files.internal("shaders/"+name+".vert").readString(),fragment=Gdx.files.internal("shaders/"+(name.equals("hullwater")?"ocean":name)+".frag").readString();
        if(name.equals("ocean")||name.equals("hullwater")){String shore=Gdx.files.internal("shaders/coast.glsl").readString();vertex=vertex.replace("#include coast.glsl",shore);fragment=fragment.replace("#include coast.glsl",shore);}
        if(name.equals("sky")||name.equals("ocean")||name.equals("hullwater"))
            fragment=fragment.replace("#include atmosphere.glsl",Gdx.files.internal("shaders/atmosphere.glsl").readString())
                .replace("#include underwater.glsl",Gdx.files.internal("shaders/underwater.glsl").readString());
        if(name.equals("ocean")||name.equals("hullwater")) {
            String waves=Gdx.files.internal("shaders/balance-waves.glsl").readString();
            vertex=vertex.replace("#include balance-waves.glsl",waves);
            fragment=fragment.replace("#include balance-waves.glsl",waves);
        }
        if(name.equals("ocean")||name.equals("hullwater")) {
            String surf=Gdx.files.internal("shaders/owl_surf.glsl").readString();
            vertex=vertex.replace("#include owl_surf.glsl",surf);
            fragment=fragment.replace("#include owl_surf.glsl",surf);
        }
        if(!defines.isEmpty()) {
            int vLine=vertex.indexOf('\n')+1;
            if(vLine>0)vertex=vertex.substring(0,vLine)+defines+vertex.substring(vLine);
            int fLine=fragment.indexOf('\n')+1;
            if(fLine>0)fragment=fragment.substring(0,fLine)+defines+fragment.substring(fLine);
        }
        ShaderProgram program=new ShaderProgram(vertex,fragment);
        if(!program.isCompiled()) {
            String log=program.getLog();program.dispose();
            throw new IllegalStateException("Cannot compile the "+name+" renderer: "+log);
        }
        return program;
    }

    private Model keep(Model model) { ownedModels.add(model);return model; }
    private static ModelInstance instance(Model model) { return new ModelInstance(model); }
    private static float fract(float value) { return value-(float)Math.floor(value); }
    private static Material matte(String name,String hex) {
        return new Material(name,ColorAttribute.createDiffuse(Color.valueOf(hex)),IntAttribute.createCullFace(GL20.GL_NONE));
    }

    private static Material metal(String name,String hex,float shine) {
        return new Material(name,ColorAttribute.createDiffuse(Color.valueOf(hex)),ColorAttribute.createSpecular(.24f,.26f,.25f,1),FloatAttribute.createShininess(shine),IntAttribute.createCullFace(GL20.GL_NONE));
    }
    private static Material emissive(String name,String hex,float intensity) {
        Color color=Color.valueOf(hex);
        return new Material(name,ColorAttribute.createDiffuse(color),ColorAttribute.createEmissive(new Color(color).mul(intensity)),IntAttribute.createCullFace(GL20.GL_NONE));
    }
    private static Material transparent(String name,String hex,float opacity) {
        return new Material(name,ColorAttribute.createDiffuse(Color.valueOf(hex)),new BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,opacity),IntAttribute.createCullFace(GL20.GL_NONE));
    }

    @Override public void dispose() {
        if(disposed)return;
        disposed=true;
        if(debugOverlay!=null)debugOverlay.dispose();
        if(artifactInspector!=null)artifactInspector.dispose();
        if(ashoreScene!=null)ashoreScene.dispose();
        if(endingActors!=null)endingActors.dispose();
        batch.dispose();
        skyMesh.dispose();cloudNoise.dispose();oceanMesh.dispose();shoreOceanMesh.dispose();horizonMesh.dispose();rainMesh.dispose();
        skyShader.dispose();oceanShader.dispose();openOceanShader.dispose();underOceanShader.dispose();shoreOceanShader.dispose();shoreHullOceanShader.dispose();hullWaterShader.dispose();rainShader.dispose();
        worldTarget.dispose();shadows.dispose();flows.dispose();ocean.dispose();waterMaterial.dispose();wake.dispose();caustics.dispose();shoreSim.dispose();coast.dispose();
        toolIcons.dispose();
        for(Model model:ownedModels)model.dispose();
        village.dispose();assets.dispose();
        ownedModels.clear();
    }

    /** Small mesh construction helper: geometry sharing by material keeps draw calls modest. */
    private static final class Shapes {
        private final ModelBuilder builder=new ModelBuilder();
        private final Map<Material,List<Consumer<MeshPartBuilder>>> shapes=new LinkedHashMap<>();
        Shapes(){builder.begin();}
        private void add(Material material,Consumer<MeshPartBuilder> command){
            shapes.computeIfAbsent(material,key->new ArrayList<>()).add(command);
        }
        void box(Material m,float w,float h,float d,float x,float y,float z){box(m,w,h,d,x,y,z,0,0,0);}
        void box(Material m,float w,float h,float d,float x,float y,float z,float rx,float ry,float rz){
            Matrix4 transform=new Matrix4().set(new Vector3(x,y,z),new Quaternion().setEulerAngles(ry,rx,rz),new Vector3(1,1,1));
            add(m,p->{p.setVertexTransform(transform);p.box(w,h,d);});
        }
        void beam(Material m,float ax,float ay,float az,float bx,float by,float bz,float radius,int sides){
            Vector3 direction=new Vector3(bx-ax,by-ay,bz-az);
            float length=direction.len();
            Quaternion q=new Quaternion().setFromCross(Vector3.Y,direction.nor());
            Matrix4 transform=new Matrix4().set(new Vector3((ax+bx)*.5f,(ay+by)*.5f,(az+bz)*.5f),q,new Vector3(1,1,1));
            add(m,p->{p.setVertexTransform(transform);p.cylinder(radius*2,length,radius*2,sides);});
        }
        void sphere(Material m,float x,float y,float z,float w,float h,float d,int sides){
            Matrix4 transform=new Matrix4().setToTranslation(x,y,z);
            add(m,p->{p.setVertexTransform(transform);p.sphere(w,h,d,sides,Math.max(4,sides/2));});
        }
        void cone(Material m,float x,float y,float z,float w,float h,float d,int sides){
            Matrix4 transform=new Matrix4().setToTranslation(x,y,z);
            add(m,p->{p.setVertexTransform(transform);p.cone(w,h,d,sides);});
        }
        void triangle(Material m,Vector3 a,Vector3 b,Vector3 c){
            Vector3 normal=new Vector3(b).sub(a).crs(new Vector3(c).sub(a)).nor();
            if(a.y==b.y && a.y==c.y)normal.y=Math.abs(normal.y);
            add(m,p->{p.setVertexTransform(new Matrix4());
                p.triangle(new MeshPartBuilder.VertexInfo().setPos(a).setNor(normal),
                    new MeshPartBuilder.VertexInfo().setPos(b).setNor(normal),new MeshPartBuilder.VertexInfo().setPos(c).setNor(normal));});
        }
        void quad(Material m,Vector3 a,Vector3 b,Vector3 c,Vector3 d){
            Vector3 normal=new Vector3(b).sub(a).crs(new Vector3(c).sub(a)).nor();
            if(a.y==b.y && a.y==c.y && a.y==d.y)normal.y=Math.abs(normal.y);
            add(m,p->{p.setVertexTransform(new Matrix4());p.rect(a,b,c,d,normal);});
        }
        Model end(){
            int index=0;
            for(Map.Entry<Material,List<Consumer<MeshPartBuilder>>> group:shapes.entrySet()){
                MeshPartBuilder part=builder.part("part-"+index++,GL20.GL_TRIANGLES,VERTICES,group.getKey());
                for(Consumer<MeshPartBuilder> command:group.getValue())command.accept(part);
            }
            return builder.end();
        }
    }
}
