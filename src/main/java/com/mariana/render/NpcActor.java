package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.HousePlan;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import java.util.Random;

/** Animation and live acting for one ashore cast member. */
final class NpcActor {
    enum Profile {
        MARIA("maria", 1, 0.416003f),
        MARIA_DAY1("maria-day1", 1, 0.405339f),
        VINCENT("vincent", 1, 0.430519f),
        VINCENT_SHORTS("vincent-shorts", VINCENT.blinkSign, VINCENT.seatY),
        VINCENT_CHILD("vincent-child", 1, 0.263302f),
        ECRU_SANDO("ecru-sando", 1, 0.459613f),
        OCHRE_TEE("ochre-tee", 1, 0.395647f),
        SEA_GLASS_DRESS("sea-glass-dress", 1, 0.333653f),
        BRICK_JERSEY("brick-jersey", 1, 0.416083f),
        INDIGO_BLOUSE("indigo-blouse", 1, 0.393392f),
        SILT_SHIRT("silt-shirt", 1, 0.436357f),
        AUGUSTIN("fisherman-ashore", 1, .409448f),
        LINA("fish-seller", 1, 0.404897f),
        ROSA("madder-wrap", 1, 0.415007f),
        BETO("dock-worker", 1, 0.473804f),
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
    private static final float BLINK = .17f, LID_CLOSED = 34f;
    static final float CHILD_FLOOR_LIFT = .050f, CHILD_FLOOR_PITCH = 7f;
    private final Profile profile;
    private final ModelInstance body;
    private final AnimationController animation;
    private final Node pelvis, chest, head, leftHand, rightHand;
    private final Node leftLid, rightLid;
    private final Random blinkRandom;
    private final Vector3 pelvisForward, chestForward, leftPalm, rightPalm;
    private final Vector3 aim = new Vector3(), toward = new Vector3(), ahead = new Vector3(), at = new Vector3();
    private final Quaternion rotation = new Quaternion(), inverseRotation = new Quaternion(), turn = new Quaternion();
    private final Matrix4 modelFromWorld = new Matrix4();
    private Move move;
    private boolean timed, looking;
    private float gazeYaw, gazePitch;
    private float nextBlink, blinkElapsed = BLINK;

    NpcActor(Model model, Profile profile) {
        this.profile = profile;
        body = new ModelInstance(model);
        pelvis = bone("pelvis");
        chest = bone("spine_03");
        head = bone("head");
        leftHand = bone("hand_l");
        rightHand = bone("hand_r");
        boolean blinks = profile.blinkSign != 0;
        leftLid = blinks ? bone("eyelid_upper_l") : null;
        rightLid = blinks ? bone("eyelid_upper_r") : null;
        blinkRandom = blinks ? new Random() : null;
        if (blinks) nextBlink = blinkInterval();
        pelvisForward = localForward(pelvis);
        chestForward = localForward(chest);
        leftPalm = palmOffset(leftHand, "middle_01_l");
        rightPalm = palmOffset(rightHand, "middle_01_r");
        animation = new AnimationController(body);
        animation.allowSameAnimation = true;
    }

    ModelInstance instance() { return body; }

    void update(Pose pose, float floor, float dt) {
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
        boolean turning = move == Move.TURN
            || animation.previous != null && animation.previous.animation.id.equals(Move.TURN.clip);
        animation.update(dt);
        float yaw = pose.yaw();
        if (turning) {
            // The clip turns internally. The staging yaw controls the total amount through the blend.
            ahead.set(pelvisForward).mul(pelvis.globalTransform.getRotation(rotation, true));
            yaw -= MathUtils.atan2(ahead.x, ahead.z) * MathUtils.radDeg;
        }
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

    Vector3 cakePosition(Vector3 out) {
        // Centre the level platter between Maria's palms as the grip closes during the reach.
        out.set(rightPalm).mul(rightHand.globalTransform)
            .lerp(at.set(leftPalm).mul(leftHand.globalTransform), .5f).add(0, .014f, 0);
        return out.mul(body.transform);
    }

    Vector3 headPosition(Vector3 out) {
        return head.globalTransform.getTranslation(out).mul(body.transform);
    }

    void lookAt(Vector3 target, float dt) {
        if (move == Move.SLEEP) return;
        ahead.set(chestForward).mul(chest.globalTransform.getRotation(rotation, true));
        float aheadYaw = MathUtils.atan2(ahead.x, ahead.z) * MathUtils.radDeg;
        float aheadPitch = pitch(ahead);
        float yaw = 0, pitch = 0;
        if (target != null) {
            head.globalTransform.getTranslation(at);
            aim.set(target).mul(modelFromWorld.set(body.transform).inv()).sub(at).nor();
            float desiredYaw = MathUtils.atan2(aim.x, aim.z) * MathUtils.radDeg;
            yaw = MathUtils.clamp((desiredYaw - aheadYaw + 540) % 360 - 180, -62, 62);
            pitch = MathUtils.clamp(pitch(aim) - aheadPitch, -32, 35);
        }
        float settle = looking ? 1 - (float)Math.exp(-dt * 10) : 1;
        looking = true;
        gazeYaw = MathUtils.lerp(gazeYaw, yaw, settle);
        gazePitch = MathUtils.lerp(gazePitch, pitch, settle);
        float finalYaw = aheadYaw + gazeYaw, finalPitch = aheadPitch + gazePitch;
        toward.set(MathUtils.sinDeg(finalYaw) * MathUtils.cosDeg(finalPitch), MathUtils.sinDeg(finalPitch),
            MathUtils.cosDeg(finalYaw) * MathUtils.cosDeg(finalPitch));
        turn.setFromCross(ahead, toward);
        head.globalTransform.getRotation(rotation, true);
        turn.mulLeft(inverseRotation.set(rotation).conjugate()).mul(rotation);
        head.localTransform.rotate(turn);
        if (blinkRandom != null) blink(dt);
        body.calculateTransforms();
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
            leftLid.localTransform.rotate(Vector3.X, angle);
            rightLid.localTransform.rotate(Vector3.X, angle);
        }
    }

    private float blinkInterval() {
        return 2.2f + blinkRandom.nextFloat() * 4.5f;
    }

    private static float pitch(Vector3 direction) {
        return MathUtils.asin(MathUtils.clamp(direction.y, -1, 1)) * MathUtils.radDeg;
    }

    private Vector3 localForward(Node bone) {
        return new Vector3(Vector3.Z).mul(bone.globalTransform.getRotation(rotation, true).conjugate());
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
}
