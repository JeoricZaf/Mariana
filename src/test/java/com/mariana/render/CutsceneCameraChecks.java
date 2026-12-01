package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.mariana.model.BoatDeck;
import com.mariana.model.EndingDirector;
import com.mariana.model.GameSession;
import com.mariana.model.HousePlan;
import com.mariana.model.VillageLayout;

public final class CutsceneCameraChecks {
    public static void verify() {
        GdxNativesLoader.load();
        var director = new HomecomingDirector();
        var scene = new SceneState();
        var screenNormal = new Vector3(-1,0,0);
        var toBench = new Vector3(HousePlan.Fixture.BENCH.x-HousePlan.TV_X,0,
            HousePlan.Fixture.BENCH.z-HousePlan.TV_Z).nor();
        if (screenNormal.dot(toBench) < .85f) throw new AssertionError("TV does not face the bench");
        for (int width : new int[]{960, 1280}) {
            var camera = new PerspectiveCamera(45, width, 720);
            camera.near = .08f;
            for (int day : new int[]{1,2,4}) {
                var game = new GameSession(31);
                while (game.dayNumber() < day) {
                    game.startDay();
                    game.finishDay();
                    game.beginNextDay();
                }
                game.startDay();
                game.finishDay();
                game.reachShore();
                scene.ashore = game.ashore();
                if (day == 1) scene.ashore.enterFirstHome();
                int films = 0;
                for (int spot = -1; spot < scene.ashore.spots().size(); spot++) {
                if (spot >= 0) scene.ashore.use(scene.ashore.spots().get(spot));
                Vector3 previous = null;
                if (scene.ashore.filming()) films++;
                while (scene.ashore.filming()) {
                    scene.day = day;
                    director.ashoreFrame(camera,scene,true);
                    checkHouse(scene.ashore.shot(), camera.position);
                    for (Vector3 point : nearPlane(camera)) checkHouse(scene.ashore.shot(), point);
                    if (previous != null && previous.dot(camera.direction) < .99f)
                        throw new AssertionError(scene.ashore.shot() + " snaps between gaze targets");
                    previous = new Vector3(camera.direction);
                    float height = day == 1 ? EyeHeight.CHILD_STANDING : EyeHeight.ADULT_SEATED;
                    if (day == 4 && !scene.ashore.shot().equals("brothers-catch-up")) {
                        height = EyeHeight.ADULT_SEATED;
                        if (Math.abs(camera.position.x-HousePlan.NEWS_SEAT_X) > .01f
                                || Math.abs(camera.position.z-HousePlan.NEWS_SEAT_Z) > .01f)
                            throw new AssertionError("Carlo stays seated through the news and blackout");
                    }
                    if (day == 1 && scene.ashore.shot().equals("birthday-at-home") && scene.ashore.shotTime() >= 3.90f)
                        height = EyeHeight.CHILD_SEATED;
                    if ((!scene.ashore.shot().equals("birthday-at-home") || scene.ashore.shotTime() >= 3.90f)
                            && Math.abs(camera.position.y-height-HousePlan.SLAB) > .03f)
                        throw new AssertionError("Day " + day + " eye height: " + camera.position.y);
                    if (WorldRenderer.showsViewmodel(scene,true)) throw new AssertionError("Viewmodel in ashore film");
                    scene.ashore.advance(.02f);
                }
                while (game.story().kind() != null) game.story().advanceLine();
                }
                if (films != (day == 4 ? 2 : 1)) throw new AssertionError("Day " + day + " house films: " + films);
            }
            director.start();
            for (int i = 0; i <= 1300; i++) {
                director.frame(camera, scene);
                checkWater("homecoming " + director.shotNumber(), camera, i*.01f, 0);
                director.advance(.01f);
            }
            for (boolean good : new boolean[]{true, false}) {
                var endingScene = new SceneState();
                var game = new GameSession(31);
                if(good)game.startPracticeDay(5);
                else for(int day=1;day<5;day++) {
                    game.startDay();
                    game.finishDay();
                    game.beginNextDay();
                }
                game.startDay();
                boolean started = good ? game.openRadioHatchForPractice() : game.finishDay();
                if (!started) throw new AssertionError("Could not start ending");
                var ending = game.endingDirector();
                float time = 0, lastBoatX = Float.NaN, lastSpeed = Float.NaN;
                while (ending.beat() != EndingDirector.Beat.END) {
                    director.endingFrame(camera, endingScene, ending, good);
                    if (ending.beat() == EndingDirector.Beat.CROSSING || ending.beat() == EndingDirector.Beat.ARRIVAL
                            || ending.beat() == EndingDirector.Beat.DOCKING) {
                        float speed = (lastBoatX - endingScene.boatX) / .02f;
                        if (Float.isFinite(lastSpeed) && (speed < 0 || Math.abs(speed - lastSpeed) > .4f))
                            throw new AssertionError("The bangka's approach jumps in speed at " + ending.beat());
                        lastSpeed = speed;
                        lastBoatX = endingScene.boatX;
                    }
                    boolean reportOrTitle = ending.beat() == EndingDirector.Beat.REPORT || ending.beat() == EndingDirector.Beat.TITLE;
                    if (endingScene.radioHatch != reportOrTitle) throw new AssertionError("Radio hatch visibility at " + ending.beat());
                    if (ending.beat() != EndingDirector.Beat.TITLE) {
                        if (endingScene.capsizeMotion == null && (!endingScene.shore
                                || camera.position.x > VillageLayout.shoreX(camera.position.z)))
                            checkWater(ending.beat().name(), camera, time,
                                endingScene.submersion());
                        if (endingScene.capsizeMotion != null) {
                            if (ending.beat() == EndingDirector.Beat.CAPSIZE && ending.duration() < 3.5f)
                                throw new AssertionError("Capsize duration too short: " + ending.duration());
                            checkCapsize(camera, endingScene);
                            endingScene.steadyCamera = true;
                            director.endingFrame(camera, endingScene, ending, good);
                            if (Math.abs(new Vector3(camera.direction).crs(camera.up).y) > .001f)
                                throw new AssertionError("Steady camera banks during capsize");
                            endingScene.steadyCamera = false;
                        }
                        if (WorldRenderer.showsViewmodel(endingScene,true)) throw new AssertionError("Viewmodel in ending");
                    }
                    ending.advance(.02f);
                    time += .02f;
                }
            }
        }
        checkBadEnding();
        if (!WorldRenderer.showsViewmodel(new SceneState(),true)) throw new AssertionError("Gameplay viewmodel hidden");
        if (java.util.Arrays.stream(com.mariana.model.NpcStaging.Cast.values()).anyMatch(cast -> cast.name().equals("CARLO"))
                || java.util.Arrays.stream(HousePlan.Person.values()).anyMatch(person -> person.name().equals("CARLO")))
            throw new AssertionError("Carlo is a cast member");
    }

