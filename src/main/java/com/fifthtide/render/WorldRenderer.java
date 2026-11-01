package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.fifthtide.model.WaveHazard;
import com.fifthtide.model.BoatDeck;
import com.fifthtide.model.FishView;
import com.fifthtide.model.FishingLine;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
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
import com.badlogic.gdx.graphics.g3d.utils.RenderContext;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Original, entirely procedural 3D presentation for Fifth Tide.
 *
 * Models and meshes are built once. Simulation enters only through SceneState;
 * no gameplay decisions, random outcomes, or resource ownership live here.
 */
public final class WorldRenderer implements Disposable {
    private static final long VERTICES = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
    private static final float SWIMMING_FISH_SCALE=1.2f;
    private static final int RAIN_LIMIT = 850, WEATHER_SEGMENTS = 3200;

    private final List<Model> ownedModels = new ArrayList<>();
    private ToolIcons toolIcons;
    private final List<ModelInstance> scenery = new ArrayList<>();
    private final Map<MeshPart,WeatherSurfaces> weatherSurfaces = new java.util.IdentityHashMap<>();
    private final List<WeatherSurfaces.Placed> weatherObstacles = new ArrayList<>();
    private final WindPaths windPaths = new WindPaths();
    private final Vector3[] windPoints = new Vector3[240];
    private final BoundingBox weatherBoatBounds = new BoundingBox();
    private WeatherSurfaces.Index weatherIndex;
    private float typhoonFog;
    private final ModelBatch batch = new ModelBatch(new DefaultShaderProvider() {
        @Override protected Shader createShader(Renderable renderable) {
            return new DefaultShader(renderable,config) {
                @Override public void begin(Camera camera, RenderContext context) {
                    super.begin(camera,context);
                    // DefaultShader encodes fog range in this component. Override its
                    // density without clipping geometry or changing gameplay targeting.
                    float density = 1.1881f/(camera.far*camera.far)+typhoonFog*typhoonFog*.006f;
                    set(u_cameraPosition,camera.position.x,camera.position.y,camera.position.z,density);
                }
            };
        }
    });
    private final Environment environment = new Environment();
    private final DirectionalLight sunlight = new DirectionalLight();
    private final PointLight porchLight = new PointLight();
    private final ColorAttribute ambient = new ColorAttribute(ColorAttribute.AmbientLight, Color.WHITE);
    private final ColorAttribute fog = new ColorAttribute(ColorAttribute.Fog, Color.WHITE);
    private final Mesh skyMesh, horizonMesh, rainMesh;
    private Mesh oceanMesh;
    private final ShaderProgram skyShader, oceanShader, hullWaterShader, rainShader;
    private final SpectralOcean ocean;
    private final OceanMaterial waterMaterial;
    private final WaterWake wake;
    private final WaterCaustics caustics;
    private final WaterCoast coast;
    private final WaterBreakers breakers;
    private final float[] rainVertices = new float[WEATHER_SEGMENTS * 6 * 7];
    private final float[] rainSeeds = new float[RAIN_LIMIT * 4];
    private final Vector3 sunDirection = new Vector3();
    private final Vector3 rodTip = new Vector3();
    private final Vector3 lineStart = new Vector3(), lineEnd = new Vector3();
    private final Matrix4 rodTransform = new Matrix4();
    private final Matrix4 boatTransform = new Matrix4(), inverseBoatTransform = new Matrix4(), localTransform = new Matrix4();
    private boolean steadyView;
    private final PerspectiveCamera renderCamera = new PerspectiveCamera();
    private final ModelInstance boat;
    private float seaRoughness = -1, previousSeaTime, boatHeel;
    private float waterWarning,waterActive;
    private int waterSide;
    private final Vector3 temporary = new Vector3();

    private final ModelInstance[] rods = new ModelInstance[3], caughtFish = new ModelInstance[7];
    private final float[] fishNoseOffsets=new float[caughtFish.length];
    private final RodFlex[] rodFlex = new RodFlex[3];
    private float rodTension, rodBend, rodSway;
    private final ModelInstance workingHand, hammer, spear, shark, sharkTail;
    private final ModelInstance crate;
    private final ModelInstance warningRing, floodPlane, line, bobber, foam, bait;
    private final ModelInstance alertSignal, equipmentBag, bucket, braceArms;

    private final Map<Mesh,float[]> floodVertices=new java.util.IdentityHashMap<>();
    private final Map<Mesh,float[]> floodOriginalVertices=new java.util.IdentityHashMap<>();
    private final HullWaterMotion hullWaterMotion=new HullWaterMotion();
    private final BucketCycle bucketCycle=new BucketCycle();
    private final ModelInstance waterDroplet;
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
            throw new IllegalStateException("Fifth Tide's spectral water requires OpenGL 4.3 compute shader support.");
        coast = new WaterCoast();
        ocean = new SpectralOcean(coast);
        waterMaterial = new OceanMaterial();
        wake = new WaterWake();
        caustics = new WaterCaustics();
        breakers = new WaterBreakers(coast);
        skyShader = shader("sky");
        oceanShader = shader("ocean");
        hullWaterShader = shader("hullwater");
        rainShader = shader("rain");
        skyMesh = new Mesh(true, 4, 6, new VertexAttribute(VertexAttributes.Usage.Position, 2, "a_position"));
        skyMesh.setVertices(new float[]{-1,-1, 1,-1, 1,1, -1,1});
        skyMesh.setIndices(new short[]{0,1,2, 2,3,0});
        oceanMesh = buildOceanMesh();
        horizonMesh = buildHorizonMesh();
        rainMesh = new Mesh(false, WEATHER_SEGMENTS * 6, 0,
                new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                new VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"));
        for (int i=0;i<windPoints.length;i++) windPoints[i]=new Vector3();
        Random random = new Random(41873);
        for (int i=0; i<rainSeeds.length; i++) rainSeeds[i] = random.nextFloat();

        environment.set(ambient);
        environment.set(fog);
        environment.add(sunlight);
        porchLight.set(1f,.65f,.28f,0,3.65f,2.9f,8f);
        environment.add(porchLight);

        boat = instance(keep(BoatAsset.load()));
        scenery.add(instance(buildIslands()));
        crate = instance(buildCrate());
        for(int level=0;level<3;level++) {
            rods[level]=instance(buildRod(level));
            rodFlex[level]=new RodFlex(rods[level].model);
        }
        for(int species=0;species<caughtFish.length;species++) {
            caughtFish[species]=instance(buildCaughtFish(species));
            fishNoseOffsets[species]=-caughtFish[species].calculateBoundingBox(new BoundingBox()).min.z*SWIMMING_FISH_SCALE;
        }
        workingHand=instance(buildWorkingHand());
        hammer=instance(buildHammer());
        spear=instance(buildSpear());
        shark=instance(buildShark());
        sharkTail=instance(buildSharkTail());
        alertSignal = instance(buildAlertSignal());
        equipmentBag = instance(buildEquipmentBag());
        bucket = instance(buildBucket());
        braceArms = instance(buildBraceArms());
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
        Shapes foamShapes = new Shapes();
        foamShapes.sphere(transparent("sea-spray", "d2e8e3", .68f),0,0,0,.15f,.29f,.15f,5);
        foam = instance(keep(foamShapes.end()));
        Shapes droplets=new Shapes();
        Material droplet=transparent("water-droplet","a8cfce",.52f);
        droplet.set(ColorAttribute.createSpecular(.8f,.85f,.9f,1),FloatAttribute.createShininess(85));
        droplets.sphere(droplet,0,0,0,.04f,.065f,.04f,12);
        waterDroplet=instance(keep(droplets.end()));
        toolIcons=new ToolIcons(rods[0].model,rods[1].model,rods[2].model,bucket.model,hammer.model,spear.model);
    }

