package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import com.mariana.model.AugustinRoutine;
import com.mariana.model.AugustinRoutine.Clip;
import com.mariana.render.NpcActor.Gaze;
import com.mariana.render.NpcActor.PosedBone;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Augustin on Day 1's bangka. Every body motion is a retargeted Mesh2Motion clip
 * (assets/source/characters/fisherman-bangka); {@link AugustinRoutine} picks the clip and where he stands, and this class
 * plays it with crossfades. On top of the clips it lays live acting: eyes lead and the head follows the gaze target,
 * and the lids blink. Chores and turns leave the head to the clip.
 */
final class AugustinActor {
    static final String PATH = "models/characters/fisherman-bangka.g3db";
    static final String HAT_PATH = "models/prop/papa-hat/papa-hat-worn.g3db";
    /** Band-base seating above the head bone origin in upright head space, tilted slightly back over his hair. */
    private static final float HAT_Y = .084f, HAT_Z = 0f, HAT_PITCH = -5f;
    /** Measured in assets/source/characters/fisherman-bangka/seat.json. */
    static final float SIT_SEAT_Y = .428503f;
    static final int BLINK_SIGN = 1;
    static final String[] ACTING = {"neck_01", "head", "eye_l", "eye_r", "eyelid_upper_l", "eyelid_upper_r"};
    private static final float EYE_REACH = 26;
    private static final float BLINK = .17f, LID_CLOSED = 34, WINK = .42f;

    private final ModelInstance body, hat;
    private final Matrix4 hatOffset;
    private final PoseGate gate;
    private final TurnAnimation animation;
    private final Node head, footL, footR;
    private final Gaze gaze;
    private final PosedBone lidL, lidR;
    /** Boat-space ball-of-foot points, left then right, for checking that a planted foot stays put. */
    private final float[] feet = new float[6];
    private final Matrix4 local = new Matrix4();
    private final PosedBone[] eyes;
    private final Map<Clip, Float> turnEndYaw = new EnumMap<>(Clip.class);
    private final Quaternion headBind = new Quaternion();
    private final Vector3[] eyeRest = {new Vector3(), new Vector3()};
    private final Vector3 headDir = new Vector3(0, 0, 1), eyeDir = new Vector3(0, 0, 1), aim = new Vector3();
    private final Vector3 from = new Vector3(), to = new Vector3(), at = new Vector3();
    private final Quaternion q = new Quaternion(), g = new Quaternion(), delta = new Quaternion();
    private final Matrix4 inverse = new Matrix4();
    private final Random random = new Random(7);
    private float blink = 1, nextBlink = 2.5f, wink = 1, weight = 1;
    private int seen = -1, winks = -1;
    AugustinActor(Model model) { this(model, null); }

    AugustinActor(Model model, Model hatModel) {
        body = new ModelInstance(model);
        hat = hatModel == null ? null : new ModelInstance(hatModel);
        for (Clip clip : Clip.values())
            if (model.getAnimation(clip.id) == null) throw new IllegalStateException("Augustin's model has no clip " + clip.id);
        head = node("head");
        hatOffset = hatOffset(head);
        gaze = new Gaze(node("spine_03"), node("neck_01"), head);
        head.globalTransform.getRotation(headBind, true);
        lidL = new PosedBone(node("eyelid_upper_l"));
        lidR = new PosedBone(node("eyelid_upper_r"));
        footL = node("ball_l"); footR = node("ball_r");
        eyes = new PosedBone[] {new PosedBone(node("eye_l")), new PosedBone(node("eye_r"))};
        for (int i = 0; i < eyes.length; i++) rest(eyes[i].node, eyeRest[i]);
        animation = new TurnAnimation(body, node("pelvis"));
        animation.allowSameAnimation = true; // the same gesture twice in a row starts over
        for (Clip clip : new Clip[] {Clip.TURN_LEFT, Clip.TURN_RIGHT, Clip.TURN_AROUND}) {
            animation.setAnimation(clip.id, 1);
            animation.current.time = animation.current.duration;
            animation.update(0);
            turnEndYaw.put(clip, clip.turn + wrap(animation.pelvisYaw() - clip.turn));
        }
        animation.setAnimation(Clip.STAND.id, -1);
        animation.update(0);
        gate = new PoseGate("augustin", body);
    }

    ModelInstance instance() { return body; }

    void draw(ModelBatch batch, Environment light) {
        batch.render(body, light);
        if (hat != null) {
            hat.transform.set(body.transform).mul(head.globalTransform).mul(hatOffset);
            batch.render(hat, light);
        }
    }

