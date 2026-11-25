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
 * (MARIANA-CHARACTERS-V_SIFU/source/characters/animate_fisherman.py): loops he settles into and one-shot acting
 * clips that start and end on his resting pose. On top of them this class lays live acting: eyes lead and the head
 * follows the gaze target (the clip's own nods and tilts ride along), he blinks, his jaw mouths the subtitle and
 * his mouth corners lift with the warmth of the line.
 */
final class FatherActor {
    static final String PATH = "models/characters/fisherman-day1.g3dj";
    /** Seated pose in model space, measured in Blender (review/fisherman-day1-checks.json): seat contact height and deck edge. */
    static final float SEAT_Y = .8269f, EDGE_Z = .3129f;
    static final String[] LAYERED = {"neck_01", "head", "eye_l", "eye_r", "jaw", "eyelid_upper_l", "eyelid_upper_r",
        "mouth_corner_l", "mouth_corner_r", "cheek_l", "cheek_r"};
    private static final float HEAD_YAW = 62, HEAD_UP = 40, HEAD_DOWN = 32, EYE_REACH = 26; // up: leaning in, he still meets the child's eyes
    /** Speech opens the jaw up to JAW_OPEN, but never past JAW_MOST counting what the clip already opened (no teeth). */
    private static final float BLINK = .17f, LID_CLOSED = 34, JAW_OPEN = 7, JAW_MOST = 11;
    /** A full smile in model space (+X his left, +Y up, +Z toward the child): corners up, out and back; cheeks up.
     *  Same as the clips' face(smile=1) in animate_fisherman.py (SMILE_MM 3). */
    private static final float[][] SMILE = {{.0072f, .0126f, -.0048f}, {-.0072f, .0126f, -.0048f}, {.0024f, .009f, .0036f}, {-.0024f, .009f, .0036f}};

    private final Model model;
    private final ModelInstance body;
    private final AnimationController animation;
    private final Node chest, neck, head, jaw, lidL, lidR;
    private final Node[] eyes, smileNodes;
    private final Vector3[] smileOffsets = new Vector3[4];
    private final Vector3 headRest = new Vector3(), eyeRest = new Vector3(), chestHead = new Vector3();
    private final Vector3 headDir = new Vector3(0, 0, 1), eyeDir = new Vector3(0, 0, 1), aim = new Vector3(), ahead = new Vector3();
    private final Vector3 from = new Vector3(), to = new Vector3(), at = new Vector3();
    private final Quaternion q = new Quaternion(), g = new Quaternion(), delta = new Quaternion(), part = new Quaternion();
    private final Matrix4 inverse = new Matrix4();
    private final Random random = new Random(7);
    private float blink = 1, nextBlink = 2.5f, jawAngle, smile, time;
    private int acts = -1;

    FatherActor(Model model) {
        this.model = model;
        body = new ModelInstance(model);
        for (Animation clip : model.animations) for (String name : LAYERED) {
            boolean keyed = false;
            for (NodeAnimation track : clip.nodeAnimations) keyed |= track.node.id.equals(name);
            if (!keyed) throw new IllegalStateException(clip.id + " must key " + name + " so live acting has a base pose");
        }
        chest = node("spine_03"); neck = node("neck_01"); head = node("head"); jaw = node("jaw");
        lidL = node("eyelid_upper_l"); lidR = node("eyelid_upper_r");
        eyes = new Node[] {node("eye_l"), node("eye_r")};
        smileNodes = new Node[] {node("mouth_corner_l"), node("mouth_corner_r"), node("cheek_l"), node("cheek_r")};
        body.calculateTransforms();
        rest(head, headRest); rest(eyes[0], eyeRest);
        animation = new AnimationController(body);
        animation.allowSameAnimation = true; // the same gesture twice in a row starts over
        animation.setAnimation("sit-idle", -1);
        animation.update(0);
        // Where "straight ahead" is for his head, held in the chest's frame: leaning or twisting carries it along.
        chestHead.set(forward(head, headRest)).mul(chest.globalTransform.getRotation(g, true).conjugate());
        for (int i = 0; i < 4; i++)
            smileOffsets[i] = new Vector3(SMILE[i][0], SMILE[i][1], SMILE[i][2]).mul(smileNodes[i].globalTransform.getRotation(g, true).conjugate());
    }

    ModelInstance instance() { return body; }
    boolean has(String clip) { return model.getAnimation(clip) != null; }

    /** Sits him on the raised bow deck of this boat, facing aft toward the child. */
    void place(Matrix4 boat) {
        body.transform.set(boat).translate(BoatDeck.FATHER_X, BoatDeck.FATHER_SEAT_Y - SEAT_Y, BoatDeck.FATHER_EDGE_Z - EDGE_Z);
    }

    void placeAtEngine(Matrix4 boat) {
        body.transform.set(boat).translate(-.43f, 1.03f - SEAT_Y, 3.94f).rotate(Vector3.Y, 147);
    }

    /**
     * @param target world point he looks at; @param pointAt world point a point aims for (picks the arm);
     * mouth and smile 0..1; base is the loop to settle into; a new actId plays act once (if it only just began).
     */
    void update(float dt, Vector3 target, Vector3 pointAt, float mouth, float smileTarget, String base, int actId, String act, float actTime) {
        time += dt;
        inverse.set(body.transform).inv();
        if (!has(base)) base = "sit-idle";
        if (actId != acts) {
            boolean fresh = acts >= 0 && actTime < .5f;
            acts = actId;
            // Clips point with his right arm; "-left" mirrors it when the spot is on his left (+X).
            String clip = act.equals("point") && at.set(pointAt).mul(inverse).x > 0 ? "point-left" : act;
            if (fresh && has(clip)) {
                animation.animate(clip, 1, 1, null, .3f);
                animation.queue(base, -1, 1, null, .45f);
            }
        }
        var current = animation.current;
        if (current == null || current.loopCount == 0) animation.animate(base, -1, 1, null, .5f);
        else if (current.loopCount < 0 && !current.animation.id.equals(base)) animation.animate(base, -1, 1, null, .6f);
        else if (current.loopCount > 0 && (animation.queued == null || !animation.queued.animation.id.equals(base)))
            animation.queue(base, -1, 1, null, .45f);
        animation.update(dt);

        head.globalTransform.getTranslation(at);
        aim.set(target).mul(inverse).sub(at).nor();
        float before = eyeDir.dot(aim);
        headDir.lerp(aim, 1 - (float) Math.exp(-dt * 3.2f)).nor();
        eyeDir.lerp(aim, 1 - (float) Math.exp(-dt * 22f)).nor();
        if (before < .9f && blink >= 1) blink = 0; // big glances come with a blink
        // Gaze is measured from where his chest says "ahead" and added on top of the clip, so nods survive.
        ahead.set(chestHead).mul(chest.globalTransform.getRotation(g, true));
        float aheadYaw = MathUtils.atan2(ahead.x, ahead.z) * MathUtils.radDeg;
        float aheadPitch = MathUtils.asin(MathUtils.clamp(ahead.y, -1, 1)) * MathUtils.radDeg;
        float yaw = aheadYaw + MathUtils.clamp(wrap(MathUtils.atan2(headDir.x, headDir.z) * MathUtils.radDeg - aheadYaw), -HEAD_YAW, HEAD_YAW)
            + MathUtils.sin(time * .37f) * 1.4f;
        float pitch = aheadPitch + MathUtils.clamp(MathUtils.asin(MathUtils.clamp(headDir.y, -1, 1)) * MathUtils.radDeg - aheadPitch, -HEAD_DOWN, HEAD_UP)
            + MathUtils.sin(time * .23f + 1) * 1.1f;
        to.set(MathUtils.sinDeg(yaw) * MathUtils.cosDeg(pitch), MathUtils.sinDeg(pitch), MathUtils.cosDeg(yaw) * MathUtils.cosDeg(pitch));
        q.setFromCross(ahead, to);
        turn(neck, part.set(q).slerp(delta.idt(), .6f)); // 40% in the neck
        neck.calculateTransforms(true);
        turn(head, part.set(q).slerp(delta.idt(), .4f)); // the other 60% in the head
        head.calculateTransforms(true);
        // Eyes: the rest of the way, within reach of the face.
        Vector3 face = forward(head, headRest);
        to.set(eyeDir);
        float off = (float) Math.acos(MathUtils.clamp(face.dot(to), -1, 1)) * MathUtils.radDeg;
        if (off > EYE_REACH) to.set(face).lerp(eyeDir, EYE_REACH / off).nor();
        for (Node eye : eyes) { q.setFromCross(forward(eye, eyeRest), to); turn(eye, q); }
        // Blinks every few seconds; the lids also follow the eyes down.
        nextBlink -= dt;
        if (nextBlink <= 0) { blink = 0; nextBlink = 2.2f + random.nextFloat() * 4.5f; }
        blink = Math.min(1, blink + dt / BLINK);
        float down = Math.max(0, -MathUtils.asin(MathUtils.clamp(to.y, -1, 1)) * MathUtils.radDeg) * .45f;
        float lid = Math.max(down, MathUtils.sin(blink * MathUtils.PI) * LID_CLOSED);
        lidL.localTransform.rotate(Vector3.X, lid);
        lidR.localTransform.rotate(Vector3.X, lid);
        float clipJaw = delta.set(jaw.rotation).conjugate().mul(jaw.localTransform.getRotation(g, true)).getAngle();
        if (clipJaw > 180) clipJaw = 360 - clipJaw;
        jawAngle = MathUtils.lerp(jawAngle, mouth * MathUtils.clamp(JAW_MOST - clipJaw, 0, JAW_OPEN), 1 - (float) Math.exp(-dt * 24f));
        jaw.localTransform.rotate(Vector3.X, jawAngle);
        smile = MathUtils.lerp(smile, smileTarget, 1 - (float) Math.exp(-dt * 4f));
        for (int i = 0; i < 4; i++) smileNodes[i].localTransform.translate(from.set(smileOffsets[i]).scl(smile));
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

    /** Rotates a node about its own pivot by a model-space rotation. */
    private void turn(Node node, Quaternion rotation) {
        node.globalTransform.getRotation(g, true);
        delta.set(g).conjugate().mul(rotation).mul(g);
        node.localTransform.rotate(delta);
    }

    private static float wrap(float degrees) { return ((degrees + 540) % 360) - 180; }
}