    public com.badlogic.gdx.graphics.g2d.TextureRegion toolIcon(int tool,int rodLevel) {
        return toolIcons.get(tool,rodLevel);
    }

    public void resize(int width, int height) {
        this.width = Math.max(1,width);
        this.height = Math.max(1,height);
    }

    public void render(PerspectiveCamera gameplayCamera, SceneState state, float dt) {
        if (disposed) return;
        typhoonFog=MathUtils.clamp(state.fogAmount,0,1);
        float storm = MathUtils.clamp(Math.max(state.storm,state.rain*.65f),0,1);
        float targetRoughness = MathUtils.clamp(Math.max(storm,Math.max(state.balanceSide!=0?1f:0f,state.waveImpact)),0,1);
        float seaDt = MathUtils.clamp(state.time-previousSeaTime,0,.1f);
        previousSeaTime = state.time;
        if(seaRoughness<0)seaRoughness=targetRoughness;
        seaRoughness = MathUtils.lerp(seaRoughness,targetRoughness,1-(float)Math.exp(-seaDt*.65f));
        ocean.update(state.time,seaDt,seaRoughness);
        if(state.balanceSide!=0){waterWarning=state.waveWarning;waterSide=state.balanceSide;}
        waterActive=MathUtils.lerp(waterActive,state.balanceSide!=0?1:0,1-(float)Math.exp(-seaDt*2));
        float hullAverage=(ocean.height(-4,0)+ocean.height(4,0)+ocean.height(0,6.5f)+ocean.height(0,-6.5f))*.25f;
        wake.update(state,seaDt,ocean.height(0,0)-hullAverage);
        // Lean away from the marked counterweight side; unwind smoothly after the threat resolves.
        boatHeel=state.balanceSide!=0 ? -MathUtils.clamp(state.boatTilt,-1,1)*WaveHazard.CAPSIZE_DEGREES
                : MathUtils.lerp(boatHeel,-MathUtils.clamp(state.boatTilt,-1,1)*WaveHazard.CAPSIZE_DEGREES,1-(float)Math.exp(-seaDt*7));
        updateBoatPresentation(gameplayCamera,state);
        float[] boatMatrix=boatTransform.val;
        hullWaterMotion.advance(seaDt,boatMatrix[Matrix4.M10]/Math.max(.1f,boatMatrix[Matrix4.M11]),
                boatMatrix[Matrix4.M12]/Math.max(.1f,boatMatrix[Matrix4.M11]));
        if(bucketCycle.advance(seaDt,state.bailing&&state.flood>0)) {
            float side=state.playerX<0?-1:1;
            Vector3 impact=new Vector3(state.playerX+side*2.6f,0,state.playerZ).mul(boatTransform);
            wake.bucketImpact(impact.x,impact.z);
        }
        float pull=state.fishOnLine?MathUtils.clamp(state.lineTension,0,1):state.bite?.18f:0;
        float landing=MathUtils.sin(MathUtils.clamp(state.reelKick,0,1)*MathUtils.PI);
        rodTension=MathUtils.lerp(rodTension,Math.max(pull,landing*.85f),1-(float)Math.exp(-seaDt*12f));
        rodBend=rodTension*.70f;
        rodSway=rodTension*MathUtils.sin(state.time*8.6f)*.045f;
        rodFlex[MathUtils.clamp(state.rodLevel,0,2)].apply(rodBend,rodSway);
        // The held rod mesh deforms; static scene meshes retain their cached BVHs.
        for (Node node:rods[MathUtils.clamp(state.rodLevel,0,2)].nodes) invalidateSurfaces(node);
        PerspectiveCamera camera = renderCamera;
        ModelInstance rod=rods[MathUtils.clamp(state.rodLevel,0,2)];
        boolean freeHands=state.braceAmount<.5f;
        boolean showBucket=freeHands&&state.selectedToolAvailable&&(state.bailing||"BUCKET".equals(state.equippedTool));
        boolean showSpear=freeHands&&state.selectedToolAvailable&&(state.spearEquipped||"SPEAR".equals(state.equippedTool));
        boolean showHammer=freeHands&&state.selectedToolAvailable&&"HAMMER".equals(state.equippedTool);
        boolean showRod=freeHands&&state.rodVisible&&state.selectedToolAvailable&&"ROD".equals(state.equippedTool);
        float progress = MathUtils.clamp(state.dayProgress,0,1);
        float flash = MathUtils.clamp(state.lightning,0,1);
        float heat = presentationHeat(state)*(1-storm*.70f);
        float sunAngle=.055f+progress*(MathUtils.PI-.11f);
        sunDirection.set(MathUtils.cos(sunAngle),MathUtils.sin(sunAngle),-.35f).nor();
        float daylight=.40f+.60f*MathUtils.sin(sunAngle);
        float warmth=1-MathUtils.sin(sunAngle);
        ambient.color.set(.53f-storm*.30f+flash*.25f+heat*.07f,.58f-storm*.31f+flash*.25f+heat*.025f,.58f-storm*.25f+flash*.25f-heat*.035f,1);
        sunlight.set(1.02f-storm*.84f+flash*.55f+heat*.10f,.88f-storm*.66f+flash*.58f+heat*.035f,.66f-storm*.37f+flash*.65f-heat*.06f,
                -sunDirection.x,-sunDirection.y,-sunDirection.z);
        ambient.color.mul(daylight,daylight,daylight,1);
        sunlight.color.mul(1,.94f-warmth*.18f,.92f-warmth*.30f,1);
        sunlight.color.mul(daylight,daylight,daylight,1);
        porchLight.intensity=.65f+storm*2.25f+warmth*.75f;
        fog.color.set(.75f-storm*.41f,.79f-storm*.37f,.74f-storm*.28f,1);
        fog.color.lerp(new Color(.43f,.51f,.53f,1),typhoonFog);
        if(storm<.995f)caustics.update(ocean,sunDirection);

        // Resize/input dimensions are logical; Retina framebuffers contain more pixels.
        HdpiUtils.glViewport(0,0,width,height);
        Gdx.gl.glClearColor(.31f,.41f,.46f,1);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthMask(false);
        Gdx.gl.glDisable(GL20.GL_BLEND);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        skyShader.bind();
        skyShader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
        common(skyShader,camera,state,storm);
        skyMesh.render(skyShader,GL20.GL_TRIANGLES);

        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);