    private static void checkCapsize(PerspectiveCamera camera, SceneState scene) {
        var motion = scene.capsizeMotion;
        if (Math.abs(motion.headYaw()) > 70 || motion.pitch() < -50 || motion.pitch() > 60)
            throw new AssertionError("Capsize exceeds head movement limits: yaw=" + motion.headYaw() + " pitch=" + motion.pitch());
        if (Math.abs(motion.x()) > .60f || motion.z() < BoatDeck.MIN_Z || motion.z() > BoatDeck.MAX_Z)
            throw new AssertionError("Carlo leaves the bangka deck during capsize: (" + motion.x() + ", " + motion.z() + ")");
        if (motion.eyeHeight() < .95f || motion.eyeHeight() > EyeHeight.ADULT_STANDING + .001f)
            throw new AssertionError("Capsize eye height outside human posture range: " + motion.eyeHeight());
    }

    private static void checkBadEnding() {
        var data = new G3dModelLoader(new MeshUBJsonReader()).loadModelData(new Lwjgl3Files().classpath(BoatAsset.PATH));
        var parts = new java.util.HashMap<String, WeatherSurfaces>();
        for (var mesh : data.meshes) {
            var attributes = new VertexAttributes(mesh.attributes);
            for (var part : mesh.parts)
                parts.put(part.id, WeatherSurfaces.from(mesh.vertices, part.indices, attributes.vertexSize/4,
                    attributes.findByUsage(VertexAttributes.Usage.Position).offset/4, 0, part.indices.length));
        }
        var boatParts = new java.util.ArrayList<WeatherSurfaces.Placed>();
        for (var node : data.nodes) {
            var transform = new Matrix4().set(
                node.translation == null ? Vector3.Zero : node.translation,
                node.rotation == null ? new com.badlogic.gdx.math.Quaternion() : node.rotation,
                node.scale == null ? new Vector3(1,1,1) : node.scale);
            for (var part : node.parts)
                boatParts.add(new WeatherSurfaces.Placed(parts.get(part.meshPartId), transform));
        }
        float minEyeClearance = Float.POSITIVE_INFINITY, minNearClearance = Float.POSITIVE_INFINITY;
        float maxStep = 0, maxAngle = 0, maxRelativeRoll = 0, maxHeadRoll = 0;
        var inverseBoat = new Matrix4();
        var localPoint = new Vector3();
        for (boolean steady : new boolean[]{false, true}) {
            var director = new HomecomingDirector();
            var scene = new SceneState();
            scene.steadyCamera = steady;
            var game = new GameSession(31);
            for(int day=1;day<5;day++) {
                game.startDay();
                game.finishDay();
                game.beginNextDay();
            }
            game.startDay();
            game.finishDay();
            var ending = game.endingDirector();
            if (ending.duration() < 4.5f || ending.badEndingBlack() != 1)
                throw new AssertionError("Engine shot must open with a half-second fade before starter pulls");
            var camera = new PerspectiveCamera(53, 1280, 720);
            camera.near = .08f;
            var boat = new Matrix4();
            var previousEye = new Vector3();
            var previousDirection = new Vector3();
            var previousUp = new Vector3();
            boolean sawApproachingWave = false, sawHighRoll = false, sawSubmerged = false;
            for (int step = 0; ; step++) {
                float time = step*.01f;
                director.endingFrame(camera,scene,ending,false);
                if (camera.fieldOfView != 53) throw new AssertionError("Bad ending changed gameplay FOV");
                var motionForSea = scene.capsizeMotion;
                WaterFlows.Surface sea = (x,z) -> .32f*MathUtils.sin(x*.29f+z*.22f-time*2)
                    + (motionForSea != null && motionForSea.crestStrength() > .0001f
                        ? WaterHazard.height(x,z,motionForSea.crestAge(),0,1)*motionForSea.crestStrength() : 0);
                float left = sea.height(-4,0), right = sea.height(4,0), stern = sea.height(0,6.5f), bow = sea.height(0,-6.5f);
                float heave = (left+right+stern+bow)*.25f+.13f;
                float swellRoll = MathUtils.clamp(MathUtils.atan2(right-left,8)*MathUtils.radiansToDegrees,-10,10);
                float swellPitch = MathUtils.clamp(-MathUtils.atan2(stern-bow,13)*MathUtils.radiansToDegrees,-6,6);
                WorldRenderer.poseBoat(boat, scene, heave, swellRoll, swellPitch, 0);
                WorldRenderer.floatFilmCamera(camera,scene,boat,sea);
                camera.update();
                if (step > 0 && ending.badEndingBlack() < .99f) {
                    float distance = previousEye.dst(camera.position);
                    float angle = MathUtils.acos(MathUtils.clamp(previousDirection.dot(camera.direction),-1,1))
                        *MathUtils.radiansToDegrees;
                    angle = Math.max(angle, MathUtils.acos(MathUtils.clamp(previousUp.dot(camera.up),-1,1))
                        *MathUtils.radiansToDegrees);
                    if (distance > .055f || angle > 2.5f)
                        throw new AssertionError(ending.beat()+" at "+time+"s jumps "+distance+" m / "+angle+" deg");
                    maxStep = Math.max(maxStep,distance);
                    maxAngle = Math.max(maxAngle,angle);
                }
                if (scene.capsizeMotion != null && ending.badEndingBlack() < .99f) {
                    var motion = scene.capsizeMotion;
                    if (ending.beat() == EndingDirector.Beat.QUIET_PAUSE) {
                        if (ending.duration() < 2.0f)
                            throw new AssertionError("Quiet pause too brief to notice the oncoming wave: " + ending.duration());
                        if (motion.crestStrength() > 1f && camera.direction.x > .85f) sawApproachingWave = true;
                    }
                    if (ending.beat() == EndingDirector.Beat.CAPSIZE) {
                        if (motion.roll() >= 25 && motion.roll() <= 105) {
                            if (motion.relativeRoll() < 20)
                                throw new AssertionError("Boat roll does not read ahead of head at roll=" + motion.roll());
                            maxRelativeRoll = Math.max(maxRelativeRoll, motion.relativeRoll());
                        }
                        if (!steady) maxHeadRoll = Math.max(maxHeadRoll, motion.headRoll());
                        if (motion.roll() >= 175) sawHighRoll = true;
                    }
                    if (steady && Math.abs(new Vector3(camera.direction).crs(camera.up).y) > .001f)
                        throw new AssertionError("Steady camera banks at " + time + "s");
                    float sub = scene.submersion();
                    if (sub == 0) checkAbove(ending.beat().name(), camera, sea);
                    if (sub == 1) {
                        sawSubmerged = true;
                        for (var point : nearPlane(camera))
                            if (point.y >= sea.height(point.x, point.z))
                                throw new AssertionError(ending.beat() + " fails to submerge near plane at " + time + "s");
                    }
                    inverseBoat.set(boat).rotate(Vector3.Y, 180).inv();
                    float eyeClear = Float.POSITIVE_INFINITY;
                    localPoint.set(camera.position).mul(inverseBoat);
                    for (var placed : boatParts) eyeClear = placed.nearest(localPoint, eyeClear, null);
                    if (eyeClear < .35f)
                        throw new AssertionError(ending.beat()+" at "+time+"s eye clears boat by "+eyeClear+" m");
                    minEyeClearance = Math.min(minEyeClearance, eyeClear);
                    for (var corner : nearPlane(camera)) {
                        float nearClear = Float.POSITIVE_INFINITY;
                        localPoint.set(corner).mul(inverseBoat);
                        for (var placed : boatParts) nearClear = placed.nearest(localPoint, nearClear, null);
                        if (nearClear < .20f)
                            throw new AssertionError(ending.beat()+" at "+time+"s near plane clears boat by "+nearClear+" m");
                        minNearClearance = Math.min(minNearClearance, nearClear);
                    }
                }
                if (ending.beat() == EndingDirector.Beat.END) break;
                previousEye.set(camera.position);
                previousDirection.set(camera.direction);
                previousUp.set(camera.up);
                ending.advance(.01f);
            }
            if (!sawApproachingWave) throw new AssertionError("Player never watches the oncoming wave during quiet pause");
            if (!sawHighRoll) throw new AssertionError("Boat never completes capsize roll");
            if (!sawSubmerged) throw new AssertionError("Carlo never submerges with the capsizing boat");
        }
        if (maxRelativeRoll < 40) throw new AssertionError("Relative roll too small to read: " + maxRelativeRoll);
        if (maxHeadRoll < 45) throw new AssertionError("Camera does not visibly tip over with the boat: " + maxHeadRoll);
        System.out.printf(java.util.Locale.ROOT,
            "Bad ending camera: min clearance %.3f m (near %.3f m), max 10 ms step %.4f m / %.3f deg, peak relRoll %.1f deg / headRoll %.1f deg%n",
            minEyeClearance, minNearClearance, maxStep, maxAngle, maxRelativeRoll, maxHeadRoll);
    }

