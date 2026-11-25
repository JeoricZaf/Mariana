package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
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
                    if (day == 1 && scene.ashore.shot().equals("birthday-at-home") && scene.ashore.shotTime() >= 1.75f)
                        height = EyeHeight.CHILD_SEATED;
                    if ((!scene.ashore.shot().equals("birthday-at-home") || scene.ashore.shotTime() >= 1.75f)
                            && Math.abs(camera.position.y-height) > .03f)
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
                game.startPracticeDay(5);
                game.startDay();
                boolean started = good ? game.turnOnRadio(0, BoatDeck.RADIO_HATCH_Z) : game.finishDay();
                if (!started) throw new AssertionError("Could not start ending");
                var ending = game.endingDirector();
                float time = 0;
                while (ending.beat() != EndingDirector.Beat.END) {
                    if (ending.beat() != EndingDirector.Beat.TITLE) {
                        director.endingFrame(camera, endingScene, ending, good);
                        if (!endingScene.shore || camera.position.x > VillageLayout.shoreX(camera.position.z))
                            checkWater(ending.beat().name(), camera, time,
                                endingScene.submersion());
                        if (ending.beat() == EndingDirector.Beat.CAPSIZE)
                            checkCapsize(camera, endingScene);
                        if (WorldRenderer.showsViewmodel(endingScene,true)) throw new AssertionError("Viewmodel in ending");
                    }
                    ending.advance(.02f);
                    time += .02f;
                }
            }
        }
        if (!WorldRenderer.showsViewmodel(new SceneState(),true)) throw new AssertionError("Gameplay viewmodel hidden");
        if (java.util.Arrays.stream(EndingActors.Cast.values()).anyMatch(cast -> cast.name().equals("CARLO"))
                || java.util.Arrays.stream(HousePlan.Person.values()).anyMatch(person -> person.name().equals("CARLO")))
            throw new AssertionError("Carlo is a cast member");
    }

    private static void checkCapsize(PerspectiveCamera camera, SceneState scene) {
        float t = scene.endingProgress;
        float bank = Math.abs(new Vector3(camera.direction).crs(camera.up).y);
        if (t < .12f && (scene.submersion() != 0 || bank > .02f))
            throw new AssertionError("Carlo banks or submerges before the fall");
        if (t > .37f && t < .49f) {
            if (scene.endingRoll < 90 || camera.position.x > -1.9f || camera.direction.x < .60f)
                throw new AssertionError("Carlo must clear the gunwale and look back during the roll");
            if (bank > .60f)
                throw new AssertionError("Carlo banks too far with the boat");
        }
        if (t > .70f && t < .81f &&
                (scene.submersion() != 1 || camera.direction.y < .35f || EndingDirector.capsizeBlack(t) != 0))
            throw new AssertionError("Carlo must see the surface before the fade");
        if (t > .97f && EndingDirector.capsizeBlack(t) != 1)
            throw new AssertionError("Capsize must go black before the climb");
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