        weatherObstacles.clear();
        batch.begin(camera);
        // The source's +Z bow faces the old scene's -Z bow. Keep the shared
        // motion transform for the boat and every other on-boat object.
        boat.transform.set(boatTransform).rotate(Vector3.Y,180);
        renderSurface(boat);
        boat.calculateBoundingBox(weatherBoatBounds).mul(boat.transform);
        for (ModelInstance object : scenery) renderSurface(object);
        drawCrate(state);
        drawEquipment(state);
        castObstacles.clear();castObstacles.addAll(weatherObstacles);
        drawFish(state);
        drawLeaks(state);
        drawSharks(state);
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
                    float disturbance=0;
                    if(state.leaks!=null)for(SceneState.LeakVisual leak:state.leaks) {
                        float hitX=leak.x-Math.signum(leak.x)*(.24f+MathUtils.clamp(leak.severity,0,1)*.12f);
                        float distance=(float)Math.hypot(vertices[i]-hitX,z-leak.z);
                        disturbance+=.0025f*leak.severity*(float)Math.sin(distance*22-state.time*11)*Math.max(0,1-distance/.55f);
                    }
                    vertices[i+1]=Math.max(.7001f,FloodSurface.height(flooding,state.time,0,vertices[i],z)+slosh+disturbance);
                }
                mesh.setVertices(vertices);
            }
            for(Node node:floodPlane.nodes)invalidateSurfaces(node);

        }
        drawWave(state);
        drawWaterSplashes(state);

        if (!state.cinematic && showRod) {
            float bob = state.cameraBob;
            rodTransform.set(camera.view).inv();
            rodTransform.translate(.34f,-.43f+MathUtils.sin(state.time*5f)*bob*.018f-state.workAmount*.45f,-.64f);
            rodTransform.rotate(Vector3.X,MathUtils.sin(state.castKick*MathUtils.PI)*-32f+MathUtils.sin(state.reelKick*MathUtils.PI)*26f);
            rodTransform.rotate(Vector3.X,-state.braceAmount*28f + (state.fishing ? -4f+MathUtils.sin(state.time*3f)*1.3f : 0));
            rodTransform.rotate(Vector3.X,rodTension*12f);
            rodTransform.rotate(Vector3.Z,MathUtils.sin(state.time*.8f)*.5f-state.braceAmount*15f);
            rodTransform.rotate(Vector3.Z,rodTension*MathUtils.sin(state.time*5.3f)*1.8f);
            rod.transform.set(rodTransform);
            rodTip.set(.10f+rodSway,.65f-rodBend,-1.97f).mul(rodTransform);
            if (state.fishing) {
                    float flight=MathUtils.clamp(state.castFlight,0,1);
                    float lift=state.fishOnLine?retrievalLift(state.baitX,state.baitZ,state.time):0;
                    float biteDip=state.bite?.04f:0;
                    Vector3 end = temporary.set(state.baitX,seaHeight(state.baitX,state.baitZ,state.time)+lift+.32f-biteDip,state.baitZ);
                    end.lerp(rodTip,1-flight);
                    end.y+=MathUtils.sin(flight*MathUtils.PI)*2f;
                    // Loose while waiting; pulled straight as the fish loads the rod.
                    lineStart.set(rodTip);
                    for(int segment=1;segment<=5;segment++) {
                        float fraction=segment/5f;
                        lineEnd.set(rodTip).lerp(end,fraction);
                        lineEnd.y-=MathUtils.sin(fraction*MathUtils.PI)*.20f*(1-MathUtils.clamp(rodTension,0,1));
                        if(placeBeam(line,lineStart,lineEnd))renderSurface(line);
                        lineStart.set(lineEnd);
                    }
                    // The line attaches to the stem; the float body straddles the sampled interface.
                    bobber.transform.setToTranslation(end.x,end.y-.31f,end.z);
                    renderSurface(bobber);
                    lineEnd.set(end.x,end.y-.32f+biteDip-FishingLine.BAIT_DEPTH,end.z);
                    bait.transform.setToTranslation(lineEnd);
                    batch.render(bait,environment);
                    lineStart.set(end).add(0,-.31f,0);
                    // The submerged leader does not obstruct rain; the five air-line segments do.
                    if(placeBeam(line,lineStart,lineEnd))batch.render(line,environment);
            }
        }
        batch.end();

        // The water sees the opaque hull / islands through depth and color, before weather and held tools.
        oceanShader.bind();
        waterMaterial.capture(oceanShader);
        oceanShader.setUniformMatrix("u_projectionView",camera.combined);
        oceanShader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
        common(oceanShader,camera,state,storm);
        ocean.bind(oceanShader);
        wake.bind(oceanShader);
        caustics.bind(oceanShader);
        coast.bind(oceanShader);
        oceanShader.setUniformf("u_waterLod",waterLod.near,waterLod.far);
        oceanShader.setUniformf("u_roughness",seaRoughness);
        oceanShader.setUniformf("u_windSpeed",OceanSpectrum.wind(seaRoughness));
        oceanShader.setUniformf("u_wave",waterWarning,(float)waterSide,waterActive);
        oceanShader.setUniformi("u_hull",0);
        oceanShader.setUniformMatrix("u_hullTransform",boatTransform);
        oceanShader.setUniformMatrix("u_inverseHullTransform",inverseBoatTransform.set(boatTransform).inv());
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        // Extend only the sea to its horizon, retaining the gameplay/opaque camera's far plane.
        org.lwjgl.opengl.GL32.glEnable(org.lwjgl.opengl.GL32.GL_DEPTH_CLAMP);
        oceanMesh.render(oceanShader,GL20.GL_TRIANGLES);
        horizonMesh.render(oceanShader,GL20.GL_TRIANGLES);
        org.lwjgl.opengl.GL32.glDisable(org.lwjgl.opengl.GL32.GL_DEPTH_CLAMP);
        breakers.draw(camera,state,sunDirection,seaRoughness,storm,ocean,waterMaterial.foamTexture());

        if(state.flood>.0001f) {
            // Resolve the opaque scene plus exterior sea: interior refraction must see the floor,
            // but must never sample the hull-water surface that is currently being drawn.
            hullWaterShader.bind();
            waterMaterial.capture(hullWaterShader);
            hullWaterShader.setUniformMatrix("u_projectionView",camera.combined);
            hullWaterShader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
            hullWaterShader.setUniformMatrix("u_hullTransform",boatTransform);
            common(hullWaterShader,camera,state,storm);
            ocean.bindDerivatives(hullWaterShader);wake.bind(hullWaterShader);caustics.bind(hullWaterShader);coast.bind(hullWaterShader);
            hullWaterShader.setUniformf("u_roughness",seaRoughness);
            hullWaterShader.setUniformf("u_windSpeed",OceanSpectrum.wind(seaRoughness));
            hullWaterShader.setUniformf("u_wave",waterWarning,(float)waterSide,waterActive);
            hullWaterShader.setUniformi("u_hull",1);
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
            for(Mesh mesh:floodPlane.model.meshes)mesh.render(hullWaterShader,GL20.GL_TRIANGLES);
        }

        List<ModelInstance> foreground=new ArrayList<>();
        if (!state.cinematic && (showRod || showBucket || showHammer || showSpear
                || state.workAmount>0 || state.catchAmount>0)) {

            if(showBucket) {
                float phase=bucketCycle.phase();
                float scoop=state.bailing?MathUtils.sin(MathUtils.clamp(phase/.52f,0,1)*MathUtils.PI):0;
                float pour=state.bailing?MathUtils.sin(MathUtils.clamp((phase-.50f)/.35f,0,1)*MathUtils.PI):0;
                bucket.transform.set(camera.view).inv().translate(.39f,-.64f-scoop*.17f+pour*.16f,-.83f-pour*.14f);
                bucket.transform.rotate(Vector3.X,-9f-scoop*16f-pour*65f);
                bucket.transform.rotate(Vector3.Z,9f);
                foreground.add(bucket);
            } else if (showHammer) {
                float swing=state.workAmount*MathUtils.sin(state.time*11f);
                hammer.transform.set(camera.view).inv().translate(.37f,-.45f,-.70f);
                hammer.transform.rotate(Vector3.X,-12f-swing*35f).rotate(Vector3.Z,12f);
                foreground.add(hammer);
            } else if (showSpear) {
                float thrust=MathUtils.sin(MathUtils.clamp(state.spearKick,0,1)*MathUtils.PI);
                spear.transform.set(camera.view).inv().translate(.34f-thrust*.13f,-.39f+thrust*.12f,-.48f-thrust*.72f);
                spear.transform.rotate(Vector3.X,-thrust*6f);
                foreground.add(spear);
            } else if(showRod)foreground.add(rod);
            if(state.workAmount>0) {
                workingHand.transform.set(camera.view).inv().translate(-.19f,-.40f-MathUtils.sin(state.time*8f)*.06f,-.72f);
                workingHand.transform.rotate(Vector3.X,MathUtils.sin(state.time*8f)*9f);
                foreground.add(workingHand);
            }
            if(state.catchAmount>0&&!state.fishing) {
                ModelInstance fish=caughtFish[MathUtils.clamp(state.catchSpecies,0,caughtFish.length-1)];
                float lift=MathUtils.sin(MathUtils.clamp((1-state.catchAmount)*3f,0,1)*MathUtils.PI)*.22f;
                fish.transform.set(camera.view).inv().translate(-.22f,-.18f+lift,-1.05f);
                fish.transform.rotate(Vector3.Y,90+MathUtils.sin(state.time*15f)*12f);
                fish.transform.rotate(Vector3.Z,MathUtils.sin(state.time*19f)*9f);
                foreground.add(fish);
            }

        }
        for (ModelInstance object:foreground) collectSurface(object);
        weatherIndex=new WeatherSurfaces.Index(weatherObstacles);
        if (state.rain>.03f) drawWeather(camera,state,state.rain,false);
        float wind=Math.max(state.wind,state.storm>.7f?.6f:0);
        if (wind>.03f) drawWeather(camera,state,wind,true);
        if (!foreground.isEmpty()) {
            // Keep the existing comfortable held-tool depth layer after weather collision collection.
            Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
            batch.begin(camera);
            for (ModelInstance object:foreground) batch.render(object,environment);
            batch.end();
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

    private float seaHeight(float x, float z, float time) {
        return ocean.height(x,z)+wake.height(x,z)+WaterHazard.height(x,z,waterWarning,waterSide)*waterActive;
    }

    private void updateBoatPresentation(PerspectiveCamera source, SceneState state) {
        // Broad same-frame samples follow the swell without reacting to every short ripple.
        // Only this render camera moves: input, range checks, collision and saves use source.
        float t = state.time;
        float left=seaHeight(-4,0,t), right=seaHeight(4,0,t);
        float stern=seaHeight(0,6.5f,t), bow=seaHeight(0,-6.5f,t);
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
        float motion=state.steadyCamera&&!state.cinematic?0:1;
        // Imported floats span y=.13..67: their .40 centre is the model's physical waterline.
        // Shift the complete presentation (including feet/props), retaining deck-local domain coordinates.
        boatTransform.idt().translate(0,BoatDeck.DRAFT+heave*motion,0)
                .rotate(Vector3.Z,MathUtils.clamp(roll*motion*(state.balanceSide!=0?0:1-Math.abs(state.boatTilt))+boatHeel,-WaveHazard.CAPSIZE_DEGREES,WaveHazard.CAPSIZE_DEGREES)).rotate(Vector3.X,pitch*motion);
        renderCamera.fieldOfView=source.fieldOfView;
        renderCamera.viewportWidth=source.viewportWidth;
        renderCamera.viewportHeight=source.viewportHeight;
        renderCamera.near=source.near;
        renderCamera.far=source.far;
        renderCamera.position.set(source.position);
        renderCamera.direction.set(source.direction);
        renderCamera.up.set(source.up);
        steadyView=state.steadyCamera;
        if(!state.cinematic) {
            worldEye(source,renderCamera.position);
            worldViewDirection(source,renderCamera.direction);
            if(!steadyView)renderCamera.up.rot(boatTransform).nor();
        }
        renderCamera.update();
        porchLight.position.set(0,3.65f,2.9f).mul(boatTransform);
    }

    private Vector3 worldEye(PerspectiveCamera source,Vector3 out) {
        if(!steadyView)return out.set(source.position).mul(boatTransform);
        out.set(source.position.x,BoatDeck.FLOOR_Y,source.position.z).mul(boatTransform);
        return out.add(0,source.position.y-BoatDeck.FLOOR_Y,0);
    }

    /** Convert deck-local mouse look to the world-space direction actually rendered. */
    public Vector3 worldViewDirection(PerspectiveCamera source,Vector3 out) {
        out.set(source.direction);
        return steadyView?out:out.rot(boatTransform).nor();
    }

    private final List<WeatherSurfaces.Placed> castObstacles=new java.util.ArrayList<>();
    /** The first water intersection must be unobstructed by measured boat/prop triangles. */
    public boolean clearCastAim(PerspectiveCamera source) {
        Vector3 eye=worldEye(source,new Vector3());
        Vector3 view=worldViewDirection(source,new Vector3());
        if(debugEnabled){lastCastOrigin=vector(eye);lastCastDirection=vector(view);}
        if(view.y>=-.035f) { if(debugEnabled){lastCastClear=false;lastCastEnd=null;} return false; }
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

    private void renderSurface(ModelInstance object) {
        batch.render(object,environment);
        collectSurface(object);
    }

    private void collectSurface(ModelInstance object) {
        for (Node node:object.nodes) collectSurface(node,object.transform);
    }

    private void collectSurface(Node node, Matrix4 transform) {
        for (NodePart part:node.parts) if(part.enabled) {
            weatherObstacles.add(new WeatherSurfaces.Placed(weatherSurfaces.computeIfAbsent(
                    part.meshPart,WeatherSurfaces::from),new Matrix4(transform).mul(node.globalTransform)));
        }
        for (Node child:node.getChildren()) collectSurface(child,transform);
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
        shader.setUniformf("u_cameraPosition",camera.position);
        shader.setUniformf("u_sunDirection",sunDirection);
        shader.setUniformf("u_time",s.time);
        shader.setUniformf("u_storm",storm);
        shader.setUniformf("u_dayProgress",MathUtils.clamp(s.dayProgress,0,1));
        shader.setUniformf("u_lightning",MathUtils.clamp(s.lightning,0,1));
        shader.setUniformf("u_heat",presentationHeat(s));
        shader.setUniformf("u_fogAmount",typhoonFog);
    }

    private float presentationHeat(SceneState s) {
        return MathUtils.clamp(s.heatwave ? Math.max(.55f,s.heat) : s.heat*.38f,0,1);
    }

    private void drawEquipment(SceneState s) {
        if(!s.gearLoose)return;
        float x=s.gearX,z=s.gearZ;
        equipmentBag.transform.setToTranslation(x,BoatDeck.FLOOR_Y,z).rotate(Vector3.Y,18f).scale(.4f,.4f,.4f);
        if(s.gearLoose)equipmentBag.transform.rotate(Vector3.Z,MathUtils.sin(s.time*5.3f)*5f);
        renderOnBoat(equipmentBag);
        if(s.gearLoose) {
            float pulse=.72f+MathUtils.sin(s.time*4f)*.045f;
            warningRing.transform.setToTranslation(x,BoatDeck.FLOOR_Y+.01f,z).scale(pulse*.3f,1,pulse*.3f);
            renderOnBoat(warningRing,false);
            alertSignal.transform.setToTranslation(x,1.90f+MathUtils.sin(s.time*4f)*.04f,z);
            renderOnBoat(alertSignal,false);
        }
    }

    private void drawCrate(SceneState s) {
        float shake = s.crateLoose ? MathUtils.sin(s.time*4.7f)*.025f : 0;
        crate.transform.setToTranslation(BoatDeck.CRATE_X+shake,BoatDeck.FLOOR_Y,BoatDeck.CRATE_Z).scale(.55f,.55f,.55f);
        renderOnBoat(crate);
        if (s.crateLoose) {
            warningRing.transform.setToTranslation(BoatDeck.CRATE_X,BoatDeck.FLOOR_Y+.01f,BoatDeck.CRATE_Z).scale(.4f,1,.4f);
            renderOnBoat(warningRing,false);
        }
    }

    private void drawFish(SceneState s) {
        for(FishView fish:s.fish) {
            float y=seaHeight(fish.x(),fish.z(),s.time)-FishingLine.BAIT_DEPTH;
            if(fish.activity()==FishView.Activity.HOOKED)y+=retrievalLift(fish.x(),fish.z(),s.time);
            float heading=fish.heading()+MathUtils.sin(s.time*8+fish.id())*3f;
            float nose=fishNoseOffsets[fish.species().ordinal()];
            ModelInstance model=caughtFish[fish.species().ordinal()];
            // Near-surface fish periodically break the interface; refraction uses the real mesh below it.
            model.transform.setToTranslation(fish.x()-MathUtils.sinDeg(heading)*nose,
                y,fish.z()+MathUtils.cosDeg(heading)*nose)
                .rotate(Vector3.Y,-heading).scale(SWIMMING_FISH_SCALE,SWIMMING_FISH_SCALE,SWIMMING_FISH_SCALE);
            batch.render(model,environment);
        }
    }
    private float retrievalLift(float x,float z,float time) {
        Vector3 local=new Vector3(x,seaHeight(x,z,time),z).mul(new Matrix4(boatTransform).inv());
        return BoatDeck.retrievalLift(local.x,local.z);
    }

    private void drawLeaks(SceneState s) {
        if (s.leaks == null) return;
        for (SceneState.LeakVisual leak : s.leaks) {
            float severity = MathUtils.clamp(leak.severity,0,1);
            warningRing.transform.setToTranslation(leak.x,1.10f,leak.z).scale(.18f,1,.18f);
            renderOnBoat(warningRing,false);
            for (int k=0;k<18;k++) {
                float f = fract(s.time*(2.2f+severity)+k*.618034f);
                float inward = leak.x>0 ? -1f : 1f;
                float spread=(fract(k*.754877f)-.5f)*.08f*f;
                float y=1.08f+f*.07f-f*f*.34f;
                waterDroplet.transform.setToTranslation(leak.x+inward*f*(.24f+severity*.12f),y,leak.z+spread);
                float size=.28f+.27f*fract(k*.4142f);
                waterDroplet.transform.scale(size,size*.8f,size);
                renderOnBoat(waterDroplet,false);
            }
        }
    }

    private void drawSharks(SceneState s) {
        if (s.sharks == null) return;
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
            shark.transform.setToTranslation(x,y,z).rotate(Vector3.Y,facing).scale(1.1f,1.1f,1.1f);
            renderSurface(shark);
            sharkTail.transform.set(shark.transform).translate(0,0,.83f).rotate(Vector3.Y,MathUtils.sin(phase*7f)*22f);
            renderSurface(sharkTail);
            float pulse=.85f+MathUtils.sin(s.time*5f)*.035f;
            warningRing.transform.setToTranslation(x,y+.12f,z).rotate(Vector3.Y,facing).scale(pulse,1,pulse*1.35f);
            batch.render(warningRing,environment);
            alertSignal.transform.setToTranslation(x,y+1.2f+MathUtils.sin(s.time*5f)*.05f,z);
            batch.render(alertSignal,environment);
        }
    }

    private void drawWave(SceneState s) {
        float warning = MathUtils.clamp(s.waveWarning,0,1);
        float impact = MathUtils.clamp(s.waveImpact,0,1);
        float side=s.balanceSide<0?-1:1;
        if(s.braceAmount>.5f&&!s.cinematic) {
            braceArms.transform.idt();
            renderOnBoat(braceArms,false);
        }
        if (impact > .01f) {
            for (int k=0;k<48;k++) {
                float seed = rainSeeds[k*4];
                float phase = fract(s.time*.65f+seed*3f);
                float x = side*(4.05f-phase*(1.7f+impact*1.4f));
                float y = 1.2f+MathUtils.sin(phase*MathUtils.PI)*(1.1f+impact*2.1f);
                float z = (rainSeeds[k*4+1]-.5f)*13.5f;
                foam.transform.setToTranslation(x,y,z).scale(.55f+impact,.8f+impact*1.4f,.55f+impact);
                foam.transform.rotate(Vector3.Z,-phase*80f);
                batch.render(foam,environment);
            }
        }
    }

    private void drawWaterSplashes(SceneState s) {
        if(s.bailing&&s.flood>0)for(int k=0;k<24;k++) {
            float phase=bucketCycle.phase(),f=(phase-.52f-k*.0025f)/.30f;
            if(f<0||f>1)continue;
            float side=s.playerX<0?-1:1;
            Vector3 start=new Vector3(s.playerX,1.55f,s.playerZ).mul(boatTransform);
            Vector3 end=new Vector3(s.playerX+side*2.6f,0,s.playerZ+(fract(k*.618f)-.5f)*.3f).mul(boatTransform);
            end.y=seaHeight(end.x,end.z,s.time);
            start.lerp(end,f);start.y+=MathUtils.sin(f*MathUtils.PI)*.35f;
            float size=.6f+.35f*fract(k*.754f);
            waterDroplet.transform.setToTranslation(start).scale(size,size*1.15f,size);
            batch.render(waterDroplet,environment);
        }
        for(int event=0;event<8;event++) {
            float age=s.time-wake.splashes[event*3+2];if(age<0||age>1.1f)continue;
            float x=wake.splashes[event*3],z=wake.splashes[event*3+1];
            for(int p=0;p<12;p++) {
                float angle=p*MathUtils.PI2/12,speed=.55f+(p%3)*.25f;
                float px=x+MathUtils.cos(angle)*age*speed,pz=z+MathUtils.sin(angle)*age*speed;
                float y=seaHeight(px,pz,s.time)+.05f+Math.max(0,age*(2.8f+(p%4)*.2f)-4.9f*age*age);
                float size=Math.max(.02f,(1-age/1.1f)*.35f);
                waterDroplet.transform.setToTranslation(px,y,pz).scale(size*4,size*5,size*4);batch.render(waterDroplet,environment);
            }
        }
    }

    private void drawWeather(PerspectiveCamera camera, SceneState s, float intensity, boolean wind) {
        int offset=0;
        Vector3 start=new Vector3(),end=new Vector3(),upstream=new Vector3(),sideA=new Vector3(),sideB=new Vector3(),fall=new Vector3(-intensity*.58f,-1,.12f);
        if (wind) {
            int count=Math.min(72,(int)(intensity*72));
            for (int i=0;i<count;i++) {
                int seed=i*4;
                float z=MathUtils.lerp(weatherBoatBounds.min.z-10,weatherBoatBounds.max.z+10,rainSeeds[seed+1]);
                float y=MathUtils.lerp(Math.max(2.7f,weatherBoatBounds.min.y+.3f),weatherBoatBounds.max.y+9,rainSeeds[seed+2]);
                float dz=z-MathUtils.clamp(z,weatherBoatBounds.min.z,weatherBoatBounds.max.z);
                float dy=y-MathUtils.clamp(y,weatherBoatBounds.min.y,weatherBoatBounds.max.y);
                float reach=(float)Math.sqrt(Math.max(0,14.7f*14.7f-dz*dz-dy*dy));
                start.set(weatherBoatBounds.min.x-reach,y,z);
                float span=weatherBoatBounds.max.x-weatherBoatBounds.min.x+reach*2;
                float life=fract(rainSeeds[seed]+s.time*(.12f+intensity*.08f));
                float head=life*span, length=2.6f+rainSeeds[seed+3]*1.2f;
                int points=windPaths.build(windPoints,weatherIndex,weatherBoatBounds,start,head+length,s.time,
                        rainSeeds[seed+3],p -> p.y>ocean.maximumHeight+4?ocean.maximumHeight+3:seaHeight(p.x,p.z,s.time));
                float fade=MathUtils.clamp(life*10,0,1)*MathUtils.clamp((1-life)*10,0,1);
                int curved=windPaths.curve(windPoints,points,head,length,weatherIndex);
                Vector3[] curve=windPaths.curve;
                float total=0;
                for(int j=1;j<curved;j++)total+=curve[j-1].dst(curve[j]);
                float travelled=0;
                upstream.setZero();
                for (int j=1;j<curved;j++) {
                    start.set(curve[j-1]);end.set(curve[j]);
                    float next=travelled+start.dst(end);
                    float wa=.09f*MathUtils.sin(MathUtils.PI*travelled/total);
                    float wb=.09f*MathUtils.sin(MathUtils.PI*next/total);
                    if(j==1)upstream.set(end).sub(start).crs(temporary.set(camera.position).sub(start)).nor();
                    sideA.set(upstream).scl(wa);
                    sideB.set(curve[Math.min(curved-1,j+1)]).sub(curve[j-1]).crs(temporary.set(camera.position).sub(end)).nor();
                    if(sideB.dot(upstream)<0)sideB.scl(-1);
                    upstream.set(sideB);sideB.scl(wb);
                    offset=weatherQuad(offset,start,end,sideA,sideB,.22f*intensity*fade,.22f*intensity*fade);
                    travelled=next;
                }
            }
        } else {
            int count=Math.min(RAIN_LIMIT,(int)(intensity*RAIN_LIMIT));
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

        // Weathered wheelhouse, forward porch, and warm practical lighting.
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

        // Stern ladder, lifebuoy, small air vent, and exhaust.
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

        // A working mast and rigging, all concentrated along the deck edge.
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

        // Rope coils, bollards, side fenders, a rolled net, and wooden tool boxes.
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
                // Bent outrigger arms are built from bamboo segments lashed at the joints.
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
        Material alert=emissive("companion-alert","ffd483",.72f);
        b.beam(alert,0,.12f,0,0,.33f,0,.027f,7);
        b.sphere(alert,0,.04f,0,.068f,.068f,.068f,7);
        return keep(b.end());
    }

    private Model buildEquipmentBag() {
        Shapes b=new Shapes();
        Material canvas=matte("gear-canvas","596f67");
        Material seam=matte("gear-seam","344d4e");
        b.box(seam,.61f,.15f,.44f,0,.10f,0);
        b.sphere(canvas,0,.24f,0,.70f,.39f,.48f,8);
        for(int side:new int[]{-1,1}) {
            b.box(orange,.050f,.025f,.44f,side*.21f,.39f,0);
            b.box(orange,.050f,.28f,.022f,side*.21f,.25f,-.235f);
            b.box(orange,.050f,.28f,.022f,side*.21f,.25f,.235f);
        }
        b.beam(rope,-.14f,.39f,0,-.12f,.55f,0,.024f,6);
        b.beam(rope,-.12f,.55f,0,.12f,.55f,0,.024f,6);
        b.beam(rope,.12f,.55f,0,.14f,.39f,0,.024f,6);
        b.box(brass,.045f,.035f,.065f,0,.427f,-.04f);
        b.beam(woodDark,-.49f,.16f,-.32f,.17f,.40f,.20f,.025f,7);
        b.beam(brass,.17f,.40f,.20f,.57f,.54f,.49f,.011f,6);
        b.sphere(darkMetal,-.20f,.28f,-.10f,.13f,.15f,.10f,7);
        return keep(b.end());
    }

    private Model buildBucket() {
        Shapes b=new Shapes();
        Material steel=metal("bucket-steel","a2b4b1",25f);
        Material inside=matte("bucket-inside","4b6268");
        Material water=metal("bucket-water","679fa5",48f);
        Material sleeve=matte("bucket-jacket","2f535f");
        Material glove=matte("bucket-glove","bd956b");
        for(int j=0;j<14;j++) {
            float a=j*MathUtils.PI2/14,c=(j+1)*MathUtils.PI2/14;
            Vector3 at=new Vector3(MathUtils.cos(a)*.215f,.35f,MathUtils.sin(a)*.215f);
            Vector3 ct=new Vector3(MathUtils.cos(c)*.215f,.35f,MathUtils.sin(c)*.215f);
            Vector3 ab=new Vector3(MathUtils.cos(a)*.165f,0,MathUtils.sin(a)*.165f);
            Vector3 cb=new Vector3(MathUtils.cos(c)*.165f,0,MathUtils.sin(c)*.165f);
            b.quad(steel,ab,cb,ct,at);
            b.beam(creamShade,at.x,at.y,at.z,ct.x,ct.y,ct.z,.013f,5);
            b.triangle(inside,new Vector3(0,.01f,0),ab,cb);
            b.triangle(water,new Vector3(0,.25f,0),new Vector3(MathUtils.cos(a)*.195f,.25f,MathUtils.sin(a)*.195f),
                    new Vector3(MathUtils.cos(c)*.195f,.25f,MathUtils.sin(c)*.195f));
        }
        b.beam(darkMetal,-.213f,.29f,0,-.16f,.58f,0,.012f,6);
        b.beam(darkMetal,-.16f,.58f,0,.16f,.58f,0,.012f,6);
        b.beam(darkMetal,.16f,.58f,0,.213f,.29f,0,.012f,6);
        b.beam(woodDark,-.05f,.58f,0,.08f,.58f,0,.025f,7);
        b.sphere(glove,.06f,.575f,.015f,.15f,.13f,.18f,7);
        b.beam(sleeve,.09f,.56f,.10f,.60f,-.24f,1.20f,.084f,7);
        return keep(b.end());
    }

    private Model buildBraceArms() {
        Shapes b=new Shapes();
        Material sleeve=matte("brace-sleeve","2f535f"),skin=matte("brace-hand","bd956b");
        // Runtime rails 0128/0162, after boat yaw: |x|=.586..966, y=1.186..1.380.
        // Grip above the benches, between canopy posts at z=.55 and z=3.55.
        for(int side:new int[]{-1,1}) {
            b.beam(sleeve,side*.23f,1.65f,1.50f,side*.48f,1.38f,1.30f,.12f,8);
            b.beam(sleeve,side*.48f,1.38f,1.30f,side*.89f,1.28f,1.10f,.10f,8);
            b.box(skin,.13f,.10f,.19f,side*.91f,1.28f,1.10f);
        }
        return keep(b.end());
    }

    private Model buildCrate() {
        Shapes b=new Shapes();
        b.box(woodDark,1.10f,.10f,1.20f,0,.05f,0);
        for(int k=0;k<3;k++) {
            float y=.17f+k*.21f;
            b.box(wood,1.10f,.17f,.08f,0,y,-.57f);
            b.box(woodLight,1.10f,.17f,.08f,0,y,.57f);
            b.box(woodLight,.08f,.17f,1.12f,-.51f,y,0);
            b.box(wood,.08f,.17f,1.12f,.51f,y,0);
        }
        for(int x : new int[]{-1,1}) for(int z : new int[]{-1,1}) b.box(woodDark,.09f,.73f,.09f,x*.50f,.36f,z*.54f);
        b.box(creamShade,.86f,.06f,.95f,0,.30f,0);
        Material fishSilver=metal("catch-silver","b1c5bd",35f);
        Material fishBack=matte("catch-back","446c70");
        for(int k=0;k<5;k++) {
            float x=-.31f+(k%3)*.29f, z=-.27f+(k/3)*.48f;
            b.sphere(fishSilver,x,.39f,z,.18f,.12f,.46f,7);
            b.sphere(fishBack,x,.43f,z-.025f,.12f,.07f,.31f,6);
            b.triangle(fishBack,new Vector3(x,.39f,z+.16f),new Vector3(x-.12f,.39f,z+.30f),new Vector3(x+.12f,.39f,z+.30f));
        }
        b.beam(rope,-.47f,.72f,-.54f,.47f,.72f,.54f,.021f,5);
        b.beam(rope,.47f,.72f,-.54f,-.47f,.72f,.54f,.021f,5);
        return keep(b.end());
    }

    private Model buildRod(int level) {
        Shapes b=new Shapes();
        Material sleeve=matte("fisherman-jacket","2f535f");
        Material glove=matte("weathered-glove","bd956b");
        b.beam(sleeve,.13f,-.17f,.49f,.015f,-.01f,.04f,.087f,7);
        b.sphere(glove,.01f,.015f,-.035f,.17f,.15f,.24f,7);
        Material shaft=level==0?woodDark:level==1?hullBlue:darkMetal;
        Material trim=level==2?brass:level==1?metal:woodLight;
        b.beam(shaft,0,-.06f,.12f,.025f,.06f,-.30f,level==2?.045f:.033f,9);
        if(level>0) {
            for(int ring=0;ring<5+level*2;ring++)
                b.beam(trim,0,-.045f+ring*.012f,.08f-ring*.045f,.008f,-.03f+ring*.012f,.055f-ring*.045f,.041f,8);
            b.sphere(trim,-.10f,-.045f,-.18f,.22f,.20f,.15f,10);
            b.box(level==2?orange:cream,.075f,.08f,.16f,.025f,.08f,-.34f);
        }
        // Enough sections for a continuous flexing arc, retaining the existing materials/taper.
        for(int section=0;section<12;section++) {
            float a=section/12f,c=(section+1)/12f;
            Material finish=a<.35f?(level==0?brass:shaft):a<.75f?(level==2?brass:hullShadow):orange;
            b.beam(finish,.025f+a*.075f,.06f+a*.59f,-.30f-a*1.67f,
                    .025f+c*.075f,.06f+c*.59f,-.30f-c*1.67f,MathUtils.lerp(.020f+level*.003f,.006f,a),7);
        }
        b.beam(brass,-.075f,-.045f,-.18f,.075f,-.045f,-.18f,.078f,10);
        b.beam(darkMetal,-.09f,-.045f,-.18f,-.13f,-.12f,-.18f,.016f,6);
        b.beam(woodDark,-.13f,-.12f,-.18f,-.20f,-.12f,-.18f,.025f,7);
        for(int k=0;k<4;k++) {
            float t=(k+1)/4f;
            b.beam(brass,.026f+t*.075f,.06f+t*.59f,-.3f-t*1.67f,.063f+t*.075f,.07f+t*.59f,-.3f-t*1.67f,.010f,5);
        }
        return keep(b.end());
    }

    /** Bend the existing shaft and guides together; grip/hand stay rigid. No models are rebuilt per frame. */
    private static final class RodFlex {
        private final List<Mesh> meshes = new ArrayList<>();
        private final List<float[]> rest = new ArrayList<>(), deformed = new ArrayList<>();
        private float lastBend=Float.NaN,lastSway=Float.NaN;
        RodFlex(Model model) {
            for(Mesh mesh:model.meshes) {
                float[] vertices=new float[mesh.getNumVertices()*mesh.getVertexSize()/4];
                mesh.getVertices(vertices);
                meshes.add(mesh);rest.add(vertices);deformed.add(vertices.clone());
            }
        }
        void apply(float bend,float sway) {
            if(bend==lastBend&&sway==lastSway)return;
            lastBend=bend;lastSway=sway;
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
    }

    private Model buildWorkingHand() {
        Shapes b=new Shapes();
        Material sleeve=matte("working-sleeve","2f535f"),skin=matte("working-hand","bd956b");
        b.beam(sleeve,-.30f,-.30f,.65f,0,0,.05f,.085f,7);
        b.sphere(skin,0,.02f,-.035f,.16f,.10f,.24f,8);
        for(int i=0;i<4;i++)b.beam(skin,-.055f+i*.035f,.02f,-.10f,-.055f+i*.035f,.01f,-.23f,.018f,6);
        return keep(b.end());
    }

    private Model buildHammer() {
        Shapes b=new Shapes();
        Material sleeve=matte("hammer-sleeve","2f535f"),skin=matte("hammer-hand","bd956b");
        b.beam(woodDark,0,-.16f,.15f,0,.40f,-.11f,.038f,8);
        b.beam(woodLight,.008f,-.10f,.12f,.008f,.38f,-.10f,.023f,7);
        b.box(metal,.35f,.17f,.18f,0,.43f,-.13f);
        b.box(darkMetal,.055f,.19f,.20f,-.18f,.43f,-.13f);
        b.beam(metal,.15f,.43f,-.13f,.24f,.35f,-.13f,.033f,6);
        b.beam(sleeve,.24f,-.25f,.60f,.02f,-.07f,.10f,.085f,7);
        b.sphere(skin,.012f,-.065f,.085f,.17f,.15f,.22f,8);
        return keep(b.end());
    }

    private Model buildSpear() {
        Shapes b=new Shapes();
        Material sleeve=matte("spear-sleeve","2f535f"), skin=matte("spear-hand","bd956b");
        b.beam(woodDark,0,-.02f,.65f,0,.16f,-1.66f,.031f,8);
        b.beam(woodLight,0,.04f,-.18f,0,.13f,-1.35f,.026f,8);
        for(int ring=0;ring<6;ring++) b.beam(rope,0,.025f+ring*.002f,.05f-ring*.035f,0,.027f+ring*.002f,.035f-ring*.035f,.036f,7);
        b.beam(metal,0,.15f,-1.53f,0,.17f,-1.78f,.036f,8);
        Vector3 point=new Vector3(0,.21f,-2.12f);
        Vector3 left=new Vector3(-.075f,.18f,-1.76f), right=new Vector3(.075f,.18f,-1.76f);
        Vector3 top=new Vector3(0,.23f,-1.76f), bottom=new Vector3(0,.13f,-1.76f);
        b.triangle(metal,left,top,point);b.triangle(creamShade,top,right,point);
        b.triangle(metal,right,bottom,point);b.triangle(darkMetal,bottom,left,point);
        b.beam(sleeve,.24f,-.18f,.64f,.035f,0,.09f,.086f,7);
        b.sphere(skin,.015f,.015f,.015f,.17f,.15f,.24f,8);
        return keep(b.end());
    }

    private Model buildShark() {
        Shapes b=new Shapes();
        Material back=matte("shark-back","647f88"), belly=matte("shark-belly","b9c9c4");
        Material fin=matte("shark-fin","48636d"), eye=matte("shark-eye","182b30");
        b.sphere(back,0,0,0,.68f,.48f,1.96f,10);
        b.sphere(belly,0,-.105f,-.22f,.58f,.24f,1.65f,9);
        b.sphere(back,0,.015f,-.80f,.52f,.32f,.69f,9);
        b.sphere(belly,0,-.10f,-.85f,.43f,.15f,.57f,8);
        Vector3 dorsalTip=new Vector3(0,.89f,.18f);
        Vector3 dorsalFront=new Vector3(0,.17f,-.38f), dorsalRear=new Vector3(0,.17f,.55f);
        Vector3 dorsalLeft=new Vector3(-.075f,.17f,.04f), dorsalRight=new Vector3(.075f,.17f,.04f);
        b.triangle(fin,dorsalFront,dorsalLeft,dorsalTip);b.triangle(fin,dorsalLeft,dorsalRear,dorsalTip);
        b.triangle(back,dorsalRear,dorsalRight,dorsalTip);b.triangle(back,dorsalRight,dorsalFront,dorsalTip);
        for(int side:new int[]{-1,1}) {
            b.triangle(fin,new Vector3(side*.23f,-.02f,-.38f),new Vector3(side*.99f,-.035f,.30f),new Vector3(side*.24f,-.04f,.37f));
            b.triangle(back,new Vector3(side*.17f,-.02f,.48f),new Vector3(side*.48f,-.06f,.79f),new Vector3(side*.13f,-.035f,.79f));
            b.sphere(eye,side*.218f,.10f,-.82f,.045f,.045f,.045f,6);
            b.sphere(cream,side*.224f,.113f,-.832f,.012f,.012f,.012f,5);
            for(int gill=0;gill<3;gill++)
                b.beam(fin,side*.30f,.075f,-.50f+gill*.075f,side*.31f,-.045f,-.46f+gill*.075f,.008f,4);
        }
        b.beam(eye,-.17f,-.055f,-1.035f,.17f,-.055f,-1.035f,.011f,5);
        return keep(b.end());
    }

    private Model buildSharkTail() {
        Shapes b=new Shapes();
        Material tail=matte("shark-tail","48636d");
        b.sphere(tail,0,0,.10f,.25f,.23f,.59f,8);
        b.triangle(tail,new Vector3(0,0,.27f),new Vector3(0,.66f,.82f),new Vector3(0,.15f,.66f));
        b.triangle(tail,new Vector3(0,0,.27f),new Vector3(0,.15f,.66f),new Vector3(0,-.43f,.73f));
        return keep(b.end());
    }

    private Model buildCaughtFish(int species) {
        Shapes b=new Shapes();
        // Stable species order matches SceneState.catchSpecies; size is a silhouette choice,
        // not a function of enum ordinal or rarity. All seven assets are built once.
        String[] bodyColors={"cbd5d0","70bfb3","d9b457","84b8d9","c0d4bf","6dabc4","d98575"};
        String[] finColors={"657d8a","356c75","96713a","35658d","567967","355b6b","984b50"};
        float[] profile=switch(species) {
            case 1 -> new float[]{.54f,.145f,.20f}; // deep reef bream
            case 2 -> new float[]{.66f,.18f,.225f}; // golden trevally
            case 3 -> new float[]{.47f,.10f,.12f};  // blue sardine
            case 4 -> new float[]{.45f,.075f,.085f};// slender anchovy
            case 5 -> new float[]{.65f,.125f,.16f}; // long mackerel
            case 6 -> new float[]{.56f,.16f,.24f};  // tall red snapper
            default -> new float[]{.42f,.11f,.1375f};
        };
        float length=profile[0],width=profile[1],height=profile[2];
        Material body=metal("fish-body-"+species,bodyColors[species],35f);
        Material fin=matte("fish-fin-"+species,finColors[species]);
        Material belly=matte("fish-belly-"+species,species==6?"efc2a1":species==2?"efdab1":"dce1d3");
        b.sphere(body,0,0,0,width,height,length,10);
        b.sphere(belly,0,-height*.13f,-length*.02f,width*.89f,height*.65f,length*.88f,9);
        // Vertical forked tails and dorsal fins remain readable in the side-on catch pose.
        fishFin(b,fin,new Vector3(0,0,length*.39f),new Vector3(0,height*.72f,length*.76f),new Vector3(0,0,length*.60f));
        fishFin(b,fin,new Vector3(0,0,length*.39f),new Vector3(0,0,length*.60f),new Vector3(0,-height*.64f,length*.76f));
        fishFin(b,fin,new Vector3(0,height*.43f,-length*.19f),new Vector3(0,height*.86f,-length*.02f),new Vector3(0,height*.41f,length*.24f));
        for(int side:new int[]{-1,1}) {
            b.sphere(darkMetal,side*width*.36f,height*.19f,-length*.32f,.025f,.025f,.025f,6);
            b.sphere(cream,side*width*.40f,height*.22f,-length*.325f,.008f,.008f,.008f,5);
            fishFin(b,fin,new Vector3(side*width*.40f,0,-length*.18f),new Vector3(side*width*.72f,-height*.30f,length*.07f),new Vector3(side*width*.35f,-height*.20f,0));
            if(species==3) { // Sardine's dark flank dots distinguish it from silver sprat.
                for(int dot=0;dot<4;dot++) b.sphere(fin,side*width*.46f,height*.12f,-length*.12f+dot*length*.09f,.012f,.012f,.015f,5);
            } else if(species==4) {
                Material stripe=matte("anchovy-stripe-"+side,"d5bc68");
                b.beam(stripe,side*width*.40f,0,-length*.29f,side*width*.40f,0,length*.29f,.007f,5);
            } else if(species==5) {
                for(int stripe=0;stripe<5;stripe++) {
                    float z=-length*.21f+stripe*length*.10f;
                    b.beam(fin,side*width*.37f,height*.30f,z,side*width*.48f,0,z+length*.065f,.009f,5);
                }
            }
        }
        if(species==6) { // Snapper's spiny dorsal outline is visible even in dim weather.
            for(int spike=0;spike<5;spike++) {
                float z=-length*.25f+spike*length*.09f;
                fishFin(b,fin,new Vector3(0,height*.43f,z),new Vector3(0,height*.77f,z+length*.035f),new Vector3(0,height*.43f,z+length*.09f));
            }
        }
        return keep(b.end());
    }

    private static void fishFin(Shapes b,Material material,Vector3 a,Vector3 c,Vector3 d) {
        b.triangle(material,a,c,d);
        b.triangle(material,d,c,a);
    }

    private Model buildIslands() {
        Shapes b=new Shapes();
        Material[] colors={matte("coast-near","45656a"),matte("coast-mid","637c7c"),matte("coast-far","7d9190")};
        Random random=new Random(2705);
        float[][] islands={{-122,-184,70,24},{146,-237,94,32},{-255,43,88,29},{229,132,62,22},{-44,330,132,38}};
        for(int index=0;index<islands.length;index++) {
            float[] island=islands[index];
            int n=12;
            Vector3[] perimeter=new Vector3[n];
            for(int k=0;k<n;k++) {
                float a=k*MathUtils.PI2/n;
                float r=island[2]*(.68f+random.nextFloat()*.32f);
                perimeter[k]=new Vector3(island[0]+MathUtils.cos(a)*r,-.45f,island[1]+MathUtils.sin(a)*r*.42f);
            }
            Vector3 peak=new Vector3(island[0]-island[2]*.13f,island[3],island[1]);
            for(int k=0;k<n;k++) b.triangle(colors[(index+k)%3],perimeter[k],perimeter[(k+1)%n],peak);
            for(int k=0;k<4;k++) {
                float x=island[0]+(random.nextFloat()-.5f)*island[2];
                b.cone(colors[(index+1)%3],x,island[3]*.35f,island[1]-island[2]*.12f,18f,18f+random.nextFloat()*15f,15f,5);
            }
        }
        return keep(b.end());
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
        Mesh replacement;
        try { replacement = buildOceanMesh(); }
        catch (RuntimeException e) { waterLod = previous; throw e; }
        oceanMesh.dispose();
        oceanMesh = replacement;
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
        int t=0;
        for(int z=0;z<n;z++) for(int x=0;x<n;x++) {
            short a=(short)(z*side+x),b=(short)(a+1),c=(short)(a+side),d=(short)(c+1);
            indices[t++]=a;indices[t++]=c;indices[t++]=b;
            indices[t++]=b;indices[t++]=c;indices[t++]=d;
        }
        Mesh mesh=new Mesh(true,side*side,indices.length,new VertexAttribute(VertexAttributes.Usage.Position,3,"a_position"));
        mesh.setVertices(vertices);mesh.setIndices(indices);
        return mesh;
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

    private static ShaderProgram shader(String name) {
        String vertex=Gdx.files.internal("shaders/"+name+".vert").readString(),fragment=Gdx.files.internal("shaders/"+(name.equals("hullwater")?"ocean":name)+".frag").readString();
        if(name.equals("ocean")||name.equals("hullwater")){String shore=Gdx.files.internal("shaders/coast.glsl").readString();vertex=vertex.replace("#include coast.glsl",shore);fragment=fragment.replace("#include coast.glsl",shore);}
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
        batch.dispose();
        skyMesh.dispose();oceanMesh.dispose();horizonMesh.dispose();rainMesh.dispose();
        skyShader.dispose();oceanShader.dispose();hullWaterShader.dispose();rainShader.dispose();
        ocean.dispose();waterMaterial.dispose();wake.dispose();caustics.dispose();breakers.dispose();coast.dispose();
        toolIcons.dispose();
        for(Model model:ownedModels)model.dispose();
        ownedModels.clear();scenery.clear();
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
