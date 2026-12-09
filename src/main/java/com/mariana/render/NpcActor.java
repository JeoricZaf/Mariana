package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.HousePlan;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import com.mariana.render.AugustinActor.TurnAnimation;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/** Animation and live acting for one ashore cast member. */
final class NpcActor {
    enum Profile {
        MARIA("maria", 1, 0.416003f),
        MARIA_DAY1("maria-day1", 1, 0.405339f),
        VINCENT("vincent", 1, 0.430519f),
        VINCENT_SHORTS("vincent-shorts", VINCENT.blinkSign, VINCENT.seatY),
        VINCENT_CHILD("vincent-child", 1, 0.263302f),
        ECRU_SANDO("ecru-sando", 1, 0.455478f),
        OCHRE_TEE("ochre-tee", 1, 0.395647f),
        SEA_GLASS_DRESS("sea-glass-dress", 1, 0.333653f),
        BRICK_JERSEY("brick-jersey", 1, 0.416083f),
        INDIGO_BLOUSE("indigo-blouse", 1, 0.393392f),
        SILT_SHIRT("silt-shirt", 1, 0.436357f),
        AUGUSTIN("fisherman-ashore", 1, .429066f),
        LINA("fish-seller", 1, 0.404897f),
        ROSA("madder-wrap", 1, 0.416010f),
        BETO("dock-worker", 1, 0.472856f),
        SALT_TOWEL("salt-towel", 1, 0.437217f),
        PANDAN_BRIM("pandan-brim", 1, 0.457714f);

        final String model;
        final String path;
        final int blinkSign;
        final float seatY;

        Profile(String model, int blinkSign, float seatY) {
            this.model = model;
            this.path = "models/characters/" + model + ".g3db";
            this.blinkSign = blinkSign;
            this.seatY = seatY;
        }

        static Profile forPose(Pose pose) {
            for (Profile profile : values()) if (profile.model.equals(pose.model())) return profile;
            throw new IllegalArgumentException("Unknown character model " + pose.model());
        }
    }

    private static final float BLEND_SECONDS = .16f;
    /** Moves that keep both feet on the floor, so the gate checks the soles against it. */
    private static final Set<Move> STANDING = EnumSet.of(Move.IDLE, Move.TALK, Move.WALK, Move.TURN, Move.HOLD,
        Move.CARRY, Move.PLACE, Move.FOLD_ARMS, Move.LISTEN, Move.NOD, Move.GREET, Move.CROUCH, Move.WALK_RELAXED, Move.PICKUP);
    private static final float BLINK = .17f, LID_CLOSED = 34f;
    static final float CHILD_FLOOR_LIFT = .050f, CHILD_FLOOR_PITCH = 7f;
    private final Profile profile;
    private final ModelInstance body, hat;
    private final Matrix4 hatOffset;
    private final PoseGate gate;
    private final TurnAnimation animation;
    private final Node head, leftHand, rightHand;
    private final PosedBone leftLid, rightLid;
    private final Gaze gaze;
    private final Random blinkRandom;
    private final Vector3 leftPalm, rightPalm;
    private final Vector3 aim = new Vector3(), at = new Vector3();
    private final Matrix4 modelFromWorld = new Matrix4();
    private Move move;
    private boolean timed, looking, seated;
    private float gazeYaw, gazePitch, gazeWeight;
    private float nextBlink, blinkElapsed = BLINK;

    NpcActor(Model model, Profile profile) { this(model, profile, null); }

    NpcActor(Model model, Profile profile, Model hatModel) {
        this.profile = profile;
        body = new ModelInstance(model);
        hat = hatModel == null ? null : new ModelInstance(hatModel);
        gate = new PoseGate(profile.model, body);
        head = bone("head");
        hatOffset = hat == null ? null : AugustinActor.hatOffset(head);
        gaze = new Gaze(bone("spine_03"), bone("neck_01"), head);
        leftHand = bone("hand_l");
        rightHand = bone("hand_r");
        boolean blinks = profile.blinkSign != 0;
        leftLid = blinks ? new PosedBone(bone("eyelid_upper_l")) : null;
        rightLid = blinks ? new PosedBone(bone("eyelid_upper_r")) : null;
        blinkRandom = blinks ? new Random() : null;
        if (blinks) nextBlink = blinkInterval();
        leftPalm = palmOffset(leftHand, "middle_01_l");
        rightPalm = palmOffset(rightHand, "middle_01_r");
        animation = new TurnAnimation(body, bone("pelvis"));
        animation.allowSameAnimation = true;
    }

    ModelInstance instance() { return body; }

    void draw(ModelBatch batch, Environment light) {
        batch.render(body, light);
        if (hat != null) {
            hat.transform.set(body.transform).mul(head.globalTransform).mul(hatOffset);
            batch.render(hat, light);
        }
    }