    private static Vector3[] nearPlane(PerspectiveCamera camera) {
        float height = camera.near * MathUtils.tanDeg(camera.fieldOfView / 2);
        float width = height * camera.viewportWidth / camera.viewportHeight;
        var middle = new Vector3(camera.position).mulAdd(camera.direction, camera.near);
        var right = new Vector3(camera.direction).crs(camera.up).nor();
        var points = new Vector3[9];
        int i = 0;
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                points[i++] = new Vector3(middle).mulAdd(right, x*width).mulAdd(camera.up, y*height);
        return points;
    }

    private static void checkHouse(String shot, Vector3 point) {
        float x = point.x, y = point.y, z = point.z;
        if (x <= HousePlan.LEFT || x >= HousePlan.RIGHT || z <= HousePlan.BACK || z >= HousePlan.FRONT
            || y <= 0 || y >= HousePlan.HEIGHT)
            throw new AssertionError(shot + " leaves the interior at " + point);
        for (var wall : HousePlan.WALLS) {
            if (wall.area().contains(x, z) && y >= wall.base() && y <= wall.top())
                throw new AssertionError(shot + " hits a wall at " + point);
        }
        for (var fixture : HousePlan.Fixture.values()) {
            if (fixture.contains(x, y, z))
                throw new AssertionError(shot + " hits " + fixture + " at " + point);
        }
    }

