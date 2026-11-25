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
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Pose;
import com.mariana.model.VillageLayout;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import static com.mariana.model.EndingDirector.Beat.*;
import static com.mariana.render.HomecomingDirector.*;

/** Day 5 props, shared cast instances and world lettering. */
final class EndingActors implements Disposable {
    private static final long VERTICES = Usage.Position | Usage.Normal;
    private final Model block = new ModelBuilder().createBox(1,1,1,new Material(),VERTICES);
    private final ModelInstance engine = part(block,"474d52"), handle = part(block,"262726"), cord = part(block,"b6a17e"), sign = part(block,"244044"),
        radioCase = part(block,"25383a"), radioDial = part(block,"dad3a1");
    private final Matrix4 root = new Matrix4(), lettering = new Matrix4();
    private final Vector3 gaze = new Vector3();
    private final Supplier<Model> loadMannequin;
    private final Map<String, NpcActor> people = new HashMap<>();
    private Model mannequin;
    private final BitmapFont font = new BitmapFont(Gdx.files.internal("assets/coastal/heading.fnt"));
    private final SpriteBatch type = new SpriteBatch();
    private final GlyphLayout text = new GlyphLayout();
    private static final Color IVORY = Color.valueOf("fff0d3");
    private static final Color INK = Color.valueOf("231b18");
    private static final float SIGN_X=-20.1f, SIGN_Z=-12.5f;
    private static final float SIGN_Y=VillageLayout.ground(SIGN_X,SIGN_Z)+1.60f;
    private static final float SIGN_YAW=83;

    EndingActors(Supplier<Model> loadMannequin) {
        this.loadMannequin = loadMannequin;
        font.setUseIntegerPositions(false);
        font.getRegion().getTexture().setFilter(
            com.badlogic.gdx.graphics.Texture.TextureFilter.Linear, com.badlogic.gdx.graphics.Texture.TextureFilter.Linear);
    }

    void drawEngine(ModelBatch batch, Environment light, Matrix4 boat, float pull, float jitter) {
        root.set(boat);
        render(batch,light,engine,jitter,1.17f,3.65f,.66f,.38f,.68f);
        render(batch,light,handle,jitter,1.38f,3.74f,.38f,.08f,.35f);
        render(batch,light,handle,0,1.38f,3.30f-.37f*pull,.18f,.042f,.051f);
        render(batch,light,cord,0,1.379f,3.43f-.184f*pull,.017f,.017f,.25f+.37f*pull);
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
        if (s.endingCast == null) return;
        var cast = s.endingCast;
        gaze.set(cast.carloX(), VillageLayout.ground(cast.carloX(), cast.carloZ()) + EyeHeight.ADULT_STANDING, cast.carloZ());
        for (Pose pose : cast.people()) person(batch, light, "ending", pose,
            VillageLayout.ground(pose.x(), pose.z()), dt, pose.look() == Look.CARLO ? gaze : null);
        if (s.endingBeat == EVACUATION || s.endingBeat == FADE) {
            root.setToTranslation(SIGN_X,SIGN_Y,SIGN_Z).rotate(Vector3.Y,SIGN_YAW);
            render(batch,light,engine,0,-1,0,.14f,2.1f,.14f);
            render(batch,light,sign,0,0,0,2.35f,.41f,.09f);
        }
    }

    NpcActor stage(String scene, Pose pose, float floor, float dt) {
        if (mannequin == null) mannequin = loadMannequin.get();
        NpcActor actor = people.computeIfAbsent(scene + "/" + pose.id(), key -> new NpcActor(mannequin,
            Color.valueOf(switch (pose.cast()) {
                case MARIA -> "a44d55";
                case VINCENT -> "68ad9d";
                case AUGUSTIN -> "476c88";
                case NEIGHBOUR -> "9d734c";
            })));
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
        if (s.endingCredit.isEmpty() && !(s.shore && s.endingBeat == FADE)) return;
        type.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        if (s.endingBeat == ARRIVAL) {
            label(s.endingCredit,ARRIVAL_CREDIT_X,ARRIVAL_CREDIT_Y,ARRIVAL_CREDIT_Z,.024f,
                billboardYaw(camera,ARRIVAL_CREDIT_X,ARRIVAL_CREDIT_Z));
        } else {
            label("EVACUATION CENTER",SIGN_X+.049f,SIGN_Y+.10f,SIGN_Z+.006f,.00172f,SIGN_YAW);
            if (!s.endingCredit.isEmpty()) {
                // Keep the world-anchored credit legible where the roofline crosses it.
                Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
                label(s.endingCredit,EVAC_CREDIT_X,EVAC_CREDIT_Y,EVAC_CREDIT_Z,.0074f,
                    billboardYaw(camera,EVAC_CREDIT_X,EVAC_CREDIT_Z));
                Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
            }
        }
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