    void update(Pose pose, float floor, float dt) {
        gate.release();
        restoreActing();
        seated = pose.seating() > 0;
        boolean timedMove = pose.phase() >= 0;
        if (move != pose.move() || timed != timedMove) {
            float speed = timedMove ? 0 : 1;
            if (move == null) animation.setAnimation(pose.move().clip, -1, speed, null);
            else animation.animate(pose.move().clip, -1, speed, null, BLEND_SECONDS);
            if (!timedMove) animation.current.time = (-1 - pose.phase()) * animation.current.duration;
            move = pose.move();
            timed = timedMove;
        }
        if (timed) animation.current.time = Math.min(Math.nextDown(animation.current.duration),
            pose.phase() * animation.current.duration);
        animation.update(dt, Move.TURN.clip);
        float yaw = pose.yaw();
        if (move == Move.TURN) yaw -= animation.pelvisYaw();
        else yaw -= animation.outgoingTurnYaw;
        boolean onFloor = profile == Profile.VINCENT_CHILD && pose.move() == Move.SIT_GROUND;
        float seat = onFloor ? CHILD_FLOOR_LIFT
            : pose.seating() > 0 ? HousePlan.SEAT - profile.seatY : 0;
        body.transform.setToTranslation(pose.x(), floor + seat, pose.z())
            .rotate(Vector3.Y, yaw);
        if (onFloor) {
            // The stock pose rests across the raised mat and the bare floor behind it.
            body.transform.rotate(Vector3.X, CHILD_FLOOR_PITCH);
        } else if (profile == Profile.SEA_GLASS_DRESS && pose.move() == Move.SIT_GROUND) {
            body.transform.trn(0, .0585f, 0).rotate(Vector3.X, 6.5f);
        }
        if (pose.seating() > 0 && profile == Profile.MARIA) {
            // Maria's seated clips put the support band 21–25 cm ahead of the model origin.
            body.transform.translate(0, 0, -.155f);
        }
    }

    /** Call after {@link #lookAt}, which commits the pose the hands are read from. */
    Vector3 cakePosition(Vector3 out) {
        // Centre the level platter between Maria's palms as the grip closes during the reach.
        out.set(rightPalm).mul(rightHand.globalTransform)
            .lerp(at.set(leftPalm).mul(leftHand.globalTransform), .5f).add(0, .014f, 0);
        return out.mul(body.transform);
    }

    Vector3 headPosition(Vector3 out) {
        return head.globalTransform.getTranslation(out).mul(body.transform);
    }

    /** Lays the live acting over the clip and commits the pose; the body is drawable only after this. */
    void lookAt(Vector3 target, float dt) {
        boolean released = gate.release();
        if (move == Move.SLEEP) {
            gate.commit(dt, false, 0);
            return;
        }
        if (restoreActing() | released) body.calculateTransforms();
        if (target != null) {
            head.globalTransform.getTranslation(at);
            aim.set(target).mul(modelFromWorld.set(body.transform).inv()).sub(at).nor();
        }
        float settle = looking ? 1 - (float)Math.exp(-dt * 10) : 1;
        looking = true;
        boolean hasTarget = target != null && !aim.isZero();
        if (hasTarget) {
            gaze.toChest(aim);
            gazeYaw = MathUtils.lerp(gazeYaw, Gaze.limitYaw(Gaze.yaw(aim)), settle);
            gazePitch = MathUtils.lerp(gazePitch, Gaze.limitPitch(Gaze.pitch(aim)), settle);
        }
        gazeWeight = MathUtils.lerp(gazeWeight, hasTarget ? 1 : 0, settle);
        gaze.apply(gazeYaw, gazePitch, gazeWeight);
        if (blinkRandom != null) blink(dt);
        gate.commit(dt, !seated && STANDING.contains(move), 0);
    }

    private boolean restoreActing() {
        boolean posed = gaze.restore();
        if (leftLid != null) posed |= leftLid.restore() | rightLid.restore();
        return posed;
    }

    private void blink(float dt) {
        nextBlink -= dt;
        if (nextBlink <= 0) {
            blinkElapsed = -nextBlink;
            nextBlink = blinkInterval();
        } else {
            blinkElapsed += dt;
        }
        if (blinkElapsed < BLINK) {
            float angle = MathUtils.sin(MathUtils.PI * blinkElapsed / BLINK) * LID_CLOSED * profile.blinkSign;
            leftLid.edit().rotate(Vector3.X, angle);
            rightLid.edit().rotate(Vector3.X, angle);
        }
    }

    private float blinkInterval() {
        return 2.2f + blinkRandom.nextFloat() * 4.5f;
    }

