package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import com.mariana.model.FatherRoutine;
import com.mariana.model.FatherRoutine.Clip;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Day 1's father on the bangka. Every body motion is a retargeted Mesh2Motion clip
 * (assets/source/characters/fisherman-bangka); {@link FatherRoutine} picks the clip and where he stands, and this class
 * plays it with crossfades. On top of the clips it lays live acting: eyes lead and the head follows the gaze target,
 * and the lids blink. Chores and turns leave the head to the clip.
 */
final class FatherActor {
    static final String PATH = "models/characters/fisherman-bangka.g3db";
    /** Measured in assets/source/characters/fisherman-bangka/seat.json. */
    static final float SIT_SEAT_Y = .409142f;
    static final int BLINK_SIGN = 1;
    static final String[] ACTING = {"neck_01", "head", "eye_l", "eye_r", "eyelid_upper_l", "eyelid_upper_r"};
    private static final float HEAD_YAW = 62, HEAD_UP = 40, HEAD_DOWN = 32, EYE_REACH = 26;
    private static final float BLINK = .17f, LID_CLOSED = 34, WINK = .42f;

    private final Model model;
    private final ModelInstance body;
    private final AnimationController animation;
    private final Node pelvis, chest, neck, head, lidL, lidR, footL, footR;
    /** Boat-space ball-of-foot points, left then right, for checking that a planted foot stays put. */
    private final float[] feet = new float[6];
    private final Matrix4 local = new Matrix4();
    private final Node[] eyes;
    private final Node[] acting;
    private final Matrix4[] actingRest;
    private final Map<Clip, Float> turned = new EnumMap<>(Clip.class);
    private final Vector3 pelvisRest = new Vector3(), headRest = new Vector3(), eyeRest = new Vector3(), chestHead = new Vector3();
    private final Vector3 headDir = new Vector3(0, 0, 1), eyeDir = new Vector3(0, 0, 1), aim = new Vector3(), ahead = new Vector3();
    private final Vector3 from = new Vector3(), to = new Vector3(), at = new Vector3();
    private final Quaternion q = new Quaternion(), g = new Quaternion(), delta = new Quaternion(), part = new Quaternion();
    private final Matrix4 inverse = new Matrix4();
    private final Random random = new Random(7);
    private float blink = 1, nextBlink = 2.5f, wink = 1, time, weight = 1;
    private int seen = -1, winks = -1;
    /** The turn being played or blended out of, its degrees as the clip really turns, and the heading it began from. */
    private Clip turn;
    private float turnFrom, blendLeft, blendTime;

    FatherActor(Model model) {
        this.model = model;
        body = new ModelInstance(model);
        for (Clip clip : Clip.values())
            if (model.getAnimation(clip.id) == null) throw new IllegalStateException("Father model has no clip " + clip.id);
        pelvis = node("pelvis"); chest = node("spine_03"); neck = node("neck_01"); head = node("head");
        lidL = node("eyelid_upper_l"); lidR = node("eyelid_upper_r");
        footL = node("ball_l"); footR = node("ball_r");
        eyes = new Node[] {node("eye_l"), node("eye_r")};
        acting = new Node[ACTING.length];
        actingRest = new Matrix4[ACTING.length];
        for (int i = 0; i < ACTING.length; i++) {
            acting[i] = node(ACTING[i]);
            actingRest[i] = new Matrix4(acting[i].localTransform);
        }
        body.calculateTransforms();
        rest(pelvis, pelvisRest); rest(head, headRest); rest(eyes[0], eyeRest);
        animation = new AnimationController(body);
        animation.allowSameAnimation = true; // the same gesture twice in a row starts over
        for (Clip clip : new Clip[] {Clip.TURN_LEFT, Clip.TURN_RIGHT, Clip.TURN_AROUND}) {
            animation.setAnimation(clip.id, 1);
            animation.update(0);
            float start = pelvisYaw();
            animation.current.time = animation.current.duration;
            animation.update(0);
            turned.put(clip, clip.turn + wrap(pelvisYaw() - start - clip.turn));
        }
        animation.setAnimation(Clip.STAND.id, -1);
        animation.update(0);
        // Where "straight ahead" is for his head, held in the chest's frame: leaning or twisting carries it along.
        chestHead.set(forward(head, headRest)).mul(chest.globalTransform.getRotation(g, true).conjugate());
    }

    ModelInstance instance() { return body; }

    /** The clip's own turn in degrees, as measured from its pelvis. */
    float turned(Clip clip) { return turned.getOrDefault(clip, 0f); }

