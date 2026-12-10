package com.mariana.render;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.g3d.utils.DefaultTextureBinder;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.RenderContext;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.ArtifactInspection;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws the Artifact Carlo is holding, close in front of his eyes, over the live frame. Each Artifact's model is
 * loaded the first time he picks it up, centred on its own bounds and framed so it fits whichever way he turns it.
 * Its front faces him at yaw 0, pitch 0; papers stand upright so he can read them.
 *
 * <p>This draws only the Artifact: dim the world behind it first (see {@link ArtifactInspection#backdrop()}).
 * It clears the depth buffer, never colour.
 */
public final class ArtifactInspector implements Disposable {
    /** Inspection camera: field of view (degrees) and clip planes (metres). */
    public static final float FIELD_OF_VIEW = 34f, NEAR = .015f, FAR = 20f;
    /** Room around the Artifact's bounding sphere at zoom 1. */
    public static final float MARGIN = 1.28f;
    /** How far above the middle of the screen the Artifact sits at zoom 1, clear of the dialogue box and top header. */
    public static final float LIFT = .05f;
    /** The pick-up: the Artifact grows from this scale, rises from this many radii below and turns in by this much. */
    private static final float OPEN_SCALE = .84f, OPEN_DROP = .35f, OPEN_TURN = -22f;

    static final String PORTRAIT = "family-picture", BUCKET = "bucket";
    /** The house atlas cell holding the family portrait print (runtime UVs, v down), as the house mesh maps it. */
    static final float PORTRAIT_U0 = .0035f, PORTRAIT_V0 = .0035f, PORTRAIT_U1 = .2465f, PORTRAIT_V1 = .2465f;
    /** The framed family picture: outer size, frame border, bevel and print depth (metres). */
    static final float FRAME_W = .44f, FRAME_H = .32f, FRAME_D = .032f, FRAME_BORDER = .036f, FRAME_FLAT = .022f,
        PRINT_DEPTH = .014f;
    /** Metres per repeat of the house's wood-framing texture, as the house maps it. */
    private static final float WOOD_TILE = 1.15f;

    /**
     * How an Artifact is held. {@code upright} turns the model in its own space so its front faces +Z and its top is
     * up; {@code tilt} then tips its top toward Carlo in his view, after the turn, so a tin or bucket keeps showing
     * its top while he spins it. A {@code metal} Artifact gets the brighter light: bare metal takes almost nothing
     * from a dim ambient and would sink into the darkened world.
     */
    private record Pose(String path, float upright, float tilt, boolean metal) {
        Pose(String path, float upright, float tilt) { this(path, upright, tilt, false); }
    }

    private static final Map<String, Pose> POSES = Map.of(
        // Framed print on the wall, front +Z, upright.
        "exam-result", new Pose("models/prop/exam-result/exam-result.g3db", 0, 0),
        // Lies on the nightstand, brand panel +Z: tip its lid toward Carlo so he sees the receipts in the gap.
        "medicine-tin", new Pose("models/prop/medicine-tin/medicine-tin.g3db", 0, 22),
        // Pinned to the wall, front +Z, upright.
        "acceptance-letter", new Pose("models/prop/acceptance-letter/acceptance-letter.g3db", 0, 0),
        // Lies flat, reading the right way up from +Z with its top edge at -Z: stand it up facing him.
        "tuition-receipts", new Pose("models/prop/tuition-receipts/tuition-receipts.g3db", 90, 0),
        // Hangs on the kitchen wall, front +Z, upright.
        "old-calendar", new Pose("models/prop/old-calendar/old-calendar.g3db", 0, 0),
        // Stapled to the pole, front +Z, upright.
        "brownout-notice", new Pose("models/prop/brownout-notice/brownout-notice.g3db", 0, 0),
        // Stands on the floor: a slight tip shows its rim and handle.
        BUCKET, new Pose(null, 0, 14, true),
        // Built here from the house's own textures, front +Z, upright.
        PORTRAIT, new Pose(null, 0, 0));

    /** One Artifact ready to draw: its instance, the model this owns (if any) and its framing. */
    private static final class Held {
        final ModelInstance item;
        final Model owned;
        final Matrix4 upright;
        final Vector3 centre;
        final float radius, tilt;
        final boolean metal;

        Held(ModelInstance item, Model owned, Pose pose) {
            this.item = item;
            this.owned = owned;
            upright = new Matrix4().setToRotation(Vector3.X, pose.upright());
            BoundingBox bounds = item.calculateBoundingBox(new BoundingBox());
            centre = bounds.getCenter(new Vector3());
            radius = Math.max(.02f, bounds.getDimensions(new Vector3()).len() * .5f);
            tilt = pose.tilt();
            metal = pose.metal();
        }
    }

    private final RealisticAssets assets;
    private final Model bucketModel;
    private final Map<String, Held> held = new HashMap<>();
    private final PerspectiveCamera camera = new PerspectiveCamera();
    private final Environment light = new Environment(), metalLight = new Environment();
    // Material textures start at unit 1: unit 0 is left to asset.frag's shadow sampler.
    private final RenderContext context = new RenderContext(new DefaultTextureBinder(DefaultTextureBinder.LRU, 1, 10));
    private final ModelBatch batch;
    private int retroStyle;
    private boolean celShading;

    /**
     * @param assets      the game's shared asset cache, so the Artifacts reuse textures already on the GPU
     * @param bucketModel Papa's bucket as the world draws it; borrowed, never disposed here
     */
    public ArtifactInspector(RealisticAssets assets, Model bucketModel) {
        this.assets = assets;
        this.bucketModel = bucketModel;
        // A warm room ambient, a soft key from front-left above and a cool rim from behind right. Kept low enough
        // that a white sheet facing Carlo stays below full white in the unlit (stock) shader too.
        light.set(ColorAttribute.createAmbientLight(.44f, .41f, .37f, 1f));
        light.add(new DirectionalLight().set(.60f, .55f, .47f, .46f, -.50f, -.73f));
        light.add(new DirectionalLight().set(.20f, .24f, .31f, -.50f, -.32f, .80f));
        // Galvanised zinc: a bright room for its sky reflection and a stronger key for its sheen.
        metalLight.set(ColorAttribute.createAmbientLight(1.05f, 1.0f, .93f, 1f));
        metalLight.add(new DirectionalLight().set(1.10f, 1.0f, .86f, .46f, -.50f, -.73f));
        metalLight.add(new DirectionalLight().set(.42f, .48f, .58f, -.50f, -.32f, .80f));
        batch = new ModelBatch(context, new DefaultShaderProvider() {
            @Override protected Shader createShader(Renderable renderable) {
                return new RealisticAssets.AssetShader(renderable, config) {
                    @Override public void begin(Camera camera, RenderContext context) {
                        super.begin(camera, context);
                        // The held Artifact is in no sun and under no sea: every asset.frag uniform gets a value.
                        if (program.hasUniform("u_shadowParams")) program.setUniformf("u_shadowParams", 0, 0, 0, 0);
                        if (program.hasUniform("u_shadowMap")) program.setUniformi("u_shadowMap", 0);
                        if (program.hasUniform("u_retro")) program.setUniformi("u_retro", retroStyle);
                        if (program.hasUniform("u_underwater")) program.setUniformf("u_underwater", 0, 0, 0, 0);
                        if (program.hasUniform("u_celShading")) program.setUniformf("u_celShading", celShading ? 1f : 0f);
                    }
                };
            }
        });
    }

    /** Whether this Artifact can be held up close. */
    public boolean supports(String artifactId) {
        return artifactId != null && POSES.containsKey(artifactId) && (!artifactId.equals(BUCKET) || bucketModel != null);
    }

    /** Matches the world's look: the retro style (0 off, 1, 2) and cel shading, for the Artifacts using asset.frag. */
    public void style(int retroStyle, boolean celShading) {
        this.retroStyle = retroStyle;
        this.celShading = celShading;
    }

    /** Loads an Artifact's model ahead of time, for example while its prompt is showing. Optional. */
    public void prepare(String artifactId) {
        if (supports(artifactId)) held(artifactId);
    }

    /**
     * Draws the held Artifact over whatever is on screen. Call after the world and its dimming, before the HUD text.
     * The size is the drawable area in pixels (the back buffer when drawing to the screen).
     */
    public void render(ArtifactInspection inspection, int viewportWidth, int viewportHeight) {
        if (inspection == null || !inspection.active() || viewportWidth <= 0 || viewportHeight <= 0) return;
        if (!supports(inspection.artifactId())) return;
        Held shown = held(inspection.artifactId());
        float open = inspection.openProgress();
        float half = FIELD_OF_VIEW * .5f * MathUtils.degreesToRadians;
        float zoom = Math.max(.01f, inspection.zoom());
        float distance = shown.radius / MathUtils.sin(half) * MARGIN / zoom;
        float lift = (LIFT / Math.max(1f, zoom)) * distance * MathUtils.tan(half) - (1f - open) * OPEN_DROP * shown.radius;
        float scale = MathUtils.lerp(OPEN_SCALE, 1f, open);

        camera.fieldOfView = FIELD_OF_VIEW;
        camera.viewportWidth = viewportWidth;
        camera.viewportHeight = viewportHeight;
        camera.near = NEAR;
        camera.far = FAR;
        camera.position.set(0, 0, distance);
        camera.up.set(Vector3.Y);
        camera.direction.set(0, 0, -1);
        camera.update();

        // Turn about the screen's axes: tip (pitch) about its horizontal, spin (yaw) about its vertical.
        Vector3 centre = shown.centre;
        shown.item.transform.setToTranslation(0, lift, 0)
            .rotate(Vector3.X, inspection.pitch() + shown.tilt)
            .rotate(Vector3.Y, inspection.yaw() + (1f - open) * OPEN_TURN)
            .scale(scale, scale, scale)
            .mul(shown.upright)
            .translate(-centre.x, -centre.y, -centre.z);

        Gdx.gl.glViewport(0, 0, viewportWidth, viewportHeight);
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        context.begin();
        try {
            batch.begin(camera);
            batch.render(shown.item, shown.metal ? metalLight : light);
            batch.end();
        } finally {
            context.end();
        }
    }

    private Held held(String id) {
        Held ready = held.get(id);
        if (ready != null) return ready;
        Pose pose = POSES.get(id);
        if (id.equals(BUCKET)) ready = new Held(new ModelInstance(bucketModel), null, pose);
        else if (id.equals(PORTRAIT)) {
            Model portrait = portrait();
            ready = new Held(new ModelInstance(portrait), portrait, pose);
        } else {
            Model model = assets.loadPath(pose.path());
            ready = new Held(new ModelInstance(model), model, pose);
        }
        held.put(id, ready);
        return ready;
    }

    // ---- The family picture -------------------------------------------------------------------------------------

    /**
     * The house's two materials, by the same texture paths the house model uses, so the cache hands back the maps
     * already on the GPU. Only materials: no mesh is loaded.
     */
    private static final String HOUSE_DIR = "models/houses/barangay-house/";
    private static final String HOUSE_MATERIALS = """
        {"version":[0,1],"id":"artifact-inspector-house-materials","materials":[
         {"id":"real-house-Mat_Wood_Framing","diffuse":[1,1,1],"specular":[1,1,1],"shininess":32,"textures":[
          {"id":"wood-framing-color","filename":"wood-framing-color.png","type":"DIFFUSE"},
          {"id":"wood-framing-surface","filename":"wood-framing-surface.png","type":"SPECULAR"},
          {"id":"wood-framing-normal","filename":"wood-framing-normal.png","type":"NORMAL"}]},
         {"id":"real-house-Mat_Home_Decals","diffuse":[1,1,1],"specular":[1,1,1],"shininess":32,"textures":[
          {"id":"home-decals-color","filename":"home-decals-color.png","type":"DIFFUSE"},
          {"id":"home-decals-surface","filename":"home-decals-surface.png","type":"SPECULAR"},
          {"id":"home-decals-normal","filename":"home-decals-normal.png","type":"NORMAL"}]}]}
        """;

    private Material[] houseMaterials() {
        byte[] json = HOUSE_MATERIALS.getBytes(StandardCharsets.UTF_8);
        FileHandle file = new FileHandle(HOUSE_DIR + "artifact-inspector-materials.g3dj", Files.FileType.Internal) {
            @Override public InputStream read() { return new ByteArrayInputStream(json); }
            @Override public boolean exists() { return true; }
            @Override public long length() { return json.length; }
        };
        Model materials = assets.load(file);
        try {
            Material wood = materials.getMaterial("real-house-Mat_Wood_Framing");
            Material print = materials.getMaterial("real-house-Mat_Home_Decals");
            if (wood == null || print == null) throw new IllegalStateException("The house materials did not load");
            Material frame = wood.copy(), photo = print.copy();
            frame.id = "real-inspect-portrait-frame";
            photo.id = "real-inspect-portrait-print";
            for (Material material : new Material[] {frame, photo})
                material.set(IntAttribute.createCullFace(GL20.GL_BACK));
            return new Material[] {frame, photo};
        } finally {
            // The textures belong to the asset cache, so this frees nothing they need.
            materials.dispose();
        }
    }

    /**
     * The framed family portrait, built to the Artifact's bounds: a wooden frame with a flat face and a 45-degree
     * bevel down to the print, the house's portrait print recessed inside it, and plain wood behind. Front +Z.
     */
    private Model portrait() {
        Material[] materials = houseMaterials();
        float ow = FRAME_W * .5f, oh = FRAME_H * .5f, front = FRAME_D * .5f, back = -FRAME_D * .5f;
        float fw = ow - FRAME_FLAT, fh = oh - FRAME_FLAT, pw = ow - FRAME_BORDER, ph = oh - FRAME_BORDER;
        float print = front - PRINT_DEPTH;
        long attributes = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal
            | VertexAttributes.Usage.TextureCoordinates;
        var builder = new ModelBuilder();
        builder.begin();
        MeshPartBuilder wood = builder.part("frame", GL20.GL_TRIANGLES, attributes, materials[0]);
        // Flat face of the frame, then the bevel down to the print.
        ring(wood, ow, oh, front, fw, fh, front);
        ring(wood, fw, fh, front, pw, ph, print);
        // Outer edges.
        quad(wood, new Vector3(-ow, oh, back), new Vector3(ow, oh, back), new Vector3(ow, oh, front), new Vector3(-ow, oh, front), Vector3.Y);
        quad(wood, new Vector3(-ow, -oh, back), new Vector3(ow, -oh, back), new Vector3(ow, -oh, front), new Vector3(-ow, -oh, front), new Vector3(0, -1, 0));
        quad(wood, new Vector3(ow, -oh, back), new Vector3(ow, oh, back), new Vector3(ow, oh, front), new Vector3(ow, -oh, front), Vector3.X);
        quad(wood, new Vector3(-ow, -oh, back), new Vector3(-ow, oh, back), new Vector3(-ow, oh, front), new Vector3(-ow, -oh, front), new Vector3(-1, 0, 0));
        // The back board.
        quad(wood, new Vector3(-ow, -oh, back), new Vector3(ow, -oh, back), new Vector3(ow, oh, back), new Vector3(-ow, oh, back), new Vector3(0, 0, -1));
        MeshPartBuilder photo = builder.part("print", GL20.GL_TRIANGLES, attributes, materials[1]);
        var corner = new MeshPartBuilder.VertexInfo[4];
        float[][] at = {{-pw, -ph, PORTRAIT_U0, PORTRAIT_V1}, {pw, -ph, PORTRAIT_U1, PORTRAIT_V1},
            {pw, ph, PORTRAIT_U1, PORTRAIT_V0}, {-pw, ph, PORTRAIT_U0, PORTRAIT_V0}};
        for (int i = 0; i < 4; i++)
            corner[i] = new MeshPartBuilder.VertexInfo().setPos(at[i][0], at[i][1], print).setNor(0, 0, 1)
                .setUV(at[i][2], at[i][3]);
        photo.rect(corner[0], corner[1], corner[2], corner[3]);
        return builder.end();
    }

    /** The four mitred sides between an outer rectangle at one depth and an inner one at another, facing +Z. */
    private static void ring(MeshPartBuilder part, float ow, float oh, float oz, float iw, float ih, float iz) {
        quad(part, new Vector3(-iw, ih, iz), new Vector3(iw, ih, iz), new Vector3(ow, oh, oz), new Vector3(-ow, oh, oz), Vector3.Z);
        quad(part, new Vector3(iw, -ih, iz), new Vector3(ow, -oh, oz), new Vector3(ow, oh, oz), new Vector3(iw, ih, iz), Vector3.Z);
        quad(part, new Vector3(-ow, -oh, oz), new Vector3(ow, -oh, oz), new Vector3(iw, -ih, iz), new Vector3(-iw, -ih, iz), Vector3.Z);
        quad(part, new Vector3(-ow, -oh, oz), new Vector3(-iw, -ih, iz), new Vector3(-iw, ih, iz), new Vector3(-ow, oh, oz), Vector3.Z);
    }

    /**
     * One flat wooden face, wound so it faces the {@code outward} side, with the wood texture projected along its
     * main axis at the house's scale.
     */
    private static void quad(MeshPartBuilder part, Vector3 a, Vector3 b, Vector3 c, Vector3 d, Vector3 outward) {
        Vector3 normal = new Vector3(b).sub(a).crs(new Vector3(d).sub(a)).nor();
        if (normal.dot(outward) < 0) {
            Vector3 swap = b;
            b = d;
            d = swap;
            normal.scl(-1);
        }
        float ax = Math.abs(normal.x), ay = Math.abs(normal.y), az = Math.abs(normal.z);
        var corners = new MeshPartBuilder.VertexInfo[4];
        Vector3[] points = {a, b, c, d};
        for (int i = 0; i < 4; i++) {
            Vector3 p = points[i];
            float u, v;
            if (az >= ax && az >= ay) { u = p.x; v = p.y; }
            else if (ay >= ax) { u = p.x; v = p.z; }
            else { u = p.z; v = p.y; }
            corners[i] = new MeshPartBuilder.VertexInfo().setPos(p).setNor(normal)
                .setUV(.31f + u / WOOD_TILE, .47f - v / WOOD_TILE);
        }
        part.rect(corners[0], corners[1], corners[2], corners[3]);
    }

    @Override public void dispose() {
        for (Held shown : held.values()) if (shown.owned != null) shown.owned.dispose();
        held.clear();
        batch.dispose();
    }
}
