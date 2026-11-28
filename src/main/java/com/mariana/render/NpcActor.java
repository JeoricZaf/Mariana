package com.mariana.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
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
    enum Rig { DUMMY, PAINTED }

    enum Profile {
        MARIA("mannequin", Rig.DUMMY, 0, .4804f, "a44d55"),
        VINCENT("mannequin", Rig.DUMMY, 0, .4804f, "68ad9d"),
        AUGUSTIN("fisherman-ashore", Rig.PAINTED, 1, .4112f, null),
        LINA("fish-seller", Rig.PAINTED, 1, .4112f, null),
        ROSA("madder-wrap", Rig.PAINTED, 1, .4112f, null),
        BETO("dock-worker", Rig.PAINTED, -1, .4112f, null),
        SALT_TOWEL("salt-towel", Rig.PAINTED, 1, .4112f, null),
        PANDAN_BRIM("pandan-brim", Rig.PAINTED, -1, .4112f, null);

        final String path;
        final Rig rig;
        final int blinkSign;
        final float seatY;
        final String tint;

        Profile(String model, Rig rig, int blinkSign, float seatY, String tint) {
            this.path = "models/characters/" + model + (model.equals("fisherman-ashore") ? ".g3dj" : ".g3db");
            this.rig = rig;
            this.blinkSign = blinkSign;
            this.seatY = seatY;
            this.tint = tint;
        }

        static Profile forPose(Pose pose) {
            return switch (pose.model()) {
                case "maria-day1", "maria" -> MARIA;
                case "vincent-child", "vincent" -> VINCENT;
                case "fisherman-ashore" -> AUGUSTIN;
                case "fish-seller" -> LINA;
                case "madder-wrap" -> ROSA;
                case "dock-worker" -> BETO;
                case "salt-towel" -> SALT_TOWEL;
                case "pandan-brim" -> PANDAN_BRIM;
                default -> throw new IllegalArgumentException("Unknown character model " + pose.model());
            };
        }
    }

    private static final float SCALE = 1.575f / 1.829f;
    private static final float BLEND_SECONDS = .16f;
    private static final float BLINK = .17f, LID_CLOSED = 34f;
    private final Profile profile;
    private final float forwardSign;
    private final ModelInstance body;
    private final AnimationController animation;
    private final Node pelvis, chest, head, hand;
    private final Node leftLid, rightLid;
    private final Random blinkRandom;
    private final Vector3 pelvisForward, chestForward, handPalm;
    private final Vector3 aim = new Vector3(), toward = new Vector3(), ahead = new Vector3(), at = new Vector3();
    private final Quaternion rotation = new Quaternion(), inverseRotation = new Quaternion(), turn = new Quaternion();
    private final Matrix4 modelFromWorld = new Matrix4();
    private Move move;
    private boolean timed, looking;
    private float gazeYaw, gazePitch;
    private float nextBlink, blinkElapsed = BLINK;

    NpcActor(Model model, Profile profile) {
        this.profile = profile;
        boolean painted = profile.rig == Rig.PAINTED;
        forwardSign = painted ? 1 : -1;
        body = new ModelInstance(model);
        if (profile.tint != null) {
            Color tint = Color.valueOf(profile.tint);
            body.materials.forEach(material -> material.set(ColorAttribute.createDiffuse(tint)));
        }
        pelvis = bone("pelvis");
        chest = bone("spine_03");
        head = bone("head");
        hand = bone("hand_r");
        boolean blinks = profile.blinkSign != 0;
        leftLid = blinks ? bone("eyelid_upper_l") : null;
        rightLid = blinks ? bone("eyelid_upper_r") : null;
        blinkRandom = blinks ? new Random() : null;
        if (blinks) nextBlink = blinkInterval();
        pelvisForward = localForward(pelvis);
        chestForward = localForward(chest);
        handPalm = bone("middle_01_r").globalTransform.getTranslation(new Vector3())
            .mul(new Matrix4(hand.globalTransform).inv()).scl(.65f);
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
            move = pose.move();
            timed = timedMove;
        }
        if (timed) animation.current.time = Math.min(Math.nextDown(animation.current.duration),
            pose.phase() * animation.current.duration);
        boolean turning = move == Move.TURN
            || animation.previous != null && animation.previous.animation.id.equals(Move.TURN.clip);
        animation.update(dt);
        boolean painted = profile.rig == Rig.PAINTED;
        float yaw = pose.yaw() + (painted ? 0 : 180);
        if (turning) {
            // The clip turns internally. The staging yaw controls the total amount through the blend.
            ahead.set(pelvisForward).mul(pelvis.globalTransform.getRotation(rotation, true));
            yaw -= MathUtils.atan2(forwardSign * ahead.x, forwardSign * ahead.z) * MathUtils.radDeg;
        }
        float scale = painted ? 1 : SCALE * pose.size();
        float contact = profile.seatY * scale;
        float seat = pose.seating() < 0 ? -contact : (HousePlan.SEAT - contact) * pose.seating();
        body.transform.setToTranslation(pose.x(), floor + seat, pose.z())
            .rotate(Vector3.Y, yaw).scale(scale, scale, scale);
    }

    Vector3 cakePosition(Vector3 out) {
        // The palm carries one edge of the level platter. Its centre is inboard of the right hand.
        out.set(handPalm).mul(hand.globalTransform).add(-.15f, .026f, -.018f);
        return out.mul(body.transform);
    }

    Vector3 headPosition(Vector3 out) {
        return head.globalTransform.getTranslation(out).mul(body.transform);
    }

    void lookAt(Vector3 target, float dt) {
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
        return new Vector3(0, 0, forwardSign).mul(bone.globalTransform.getRotation(rotation, true).conjugate());
    }

    private Node bone(String name) {
        Node bone = body.getNode(name);
        if (bone == null) throw new IllegalStateException(profile.path + " is missing bone " + name);
        return bone;
    }
}