    /** Day 1 ride home: on the starboard bench just ahead of the engine, within reach of its throttle. */
    static final float ENGINE_SEAT_X = -.43f, ENGINE_SEAT_Z = BoatDeck.ENGINE_Z - .35f, ENGINE_SEAT_Y = 1.03f;

    void placeAtEngine(Matrix4 boat) {
        body.transform.set(boat).translate(ENGINE_SEAT_X, ENGINE_SEAT_Y - SIT_SEAT_Y, ENGINE_SEAT_Z).rotate(Vector3.Y, 147);
    }

    /**
     * Stands him where the routine says on this boat's cockpit floor, plays its clip and lays the live acting on top.
     * @param target world point he looks at; @param winks a new count winks one eye at the child
     */
    void update(float dt, Matrix4 boat, FatherRoutine.Pose pose, Vector3 target, int winks) {
        time += dt;
        if (pose.clips() != seen) {
            Clip before = seen < 0 ? null : clipOf(animation.current);
            float blend = blend(before, pose.clip());
            // LibGDX cuts rather than blends from a one-shot that has run out; keep it on its last frame to blend from.
            var ended = animation.current;
            if (ended != null && ended.loopCount == 0) { ended.loopCount = 1; ended.time = ended.duration; }
            var started = before == null ? animation.setAnimation(pose.clip().id, pose.clip().loops ? -1 : 1)
                : animation.animate(pose.clip().id, pose.clip().loops ? -1 : 1, 1, null, blend);
            started.time = pose.clipTime(); // a walk starts partway into its cycle
            boolean leavingTurn = before != null && before.turn != 0 && pose.clip().turn == 0;
            if (pose.clip().turn != 0) { turn = pose.clip(); turnFrom = pose.heading(); }
            else if (!leavingTurn) turn = null;
            blendTime = blendLeft = leavingTurn ? blend : 0;
            seen = pose.clips();
        } else if (blendLeft > 0 && (blendLeft -= dt) <= 0) { blendLeft = 0; turn = null; }
        float yaw = pose.heading();
        if (turn != null) {
            float clipTurn = turned(turn);
            if (pose.clip() == turn) {
                // The clip turns his pelvis; spread its small miss from the routine's exact turn over the clip.
                float progress = MathUtils.clamp(pose.clipTime() / turn.seconds, 0, 1);
                yaw = turnFrom + (turn.turn - clipTurn) * progress;
            } else {
                // Blending out of the turn: the body takes over the turn as the clip's pelvis lets go of it. The blend
                // slerps the pelvis home the short way round, so a turn-around past 180 unwinds the other way.
                yaw = pose.heading() - wrap(clipTurn) * (blendLeft / blendTime);
            }
        }
        body.transform.set(boat).translate(pose.x(), BoatDeck.FLOOR_Y, pose.z()).rotate(Vector3.Y, yaw);
        for (int i = 0; i < acting.length; i++) acting[i].localTransform.set(actingRest[i]); // clips may leave them unkeyed
        animation.update(dt);
        if (winks != this.winks) { if (this.winks >= 0) wink = 0; this.winks = winks; }
        act(dt, target, pose.gazeWeight());
        local.idt().translate(pose.x(), BoatDeck.FLOOR_Y, pose.z()).rotate(Vector3.Y, yaw);
        foot(footL, 0); foot(footR, 3);
    }

    float[] feet() { return feet; }
    private void foot(Node node, int at) {
        node.globalTransform.getTranslation(from).mul(local);
        feet[at] = from.x; feet[at + 1] = from.y; feet[at + 2] = from.z;
    }

    /** Seated at the engine for the ride home. */
    void sit(float dt, Vector3 target) {
        Clip before = clipOf(animation.current);
        if (before != Clip.SIT) { animation.setAnimation(Clip.SIT.id, -1); seen = -1; turn = null; }
        for (int i = 0; i < acting.length; i++) acting[i].localTransform.set(actingRest[i]);
        animation.update(dt);
        act(dt, target, 1);
    }

    private static float blend(Clip from, Clip to) {
        if (from == null) return 0;
        if (to == Clip.WALK) return .3f;
        if (from == Clip.WALK) return .35f;
        if (to.turn != 0 || from.turn != 0) return .3f;
        if ((from == Clip.STAND || from == Clip.TALK) && (to == Clip.STAND || to == Clip.TALK)) return .6f;
        return .4f;
    }

    private Clip clipOf(AnimationController.AnimationDesc desc) {
        return desc == null || desc.animation == null ? null : Clip.of(desc.animation.id);
    }

