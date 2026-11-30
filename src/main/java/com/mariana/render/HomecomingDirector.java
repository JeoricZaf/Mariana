package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import com.mariana.model.CapsizeMotion;
import com.mariana.model.EndingDirector;
import com.mariana.model.EndingDirector.Beat;
import com.mariana.model.VillageLayout;

import static com.mariana.model.NpcStaging.*;
import static com.mariana.model.EndingDirector.Beat.*;

public final class HomecomingDirector {
    private record Passage(float start, float end, float fromX, float toX, boolean nearShore, float wake) {}
    private static final float M = VillageLayout.MOORING.x();
    private static final float Z = VillageLayout.MOORING.z();
    private static final float CROSSING_START = 96f, ARRIVAL_START = 74f, DOCKING_START = M+20f;
    private static final Passage[] PASSAGES = {
        new Passage(0, 2.8f, 97, 78, false, .85f),
        new Passage(2.8f, 5.4f, 78, 58, false, 1),
        new Passage(5.4f, 8.1f, 58, 33, true, .86f),
        new Passage(8.1f, 10.8f, 33, M, true, .55f),
        new Passage(10.8f, 13, M, M, true, 0)
    };

    private static final float SEATED_DECK = BoatDeck.FLOOR_Y + EyeHeight.ADULT_SEATED;
    private static final float CHILD_SEATED_DECK = BoatDeck.FLOOR_Y + EyeHeight.CHILD_SEATED;
    private static final float HOME_HEAD_TURN = 10.8f;
    private static final float PRAYER_Z = 1.4f;
    static final float ARRIVAL_CREDIT_X = 20f, ARRIVAL_CREDIT_Y = 4.6f, ARRIVAL_CREDIT_Z = -4.5f;
    static final float EVAC_CREDIT_X = -23.9f, EVAC_CREDIT_Y = 5.06f, EVAC_CREDIT_Z = -10.45f;

    /** Deck-local eye, target, vertical FOV and seconds spent turning toward this pose. */
    private enum DeckBeat {
        RADIO(.22f, SEATED_DECK, 1.58f, 0, .88f, 2.46f, 44, 0),
        STARTER(.30f, SEATED_DECK, 2.49f, 0, 1.28f, 3.53f, 53, 0),
        DRIVE(.30f, SEATED_DECK, 2.49f, 0, 1.90f, -10f, 57, 1.37f),
        HOME(.30f, SEATED_DECK, 2.49f, .25f, 2.05f, -15f, 56, 0);

        final float x, y, z, aimX, aimY, aimZ, fov, turn;

        DeckBeat(float x, float y, float z, float aimX, float aimY, float aimZ, float fov, float turn) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.aimX = aimX;
            this.aimY = aimY;
            this.aimZ = aimZ;
            this.fov = fov;
            this.turn = turn;
        }

        private Vector3 gaze() {
            return new Vector3(aimX-x, aimY-y, aimZ-z).nor();
        }

