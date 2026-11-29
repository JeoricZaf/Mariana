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
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.AshoreDirector;
import com.mariana.model.MorningDirector;
import com.mariana.model.NpcStaging;
import com.mariana.model.NpcStaging.Cake;
import com.mariana.model.NpcStaging.Cast;
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Pose;
import java.util.EnumMap;
import com.mariana.model.VillageLayout;

import static com.mariana.model.AshoreDirector.*;
import static com.mariana.render.HomecomingDirector.ease;
import static com.mariana.model.HousePlan.*;
import static com.mariana.model.HousePlan.Fixture.*;
import static com.mariana.render.FamilyHome.*;

/** Family home, scene props and Day 3 village cast. */
final class AshoreScene implements Disposable {
    private static final float HOUSE_Y = AshoreDirector.houseBase();
    private static final String BANNER_MODEL = "models/prop/vincent-banner/vincent-banner-half-painted.g3db";

    private final Model cube = new ModelBuilder().createBox(1, 1, 1, new Material(), Usage.Position | Usage.Normal);
    private final Model sphere = new ModelBuilder().createSphere(1, 1, 1, 16, 8, new Material(), Usage.Position | Usage.Normal);
    private final Model cylinder = new ModelBuilder().createCylinder(1, 1, 1, 20, new Material(), Usage.Position | Usage.Normal);
    private final ModelInstance trim = part(cube, "5e4030"), tarp = part(cube, "244c67"),
        wood = part(cube, "855b39"), ceramic = part(sphere, "e5d4a4"),
        pot = part(sphere, "4d5456"), fish = part(sphere, "5c8989"), rice = part(sphere, "e6ceb0"),
        pan = part(cylinder, "4d5456"),
        cake = part(cylinder, "c59462"), cakeTop = part(cylinder, "ead8aa"), candle = part(cube, "a95055"),
        flame = glowing(sphere, "ffc36b"), paper = part(cube, "ead8b2");
    private final FamilyHome home;
    private final Model bannerModel;
    private final Model halfPaintedModel;
    private final ModelInstance banner, halfPaintedBanner, kitchenBucket;
    private final float kitchenBucketY;
    private final Vector3 gaze = new Vector3(), platter = new Vector3();
    private final EnumMap<Cast, NpcActor> housePeople = new EnumMap<>(Cast.class);
    private final Matrix4 local = new Matrix4();
    private final Matrix4 village = new Matrix4().setToTranslation(FRONT_X, HOUSE_Y, HOUSE_Z)
        .rotate(Vector3.Y, 90).translate(0, 0, -FRONT);
    private final PerspectiveCamera windowCamera = new PerspectiveCamera();
    private final Matrix3 windowRotation = new Matrix3().set(village);
    private final Environment yard = new Environment();
    private final ColorAttribute yardFill = ColorAttribute.createAmbientLight(1,1,1,1);
    private final DirectionalLight yardLight = new DirectionalLight();
    private final Environment room = new Environment();
    private final ColorAttribute fill = ColorAttribute.createAmbientLight(.58f, .51f, .44f, 1);
    private final DirectionalLight window = new DirectionalLight();
    private final PointLight bulb = new PointLight(), screenLight = new PointLight();
    private final EndingActors actors;

    AshoreScene(EndingActors actors, RealisticAssets assets, Model bucket) {
        home = new FamilyHome(assets);
        this.actors = actors;
        bannerModel = assets.loadPath("models/prop/vincent-banner/vincent-banner-finished.g3db");
        banner = new ModelInstance(bannerModel);
        banner.transform.setToTranslation(FRONT_X + .035f, HOUSE_Y + 2.34f, HOUSE_Z - ENTRY_X)
            .rotate(Vector3.Y, 90);
        halfPaintedModel = Gdx.files.internal(BANNER_MODEL).exists() ? assets.loadPath(BANNER_MODEL) : null;
        halfPaintedBanner = halfPaintedModel == null ? null : new ModelInstance(halfPaintedModel);
        kitchenBucket = new ModelInstance(bucket);
        kitchenBucketY = SLAB - kitchenBucket.calculateBoundingBox(new BoundingBox()).min.y;
        yard.set(yardFill);
        yard.add(yardLight);
        room.set(fill);
        room.add(window, bulb, screenLight);
    }