    private void act(float dt, Vector3 target, float want) {
        weight += (want - weight) * (1 - (float) Math.exp(-dt * 4f));
        inverse.set(body.transform).inv();
        head.globalTransform.getTranslation(at);
        aim.set(target).mul(inverse).sub(at).nor();
        float before = eyeDir.dot(aim);
        headDir.lerp(aim, 1 - (float) Math.exp(-dt * 3.2f)).nor();
        eyeDir.lerp(aim, 1 - (float) Math.exp(-dt * 22f)).nor();
        if (before < .9f && blink >= 1) blink = 0; // big glances come with a blink
        // Gaze is measured from where his chest says "ahead" and added on top of the clip, so its nods survive.
        ahead.set(chestHead).mul(chest.globalTransform.getRotation(g, true));
        float aheadYaw = MathUtils.atan2(ahead.x, ahead.z) * MathUtils.radDeg;
        float aheadPitch = MathUtils.asin(MathUtils.clamp(ahead.y, -1, 1)) * MathUtils.radDeg;
        float yaw = aheadYaw + MathUtils.clamp(wrap(MathUtils.atan2(headDir.x, headDir.z) * MathUtils.radDeg - aheadYaw), -HEAD_YAW, HEAD_YAW);
        float pitch = aheadPitch + MathUtils.clamp(MathUtils.asin(MathUtils.clamp(headDir.y, -1, 1)) * MathUtils.radDeg - aheadPitch, -HEAD_DOWN, HEAD_UP);
        to.set(MathUtils.sinDeg(yaw) * MathUtils.cosDeg(pitch), MathUtils.sinDeg(pitch), MathUtils.cosDeg(yaw) * MathUtils.cosDeg(pitch));
        q.setFromCross(ahead, to);
        q.slerp(delta.idt(), 1 - weight); // a chore keeps the head the clip gives it
        turn(neck, part.set(q).slerp(delta.idt(), .6f)); // 40% in the neck
        neck.calculateTransforms(true);
        turn(head, part.set(q).slerp(delta.idt(), .4f)); // the other 60% in the head
        head.calculateTransforms(true);
        // Eyes: the rest of the way, within reach of the face.
        Vector3 face = forward(head, headRest);
        to.set(face).lerp(eyeDir, weight).nor();
        float off = (float) Math.acos(MathUtils.clamp(face.dot(to), -1, 1)) * MathUtils.radDeg;
        if (off > EYE_REACH) to.set(face).lerp(eyeDir, EYE_REACH / off).nor();
        for (Node eye : eyes) { q.setFromCross(forward(eye, eyeRest), to); turn(eye, q); }
        // Blinks every few seconds; the lids also follow the eyes down. A wink closes his left eye alone.
        nextBlink -= dt;
        if (nextBlink <= 0) { blink = 0; nextBlink = 2.2f + random.nextFloat() * 4.5f; }
        blink = Math.min(1, blink + dt / BLINK);
        wink = Math.min(1, wink + dt / WINK);
        float down = Math.max(0, -MathUtils.asin(MathUtils.clamp(to.y, -1, 1)) * MathUtils.radDeg) * .45f;
        float lid = Math.max(down, MathUtils.sin(blink * MathUtils.PI) * LID_CLOSED);
        float winked = Math.max(lid, MathUtils.sin(wink * MathUtils.PI) * LID_CLOSED);
        lidL.localTransform.rotate(Vector3.X, BLINK_SIGN * winked);
        lidR.localTransform.rotate(Vector3.X, BLINK_SIGN * lid);
        body.calculateTransforms();
    }

    private float pelvisYaw() {
        from.set(pelvisRest).mul(pelvis.globalTransform.getRotation(g, true));
        return MathUtils.atan2(from.x, from.z) * MathUtils.radDeg;
    }

    private Node node(String id) {
        Node node = body.getNode(id);
        if (node == null) throw new IllegalStateException("Father model has no bone " + id);
        return node;
    }

    /** The node-space vector that points along the model's +Z (his forward) at rest. */
    private static void rest(Node node, Vector3 out) {
        Quaternion rotation = node.globalTransform.getRotation(new Quaternion(), true);
        out.set(0, 0, 1).mul(rotation.conjugate());
    }

    private Vector3 forward(Node node, Vector3 rest) {
        return from.set(rest).mul(node.globalTransform.getRotation(g, true));
    }

    /** Rotates a node about its own pivot by a model-space rotation. */
    private void turn(Node node, Quaternion rotation) {
        node.globalTransform.getRotation(g, true);
        delta.set(g).conjugate().mul(rotation).mul(g);
        node.localTransform.rotate(delta);
    }

    private static float wrap(float degrees) { return ((degrees + 540) % 360) - 180; }
}
