package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.BoatDeck;
import com.mariana.model.NpcStaging.Pose;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static com.mariana.model.EndingDirector.Beat.*;
import static com.mariana.render.HomecomingDirector.*;

/** Day 5 props, shared cast instances and world lettering. */
final class EndingActors implements Disposable {
    private static final long VERTICES = Usage.Position | Usage.Normal;
    private static final String ENGINE_MODEL = "models/prop/bangka-engine/bangka-engine.g3db";
    private static final float ENGINE_Z = 3.65f;
    // Measured runtime recoil starter cord exit relative to engine origin (flush on BoatDeck.FLOOR_Y).
    private static final float RECOIL_X = .034f, RECOIL_Y = BoatDeck.FLOOR_Y + .446f, RECOIL_Z = ENGINE_Z - .260f;
    private final Model block = new ModelBuilder().createBox(1,1,1,new Material(),VERTICES);
    private final ModelInstance handle = part(block,"262726"), cord = part(block,"b6a17e"),
        radioCase = part(block,"25383a"), radioDial = part(block,"dad3a1");
    private ModelInstance engine;
    private final Matrix4 root = new Matrix4(), lettering = new Matrix4();
    private final Function<String, Model> loadModel;
    private final Map<String, Model> models = new HashMap<>();
    private final Map<String, NpcActor> people = new HashMap<>();
    private final BitmapFont font = new BitmapFont(Gdx.files.internal("assets/coastal/heading.fnt"));
    private final SpriteBatch type = new SpriteBatch();
    private final GlyphLayout text = new GlyphLayout();
    private static final Color IVORY = Color.valueOf("fff0d3");
    private static final Color INK = Color.valueOf("231b18");

    EndingActors(Function<String, Model> loadModel) {
        this.loadModel = loadModel;
        font.setUseIntegerPositions(false);
        font.getRegion().getTexture().setFilter(
            com.badlogic.gdx.graphics.Texture.TextureFilter.Linear, com.badlogic.gdx.graphics.Texture.TextureFilter.Linear);
    }

    void drawEngine(ModelBatch batch, Environment light, Matrix4 boat, float pull, float jitter) {
        root.set(boat);
        if (engine == null) engine = new ModelInstance(models.computeIfAbsent(ENGINE_MODEL, loadModel));
        engine.transform.set(root).translate(jitter, BoatDeck.FLOOR_Y, ENGINE_Z);
        batch.render(engine, light);
        float cordLen = .024f + .37f * pull;
        float gripX = RECOIL_X + jitter * (1f - pull);
        render(batch, light, handle, gripX, RECOIL_Y, RECOIL_Z - cordLen, .12f, .028f, .030f);
        render(batch, light, cord, RECOIL_X + jitter * .5f, RECOIL_Y, RECOIL_Z - cordLen * .5f, .011f, .011f, cordLen);
    }

    void draw(ModelBatch batch, Environment light, SceneState s, Matrix4 boat, float dt) {
        float t = s.endingProgress;
        switch (s.endingBeat) {
            case REPORT, TITLE, ENGINE_START, ENGINE_FAIL, QUIET_PAUSE, CAPSIZE, CROSSING, ARRIVAL, DOCKING -> {
                boolean starter = s.endingBeat == ENGINE_START || s.endingBeat == ENGINE_FAIL;
                float pull = starter ? s.starterPull : 0;
                float jitter = starter ? .022f*MathUtils.sin(t*148)*pull : 0;
                drawEngine(batch,light,boat,pull,jitter);
                if (s.radioHatch) {
                    render(batch,light,radioCase,0,.83f,2.46f,.30f,.22f,.14f);
                    render(batch,light,radioDial,-.04f,.88f,2.38f,.15f,.045f,.025f);
                    render(batch,light,radioDial,.104f,.89f,2.38f,.046f,.046f,.026f);
                    render(batch,light,radioDial,-.12f,1.02f,2.48f,.017f,.25f,.017f);
                }
            }
            default -> { }
        }
    }