    /** The family home during Cutscenes and while Carlo walks through it. */
    void interior(ModelBatch batch, PerspectiveCamera camera, SceneState state, float dt, VillageScene villageScene) {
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
        Channel channel = switch (tvText) {
            case "EVENING NEWS" -> Channel.NEWS;
            case "VISAYAS WEATHER" -> Channel.WEATHER;
            default -> Channel.OFF;
        };
        if (shot.equals("weather-handoff")) channel = t < .30f ? Channel.NEWS : Channel.WEATHER;
        if (shot.equals("evening-blackout")) channel = Channel.WEATHER;
        float opening = !night ? 0 : shot.equals("brothers-catch-up") && evening.lineIndex() == 1
            ? ease(evening.lineTime()/.75f) : evening.played("brothers-catch-up")
                || shot.equals("brothers-catch-up") && evening.lineIndex() > 1 ? 1 : 0;
        fill.color.set(dark ? .22f : .64f, dark ? .23f : .58f, dark ? .33f : .50f, 1);
        window.set(dark ? .37f : night ? .17f : .48f, dark ? .45f : night ? .23f : .46f,
            dark ? .61f : night ? .34f : .41f, -.62f, -.65f, -.24f);
        bulb.set(1, .77f, .55f, BULB_X, 2.14f, BULB_Z, dark ? 0 : 1.45f);
        screenLight.set(.29f,.48f,1, TV_X-.18f, TV_Y, TV_Z, brightness*.30f);
        float outside = night ? 1 : 0;
        if (state.morning != null) outside = morningLight(state);
        Gdx.gl.glClearColor(MathUtils.lerp(.34f, .064f, outside), MathUtils.lerp(.46f, .09f, outside),
            MathUtils.lerp(.50f, .125f, outside), 1);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        drawThroughWindows(batch, camera, villageScene, outside);
        batch.begin(camera);
        home.draw(batch, room, local, state.houseDoors, channel, brightness);

        if (evening != null || state.morning != null) {
            var cast = evening != null ? evening.houseCast() : NpcStaging.house(state.morning);
            housePeople.clear();
            for (Pose pose : cast.people()) {
                float floor = pose.move() == NpcStaging.Move.SLEEP ? NpcStaging.SLEEPING_VINCENT_Y
                    : pose.seating() > 0 ? 0 : SLAB;
                NpcActor actor = actors.stage("house", pose, floor, dt);
                housePeople.put(pose.cast(), actor);
                if (pose.cast() == Cast.MARIA && cast.cake() == Cake.HELD) actor.cakePosition(platter);
            }
            for (Pose pose : cast.people()) {
                NpcActor actor = housePeople.get(pose.cast());
                actor.lookAt(houseGaze(pose.look(), camera), dt);
                batch.render(actor.instance(), room);
            }
            switch (cast.cake()) {
                case HELD -> drawCake(batch, platter.x, platter.y, platter.z);
                case ON_TABLE -> drawCake(batch, BIRTHDAY_CAKE_X, TABLE_TOP, BIRTHDAY_CAKE_Z);
                case ABSENT -> { }
            }
        }
        if (state.morning != null) morningProps(batch, state.morning, state.day);
        switch (staged) {
            case "arrive-home", "birthday-at-home" -> plate(batch, TABLE.x-.29f, TABLE.z-.10f, 1);
            case "dinner-news", "dinner-together" -> {
                box(batch, room, pan, TABLE.x-.22f, TABLE_TOP+.027f, TABLE.z-.09f, .33f, .054f, .29f);
                box(batch, room, wood, TABLE.x+.02f, TABLE_TOP+.048f, TABLE.z-.09f, .24f, .030f, .033f);
                box(batch, room, fish, TABLE.x-.22f, TABLE_TOP+.057f, TABLE.z-.09f, .17f, .03f, .074f);
                float serving = shot.equals("dinner-together") ? ease(t/.68f)
                    : evening.played("dinner-together") ? 1 : 0;
                plate(batch, TABLE.x+.35f, TABLE.z+.02f, serving);
                plate(batch, TABLE.x-.04f, TABLE.z-.17f, 1);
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
        if (night && opening > .97f) actors.pageLabel(camera, TABLE.x+.124f, TABLE_TOP+.038f, TABLE.z+.065f);
    }

    /**
     * Before dawn the house is lit by its own lamp (Day 5: a candle, the power is still out), the windows
     * are dark blue, and both ease toward the daylight interior as the Morning's sky brightens.
     */
    private float morningLight(SceneState state) {
        float pre = state.predawn;
        boolean candle = state.day == 5;
        fill.color.set(MathUtils.lerp(.64f, candle ? .07f : .40f, pre), MathUtils.lerp(.58f, candle ? .08f : .38f, pre),
            MathUtils.lerp(.50f, candle ? .12f : .40f, pre), 1);
        window.set(MathUtils.lerp(.48f, candle ? .05f : .12f, pre), MathUtils.lerp(.46f, candle ? .08f : .17f, pre),
            MathUtils.lerp(.41f, candle ? .16f : .30f, pre), -.62f, -.65f, -.24f);
        if (candle) {
            float flicker = 1 + .06f * MathUtils.sin(state.time * 13.1f) + .04f * MathUtils.sin(state.time * 7.3f);
            bulb.set(1, .55f, .22f, TABLE.x + CANDLE_DX, TABLE_TOP + .24f, TABLE.z + CANDLE_DZ, 1.05f * flicker);
        } else bulb.set(1, .74f, .50f, BULB_X, 2.14f, BULB_Z, MathUtils.lerp(1.45f, 2.1f, pre));
        return pre;
    }

    private static final float CANDLE_DX = -.30f, CANDLE_DZ = -.05f;

    private void morningProps(ModelBatch batch, MorningDirector morning, int day) {
        if (day == 3) plate(batch, TABLE.x + .30f, TABLE.z + .19f, 1);
        else plate(batch, TABLE.x + .20f, TABLE.z + .09f, 1);
        if (morning.bucketInKitchen()) {
            kitchenBucket.transform.setToTranslation(MorningDirector.BUCKET_X, kitchenBucketY, MorningDirector.BUCKET_Z);
            batch.render(kitchenBucket, room);
        }
        if (morning.bucketByDoor()) {
            kitchenBucket.transform.setToTranslation(MorningDirector.DOOR_BUCKET_X, kitchenBucketY, MorningDirector.DOOR_BUCKET_Z);
            batch.render(kitchenBucket, room);
        }
        switch (day) {
            // Papa's old pan, still on the stove.
            case 2 -> {
                box(batch, room, pan, COUNTER.x - .35f, COUNTER.top + .027f, COUNTER.z, .33f, .054f, .29f);
                box(batch, room, wood, COUNTER.x - .07f, COUNTER.top + .048f, COUNTER.z, .24f, .030f, .033f);
                if (!morning.played("notebook")) notebook(batch, NIGHTSTAND.x, NIGHTSTAND.top, NIGHTSTAND.z);
            }
            case 3 -> {
                if (halfPaintedBanner != null) {
                    halfPaintedBanner.transform.setToTranslation(MorningDirector.BANNER_X, TABLE_TOP, MorningDirector.BANNER_Z);
                    batch.render(halfPaintedBanner, room);
                } else {
                    box(batch, room, paper, MorningDirector.BANNER_X, TABLE_TOP + .004f, MorningDirector.BANNER_Z, .96f, .008f, .34f);
                    box(batch, room, tarp, MorningDirector.BANNER_X - .18f, TABLE_TOP + .010f, MorningDirector.BANNER_Z, .40f, .004f, .07f);
                }
            }
            case 5 -> {
                box(batch, room, candle, TABLE.x + CANDLE_DX, TABLE_TOP + .06f, TABLE.z + CANDLE_DZ, .028f, .12f, .028f);
                box(batch, room, flame, TABLE.x + CANDLE_DX, TABLE_TOP + .14f, TABLE.z + CANDLE_DZ, .022f, .045f, .022f);
                if (!morning.played("notebook")) notebook(batch, TABLE.x - .05f, TABLE_TOP, TABLE.z + .12f);
            }
            default -> { }
        }
    }

    private void notebook(ModelBatch batch, float x, float top, float z) {
        box(batch, room, tarp, x, top + .008f, z, .225f, .016f, .32f);
        box(batch, room, paper, x, top + .018f, z, .21f, .006f, .30f);
    }

    private void drawThroughWindows(ModelBatch batch, PerspectiveCamera camera, VillageScene villageScene, float night) {
        windowCamera.position.set(camera.position).mul(village);
        windowCamera.direction.set(camera.direction).mul(windowRotation);
        windowCamera.up.set(camera.up).mul(windowRotation);
        windowCamera.viewportWidth = camera.viewportWidth;
        windowCamera.viewportHeight = camera.viewportHeight;
        windowCamera.near = camera.near;
        windowCamera.far = camera.far;
        windowCamera.fieldOfView = camera.fieldOfView;
        windowCamera.update();
        yardFill.color.set(MathUtils.lerp(.63f, .14f, night), MathUtils.lerp(.67f, .19f, night), MathUtils.lerp(.72f, .30f, night), 1);
        yardLight.set(MathUtils.lerp(.64f, .15f, night), MathUtils.lerp(.58f, .23f, night), MathUtils.lerp(.49f, .37f, night), -.6f,-.7f,-.4f);
        batch.begin(windowCamera);
        villageScene.render(batch,yard,windowCamera);
        batch.end();
    }

    private void bookCover(ModelBatch batch, ModelInstance item, float opening, float y, float width, float height, float depth) {
        item.transform.setToTranslation(TABLE.x, TABLE_TOP+.043f-.021f*opening, TABLE.z)
            .rotate(Vector3.Z, 180*opening).translate(.112f, y, 0).scale(width, height, depth);
        batch.render(item, room);
    }

    private Vector3 houseGaze(Look look, PerspectiveCamera camera) {
        return switch (look) {
            case AHEAD -> null;
            case CARLO -> camera.position;
            case MARIA -> eyeOf(Cast.MARIA);
            case AUGUSTIN -> eyeOf(Cast.AUGUSTIN);
            case VINCENT -> eyeOf(Cast.VINCENT);
            case CAKE -> gaze.set(platter).add(0, .1f, 0);
            case NOTEBOOK -> gaze.set(TABLE.x, TABLE_TOP, TABLE.z);
            case TELEVISION -> gaze.set(TV_X, TV_Y, TV_Z);
        };
    }

    private Vector3 eyeOf(Cast cast) {
        NpcActor actor = housePeople.get(cast);
        return actor == null ? null : actor.headPosition(gaze);
    }

    private void plate(ModelBatch batch, float x, float z, float served) {
        box(batch, room, ceramic, x, TABLE_TOP+.014f, z, .28f, .028f, .23f);
        if (served > 0) {
            box(batch, room, rice, x-.056f, TABLE_TOP+.025f+.015f*served, z, .099f*served, .046f*served, .105f*served);
            box(batch, room, fish, x+.050f, TABLE_TOP+.025f+.010f*served, z, .103f*served, .034f*served, .063f*served);
        }
    }

    private void drawCake(ModelBatch batch, float x, float base, float z) {
        box(batch, room, ceramic, x, base+.016f, z, .58f, .032f, .40f);
        box(batch, room, cake, x, base+.101f, z, .35f, .17f, .33f);
        box(batch, room, cakeTop, x, base+.152f, z, .36f, .08f, .34f);
        for (int i=0; i<8; i++) {
            float px = x+.12f*MathUtils.cos(i*MathUtils.PI/4);
            float pz = z+.11f*MathUtils.sin(i*MathUtils.PI/4);
            box(batch, room, candle, px, base+.211f, pz, .014f, .075f, .014f);
            box(batch, room, flame, px, base+.262f, pz, .025f, .042f, .025f);
        }
    }

    ModelInstance exterior(SceneState state) { return home.exterior(village,state.houseDoors); }

    void village(ModelBatch batch, Environment light, SceneState state, float dt) {
        batch.render(exterior(state), light);
        if (state.morning != null) {
            var carlo = state.villagePosition;
            boolean child = state.morning.withPapa();
            gaze.set(carlo.x(), outdoorFloor(carlo) + (child ? EyeHeight.CHILD_STANDING : EyeHeight.ADULT_STANDING), carlo.z());
            Pose pose = child ? NpcStaging.shoreFather(state.morning) : state.morning.neighbourPose();
            if (pose != null) actors.person(batch, light, "village", pose, VillageLayout.ground(pose.x(), pose.z()), dt,
                pose.look() == Look.CARLO ? gaze : null);
            return;
        }
        for (Pose pose : NpcStaging.bystanders(state.day, state.rain == 0f, state.time))
            actors.person(batch, light, "village", pose, VillageLayout.ground(pose.x(), pose.z()), dt, null);
        if (state.ashore == null) return;
        if (!state.ashore.banner().isEmpty()) batch.render(banner, light);
        var carlo = state.villagePosition;
        gaze.set(carlo.x(), outdoorFloor(carlo) + EyeHeight.ADULT_STANDING, carlo.z());
        for (Pose pose : state.ashore.villageCast())
            actors.person(batch, light, "village", pose, VillageLayout.ground(pose.x(), pose.z()), dt,
                pose.look() == Look.CARLO ? gaze : null);
    }

    void banner(PerspectiveCamera camera, SceneState state) {
        actors.sign(camera, state.ashore.banner(), FRONT_X+.061f, HOUSE_Y+2.41f, HOUSE_Z-ENTRY_X, .00153f, 90, .103f);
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
        bannerModel.dispose();
        home.dispose();
        if (halfPaintedModel != null) halfPaintedModel.dispose();
        cube.dispose();
        sphere.dispose();
        cylinder.dispose();
    }
}