    /** Bone-local transform that seats the worn buri hat upright on Augustin's head bone. */
    static Matrix4 hatOffset(Node head) {
        Quaternion invBind = head.globalTransform.getRotation(new Quaternion(), true).conjugate();
        return new Matrix4().rotate(invBind).translate(0, HAT_Y, HAT_Z).rotate(Vector3.X, HAT_PITCH);
    }

    /** Day 1 ride home: on the starboard bench just ahead of the engine, within reach of its throttle. */
    static final float ENGINE_SEAT_X = -.43f, ENGINE_SEAT_Z = BoatDeck.ENGINE_Z - .35f, ENGINE_SEAT_Y = 1.03f;

    void placeAtEngine(Matrix4 boat) {
        body.transform.set(boat).translate(ENGINE_SEAT_X, ENGINE_SEAT_Y - SIT_SEAT_Y, ENGINE_SEAT_Z).rotate(Vector3.Y, 147);
    }

    /**
     * Stands him where the routine says on this boat's cockpit floor, plays its clip and lays the live acting on top.
     * @param target world point he looks at; @param winks a new count winks one eye at the child
     */
    void update(float dt, Matrix4 boat, AugustinRoutine.Pose pose, Vector3 target, int winks) {
        gate.release();
        restoreActing();
        Clip turn = pose.clip();
        if (pose.clips() != seen) {
            Clip before = seen < 0 ? null : clipOf(animation.current);
            float blend = blend(before, turn);
            // A completed turn blends from its final pose even if the routine crosses the end between render frames.
            var ended = animation.current;
            if (ended != null && (ended.loopCount == 0 || before != null && before.turn != 0)) {
                ended.loopCount = 1;
                ended.time = ended.duration;
            }
            float speed = turn.turn == 0 ? 1 : 0;
            int loops = turn.loops ? -1 : 1;
            var started = before == null ? animation.setAnimation(turn.id, loops, speed, null)
                : animation.animate(turn.id, loops, speed, null, blend);
            started.time = pose.clipTime(); // a walk starts partway into its cycle
            seen = pose.clips();
        }
        if (turn.turn != 0) animation.current.time = Math.min(pose.clipTime(), Math.nextDown(animation.current.duration));
        Clip previous = clipOf(animation.previous);
        animation.update(dt, previous != null && previous.turn != 0 && turn.turn == 0 ? previous.id : null);
        float yaw = pose.heading();
        if (turn.turn != 0) {
            // Spread the clip's small miss from the routine's exact heading over the turn.
            float progress = MathUtils.clamp(pose.clipTime() / turn.seconds, 0, 1);
            yaw += (turn.turn - turnEndYaw.get(turn)) * progress;
        } else {
            yaw -= animation.outgoingTurnYaw;
        }
        body.transform.set(boat).translate(pose.x(), BoatDeck.FLOOR_Y, pose.z()).rotate(Vector3.Y, yaw);
        if (winks != this.winks) { if (this.winks >= 0) wink = 0; this.winks = winks; }
        act(dt, target, pose.gazeWeight(), turn != Clip.CROUCH && turn != Clip.KNEEL);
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
        gate.release();
        restoreActing();
        Clip before = clipOf(animation.current);
        if (before != Clip.SIT) { animation.setAnimation(Clip.SIT.id, -1); seen = -1; }
        animation.update(dt);
        act(dt, target, 1, false);
    }

    private void restoreActing() {
        gaze.restore();
        for (PosedBone eye : eyes) eye.restore();
        lidL.restore();
        lidR.restore();
    }

    private static float blend(Clip from, Clip to) {
        if (from == null) return 0;
        if (to == Clip.WALK) return .3f;
        if (from == Clip.WALK) return .35f;
        if (to.turn != 0 || from.turn != 0) return .3f;
        return .4f;
    }

    private Clip clipOf(AnimationController.AnimationDesc desc) {
        return desc == null || desc.animation == null ? null : Clip.of(desc.animation.id);
    }

