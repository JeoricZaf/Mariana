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
    private static final float NIGHTSTAND_TOP = .640f, STOVE_TOP = 1.038f;
    private static final float PLATE_WELL_Y = .0115f, PAN_FLOOR_Y = .0074f;
    private static final String BANNER_MODEL = "models/prop/vincent-banner/vincent-banner-half-painted.g3db";

    private final Model cube = new ModelBuilder().createBox(1, 1, 1, new Material(), Usage.Position | Usage.Normal);
    private final Model sphere = new ModelBuilder().createSphere(1, 1, 1, 16, 8, new Material(), Usage.Position | Usage.Normal);
    private final Model cylinder = new ModelBuilder().createCylinder(1, 1, 1, 20, new Material(), Usage.Position | Usage.Normal);
    private final ModelInstance trim = part(cube, "5e4030"), tarp = part(cube, "244c67"),
        ceramic = part(sphere, "e5d4a4"),
        cake = part(cylinder, "c59462"), cakeTop = part(cylinder, "ead8aa"), candle = part(cube, "a95055"),
        flame = glowing(sphere, "ffc36b"), paper = part(cube, "ead8b2");
    private final FamilyHome home;
    private final Model bannerModel;
    private final Model halfPaintedModel;
    private final Model notebookClosedModel, notebookOpenModel;
    private final Model fryingPanModel, dinnerPlateModel, riceBowlModel, cookedFishModel;
    private final Model paintCanModel, paintbrushModel;
    private final ModelInstance banner, halfPaintedBanner, kitchenBucket;
    private final ModelInstance notebookClosed, notebookOpen;
    private final ModelInstance fryingPan, dinnerPlate, riceBowl, cookedFish;
    private final ModelInstance paintCan, paintbrush;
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
        notebookClosedModel = assets.loadPath("models/prop/notebook-closed/notebook-closed.g3db");
        notebookClosed = new ModelInstance(notebookClosedModel);
        notebookOpenModel = assets.loadPath("models/prop/notebook-open/notebook-open.g3db");
        notebookOpen = new ModelInstance(notebookOpenModel);
        fryingPanModel = assets.loadPath("models/prop/frying-pan/frying-pan.g3db");
        fryingPan = new ModelInstance(fryingPanModel);
        dinnerPlateModel = assets.loadPath("models/prop/dinner-plate/dinner-plate.g3db");
        dinnerPlate = new ModelInstance(dinnerPlateModel);
        riceBowlModel = assets.loadPath("models/prop/rice-bowl/rice-bowl.g3db");
        riceBowl = new ModelInstance(riceBowlModel);
        cookedFishModel = assets.loadPath("models/prop/cooked-fish/cooked-fish.g3db");
        cookedFish = new ModelInstance(cookedFishModel);
        paintCanModel = assets.loadPath("models/prop/paint-can/paint-can.g3db");
        paintCan = new ModelInstance(paintCanModel);
        paintbrushModel = assets.loadPath("models/prop/paintbrush/paintbrush.g3db");
        paintbrush = new ModelInstance(paintbrushModel);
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
            float actTime=state.cutsceneOpening?0:dt;
            housePeople.clear();
            for (Pose pose : cast.people()) {
                float floor = pose.move() == NpcStaging.Move.SLEEP ? NpcStaging.SLEEPING_VINCENT_Y
                    : pose.seating() > 0 ? 0 : SLAB;
                NpcActor actor = actors.stage("house", pose, floor, actTime);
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
            case "arrive-home", "birthday-at-home" ->
                meal(batch, TABLE.x - .29f, TABLE.z - .10f, TABLE.x - .27f, TABLE.z + .12f, 1);
            case "dinner-news", "dinner-together" -> {
                place(batch, fryingPan, TABLE.x - .18f, TABLE_TOP, TABLE.z + .13f, -145f);
                place(batch, cookedFish, TABLE.x - .18f, TABLE_TOP + PAN_FLOOR_Y, TABLE.z + .13f, -15f);
                float serving = shot.equals("dinner-together") ? ease(t/.68f)
                    : evening.played("dinner-together") ? 1 : 0;
                meal(batch, TABLE.x + .33f, TABLE.z + .04f, TABLE.x + .14f, TABLE.z + .23f, serving);
                meal(batch, TABLE.x - .04f, TABLE.z - .18f, TABLE.x + .17f, TABLE.z - .20f, 1);
            }
            case "brothers-catch-up", "weather-handoff", "evening-blackout" -> {
                if (opening < .35f) place(batch, notebookClosed, TABLE.x, TABLE_TOP, TABLE.z, 0);
                else place(batch, notebookOpen, TABLE.x, TABLE_TOP, TABLE.z, 0);
            }
            default -> { }
        }
        batch.end();
        if (state.morning != null && state.day == 4) {
            actors.sign(camera, "BOARD EXAM|RESULTS", EXAM_RESULT_X - .006f, EXAM_RESULT_Y + .130f,
                EXAM_RESULT_Z, .00045f, -90, .029f);
        }
        if (night && opening > .97f) actors.pageLabel(camera, TABLE.x + .01f, TABLE_TOP + .027f, TABLE.z + .078f);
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
        if (day == 3) breakfastMeal(batch, TABLE.x + .33f, TABLE.z + .19f, TABLE.x + .11f, TABLE.z + .21f,
            !morning.played("breakfast"));
        else breakfastMeal(batch, TABLE.x + .26f, TABLE.z + .08f, TABLE.x + .26f, TABLE.z - .14f,
            !morning.played("breakfast"));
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
                place(batch, fryingPan, .630f, STOVE_TOP, -4.385f, -35f);
                if (!morning.played("notebook")) place(batch, notebookClosed, 5.442f, NIGHTSTAND_TOP, -1.665f, -90f);
            }
            case 3 -> {
                if (halfPaintedBanner != null) {
                    halfPaintedBanner.transform.setToTranslation(MorningDirector.BANNER_X, TABLE_TOP, MorningDirector.BANNER_Z);
                    batch.render(halfPaintedBanner, room);
                } else {
                    box(batch, room, paper, MorningDirector.BANNER_X, TABLE_TOP + .004f, MorningDirector.BANNER_Z, .96f, .008f, .34f);
                    box(batch, room, tarp, MorningDirector.BANNER_X - .18f, TABLE_TOP + .010f, MorningDirector.BANNER_Z, .40f, .004f, .07f);
                }
                place(batch, paintCan, TABLE.x - .36f, TABLE_TOP, TABLE.z + .21f, 25f);
                place(batch, paintbrush, TABLE.x - .12f, TABLE_TOP, TABLE.z + .21f, -12f);
            }
            case 4 -> examResult(batch);
            case 5 -> {
                box(batch, room, candle, TABLE.x + CANDLE_DX, TABLE_TOP + .06f, TABLE.z + CANDLE_DZ, .028f, .12f, .028f);
                box(batch, room, flame, TABLE.x + CANDLE_DX, TABLE_TOP + .14f, TABLE.z + CANDLE_DZ, .022f, .045f, .022f);
                if (!morning.played("notebook")) place(batch, notebookClosed, TABLE.x - .10f, TABLE_TOP, TABLE.z + .16f, 18f);
            }
            default -> { }
        }
    }

    private void examResult(ModelBatch batch) {
        float x = EXAM_RESULT_X, y = EXAM_RESULT_Y, z = EXAM_RESULT_Z;
        box(batch, room, trim, x + .011f, y, z, .024f, .38f, .29f);
        box(batch, room, paper, x, y, z, .006f, .35f, .26f);
        box(batch, room, tarp, x - .004f, y + .102f, z, .002f, .072f, .232f);
        box(batch, room, tarp, x - .004f, y - .032f, z, .002f, .020f, .205f);
        for (int row = 0; row < 5; row++) {
            float lineY = y + .034f - row * .038f;
            box(batch, room, trim, x - .006f, lineY, z + .043f, .002f, .004f, .112f);
            box(batch, room, trim, x - .006f, lineY, z - .073f, .002f, .004f, .052f);
        }
    }

    private void place(ModelBatch batch, ModelInstance item, float x, float y, float z, float yaw) {
        item.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw);
        batch.render(item, room);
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

    private void meal(ModelBatch batch, float plateX, float plateZ, float bowlX, float bowlZ, float served) {
        place(batch, dinnerPlate, plateX, TABLE_TOP, plateZ, 0);
        if (served > .01f) {
            cookedFish.transform.setToTranslation(plateX, TABLE_TOP + PLATE_WELL_Y, plateZ)
                .rotate(Vector3.Y, 14f).scale(served, served, served);
            batch.render(cookedFish, room);
            riceBowl.transform.setToTranslation(bowlX, TABLE_TOP, bowlZ).scale(served, served, served);
            batch.render(riceBowl, room);
        }
    }

    /** Carlo's serving is cleared after breakfast, while the plate and rice bowl stay on the table. */
    private void breakfastMeal(ModelBatch batch, float plateX, float plateZ, float bowlX, float bowlZ, boolean served) {
        place(batch, dinnerPlate, plateX, TABLE_TOP, plateZ, 0);
        place(batch, riceBowl, bowlX, TABLE_TOP, bowlZ, 0);
        if (served) {
            cookedFish.transform.setToTranslation(plateX, TABLE_TOP + PLATE_WELL_Y, plateZ)
                .rotate(Vector3.Y, 14f);
            batch.render(cookedFish, room);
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
            Pose pose = child ? NpcStaging.shoreAugustin(state.morning) : state.morning.neighbourPose();
            if (pose != null) actors.person(batch, light, "village", pose, VillageLayout.ground(pose.x(), pose.z()),
                state.cutsceneOpening ? 0 : dt, pose.look() == Look.CARLO ? gaze : null);
            for (Pose bystander : NpcStaging.bystanders(state.day, state.rain == 0f, true, state.morning.clock()))
                actors.person(batch, light, "village", bystander, VillageLayout.ground(bystander.x(), bystander.z()),
                    state.cutsceneOpening ? 0 : dt, null);
            return;
        }
        var carlo = state.villagePosition;
        gaze.set(carlo.x(), outdoorFloor(carlo) + EyeHeight.ADULT_STANDING, carlo.z());
        float clock = state.ashore != null ? state.ashore.clock() : state.time;
        for (Pose pose : NpcStaging.bystanders(state.day, state.rain == 0f, false, clock))
            actors.person(batch, light, "village", pose, VillageLayout.ground(pose.x(), pose.z()), dt, null);
        Pose mechanic = NpcStaging.boatMechanic(state.day, carlo, clock);
        if (mechanic != null)
            actors.person(batch, light, "village", mechanic, VillageLayout.ground(mechanic.x(), mechanic.z()), dt,
                mechanic.look() == Look.CARLO ? gaze : null);
        if (state.ashore == null) return;
        if (!state.ashore.banner().isEmpty()) batch.render(banner, light);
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
        notebookClosedModel.dispose();
        notebookOpenModel.dispose();
        fryingPanModel.dispose();
        dinnerPlateModel.dispose();
        riceBowlModel.dispose();
        cookedFishModel.dispose();
        paintCanModel.dispose();
        paintbrushModel.dispose();
        cube.dispose();
        sphere.dispose();
        cylinder.dispose();
    }
}