    NpcActor stage(String scene, Pose pose, float floor, float dt) {
        NpcActor actor = people.computeIfAbsent(scene + "/" + pose.id() + "/" + pose.model(), key -> {
            var profile = NpcActor.Profile.forPose(pose);
            return new NpcActor(models.computeIfAbsent(profile.path, loadModel), profile);
        });
        actor.update(pose, floor, dt);
        return actor;
    }

    void person(ModelBatch batch, Environment light, String scene, Pose pose,
                float floor, float dt, Vector3 target) {
        NpcActor actor = stage(scene, pose, floor, dt);
        actor.lookAt(target, dt);
        batch.render(actor.instance(), light);
    }

    private void render(ModelBatch batch, Environment light, ModelInstance part,
                        float x,float y,float z,float w,float h,float d) {
        part.transform.set(root).translate(x,y,z).scale(w,h,d);
        batch.render(part,light);
    }

    void lettering(PerspectiveCamera camera, SceneState s) {
        // Only the arrival credit is drawn in the world; the rest play on black.
        if (s.endingBeat != ARRIVAL || s.endingCredit.isEmpty()) return;
        type.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        label(s.endingCredit,ARRIVAL_CREDIT_X,ARRIVAL_CREDIT_Y,ARRIVAL_CREDIT_Z,.024f,
            billboardYaw(camera,ARRIVAL_CREDIT_X,ARRIVAL_CREDIT_Z));
    }

    private static float billboardYaw(PerspectiveCamera camera,float x,float z) {
        return MathUtils.atan2(camera.position.x-x,camera.position.z-z)*MathUtils.radiansToDegrees;
    }

    private void label(String value,float x,float y,float z,float scale,float yaw) {
        lettering.setToTranslation(x,y,z).rotate(Vector3.Y,yaw).scale(scale,scale,scale);
        type.setTransformMatrix(lettering);
        drawLabel(value);
    }

    private final Color labelColor = new Color();

    private void drawLabel(String value) {
        drawLabel(value, 1);
    }

    private void drawLabel(String value, float opacity) {
        type.begin();
        labelColor.set(INK).a *= opacity;
        text.setText(font,value,labelColor,0,Align.left,false);
        font.draw(type,text,-text.width/2+1,-2);
        labelColor.set(IVORY).a *= opacity;
        text.setText(font,value,labelColor,0,Align.left,false);
        font.draw(type,text,-text.width/2,0);
        type.end();
    }

    void pageLabel(PerspectiveCamera camera, float x, float y, float z) {
        type.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        lettering.setToTranslation(x,y,z).rotate(Vector3.Y,90).rotate(Vector3.X,-90).scale(.0012f,.0012f,.0012f);
        type.setTransformMatrix(lettering);
        type.begin();
        text.setText(font,"???",INK,0,Align.left,false);
        font.draw(type,text,-text.width/2,0);
        type.end();
    }

    void sign(PerspectiveCamera camera, String value, float x, float y, float z,
              float scale, float yaw, float lineSpace) {
        sign(camera, value, x, y, z, scale, yaw, lineSpace, 1);
    }

    void sign(PerspectiveCamera camera, String value, float x, float y, float z,
              float scale, float yaw, float lineSpace, float opacity) {
        type.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        for (String row : value.split("\\|")) {
            lettering.setToTranslation(x,y,z).rotate(Vector3.Y,yaw).scale(scale,scale,scale);
            type.setTransformMatrix(lettering);
            drawLabel(row.trim(),opacity);
            y -= lineSpace;
        }
    }

    private static ModelInstance part(Model model,String color) {
        ModelInstance result = new ModelInstance(model);
        result.materials.first().set(ColorAttribute.createDiffuse(Color.valueOf(color)));
        return result;
    }

    @Override public void dispose() {
        type.dispose();
        font.dispose();
        block.dispose();
    }
}
