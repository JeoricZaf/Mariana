package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.mariana.model.VillageLayout;

/** Each cut uses a local origin to keep the bay crossing at its real scale. */
public final class HomecomingDirector {
    private record Shot(float start, float end, float fromX, float toX, boolean nearShore,
                        float eyeX, float eyeY, float eyeZ, float driftX, float driftY, float driftZ,
                        float aimX, float aimY, float aimZ, float wake) {}
    private static final float M = VillageLayout.MOORING.x();
    private static final float Z = VillageLayout.MOORING.z();
    private static final Shot[] SHOTS = {
        new Shot(0, 2.8f, 4, -7, false, 26, 13, 33, -7, -2, -6, -15, .6f, -9, .85f),
        new Shot(2.8f, 5.4f, -18, -32, false, 3, 2.2f, 11, 1, .2f, -1, -1, 1, 0, 1),
        new Shot(5.4f, 8.1f, 73, 47, true, 9, 6.8f, 16, -1, -.5f, 1, -29, 3.2f, -6, .86f),
        new Shot(8.1f, 10.8f, 19, M, true, -1, 3.4f, 17, -2, -.3f, 0, -3, 1.1f, 0, .55f),
        new Shot(10.8f, 13, M, M, true, 13, 4.5f, 17, 1, .2f, -2, -5, 1.5f, 0, 0)
    };

    private float elapsed;
    public void start() { elapsed = 0; }
    public boolean advance(float seconds) {
        elapsed += seconds;
        return elapsed >= SHOTS[SHOTS.length-1].end;
    }
    public void debugSeekShot(int number){if(number<1||number>SHOTS.length)throw new IllegalArgumentException("Shot must be 1..5");elapsed=SHOTS[number-1].start;}
    public float elapsed(){return elapsed;}
    public int shotNumber() {
        for (int i = 0; i < SHOTS.length; i++) if (elapsed < SHOTS[i].end) return i + 1;
        return SHOTS.length;
    }
    public void frame(PerspectiveCamera camera, SceneState scene) {
        Shot shot = SHOTS[shotNumber()-1];
        float t = MathUtils.clamp((elapsed - shot.start) / (shot.end - shot.start), 0, 1);
        float eased = t*t*(3-2*t);
        float travel = shotNumber()==4 ? 1-(1-t)*(1-t) : t;
        scene.boatX = MathUtils.lerp(shot.fromX, shot.toX, travel);
        scene.boatZ = shot.nearShore ? Z+(scene.boatX-M)*.12f : scene.boatX*.22f;
        scene.boatYaw = shot.nearShore ? VillageLayout.MOORING_YAW-6*Math.min(1,(scene.boatX-M)/40) : 78;
        scene.shore = shot.nearShore;
        scene.travelWake = shot.wake * (shotNumber()==4 ? 1-t : 1);
        camera.position.set(scene.boatX+shot.eyeX+shot.driftX*eased, shot.eyeY+shot.driftY*eased,
            scene.boatZ+shot.eyeZ+shot.driftZ*eased);
        camera.up.set(0, 1, 0);
        camera.lookAt(scene.boatX+shot.aimX, shot.aimY, scene.boatZ+shot.aimZ);
        camera.update();
    }
}
