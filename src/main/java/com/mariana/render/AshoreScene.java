package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.environment.PointLight;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.AshoreDirector;
import com.mariana.model.VillageLayout;

import static com.mariana.model.AshoreDirector.*;
import static com.mariana.render.HomecomingDirector.ease;
import static com.mariana.model.HousePlan.*;
import static com.mariana.model.HousePlan.Fixture.*;
import static com.mariana.render.FamilyHome.*;
import static com.mariana.render.EndingActors.Cast.*;

/** Temporary geometry for the family, table settings and Day 3 village cast. */
final class AshoreScene implements Disposable {
    private static final float HOUSE_Y = VillageLayout.ground(FRONT_X,HOUSE_Z)+.07f;

    private final Model cube = new ModelBuilder().createBox(1, 1, 1, new Material(), Usage.Position | Usage.Normal);
    private final Model sphere = new ModelBuilder().createSphere(1, 1, 1, 16, 8, new Material(), Usage.Position | Usage.Normal);
    private final Model cylinder = new ModelBuilder().createCylinder(1, 1, 1, 20, new Material(), Usage.Position | Usage.Normal);
    private final ModelInstance trim = part(cube, "5e4030"), tarp = part(cube, "244c67"),
        wood = part(cube, "855b39"), ceramic = part(sphere, "e5d4a4"),
        pot = part(sphere, "4d5456"), fish = part(sphere, "5c8989"), rice = part(sphere, "e6ceb0"),
        pan = part(cylinder, "4d5456"),
        cake = part(cylinder, "c59462"), cakeTop = part(cylinder, "ead8aa"), candle = part(cube, "a95055"),
        flame = glowing(sphere, "ffc36b"), paper = part(cube, "ead8b2");
    private final FamilyHome home = new FamilyHome();
    private final java.util.EnumMap<Person, Mark> cast = new java.util.EnumMap<>(Person.class);
    private final Matrix4 local = new Matrix4();
    private final Matrix4 village = new Matrix4().setToTranslation(FRONT_X, HOUSE_Y, HOUSE_Z)
        .rotate(Vector3.Y, 90).translate(0, 0, -FRONT);
    private final Environment room = new Environment();
    private final ColorAttribute fill = ColorAttribute.createAmbientLight(.58f, .51f, .44f, 1);
    private final DirectionalLight window = new DirectionalLight();
    private final PointLight bulb = new PointLight();
    private final EndingActors actors;

    AshoreScene(EndingActors actors) {
        this.actors = actors;
        room.set(fill);
        room.add(window, bulb);
    }

    /** House films, and Carlo walking the house between them (or in the morning, when nobody is home yet). */
    void interior(ModelBatch batch, PerspectiveCamera camera, SceneState state) {
        AshoreDirector evening = state.ashore;
        boolean filming = evening != null && evening.filming();
        String shot = filming ? evening.shot() : "";
        String staged = filming ? shot : evening == null ? "" : evening.idleShot();
        boolean night = state.day == 4 && evening != null;
        boolean dark = shot.equals("evening-blackout") || evening != null && evening.powerOut();
        float t = filming ? evening.shotTime() : 60;
        String tvText = night ? evening.tvText() : "";
        float brightness = shot.equals("brothers-catch-up") ? ease(t/.8f)
            : shot.equals("evening-blackout") ? 1-ease(t/.24f) : tvText.isEmpty() ? 0 : 1;
        float label = brightness;
        if (shot.equals("weather-handoff")) {
            tvText = t < .30f ? "EVENING NEWS" : tvText;
            label = t < .30f ? 1-ease(t/.30f) : ease((t-.30f)/.45f);
        } else if (shot.equals("evening-blackout")) {
            tvText = "VISAYAS WEATHER";
        }
        float opening = !night ? 0 : shot.equals("brothers-catch-up") && evening.lineIndex() == 1
            ? ease(evening.lineTime()/.75f) : evening.played("brothers-catch-up")
                || shot.equals("brothers-catch-up") && evening.lineIndex() > 1 ? 1 : 0;
        fill.color.set(dark ? .22f : .64f, dark ? .23f : .58f, dark ? .33f : .50f, 1);
        window.set(dark ? .37f : night ? .17f : .48f, dark ? .45f : night ? .23f : .46f,
            dark ? .61f : night ? .34f : .41f, -.62f, -.65f, -.24f);
        bulb.set(1, .77f, .55f, BULB_X, 1.96f, BULB_Z, dark ? 0 : 1.45f);
        Gdx.gl.glClearColor(night ? .064f : .34f, night ? .09f : .46f, night ? .125f : .50f, 1);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);
        home.draw(batch, room, local, false, night, dark, brightness, state.time);

