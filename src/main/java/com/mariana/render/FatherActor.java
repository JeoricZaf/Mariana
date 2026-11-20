package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodeAnimation;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import java.util.Random;

/**
 * Day 1's father, sitting on the bow deck facing the child. Body clips come from Blender
 * (MARIANA-CHARACTERS-V_SIFU/source/characters/animate_fisherman.py); on top of them this class
 * lays live acting: eyes lead and the head follows the gaze target, he blinks, and his jaw mouths the subtitle.
 */
final class FatherActor {
    static final String PATH = "models/characters/fisherman-day1.g3dj";
    /** Seated pose in model space, measured in Blender (review/fisherman-day1-checks.json): seat contact height and deck edge. */
    static final float SEAT_Y = .8263f, EDGE_Z = .3129f;
    static final String[] CLIPS = {"sit-idle", "point", "point-left"};
    static final String[] LAYERED = {"neck_01", "head", "eye_l", "eye_r", "jaw", "eyelid_upper_l", "eyelid_upper_r"};
    private static final float HEAD_YAW = 62, HEAD_UP = 22, HEAD_DOWN = 32, EYE_REACH = 26;
    private static final float BLINK = .17f, LID_CLOSED = 34, JAW_OPEN = 7;

    private final ModelInstance body;
    private final AnimationController animation;
    private final Node neck, head, jaw, lidL, lidR;
    private final Node[] eyes;
    private final Vector3 headRest = new Vector3(), eyeRest = new Vector3();
    private final Vector3 headDir = new Vector3(0, 0, 1), eyeDir = new Vector3(0, 0, 1), aim = new Vector3();
    private final Vector3 from = new Vector3(), to = new Vector3(), at = new Vector3();
    private final Quaternion q = new Quaternion(), g = new Quaternion(), delta = new Quaternion();
    private final Matrix4 inverse = new Matrix4();
    private final Random random = new Random(7);
    private float blink = 1, nextBlink = 2.5f, jawAngle, time;
    private int speech;

    FatherActor(Model model) {
        body = new ModelInstance(model);
        for (String clip : CLIPS) if (model.getAnimation(clip) == null) throw new IllegalStateException("Father model has no clip " + clip);
        for (Animation clip : model.animations) for (String name : LAYERED) {
            boolean keyed = false;
            for (NodeAnimation track : clip.nodeAnimations) keyed |= track.node.id.equals(name);
            if (!keyed) throw new IllegalStateException(clip.id + " must key " + name + " so live acting has a base pose");
        }
        neck = node("neck_01"); head = node("head"); jaw = node("jaw");
        lidL = node("eyelid_upper_l"); lidR = node("eyelid_upper_r");
        eyes = new Node[] {node("eye_l"), node("eye_r")};
        body.calculateTransforms();
        rest(head, headRest); rest(eyes[0], eyeRest);
        animation = new AnimationController(body);
        animation.setAnimation("sit-idle", -1);
    }

    ModelInstance instance() { return body; }

    /** Sits him on the raised bow deck of this boat, facing aft toward the child. */
    void place(Matrix4 boat) {
        body.transform.set(boat).translate(BoatDeck.FATHER_X, BoatDeck.FATHER_SEAT_Y - SEAT_Y, BoatDeck.FATHER_EDGE_Z - EDGE_Z);
    }

    /**
     * @param target world point he looks at; @param pointAt world point a pointing gesture aims for (picks the arm);
     * mouth 0..1; a new speech id plays its opening gesture.
     */
    void update(float dt, Vector3 target, Vector3 pointAt, float mouth, int speechId, String gesture) {
        time += dt;
        inverse.set(body.transform).inv();
        if (speechId != speech) {
            speech = speechId;
            // Clips point with his right arm; "-left" mirrors it when the spot is on his left (+X).
            String clip = gesture.equals("point") && at.set(pointAt).mul(inverse).x > 0 ? "point-left" : gesture;
            if (!clip.isEmpty()) animation.action(clip, 1, 1, null, .35f);
        }
        animation.update(dt);
        head.globalTransform.getTranslation(at);
        aim.set(target).mul(inverse).sub(at).nor();
        float before = eyeDir.dot(aim);
        headDir.lerp(aim, 1 - (float) Math.exp(-dt * 3.2f)).nor();
        eyeDir.lerp(aim, 1 - (float) Math.exp(-dt * 22f)).nor();
        if (before < .9f && blink >= 1) blink = 0; // big glances come with a blink
        // Head: clamp yaw/pitch around the body's forward (+Z); a little drift keeps him alive.
        float yaw = MathUtils.clamp(MathUtils.atan2(headDir.x, headDir.z) * MathUtils.radDeg, -HEAD_YAW, HEAD_YAW)
            + MathUtils.sin(time * .37f) * 1.4f;
        float pitch = MathUtils.clamp(MathUtils.asin(MathUtils.clamp(headDir.y, -1, 1)) * MathUtils.radDeg, -HEAD_DOWN, HEAD_UP)
            + MathUtils.sin(time * .23f + 1) * 1.1f;
        to.set(MathUtils.sinDeg(yaw) * MathUtils.cosDeg(pitch), MathUtils.sinDeg(pitch), MathUtils.cosDeg(yaw) * MathUtils.cosDeg(pitch));
        turn(neck, forward(head, headRest), to, .4f);
        neck.calculateTransforms(true);
        turn(head, forward(head, headRest), to, 1);
        head.calculateTransforms(true);
        // Eyes: the rest of the way, within reach of the face.
        Vector3 face = forward(head, headRest);
        to.set(eyeDir);
        float off = (float) Math.acos(MathUtils.clamp(face.dot(to), -1, 1)) * MathUtils.radDeg;
        if (off > EYE_REACH) to.set(face).lerp(eyeDir, EYE_REACH / off).nor();
        for (Node eye : eyes) turn(eye, forward(eye, eyeRest), to, 1);
        // Blinks every few seconds; the lids also follow the eyes down.
        nextBlink -= dt;
        if (nextBlink <= 0) { blink = 0; nextBlink = 2.2f + random.nextFloat() * 4.5f; }
        blink = Math.min(1, blink + dt / BLINK);
        float down = Math.max(0, -MathUtils.asin(MathUtils.clamp(to.y, -1, 1)) * MathUtils.radDeg) * .45f;
        float lid = Math.max(down, MathUtils.sin(blink * MathUtils.PI) * LID_CLOSED);
        lidL.localTransform.rotate(Vector3.X, lid);
        lidR.localTransform.rotate(Vector3.X, lid);
        jawAngle = MathUtils.lerp(jawAngle, mouth * JAW_OPEN, 1 - (float) Math.exp(-dt * 24f));
        jaw.localTransform.rotate(Vector3.X, jawAngle);
        body.calculateTransforms();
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

    /** Rotates a node (in model space, about its own pivot) so `current` swings `weight` of the way onto `wanted`. */
    private void turn(Node node, Vector3 current, Vector3 wanted, float weight) {
        q.setFromCross(current, wanted);
        if (weight < 1) q.slerp(delta.idt(), 1 - weight);
        node.globalTransform.getRotation(g, true);
        delta.set(g).conjugate().mul(q).mul(g);
        node.localTransform.rotate(delta);
    }
}