        void frame(PerspectiveCamera camera, SceneState scene, DeckBeat from, float seconds) {
            float t = turn == 0 ? 1 : ease(seconds / turn);
            float yaw = scene.boatYaw;
            Vector3 eye = new Vector3(MathUtils.lerp(from.x,x,t), MathUtils.lerp(from.y,y,t), MathUtils.lerp(from.z,z,t));
            Vector3 direction = from.gaze().slerp(gaze(), t).nor().rotate(Vector3.Y, yaw);
            eye.rotate(Vector3.Y, yaw).add(scene.boatX, BoatDeck.DRAFT, scene.boatZ);
            look(camera, MathUtils.lerp(from.fov,fov,t), eye, direction);
        }
    }

    private float elapsed;
    public void start() { elapsed = 0; }
    public boolean advance(float seconds) {
        elapsed += seconds;
        return elapsed >= PASSAGES[PASSAGES.length-1].end;
    }
    public void debugSeekShot(int number) {
        if (number < 1 || number > PASSAGES.length) throw new IllegalArgumentException("Shot must be 1..5");
        elapsed = PASSAGES[number-1].start;
    }
    public float elapsed() { return elapsed; }
    public int shotNumber() {
        for (int i = 0; i < PASSAGES.length; i++) if (elapsed < PASSAGES[i].end) return i + 1;
        return PASSAGES.length;
    }

    public void frame(PerspectiveCamera camera, SceneState scene) {
        Passage passage = PASSAGES[shotNumber()-1];
        float t = MathUtils.clamp((elapsed-passage.start)/(passage.end-passage.start), 0, 1);
        float travel = shotNumber() == 4 ? 1-(1-t)*(1-t) : t;
        boatAt(scene, MathUtils.lerp(passage.fromX,passage.toX,travel), passage.nearShore,
            passage.wake * (shotNumber() == 4 ? 1-t : 1));
        if (scene.dayOneRideHome()) dayOneHomeFrame(camera, scene);
        else DeckBeat.HOME.frame(camera, scene, DeckBeat.HOME, 0);
    }

    private void dayOneHomeFrame(PerspectiveCamera camera, SceneState scene) {
        Vector3 seat = new Vector3(.60f, CHILD_SEATED_DECK, 1.90f);
        Vector3 atStern = new Vector3(-.18f, 1.65f, 3.75f).sub(seat).nor();
        Vector3 eye = seat.cpy().rotate(Vector3.Y, scene.boatYaw).add(scene.boatX, BoatDeck.DRAFT, scene.boatZ);
        Vector3 atVillage = new Vector3(-8f, 2.3f, -25f).sub(eye).rotate(Vector3.Y, -scene.boatYaw).nor();
        float t = ease(elapsed / HOME_HEAD_TURN);
        float startYaw = MathUtils.atan2(atStern.x, atStern.z);
        float endYaw = MathUtils.atan2(atVillage.x, atVillage.z);
        // Looking aft at first, turn through starboard before settling on the village.
        float yawDelta = (endYaw - startYaw + MathUtils.PI2) % MathUtils.PI2;
        float yaw = startYaw + yawDelta * t;
        float pitch = MathUtils.lerp((float)Math.asin(atStern.y), (float)Math.asin(atVillage.y), t);
        float horizontal = MathUtils.cos(pitch);
        Vector3 direction = new Vector3(MathUtils.sin(yaw)*horizontal, MathUtils.sin(pitch),
            MathUtils.cos(yaw)*horizontal).rotate(Vector3.Y, scene.boatYaw).nor();
        look(camera, 56, eye, direction);
    }

    private void boatAt(SceneState scene, float x, boolean nearShore, float wake) {
        scene.boatX = x;
        scene.boatZ = Z+(x-M)*.055f;
        scene.boatYaw = VillageLayout.MOORING_YAW-3*MathUtils.clamp((x-M)/55,0,1);
        scene.shore = nearShore;
        scene.travelWake = wake;
    }

    public void endingFrame(PerspectiveCamera camera, SceneState scene, EndingDirector ending, boolean good) {
        float gameplayFov = camera.fieldOfView;
        Beat beat = ending.beat();
        float t = ending.progress();
        scene.endingBeat = beat;
        scene.endingCast = ending.shoreCast();
        scene.endingProgress = t;
        scene.endingCredit = ending.credit();
        scene.capsizeMotion = null;
        scene.starterPull = ending.starterPull();
        scene.dayProgress = good ? .57f : .75f;
        float wind = good ? switch (beat) {
            case REPORT, TITLE, ENGINE_START -> .22f;
            case CROSSING -> .28f+.19f*t;
            case ARRIVAL -> .47f+.23f*t;
            default -> .7f;
        } : .86f;
        scene.wind = wind;
        scene.storm = wind;
        scene.rain = wind*.62f;
        scene.fogAmount = good ? .12f : .28f;
        scene.flood = 0;
        scene.lightning = 0;
        scene.boatTilt = 0;
        scene.birds = java.util.List.of();
        scene.radioHatch = beat == REPORT || beat == TITLE;
        switch (beat) {
            case REPORT, TITLE -> DeckBeat.RADIO.frame(camera, scene, DeckBeat.RADIO, 0);
            case ENGINE_START, ENGINE_FAIL -> {
                if (good) {
                    float travel = ease((t-.50f)/.50f);
                    boatAt(scene, MathUtils.lerp(102, CROSSING_START, travel), false, .62f*travel);
                    DeckBeat.DRIVE.frame(camera, scene, DeckBeat.STARTER, Math.max(0, t-.49f)*ending.duration());
                } else stormEye(camera, scene, ending);
            }
            case CROSSING -> {
                boatAt(scene, MathUtils.lerp(CROSSING_START, ARRIVAL_START, t), false, .88f);
                DeckBeat.DRIVE.frame(camera, scene, DeckBeat.DRIVE, 1.37f);
            }
            case ARRIVAL -> {
                boatAt(scene, arrivalX(t, ending.duration()), true, MathUtils.lerp(.88f,.55f,ease(t)));
                DeckBeat.DRIVE.frame(camera, scene, DeckBeat.DRIVE, 1.37f);
            }
            case DOCKING -> {
                boatAt(scene, MathUtils.lerp(DOCKING_START, M, 1-(1-t)*(1-t)), true, .55f*(1-t));
                DeckBeat.DRIVE.frame(camera, scene, DeckBeat.DRIVE, 1.37f);
            }
            case REUNION -> {
                boatAt(scene, M, true, 0);
                float stride = ease(t/.76f);
                float x = SHORE_X+2.35f*(1-stride), z = SHORE_Z;
                look(camera, 55, x, walkingEye(x, z, stride), z, SHORE_X-2.05f, 2.22f, SHORE_Z-.02f);
            }
            case EVACUATION -> {
                boatAt(scene, M, true, 0);
                evacuation(camera,t);
            }
            case FADE -> {
                if (good) {
                    boatAt(scene, M, true, 0);
                    scene.endingProgress = 1;
                    evacuation(camera,1);
                } else prayer(camera, scene, 1);
            }
            case QUIET_PAUSE, CAPSIZE -> stormEye(camera, scene, ending);
            case CLIMB -> prayer(camera, scene, ease(t));
            case PRAYER -> prayer(camera, scene, 1);
            default -> { }
        }
        if (!good) {
            camera.fieldOfView = gameplayFov;
            camera.update();
        }
    }

    private static float arrivalX(float t, float duration) {
        // Match the speed of the crossing at entry and the docking glide at exit.
        float entry = (ARRIVAL_START-CROSSING_START)/EndingDirector.GOOD_CROSSING_SECONDS * duration;
        float exit = 2f*(M-DOCKING_START)/EndingDirector.GOOD_DOCKING_SECONDS * duration;
        float remaining = 1-t;
        return MathUtils.lerp(ARRIVAL_START,DOCKING_START,ease(t))
            + entry*t*remaining*remaining - exit*t*t*remaining;
    }

    private static void evacuation(PerspectiveCamera camera, float t) {
        float x = MathUtils.lerp(SHORE_X,EVAC_X,t);
        float z = MathUtils.lerp(SHORE_Z,EVAC_Z,t);
        look(camera, 55, x, walkingEye(x,z,t), z, EVAC_CREDIT_X-.95f, MathUtils.lerp(2.49f,4.08f,t), EVAC_CREDIT_Z);
    }

    private static float walkingEye(float x, float z, float travel) {
        return VillageLayout.ground(x,z)+EyeHeight.ADULT_STANDING
            + .025f*MathUtils.sin(travel*68)*MathUtils.sin(travel*MathUtils.PI);
    }

    private static void stormEye(PerspectiveCamera camera, SceneState scene, EndingDirector ending) {
        var motion = CapsizeMotion.at(ending);
        scene.capsizeMotion = motion;
        scene.endingRoll = motion.roll();
        scene.waveImpact = motion.wave();
        scene.waveImpactSide = 1;
        float t = ending.progress();
        float under = scene.submersion();
        scene.rain *= 1-under;
        float shake = scene.steadyCamera ? 0 : under;
        var direction = new Vector3(0,0,-1)
            .rotate(Vector3.X, motion.pitch()+shake*4*MathUtils.sin(t*59))
            .rotate(Vector3.Y, scene.boatYaw+motion.bodyYaw()+motion.headYaw()+shake*4*MathUtils.sin(t*74));
        look(camera, camera.fieldOfView, Vector3.Zero, direction);
        if (!scene.steadyCamera) {
            // Lag behind the boat's roll so the hull visibly turns over around Carlo before tipping him with it.
            float roll = motion.headRoll()+shake*5*MathUtils.sin(t*66);
            camera.up.set(0,1,0).rotate(Vector3.Z, roll).rotate(Vector3.Y, scene.boatYaw);
            camera.normalizeUp();
            camera.update();
        }
    }

    private static void prayer(PerspectiveCamera camera, SceneState scene, float climb) {
        scene.endingRoll = 178;
        float y = MathUtils.lerp(.17f, EyeHeight.ADULT_SEATED, climb);
        look(camera, 54, -1.1f*(1-climb), .67f+y, PRAYER_Z,
            12f, MathUtils.lerp(.3f,1.3f,climb), -17f);
    }

    static boolean onDeck(Beat beat) {
        return switch (beat) {
            case REPORT, TITLE, ENGINE_START, ENGINE_FAIL, CROSSING, ARRIVAL, DOCKING -> true;
            default -> false;
        };
    }

    /** The house-local opening frame of a house scene: where Carlo walks to before it plays. */
    public static void houseOpening(PerspectiveCamera camera, String shot) {
        HouseCoverage.frame(camera, shot, 0, 0, 0, true);
    }

    public void ashoreFrame(PerspectiveCamera camera, SceneState scene, boolean steady) {
        HouseCoverage.frame(camera, scene.ashore, steady);
        if (scene.day == 4) {
            scene.storm = .32f;
            scene.rain = .48f;
            scene.wind = .09f;
        }
    }

    static float ease(float t) {
        t = MathUtils.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    static float waterEyeY(PerspectiveCamera camera, WaterFlows.Surface surface, float submerged) {
        var eye = camera.position;
        return MathUtils.lerp(eye.y+waterLift(camera,surface),surface.height(eye.x,eye.z)-.64f,submerged);
    }

    // Enclose the near plane before measuring its clearance from the sampled swell.
    static float waterLift(PerspectiveCamera camera, WaterFlows.Surface surface) {
        float halfHeight = camera.near * MathUtils.tan(camera.fieldOfView * MathUtils.degreesToRadians / 2);
        float halfWidth = halfHeight * camera.viewportWidth / camera.viewportHeight;
        float radius = (float)Math.sqrt(camera.near*camera.near + halfHeight*halfHeight + halfWidth*halfWidth);
        var eye = camera.position;
        float crest = Float.NEGATIVE_INFINITY;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++)
                crest = Math.max(crest, surface.height(eye.x+x*radius, eye.z+z*radius));
        }
        return Math.max(0, crest + radius + .16f - eye.y);
    }

    static void look(PerspectiveCamera camera, float fov, float x, float y, float z, float ax, float ay, float az) {
        var eye = new Vector3(x,y,z);
        look(camera,fov,eye,new Vector3(ax,ay,az).sub(eye).nor());
    }

    private static void look(PerspectiveCamera camera, float fov, Vector3 eye, Vector3 direction) {
        camera.fieldOfView = fov;
        camera.position.set(eye);
        camera.direction.set(direction);
        camera.up.set(Vector3.Y);
        camera.normalizeUp();
        camera.update();
    }
}
