package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.NpcStaging.Pose;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;


/** Day 5 radio, shared cast instances and world lettering. The engine is BangkaGear, on the boat every day. */
final class EndingActors implements Disposable {
    static final String RADIO = "models/prop/portable-radio/portable-radio.g3db";
    /** Deck-local spot in the open hatch where the radio stands, bottom at {@code RADIO_Y}. */
    private static final float RADIO_X = 0, RADIO_Y = .72f, RADIO_Z = 2.46f;
    private final ModelInstance radio;
    private final Matrix4 lettering = new Matrix4();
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
        radio = new ModelInstance(models.computeIfAbsent(RADIO, loadModel));
        font.setUseIntegerPositions(false);
        font.getRegion().getTexture().setFilter(
            com.badlogic.gdx.graphics.Texture.TextureFilter.Linear, com.badlogic.gdx.graphics.Texture.TextureFilter.Linear);
    }

    void draw(ModelBatch batch, Environment light, SceneState s, Matrix4 boat, float dt) {
        if (!s.radioHatch) return;
        radio.transform.set(boat).translate(RADIO_X, RADIO_Y, RADIO_Z);
        batch.render(radio, light);
    }

    private static String actorKey(String scene, Pose pose) {
        return scene + "/" + pose.id() + "/" + pose.model();
    }

    boolean prepared(String scene, Pose pose) {
        return people.containsKey(actorKey(scene, pose));
    }

    private NpcActor actor(String scene, Pose pose) {
        return people.computeIfAbsent(actorKey(scene, pose), key -> {
            var profile = NpcActor.Profile.forPose(pose);
            return new NpcActor(models.computeIfAbsent(profile.path, loadModel), profile);
        });
    }

    void prepare(String scene, Pose pose) {
        actor(scene, pose);
    }

    NpcActor stage(String scene, Pose pose, float floor, float dt) {
        NpcActor actor = actor(scene, pose);
        actor.update(pose, floor, dt);
        return actor;
    }

    void person(ModelBatch batch, Environment light, String scene, Pose pose,
                float floor, float dt, Vector3 target) {
        NpcActor actor = stage(scene, pose, floor, dt);
        actor.lookAt(target, dt);
        batch.render(actor.instance(), light);
    }

    private final Color labelColor = new Color();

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

    @Override public void dispose() {
        type.dispose();
        font.dispose();
    }
}
