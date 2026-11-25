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
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.VillageLayout;

import static com.mariana.model.EndingDirector.Beat.*;
import static com.mariana.render.HomecomingDirector.*;

/** Temporary cast and world lettering for the Day 5 films. */
final class EndingActors implements Disposable {
    private static final long VERTICES = Usage.Position | Usage.Normal;
    private final Model rounded = new ModelBuilder().createSphere(1,1,1,12,8,new Material(),VERTICES);
    private final Model block = new ModelBuilder().createBox(1,1,1,new Material(),VERTICES);
    private final ModelInstance skin = part(rounded,"b47956"), hair = part(rounded,"292726"),
        trousers = part(rounded,"344454"), eyes = part(rounded,"2e2622"),
        maria = part(rounded,"a44d55"), vincent = part(rounded,"68ad9d"),
        augustin = part(rounded,"476c88"), neighbour = part(rounded,"9d734c"),
        engine = part(block,"474d52"), handle = part(block,"262726"), cord = part(block,"b6a17e"), sign = part(block,"244044"),
        radioCase = part(block,"25383a"), radioDial = part(block,"dad3a1");
    private final Matrix4 root = new Matrix4(), lettering = new Matrix4();
    private final Vector3 delta = new Vector3();
    private final Quaternion rotation = new Quaternion();
    private final BitmapFont font = new BitmapFont(Gdx.files.internal("assets/coastal/heading.fnt"));
    private final SpriteBatch type = new SpriteBatch();
    private final GlyphLayout text = new GlyphLayout();
    private static final Color IVORY = Color.valueOf("fff0d3");
    private static final Color INK = Color.valueOf("231b18");
    private static final float SIGN_X=-20.1f, SIGN_Z=-12.5f;
    private static final float SIGN_Y=VillageLayout.ground(SIGN_X,SIGN_Z)+1.60f;
    private static final float SIGN_YAW=83;

    EndingActors() {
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

    void draw(ModelBatch batch, Environment light, SceneState s, Matrix4 boat) {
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
            case REUNION -> {
                float x = SHORE_X+2.35f*(1-ease(t/.76f));
                waiting(batch,light,maria,SHORE_X-1.55f,SHORE_Z-.78f,.98f,x,SHORE_Z);
                waiting(batch,light,vincent,SHORE_X-2.40f,SHORE_Z+.64f,1.08f,x,SHORE_Z);
            }
            case EVACUATION, FADE -> {
                if (!s.shore) break;
                float x = MathUtils.lerp(SHORE_X,EVAC_X,t);
                float z = MathUtils.lerp(SHORE_Z,EVAC_Z,t);
                float turn = ease(t/.19f);
                person(batch,light,vincent,x-2.40f-.25f*t,z+.64f+.25f*t,MathUtils.lerp(105,245,turn),1.08f,t*8+.4f);
                person(batch,light,maria,x-1.55f-.30f*t,z-.78f,MathUtils.lerp(63,-115,turn),.98f,t*8+.8f);
                root.setToTranslation(SIGN_X,SIGN_Y,SIGN_Z).rotate(Vector3.Y,SIGN_YAW);
                render(batch,light,engine,0,-1,0,.14f,2.1f,.14f);
                render(batch,light,sign,0,0,0,2.35f,.41f,.09f);
            }
            default -> { }
        }
    }

    private void waiting(ModelBatch batch, Environment light, ModelInstance shirt,
                         float x, float z, float height, float eyeX, float eyeZ) {
        person(batch,light,shirt,x,z,MathUtils.atan2(eyeX-x,eyeZ-z)*MathUtils.radiansToDegrees,height,0);
    }

    private void person(ModelBatch batch, Environment light, ModelInstance shirt,
                        float x, float z, float yaw, float height, float step) {
        root.setToTranslation(x,VillageLayout.ground(x,z),z).rotate(Vector3.Y,yaw);
        figure(batch,light,shirt,height,MathUtils.sin(step*MathUtils.PI2)*.25f,.05f,.12f);
    }

