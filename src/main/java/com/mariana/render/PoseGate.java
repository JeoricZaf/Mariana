package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.pose.HumanoidLimits;
import com.mariana.model.pose.HumanoidRig;
import com.mariana.model.pose.PoseHarness;
import com.mariana.model.pose.Skeleton;
import com.mariana.model.pose.ViolationReport;
import com.mariana.model.pose.ViolationReport.Severity;
import java.util.ArrayList;
import java.util.List;

/**
 * The one place a character's bone pose is committed for drawing. Clips and live acting write a candidate pose into
 * the nodes; {@link #commit} reads every bone, runs it through the {@link PoseHarness} and writes the guaranteed-valid
 * pose back before anything reads global transforms. The candidate is kept so {@link #release} can hand the nodes
 * back to the clip next frame, which keeps a corrected pose from feeding back in as input on bones a clip leaves
 * unkeyed. Bone scale is written as 1: a scaled bone would stretch its children.
 */
final class PoseGate {
    private static final String TAG = "Pose";
    private static final float LOG_SECONDS = 2;

    private final String label;
    private final ModelInstance body;
    private final Node[] nodes;
    private final PoseHarness harness;
    private final Matrix4[] candidate;
    private final boolean[] wasAnimated;
    private final Quaternion rotation = new Quaternion();
    private final Vector3 translation = new Vector3();
    private boolean committed;
    private long lastFrame = Long.MIN_VALUE;
    private float sinceLog = LOG_SECONDS;
    private ViolationReport report;

    PoseGate(String label, ModelInstance body) {
        this.label = label;
        this.body = body;
        var order = new ArrayList<Node>();
        harness = new PoseHarness(new HumanoidRig(skeleton(body, order), HumanoidLimits.shipped()));
        nodes = order.toArray(new Node[0]);
        int n = nodes.length;
        candidate = new Matrix4[n];
        for (int i = 0; i < n; i++) candidate[i] = new Matrix4();
        wasAnimated = new boolean[n];
    }

    /**
     * The body's bone hierarchy from Root, parents first, with each node's rest transform as its bind pose. Fills
     * {@code order} with the nodes in skeleton order.
     */
    static Skeleton skeleton(ModelInstance body, List<Node> order) {
        Node root = body.getNode("Root");
        if (root == null) throw new IllegalStateException("A character model has no Root bone");
        collect(root, order);
        int n = order.size();
        String[] names = new String[n];
        int[] parent = new int[n];
        float[] bindRotation = new float[4 * n], bindTranslation = new float[3 * n];
        for (int i = 0; i < n; i++) {
            Node node = order.get(i);
            names[i] = node.id;
            parent[i] = node.hasParent() ? order.indexOf(node.getParent()) : -1;
            bindRotation[4 * i] = node.rotation.x; bindRotation[4 * i + 1] = node.rotation.y;
            bindRotation[4 * i + 2] = node.rotation.z; bindRotation[4 * i + 3] = node.rotation.w;
            bindTranslation[3 * i] = node.translation.x; bindTranslation[3 * i + 1] = node.translation.y;
            bindTranslation[3 * i + 2] = node.translation.z;
        }
        return new Skeleton(names, parent, bindRotation, bindTranslation);
    }

    private static void collect(Node node, List<Node> out) {
        out.add(node);
        for (Node child : node.getChildren()) collect(child, out);
    }

    /**
     * Enforces the nodes' current pose and writes the result back, then recomputes global transforms.
     * @param grounded whether the feet should be on {@code floorY} (model space); checked and reported only
     */
    ViolationReport commit(float dt, boolean grounded, float floorY) {
        release();
        // A pose not committed on the previous frame (an actor offstage, a new scene) starts without history, so it
        // is not blended from where the body was the last time it was drawn.
        long frame = Gdx.graphics == null ? lastFrame + 1 : Gdx.graphics.getFrameId();
        if (frame != lastFrame + 1 && frame != lastFrame) harness.reset();
        lastFrame = frame;
        float[] r = harness.rotation, t = harness.translation;
        for (int i = 0; i < nodes.length; i++) {
            Matrix4 local = nodes[i].localTransform;
            local.getRotation(rotation, true);
            local.getTranslation(translation);
            r[4 * i] = rotation.x; r[4 * i + 1] = rotation.y; r[4 * i + 2] = rotation.z; r[4 * i + 3] = rotation.w;
            t[3 * i] = translation.x; t[3 * i + 1] = translation.y; t[3 * i + 2] = translation.z;
        }
        report = harness.enforce(dt, grounded, floorY);
        float[] outR = harness.outRotation, outT = harness.outTranslation;
        for (int i = 0; i < nodes.length; i++) {
            Node node = nodes[i];
            candidate[i].set(node.localTransform);
            wasAnimated[i] = node.isAnimated;
            node.localTransform.set(outT[3 * i], outT[3 * i + 1], outT[3 * i + 2],
                outR[4 * i], outR[4 * i + 1], outR[4 * i + 2], outR[4 * i + 3], 1, 1, 1);
            node.isAnimated = true;
        }
        committed = true;
        body.calculateTransforms();
        log(dt);
        return report;
    }

    /** Hands the nodes back their candidate pose. Returns whether anything was committed. */
    boolean release() {
        if (!committed) return false;
        for (int i = 0; i < nodes.length; i++) {
            nodes[i].localTransform.set(candidate[i]);
            nodes[i].isAnimated = wasAnimated[i];
        }
        committed = false;
        return true;
    }

    /** Forgets motion history, for a cut where the body should not blend from its last drawn pose. */
    void reset() { harness.reset(); }

    /** The last commit's violations. */
    ViolationReport report() { return report; }

    private void log(float dt) {
        sinceLog += Math.max(0, dt);
        if (sinceLog < LOG_SECONDS || Gdx.app == null || report.count(Severity.WARNING) == 0) return;
        sinceLog = 0;
        var out = new StringBuilder(label).append(':');
        for (int i = 0; i < report.size(); i++) {
            if (report.severity(i) == Severity.INFO) continue;
            out.append(' ').append(report.type(i)).append(' ').append(report.boneName(i))
                .append(String.format(java.util.Locale.ROOT, " %.1f", report.magnitude(i))).append(';');
        }
        Gdx.app.debug(TAG, out.toString());
    }
}
