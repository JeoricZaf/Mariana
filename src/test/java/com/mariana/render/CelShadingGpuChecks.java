package com.mariana.render;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.mariana.model.GameSettings;
import com.mariana.model.VillageLayout;
import org.lwjgl.BufferUtils;
import java.nio.file.Path;
import static com.mariana.model.GameSettings.Key.*;
import static org.lwjgl.opengl.GL43.*;

/** Real-driver cel-shading & outline GPU verification plus side-by-side production scene captures. */
public final class CelShadingGpuChecks extends ApplicationAdapter {
    private WorldTarget target;
    private WorldRenderer renderer;
    private PerspectiveCamera camera, worldCamera;
    private Model floor, box;
    private ModelBatch batch;
    private final Environment light = new Environment();
    private final SceneState scene = new SceneState();
    private final Path output = Path.of(System.getProperty("cel.output", "build/verification/cel-shading"));
    private int stage;

    private record Image(byte[] color, float[] depth, int width, int height) {}
    private static void check(boolean v, String message) { if (!v) throw new AssertionError(message); }
    private static Object field(Object object, String name) {
        try { var f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object); }
        catch (Exception e) { throw new AssertionError(e); }
    }

    @Override public void create() {
        target = new WorldTarget();
        camera = new PerspectiveCamera(60, 1280, 720);
        var builder = new ModelBuilder();
        var material = new Material(ColorAttribute.createDiffuse(new Color(.82f, .76f, .66f, 1f)));
        long attributes = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
        floor = builder.createBox(6, .1f, 6, material, attributes);
        box = builder.createBox(.9f, .9f, .9f, material, attributes);
        batch = new ModelBatch();
        light.set(new ColorAttribute(ColorAttribute.AmbientLight, .85f, .85f, .85f, 1));
        camera.near = .08f; camera.far = 30;
        camera.position.set(2.2f, 2.3f, 3.1f); camera.lookAt(0, .25f, 0); camera.update();

        renderer = new WorldRenderer();
        renderer.resize(1280, 720);
        worldCamera = new PerspectiveCamera(75, 1280, 720);
        worldCamera.near = .08f; worldCamera.far = 700;
        System.out.println("Cel GPU=" + glGetString(GL_RENDERER) + " GL=" + glGetString(GL_VERSION) + " MSAA=" + glGetInteger(GL_SAMPLES));
    }

    @Override public void render() {
        if (stage == 0) {
            verifyOutlinePass();
            stage = 1;
            return;
        }
        int view = (stage - 1) / 2;
        boolean cel = ((stage - 1) % 2) == 1;
        captureWorldView(view, cel);
        stage++;
        if (stage > 8) {
            System.out.println("CEL SHADING GPU PASS: state/depth/background/fallback invariants + 4 Off/On production captures");
            Gdx.app.exit();
        }
    }

    private void verifyOutlinePass() {
        int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
        camera.viewportWidth = w; camera.viewportHeight = h; camera.update();

        // Cel ON activates WorldTarget even with AO Off, FSR Off, Scale 100%.
        var celOnly = new GameSettings().with(AMBIENT_OCCLUSION, 0).with(FSR, 0).with(SCALE, 100);
        check(target.begin(celOnly, true), "Cel shading activates WorldTarget even when AO/FSR/Scale are native");
        int world = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);

        drawFixture();
        Image before = snapshot(w, h);
        hostileState();
        WorldTarget.FullscreenState expected = new WorldTarget.FullscreenState();
        expected.restore();
        int read = glGenFramebuffers();
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read);

        target.outline(camera, 0f, false);

        check(glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == world && glGetInteger(GL_READ_FRAMEBUFFER_BINDING) == read,
            "Cel outline restores separate read/draw framebuffers");
        int[] vp = new int[4]; glGetIntegerv(GL_VIEWPORT, vp);
        check(vp[0] == 0 && vp[1] == 0 && vp[2] == w && vp[3] == h, "Cel outline restores viewport");
        WorldTarget.FullscreenState actual = new WorldTarget.FullscreenState();
        actual.restore();
        check(java.util.Arrays.equals(expected.enabled, actual.enabled)
            && expected.depthMask == actual.depthMask
            && expected.colorMask.equals(actual.colorMask), "Cel outline restores enable/depth/color masks");
        check(expected.blendSrcRgb == actual.blendSrcRgb && expected.blendDstRgb == actual.blendDstRgb
            && expected.blendSrcAlpha == actual.blendSrcAlpha && expected.blendDstAlpha == actual.blendDstAlpha
            && expected.blendEqRgb == actual.blendEqRgb && expected.blendEqAlpha == actual.blendEqAlpha,
            "Cel outline restores blend func and equation");
        check(expected.program == actual.program && expected.vao == actual.vao
            && expected.arrayBuffer == actual.arrayBuffer && expected.elementBuffer == actual.elementBuffer
            && expected.active == actual.active && java.util.Arrays.equals(expected.polygon, actual.polygon),
            "Cel outline restores program/mesh/polygon/active texture");
        check(java.util.Arrays.equals(expected.textures, actual.textures)
            && java.util.Arrays.equals(expected.samplers, actual.samplers),
            "Cel outline restores three texture/sampler units");

        glBindVertexArray(0); glBindBuffer(GL_ARRAY_BUFFER, 0); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0);
        glDeleteVertexArrays(expected.vao); glDeleteBuffers(expected.arrayBuffer); glDeleteBuffers(expected.elementBuffer);
        for (int tex : expected.textures) glDeleteTextures(tex);
        reset(); glBindFramebuffer(GL_READ_FRAMEBUFFER, world); glDeleteFramebuffers(read);

        Image after = snapshot(w, h);
        verifyOutlinePixels(before, after);
        CelOutline celOutline = (CelOutline) field(target, "celOutline");
        check(!celOutline.failed() && !target.failed(), "CelOutline and WorldTarget stay healthy");
        target.end();
        check(glGetError() == GL_NO_ERROR, "Cel outline presentation clean");

        // Turning both AO and Cel Off releases WorldTarget and CelOutline resources.
        check(!target.begin(celOnly, false), "All post-passes Off releases WorldTarget");
        check((int) field(celOutline, "sceneFbo") == 0, "Cel Off releases CelOutline FBO");

        // Setup failure disables only CelOutline, leaving WorldTarget/FSR intact.
        verifySetupFailure();
        target.dispose();
        target.dispose();
        check(glGetError() == GL_NO_ERROR, "Repeated WorldTarget disposal clean");
    }

    private void verifyOutlinePixels(Image before, Image after) {
        int bg = 0, inked = 0, untouchedObject = 0;
        for (int i = 0; i < before.depth.length; i++) {
            check(before.depth[i] == after.depth[i], "Cel outline must not modify depth at " + i);
            int br = before.color[i * 4] & 255, bgc = before.color[i * 4 + 1] & 255, bb = before.color[i * 4 + 2] & 255;
            int ar = after.color[i * 4] & 255, ag = after.color[i * 4 + 1] & 255, ab = after.color[i * 4 + 2] & 255;
            if (before.depth[i] >= .999935f) {
                bg++;
                check(br == ar && bgc == ag && bb == ab, "Sky/background pixels must stay untouched by cel outlines");
            } else {
                int diff = Math.abs(br - ar) + Math.abs(bgc - ag) + Math.abs(bb - ab);
                if (diff > 30) inked++;
                else if (diff == 0) untouchedObject++;
            }
        }
        check(bg > 1000, "Fixture sky coverage");
        check(inked > 200, "Silhouette and crease pixels should receive ink, got " + inked);
        check(untouchedObject > 1000, "Flat interior object pixels should remain untouched, got " + untouchedObject);
        System.out.println("Outline fixture check: bg=" + bg + " inked=" + inked + " untouchedObject=" + untouchedObject);
    }

    private void verifySetupFailure() {
        Files original = Gdx.files;
        var broken = new WorldTarget();
        Gdx.files = (Files) java.lang.reflect.Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class}, (proxy, method, args) -> {
            if (method.getName().equals("internal") && args[0].equals("shaders/cel/outline.glsl")) {
                return new FileHandle("forced-cel-error") {
                    @Override public String readString(String charset) { return "#version 430\n#error Forced cel outline failure\n"; }
                };
            }
            try { return method.invoke(original, args); }
            catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
        });
        try {
            var settings = new GameSettings().with(FSR, 2).with(AMBIENT_OCCLUSION, 0);
            check(broken.begin(settings, true), "Cel outline setup failure retains FSR WorldTarget");
            check(((CelOutline) field(broken, "celOutline")).failed() && !broken.failed(), "Cel failure is independent of WorldTarget/FSR");
            glClearColor(.2f, .4f, .6f, 1); glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
            broken.outline(camera, 0f, false);
            broken.end();
            Gdx.files = original;
            check(broken.begin(settings, true), "FSR survives latched cel outline setup failure");
            broken.abort();
        } finally {
            Gdx.files = original;
            broken.dispose();
        }
    }

    private void captureWorldView(int view, boolean cel) {
        var settings = new GameSettings().with(AMBIENT_OCCLUSION, 2).with(SHADOWS, 3);
        renderer.configure(settings);
        renderer.setCelShading(cel);
        scene.time = 4f;
        scene.steadyCamera = true;
        scene.cinematic = false;
        scene.ashore = null;
        scene.endingBeat = null;
        scene.shore = false;
        scene.day = 1;
        scene.dayProgress = .42f;
        scene.rain = 0; scene.wind = 0; scene.storm = 0; scene.flood = 0; scene.fogAmount = 0;
        scene.rodVisible = false; scene.equippedTool = "ROD";
        scene.playerX = 0; scene.playerZ = .4f;
        scene.boatX = 0; scene.boatZ = 0;

        worldCamera.up.set(0, 1, 0);
        String name;
        if (view == 0) {
            name = "0-boat-sea";
            scene.dayProgress = .72f; // Golden late-afternoon light for strong cel bands & ocean contrast.
            worldCamera.position.set(.35f, 2.15f, .35f);
            worldCamera.lookAt(0, 1.05f, 4.2f);
        } else if (view == 1) {
            name = "1-deck-crate";
            scene.dayProgress = .35f;
            worldCamera.position.set(.15f, 1.75f, 1.9f);
            worldCamera.lookAt(.55f, .95f, 2.65f);
        } else if (view == 2) {
            name = "2-storm-rod";
            scene.dayProgress = .58f;
            scene.rodVisible = true;
            scene.rain = .85f; scene.wind = .8f; scene.storm = .75f; scene.flood = .45f; scene.fogAmount = .35f;
            worldCamera.position.set(0, 2.15f, .4f);
            worldCamera.lookAt(-3.6f, .85f, -.6f);
        } else {
            name = "3-shore-village";
            scene.shore = true;
            scene.dayProgress = .68f;
            scene.boatX = VillageLayout.MOORING.x();
            scene.boatZ = VillageLayout.MOORING.z();
            worldCamera.position.set(2.5f, 3.0f, -1.5f);
            worldCamera.lookAt(-22f, 2.4f, -12f);
        }
        worldCamera.update();

        // Warm up 2 frames so shadow maps and ocean buffers settle.
        for (int i = 0; i < 3; i++) renderer.render(worldCamera, scene, 0f);
        glFinish();
        check(glGetError() == GL_NO_ERROR, "Production render GL error at " + name + " cel=" + cel);

        WorldTarget wt = (WorldTarget) field(renderer, "worldTarget");
        CelOutline co = (CelOutline) field(wt, "celOutline");
        check(!wt.failed() && !co.failed(), "WorldTarget/CelOutline healthy in " + name);

        var pix = Pixmap.createFromFrameBuffer(0, 0, 1280, 720);
        try {
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve(name + "-" + (cel ? "cel" : "realistic") + ".png").toAbsolutePath().toString()), pix, -1, true);
        } finally {
            pix.dispose();
        }
        System.out.println("Captured " + name + " cel=" + cel);
    }

    private void drawFixture() {
        reset();
        glClearColor(.22f, .42f, .62f, 1);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);
        var plane = new ModelInstance(floor);
        plane.transform.setToTranslation(0, -.05f, 0);
        batch.render(plane, light);
        var cube = new ModelInstance(box);
        cube.transform.setToTranslation(0, .45f, 0).rotate(0, 1, 0, 28f);
        batch.render(cube, light);
        batch.end();
    }

    private static void hostileState() {
        glEnable(GL_SCISSOR_TEST); glScissor(0, 0, 0, 0);
        glEnable(GL_STENCIL_TEST); glStencilFunc(GL_NEVER, 0, 255);
        glEnable(GL_BLEND); glBlendEquationSeparate(GL_FUNC_REVERSE_SUBTRACT, GL_MAX);
        glBlendFuncSeparate(GL_ONE_MINUS_DST_COLOR, GL_SRC_COLOR, GL_DST_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glEnable(GL_CULL_FACE); glDepthMask(true);
        glColorMask(false, true, false, false); glPolygonMode(GL_FRONT_AND_BACK, GL_LINE);
        glBindVertexArray(glGenVertexArrays()); glBindBuffer(GL_ARRAY_BUFFER, glGenBuffers()); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, glGenBuffers());
        for (int i = 0; i < 3; i++) { int sampler = glGenSamplers(); glBindSampler(i, sampler); glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, glGenTextures()); }
        glActiveTexture(GL_TEXTURE5);
    }

    private static void reset() {
        glDisable(GL_SCISSOR_TEST); glDisable(GL_STENCIL_TEST); glDisable(GL_BLEND); glDisable(GL_CULL_FACE); glDisable(GL_DEPTH_TEST);
        glBlendEquationSeparate(GL_FUNC_ADD, GL_FUNC_ADD); glBlendFuncSeparate(GL_ONE, GL_ZERO, GL_ONE, GL_ZERO);
        glDepthMask(true); glColorMask(true, true, true, true); glPolygonMode(GL_FRONT_AND_BACK, GL_FILL);
        for (int i = 0; i < 3; i++) { int sampler = glGetIntegeri(GL_SAMPLER_BINDING, i); glBindSampler(i, 0); if (sampler != 0) glDeleteSamplers(sampler); }
        glActiveTexture(GL_TEXTURE0);
    }

    private static Image snapshot(int w, int h) {
        int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int fbo = glGenFramebuffers(), color = glGenRenderbuffers(), depth = glGenRenderbuffers(), old = glGetInteger(GL_RENDERBUFFER_BINDING);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo); glBindRenderbuffer(GL_RENDERBUFFER, color); glRenderbufferStorage(GL_RENDERBUFFER, GL_RGBA8, w, h);
        glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, color);
        glBindRenderbuffer(GL_RENDERBUFFER, depth); glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH24_STENCIL8, w, h);
        glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, depth);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, draw); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, fbo);
        var pixels = BufferUtils.createByteBuffer(w * h * 4); var depths = BufferUtils.createFloatBuffer(w * h);
        glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, pixels); glReadPixels(0, 0, w, h, GL_DEPTH_COMPONENT, GL_FLOAT, depths);
        byte[] colors = new byte[w * h * 4]; float[] values = new float[w * h]; pixels.get(colors); depths.get(values);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw); glBindRenderbuffer(GL_RENDERBUFFER, old);
        glDeleteFramebuffers(fbo); glDeleteRenderbuffers(color); glDeleteRenderbuffers(depth);
        return new Image(colors, values, w, h);
    }

    @Override public void dispose() {
        if (target != null) target.dispose();
        if (renderer != null) renderer.dispose();
        if (batch != null) batch.dispose();
        if (floor != null) floor.dispose();
        if (box != null) box.dispose();
    }

    public static void main(String[] args) {
        var c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Cel shading GPU verification");
        c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 3);
        c.setWindowedMode(1280, 720);
        c.setInitialVisible(false);
        c.disableAudio(true);
        c.useVsync(false);
        c.setForegroundFPS(0);
        c.setBackBufferConfig(8, 8, 8, 8, 24, 8, Integer.getInteger("cel.samples", 4));
        new Lwjgl3Application(new CelShadingGpuChecks(), c);
    }
}