    /** Lays the live acting over the clip and commits the pose through the gate; @param grounded feet on the deck */
    private void act(float dt, Vector3 target, float want, boolean grounded) {
        weight += (want - weight) * (1 - (float) Math.exp(-dt * 4f));
        inverse.set(body.transform).inv();
        head.globalTransform.getTranslation(at);
        aim.set(target).mul(inverse).sub(at).nor();
        if (aim.isZero()) aim.set(eyeDir);
        float before = eyeDir.dot(aim);
        follow(headDir, aim, 1 - (float) Math.exp(-dt * 3.2f));
        follow(eyeDir, aim, 1 - (float) Math.exp(-dt * 22f));
        if (before < .9f && blink >= 1) blink = 0; // big glances come with a blink
        gaze.toChest(to.set(headDir));
        gaze.apply(Gaze.limitYaw(Gaze.yaw(to)), Gaze.limitPitch(Gaze.pitch(to)), weight);
        // Eyes: the rest of the way, within reach of the face.
        float down = 0;
        if (weight > .0001f) {
            head.globalTransform.getRotation(g, true).mul(delta.set(headBind).conjugate());
            from.set(Vector3.Z).mul(g);
            float off = (float) Math.acos(MathUtils.clamp(from.dot(eyeDir), -1, 1)) * MathUtils.radDeg;
            float eyeWeight = off > EYE_REACH ? weight * EYE_REACH / off : weight;
            to.set(from).mul(glance(from, eyeDir).slerp(delta.idt(), 1 - eyeWeight));
            down = Math.max(0, -Gaze.pitch(aim.set(to).mul(g.conjugate()))) * .45f;
            for (int i = 0; i < eyes.length; i++) {
                PosedBone eye = eyes[i];
                eye.node.globalTransform.getRotation(g, true);
                q.setFromCross(from.set(eyeRest[i]).mul(g), to);
                eye.edit().rotate(delta.set(g).conjugate().mul(q).mul(g));
            }
        }
        // Blinks every few seconds; the lids also follow the eyes down. A wink closes his left eye alone.
        nextBlink -= dt;
        if (nextBlink <= 0) { blink = 0; nextBlink = 2.2f + random.nextFloat() * 4.5f; }
        blink = Math.min(1, blink + dt / BLINK);
        wink = Math.min(1, wink + dt / WINK);
        float lid = Math.max(down, MathUtils.sin(blink * MathUtils.PI) * LID_CLOSED);
        float winked = Math.max(lid, MathUtils.sin(wink * MathUtils.PI) * LID_CLOSED);
        lidL.edit().rotate(Vector3.X, BLINK_SIGN * winked);
        lidR.edit().rotate(Vector3.X, BLINK_SIGN * lid);
        gate.commit(dt, grounded, 0);
    }

    private void follow(Vector3 direction, Vector3 target, float weight) {
        direction.mul(glance(direction, target).slerp(delta.idt(), 1 - weight)).nor();
    }

    private Quaternion glance(Vector3 direction, Vector3 target) {
        if (direction.dot(target) > -.999999f) return q.setFromCross(direction, target);
        // Exactly opposite directions have no cross product. Pick a consistent side.
        at.set(Math.abs(direction.y) < .99f ? Vector3.Y : Vector3.X);
        return q.setFromAxis(at.mulAdd(direction, -at.dot(direction)).nor(), 180);
    }

    private Node node(String id) {
        Node node = body.getNode(id);
        if (node == null) throw new IllegalStateException("Augustin's model has no bone " + id);
        return node;
    }

    /** The node-space vector that points along the model's +Z (his forward) at rest. */
    private static void rest(Node node, Vector3 out) {
        Quaternion rotation = node.globalTransform.getRotation(new Quaternion(), true);
        out.set(0, 0, 1).mul(rotation.conjugate());
    }

    /** Measures the outgoing turn against the incoming clip at the exact time LibGDX blends it. */
    static final class TurnAnimation extends AnimationController {
        private final Node pelvis;
        private final Vector3 forward = new Vector3(), bindForward = new Vector3();
        private final Quaternion rotation = new Quaternion();
        private String outgoingTurn;
        float outgoingTurnYaw;

        TurnAnimation(ModelInstance body, Node pelvis) {
            super(body);
            this.pelvis = pelvis;
            rest(pelvis, bindForward);
        }

        void update(float dt, String outgoingTurn) {
            this.outgoingTurn = outgoingTurn;
            outgoingTurnYaw = 0;
            super.update(dt);
        }

        @Override
        protected void applyAnimations(Animation from, float fromTime, Animation to, float toTime, float alpha) {
            if (!from.id.equals(outgoingTurn)) {
                super.applyAnimations(from, fromTime, to, toTime, alpha);
                return;
            }
            applyAnimation(to, toTime);
            float incomingYaw = pelvisYaw();
            removeAnimation(to);
            super.applyAnimations(from, fromTime, to, toTime, alpha);
            // Let the incoming clip's own sway come in gradually as the turn gives way to the new pose.
            outgoingTurnYaw = wrap(pelvisYaw() - incomingYaw * alpha);
        }

        float pelvisYaw() {
            return Gaze.yaw(forward.set(bindForward).mul(pelvis.globalTransform.getRotation(rotation, true)));
        }
    }

    static float wrap(float degrees) { return ((degrees + 540) % 360) - 180; }
}