    private static void checkWater(String shot, PerspectiveCamera camera, float time, float submerged) {
        WaterFlows.Surface swell = (x, z) -> WaterCoast.SEA_LEVEL + 1.35f*MathUtils.sin(x*.7f + z*.9f - time*2);
        float authoredY = camera.position.y;
        WaterFlows.Surface crest = (x, z) -> Math.max(swell.height(x,z), authoredY+.22f);
        for (var surface : new WaterFlows.Surface[]{swell,crest}) {
            camera.position.y = HomecomingDirector.waterEyeY(camera,surface,submerged);
            if (submerged == 0) checkAbove(shot,camera,surface);
            if (submerged == 1)
                for (var point : nearPlane(camera))
                    if (point.y >= surface.height(point.x,point.z))
                        throw new AssertionError(shot + " fails to submerge at " + point);
            camera.position.y = authoredY;
        }
    }

    private static void checkAbove(String shot, PerspectiveCamera camera, WaterFlows.Surface water) {
        var eye = camera.position;
        if (eye.y <= water.height(eye.x, eye.z))
            throw new AssertionError(shot + " puts the eye below the water at " + eye);
        for (Vector3 point : nearPlane(camera)) {
            if (point.y <= water.height(point.x, point.z))
                throw new AssertionError(shot + " puts the near plane below the water at " + point);
        }
    }
}