    private Vector3 palmOffset(Node hand, String middleFinger) {
        return bone(middleFinger).globalTransform.getTranslation(new Vector3())
            .mul(new Matrix4(hand.globalTransform).inv()).scl(.65f);
    }

    private Node bone(String name) {
        Node bone = body.getNode(name);
        if (bone == null) throw new IllegalStateException(profile.path + " is missing bone " + name);
        return bone;
    }

    /** A procedural edit is temporary, including on a bone the current clip leaves unkeyed. */
    static final class PosedBone {
        final Node node;
        private final Matrix4 base = new Matrix4();
        private boolean posed, animated;

        PosedBone(Node node) { this.node = node; }

        Matrix4 edit() {
            base.set(node.localTransform);
            animated = node.isAnimated;
            posed = node.isAnimated = true;
            return node.localTransform;
        }

        boolean restore() {
            if (!posed) return false;
            node.localTransform.set(base);
            node.isAnimated = animated;
            posed = false;
            return true;
        }
    }

    /** A shared gaze pose measured in the chest's calibrated forward/up frame. */
    static final class Gaze {
        private static final float YAW = 50, UP = 28, DOWN = 25, NECK_SHARE = .4f;
        private final Node chest;
        private final PosedBone neck, head;
        private final Quaternion chestBindInverse, neckBind, headBind;
        private final Quaternion frame = new Quaternion(), inverse = new Quaternion();
        private final Quaternion neckClip = new Quaternion(), headClip = new Quaternion();
        private final Quaternion desired = new Quaternion(), roll = new Quaternion(), rotation = new Quaternion();
        private final Vector3 forward = new Vector3();

        Gaze(Node chest, Node neck, Node head) {
            this.chest = chest;
            this.neck = new PosedBone(neck);
            this.head = new PosedBone(head);
            chestBindInverse = chest.globalTransform.getRotation(new Quaternion(), true).conjugate();
            neckBind = neck.globalTransform.getRotation(new Quaternion(), true);
            headBind = head.globalTransform.getRotation(new Quaternion(), true);
        }

        void toChest(Vector3 direction) {
            chestFrame();
            direction.mul(inverse);
        }

        void apply(float yaw, float pitch, float weight) {
            if (weight <= .0001f) return;
            chestFrame();
            readClip(neck, neckBind, neckClip);
            readClip(head, headBind, headClip);
            pose(neck, neckBind, neckClip, yaw * NECK_SHARE, pitch * NECK_SHARE, weight);
            neck.node.calculateTransforms(true);
            pose(head, headBind, headClip, yaw, pitch, weight);
            head.node.calculateTransforms(true);
        }

        private void chestFrame() {
            chest.globalTransform.getRotation(frame, true).mul(chestBindInverse);
            inverse.set(frame).conjugate();
        }

        private void readClip(PosedBone bone, Quaternion bind, Quaternion clip) {
            bone.node.globalTransform.getRotation(clip, true);
            clip.mulLeft(inverse).mul(rotation.set(bind).conjugate());
        }

        private void pose(PosedBone bone, Quaternion bind, Quaternion clip, float yaw, float pitch, float weight) {
            forward.set(Vector3.Z).mul(clip);
            float clipYaw = yaw(forward), clipPitch = pitch(forward);
            // Leave a little room for a clip's nods while respecting the gaze limits.
            float nod = MathUtils.clamp(clipPitch * .15f, -4, 4);
            pitch += nod * (1 - Math.abs(pitch) / (pitch >= 0 ? UP : DOWN));
            roll.setEulerAngles(clipYaw, -clipPitch, 0).conjugate().mul(clip);
            float blendYaw = MathUtils.lerpAngleDeg(clipYaw, yaw, weight);
            float blendPitch = MathUtils.lerp(clipPitch, pitch, weight);
            desired.setEulerAngles(blendYaw, -blendPitch, 0)
                .mul(roll.slerp(rotation.idt(), weight)).mul(bind).mulLeft(frame);
            bone.node.globalTransform.getRotation(rotation, true).conjugate();
            bone.edit().rotate(desired.mulLeft(rotation));
        }

        boolean restore() { return neck.restore() | head.restore(); }

        static float yaw(Vector3 direction) { return MathUtils.atan2(direction.x, direction.z) * MathUtils.radDeg; }
        static float pitch(Vector3 direction) { return MathUtils.asin(MathUtils.clamp(direction.y, -1, 1)) * MathUtils.radDeg; }
        static float limitYaw(float yaw) { return MathUtils.clamp(yaw, -YAW, YAW); }
        static float limitPitch(float pitch) { return MathUtils.clamp(pitch, -DOWN, UP); }
    }
}