        // The evening's whole cast holds its marks from the moment Carlo walks in: no one pops in between films.
        cast.clear();
        if (evening != null)
            for (String id : evening.houseShots()) for (Mark mark : STAGING.get(id)) cast.putIfAbsent(mark.person(), mark);
        for (Mark mark : STAGING.getOrDefault(staged, java.util.List.of())) cast.put(mark.person(), mark);
        for (Mark mark : cast.values()) {
            float arrival = ease(t/2.15f);
            float x = mark.x(arrival), z = mark.z(arrival), yaw = mark.yaw();
            float seat = mark.seated() ? SEAT : 0;
            boolean arriving = mark.startZ() != mark.z();
            float step = arriving ? stride(t, 0, 2.15f) : 0;
            if (arriving) yaw = MathUtils.lerpAngleDeg(180, yaw, ease((t-1.45f)/.7f));
            float reach = .24f+.07f*MathUtils.sin(state.time*3), handDrop = 0;
            if (staged.equals("birthday-at-home")) {
                Mark from = STAGING.get("arrive-home").stream()
                    .filter(previous -> previous.person() == mark.person()).findFirst().orElseThrow();
                switch (mark.person()) {
                    case AUGUSTIN -> {
                        x = MathUtils.lerp(from.x(), mark.x()+.07f, ease(t/.76f));
                        z = MathUtils.lerp(from.z(), mark.z(), ease((t-.48f)/1.12f));
                        yaw = MathUtils.lerpAngleDeg(from.yaw(), 238, ease(t/.28f));
                        yaw = MathUtils.lerpAngleDeg(yaw, 180, ease((t-.40f)/.30f));
                        yaw = MathUtils.lerpAngleDeg(yaw, mark.yaw(), ease((t-1.25f)/.36f));
                        float sitting = ease((t-1.61f)/.60f);
                        x -= .07f*sitting;
                        seat *= sitting;
                        step = stride(t, 0, 1.61f);
                    }
                    case MARIA -> {
                        x = MathUtils.lerp(from.x(), mark.x(), ease((t-.6f)/1.25f));
                        z = MathUtils.lerp(from.z(), mark.z(), ease(t/1.25f));
                        yaw = MathUtils.lerpAngleDeg(from.yaw(), mark.yaw(), ease((t-.4f)/1.28f));
                        float settingDown = ease((t-1.85f)/.58f);
                        reach = MathUtils.lerp(.47f, .58f, settingDown)*(1-ease((t-2.43f)/.4f))
                            + reach*ease((t-2.43f)/.4f);
                        handDrop = -.24f*settingDown*(1-ease((t-2.43f)/.4f));
                        step = stride(t, 0, 1.85f);
                        carryCake(batch, x, z, yaw, settingDown);
                    }
                    case VINCENT -> yaw = MathUtils.lerpAngleDeg(from.yaw(), yaw, ease(t/.7f));
                }
            } else if (staged.equals("arrive-home") && mark.person() == Person.MARIA) {
                reach = .47f;
                carryCake(batch, x, z, yaw, 0);
            } else if (night && mark.person() == Person.VINCENT) {
                float turn = shot.equals("brothers-catch-up")
                    ? evening.lineIndex() == 3 ? ease((evening.lineTime()-1f)/.7f) : 0
                    : evening.played("brothers-catch-up") ? 1 : 0;
                yaw = MathUtils.lerpAngleDeg(STAGING.get("brothers-catch-up").get(0).yaw(),
                    STAGING.get("weather-handoff").get(0).yaw(), turn);
            } else if (night && mark.person() == Person.MARIA && dark) {
                yaw = MathUtils.lerpAngleDeg(yaw, 140, filming ? ease(t/.85f) : 1);
            }
            actors.homePerson(batch, room, EndingActors.Cast.valueOf(mark.person().name()), x,
                0, z, yaw, mark.size(), step, reach, seat, handDrop);
        }
        switch (staged) {
            case "arrive-home", "birthday-at-home" -> plate(batch, TABLE.x-.31f, TABLE.z-.12f, 1);
            case "dinner-news", "dinner-together" -> {
                box(batch, room, pan, TABLE.x-.22f, TABLE_TOP+.027f, TABLE.z-.09f, .33f, .054f, .29f);
                box(batch, room, wood, TABLE.x+.02f, TABLE_TOP+.048f, TABLE.z-.09f, .24f, .030f, .033f);
                box(batch, room, fish, TABLE.x-.22f, TABLE_TOP+.057f, TABLE.z-.09f, .17f, .03f, .074f);
                float serving = shot.equals("dinner-together") ? ease(t/.68f)
                    : evening.played("dinner-together") ? 1 : 0;
                plate(batch, TABLE.x+.26f, TABLE.z+.074f, serving);
                plate(batch, TABLE.x-.04f, TABLE.z-.22f, 1);
            }
            case "brothers-catch-up", "weather-handoff", "evening-blackout" -> {
                box(batch, room, tarp, TABLE.x+.112f, TABLE_TOP+.008f, TABLE.z, .225f, .016f, .32f);
                box(batch, room, paper, TABLE.x+.108f, TABLE_TOP+.023f, TABLE.z, .216f, .016f, .30f);
                box(batch, room, trim, TABLE.x, TABLE_TOP+.033f, TABLE.z, .008f, .007f, .29f);
                box(batch, room, pot, TABLE.x+.085f, TABLE_TOP+.033f, TABLE.z+.045f, .084f, .005f, .15f);
                box(batch, room, pot, TABLE.x+.085f, TABLE_TOP+.033f, TABLE.z+.128f, .058f, .005f, .042f);
                box(batch, room, trim, TABLE.x+.085f, TABLE_TOP+.036f, TABLE.z-.009f, .012f, .005f, .012f);
                bookCover(batch, tarp, opening, .006f, .225f, .014f, .32f);
                bookCover(batch, paper, opening, -.005f, .211f, .008f, .30f);
            }
            default -> { }
        }
        batch.end();
        if (night) actors.pageLabel(camera, TABLE.x+.124f, TABLE_TOP+.038f, TABLE.z+.065f);
        if (!tvText.isEmpty() && label > 0)
            actors.sign(camera, tvText, TV_TEXT_X, TV_Y+.009f, TV_TEXT_Z, .00113f, -90+TV_TURN, .12f, label);
    }

    private void bookCover(ModelBatch batch, ModelInstance item, float opening, float y, float width, float height, float depth) {
        item.transform.setToTranslation(TABLE.x, TABLE_TOP+.043f-.021f*opening, TABLE.z)
            .rotate(Vector3.Z, 180*opening).translate(.112f, y, 0).scale(width, height, depth);
        batch.render(item, room);
    }

    private static float stride(float t, float start, float end) {
        return .21f*MathUtils.sin(t*11)*ease((t-start)/.22f)*ease((end-t)/.22f);
    }

    private void plate(ModelBatch batch, float x, float z, float served) {
        box(batch, room, ceramic, x, TABLE_TOP+.014f, z, .28f, .028f, .23f);
        if (served > 0) {
            box(batch, room, rice, x-.056f, TABLE_TOP+.025f+.015f*served, z, .099f*served, .046f*served, .105f*served);
            box(batch, room, fish, x+.050f, TABLE_TOP+.025f+.010f*served, z, .103f*served, .034f*served, .063f*served);
        }
    }

    private void carryCake(ModelBatch batch, float mariaX, float mariaZ, float yaw, float placed) {
        float x = MathUtils.lerp(mariaX + .47f*MathUtils.sinDeg(yaw), BIRTHDAY_CAKE_X, placed);
        float z = MathUtils.lerp(mariaZ + .47f*MathUtils.cosDeg(yaw), BIRTHDAY_CAKE_Z, placed);
        float base = MathUtils.lerp(.94f, TABLE_TOP, placed);
        box(batch, room, ceramic, x, base+.016f, z, .45f, .032f, .42f);
        box(batch, room, cake, x, base+.101f, z, .35f, .17f, .33f);
        box(batch, room, cakeTop, x, base+.152f, z, .36f, .08f, .34f);
        for (int i=0; i<8; i++) {
            float px = x+.12f*MathUtils.cos(i*MathUtils.PI/4);
            float pz = z+.11f*MathUtils.sin(i*MathUtils.PI/4);
            box(batch, room, candle, px, base+.211f, pz, .014f, .075f, .014f);
            box(batch, room, flame, px, base+.262f, pz, .025f, .042f, .025f);
        }
    }

    void village(ModelBatch batch, Environment light, SceneState state) {
        home.draw(batch, light, village, false, false, false, 0, 0);
        if (state.ashore == null) return;
        if (!state.ashore.banner().isEmpty()) box(batch, light, tarp, FRONT_X+.113f, HOUSE_Y+2.32f, HOUSE_Z, .058f, .37f, 2.77f);
        int i=0;
        for (AshoreDirector.Neighbour neighbour : state.ashore.neighbours()) {
            var point = neighbour.position();
            float x = point.x(), z = point.z();
            actors.homePerson(batch, light, i%2 == 0 ? MARIA : NEIGHBOUR, x, VillageLayout.ground(x,z), z,
                i++ == 0 ? 122 : 63, .97f, 0, .19f+.045f*MathUtils.sin(state.time*2+i));
        }
    }

    void banner(PerspectiveCamera camera, SceneState state) {
        actors.sign(camera, state.ashore.banner(), FRONT_X+.149f, HOUSE_Y+2.43f, HOUSE_Z, .00158f, 90, .146f);
    }

    private static void box(ModelBatch batch, Environment light, ModelInstance item,
                            float x, float y, float z, float w, float h, float d) {
        item.transform.setToTranslation(x, y, z).scale(w, h, d);
        batch.render(item, light);
    }

    private static ModelInstance part(Model model, String hex) {
        ModelInstance item = new ModelInstance(model);
        item.materials.first().set(ColorAttribute.createDiffuse(Color.valueOf(hex)));
        return item;
    }

    static ModelInstance glowing(Model model, String hex) {
        ModelInstance item = part(model, hex);
        item.materials.first().set(ColorAttribute.createEmissive(Color.valueOf(hex)));
        return item;
    }

    @Override public void dispose() {
        home.dispose();
        cube.dispose();
        sphere.dispose();
        cylinder.dispose();
    }
}