    enum Cast { MARIA, VINCENT, AUGUSTIN, NEIGHBOUR }

    void homePerson(ModelBatch batch, Environment light, Cast cast, float x, float y, float z,
                    float yaw, float size, float stride, float reach) {
        homePerson(batch, light, cast, x, y, z, yaw, size, stride, reach, 0, 0);
    }

    void homePerson(ModelBatch batch, Environment light, Cast cast, float x, float y, float z,
                    float yaw, float size, float stride, float reach, float seat, float handDrop) {
        ModelInstance shirt = switch (cast) {
            case MARIA -> maria;
            case VINCENT -> vincent;
            case AUGUSTIN -> augustin;
            case NEIGHBOUR -> neighbour;
        };
        root.setToTranslation(x,y,z).rotate(Vector3.Y,yaw);
        figure(batch,light,shirt,size,stride,0,reach,seat,handDrop);
    }

    private void figure(ModelBatch batch, Environment light, ModelInstance shirt,
                        float size, float step, float crouch, float reach) {
        figure(batch, light, shirt, size, step, crouch, reach, 0, 0);
    }

    private void figure(ModelBatch batch, Environment light, ModelInstance shirt,
                        float size, float step, float crouch, float reach, float seat, float handDrop) {
        root.scale(size,size,size);
        float sitting = seat / FamilyHome.SEAT;
        float hip = MathUtils.lerp(.83f-crouch, FamilyHome.SEAT/size+.065f, sitting);
        float shoulder = hip+.44f, stride = Math.abs(step)*.36f;
        render(batch,light,shirt,0,hip+.22f,crouch*.36f,.43f,.58f,.30f);
        render(batch,light,skin,0,shoulder+.16f,crouch*.72f,.24f,.29f,.24f);
        render(batch,light,hair,0,shoulder+.24f,crouch*.72f-.025f,.25f,.17f,.24f);
        for (int side = -1; side <= 1; side += 2) {
            render(batch,light,eyes,side*.043f,shoulder+.18f,crouch*.72f+.108f,.025f,.019f,.023f);
            float foot = MathUtils.lerp(side*step, Math.max(.30f, .23f/size), sitting);
            float footY = MathUtils.lerp(.065f+stride, Math.max(.065f, FamilyHome.SEAT/size-.375f), sitting);
            float kneeY = MathUtils.lerp((hip+footY+.045f)/2, hip-.05f, sitting);
            float kneeZ = MathUtils.lerp(foot*.5f, foot, sitting);
            float kneeX = MathUtils.lerp(side*.12f, side*.13f, sitting);
            limb(batch,light,trousers,side*.11f,hip,0,kneeX,kneeY,kneeZ,.16f);
            limb(batch,light,trousers,kneeX,kneeY,kneeZ,side*.13f,footY+.045f,foot,.14f);
            render(batch,light,hair,side*.13f,footY,foot+.045f,.16f,.13f,.27f);
            float handZ = reach-foot*.45f*(1-sitting);
            float handY = hip-.12f + reach*.48f + handDrop;
            limb(batch,light,shirt,side*.19f,shoulder,crouch*.42f,side*.24f,hip+.20f,handZ*.50f,.125f);
            limb(batch,light,skin,side*.24f,hip+.20f,handZ*.50f,side*.19f,handY,handZ,.095f);
        }
    }

    private void limb(ModelBatch batch, Environment light, ModelInstance part,
                      float ax,float ay,float az,float bx,float by,float bz,float width) {
        delta.set(bx-ax,by-ay,bz-az);
        float length = delta.len();
        part.transform.set(root).translate((ax+bx)/2,(ay+by)/2,(az+bz)/2)
            .rotate(rotation.setFromCross(Vector3.Y,delta.nor())).scale(width,length+width*.25f,width);
        batch.render(part,light);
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
        rounded.dispose();
        block.dispose();
    }
}
