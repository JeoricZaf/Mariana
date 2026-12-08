package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.NpcStaging.Cast;
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import com.mariana.model.pose.ViolationReport.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Every shipped clip through the game's pose gate, and the gate as the only way a character pose reaches the screen. */
public final class PoseGateChecks {
    private static final float DT = 1 / 30f;
    /** How far the gate may move a body landmark (pelvis, head, hands, feet) on a sound clip. */
    private static final float SOUND = .025f;
    /**
     * Clips the harness corrects on purpose, with the most it moves them. walk-carry overextends the hip; Augustin's
     * yes and confused roll the forearm and upper arm past what a shoulder and elbow can.
     */
    private static final Map<String, Float> CORRECTED = Map.of(
        "walk-carry", .09f, "fisherman-bangka/yes", .04f, "fisherman-bangka/confused", .20f);
    /** Finger outliers: the bangka fisherman's cast splays the index finger 42 deg, past what a knuckle allows. */
    private static final Map<String, Float> FINGERS_CORRECTED = Map.of("fisherman-bangka/fishing-cast", .04f);
    private static final String[] LANDMARKS = {"pelvis", "head", "hand_l", "hand_r", "foot_l", "foot_r", "ball_l", "ball_r"};

    private PoseGateChecks() {}

    /** Each clip of each model, played through PoseGate in sequence: sound clips pass nearly untouched, all finite. */
    public static void shippedClips() {
        var failures = new ArrayList<String>();
        for (String name : CharacterRigs.names()) {
            if (name.equals("fisherman")) continue; // the unanimated bind model
            var model = CharacterRigs.load(name);
            var body = new ModelInstance(model);
            var gate = new PoseGate(name, body);
            Node[] marks = new Node[LANDMARKS.length];
            for (int i = 0; i < marks.length; i++) marks[i] = body.getNode(LANDMARKS[i]);
            Node[] tips = {body.getNode("index_03_l"), body.getNode("index_03_r")};
            Node[] palms = {body.getNode("hand_l"), body.getNode("hand_r")};
            Vector3[] before = new Vector3[marks.length + tips.length];
            for (int i = 0; i < before.length; i++) before[i] = new Vector3();
            var at = new Vector3();
            var palm = new Matrix4();
            for (var animation : model.animations) {
                var controller = new AnimationController(body);
                var clip = controller.setAnimation(animation.id, 1);
                gate.reset();
                int frames = Math.max(1, (int) Math.ceil(animation.duration / DT));
                float worst = 0, worstFinger = 0;
                String where = "";
                for (int frame = 0; frame <= frames; frame++) {
                    gate.release();
                    clip.time = Math.min(animation.duration * frame / frames, Math.nextDown(animation.duration));
                    controller.update(0);
                    for (int i = 0; i < marks.length; i++) marks[i].globalTransform.getTranslation(before[i]);
                    for (int i = 0; i < tips.length; i++)
                        tips[i].globalTransform.getTranslation(before[marks.length + i]).mul(palm.set(palms[i].globalTransform).inv());
                    var report = gate.commit(DT, false, 0);
                    if (report.count(Type.NON_FINITE) > 0) failures.add(name + "/" + animation.id + " produced a non-finite pose");
                    for (int i = 0; i < marks.length; i++) {
                        float d = marks[i].globalTransform.getTranslation(at).dst(before[i]);
                        if (d > worst) { worst = d; where = LANDMARKS[i] + " at " + frame; }
                    }
                    for (int i = 0; i < tips.length; i++) {
                        float d = tips[i].globalTransform.getTranslation(at).mul(palm.set(palms[i].globalTransform).inv())
                            .dst(before[marks.length + i]);
                        worstFinger = Math.max(worstFinger, d);
                    }
                }
                String key = name + "/" + animation.id;
                float allowed = CORRECTED.getOrDefault(key, CORRECTED.getOrDefault(animation.id, SOUND));
                if (worst > allowed)
                    failures.add(String.format(Locale.ROOT, "%s: the gate moved %s by %.1f cm (allowed %.1f)", key, where, worst * 100, allowed * 100));
                if (worstFinger > FINGERS_CORRECTED.getOrDefault(key, SOUND))
                    failures.add(String.format(Locale.ROOT, "%s: the gate moved a fingertip by %.1f cm", key, worstFinger * 100));
            }
        }
        if (!failures.isEmpty()) throw new AssertionError(String.join(System.lineSeparator(), failures));
    }

    /**
     * The gate hands the clip back: after a release the nodes hold exactly what the clip and acting wrote, so a
     * corrected pose never feeds into the next frame, and bones the clip leaves unkeyed return to rest.
     */
    public static void releaseRestoresTheClip() {
        var model = CharacterRigs.load("maria");
        var body = new ModelInstance(model);
        var gate = new PoseGate("maria", body);
        var controller = new AnimationController(body);
        controller.setAnimation(Move.PLACE.clip, 1).time = .8f;
        controller.update(0);
        var order = new ArrayList<Node>();
        PoseGate.skeleton(body, order);
        var clip = new Matrix4[order.size()];
        var animated = new boolean[order.size()];
        for (int i = 0; i < clip.length; i++) { clip[i] = new Matrix4(order.get(i).localTransform); animated[i] = order.get(i).isAnimated; }
        gate.commit(DT, false, 0);
        boolean changed = false;
        for (int i = 0; i < clip.length; i++) changed |= !equal(order.get(i).localTransform, clip[i]);
        check(changed, "the place clip is corrected by the gate");
        check(gate.release(), "a committed pose can be released");
        for (int i = 0; i < clip.length; i++) {
            check(equal(order.get(i).localTransform, clip[i]), order.get(i).id + " gets its clip transform back");
            check(order.get(i).isAnimated == animated[i], order.get(i).id + " gets its animated flag back");
        }
        check(!gate.release(), "releasing twice changes nothing");
    }

    /**
     * Maria's house chores through the real actor: idle, walk, hold, place twice (the timed clip restarting), carry,
     * idle. The gate keeps every frame finite and no hand faster than 8 m/s, including the place restart.
     */
    public static void mariaChoreSequence() {
        var model = CharacterRigs.load("maria");
        var actor = new NpcActor(model, NpcActor.Profile.MARIA);
        Node hand = actor.instance().getNode("hand_r"), handL = actor.instance().getNode("hand_l");
        var steps = new ArrayList<Pose>();
        add(steps, Move.IDLE, -1, 30);
        add(steps, Move.WALK, -1, 40);
        add(steps, Move.HOLD, -1, 30);
        for (int i = 0; i <= 72; i++) steps.add(pose(Move.PLACE, i / 72f));
        for (int i = 0; i <= 60; i++) steps.add(pose(Move.PLACE, i / 60f));
        add(steps, Move.CARRY, -1, 40);
        add(steps, Move.IDLE, -1, 30);
        var previous = new Vector3[] {new Vector3(), new Vector3()};
        var now = new Vector3();
        float fastest = 0;
        for (int frame = 0; frame < steps.size(); frame++) {
            actor.update(steps.get(frame), 0, DT);
            actor.lookAt(null, DT);
            Node[] hands = {hand, handL};
            for (int i = 0; i < 2; i++) {
                hands[i].globalTransform.getTranslation(now);
                check(Float.isFinite(now.x) && Float.isFinite(now.y) && Float.isFinite(now.z), "Maria's hands stay finite");
                if (frame > 0) fastest = Math.max(fastest, now.dst(previous[i]) / DT);
                previous[i].set(now);
            }
        }
        System.out.printf(Locale.ROOT, "  Maria's chores through the gate: fastest hand %.1f m/s%n", fastest);
        check(fastest <= 8, String.format(Locale.ROOT, "Maria's hands stay under 8 m/s through her chores (%.1f)", fastest));
    }

    private static void add(List<Pose> steps, Move move, float phase, int frames) {
        for (int i = 0; i < frames; i++) steps.add(pose(move, phase));
    }

    private static Pose pose(Move move, float phase) {
        return new Pose("maria", Cast.MARIA, "maria", 0, 0, 0, 0, move, phase, Look.AHEAD);
    }

    /**
     * The choke point by source: only PoseGate and the actors' temporary acting edits write bone transforms, only the
     * two actors (and the tool viewmodel's own rig) animate, and each actor commits through its gate.
     */
    public static void singleChokePoint() throws Exception {
        var writers = Set.of("PoseGate.java", "NpcActor.java", "Viewmodel.java");
        var animators = Set.of("NpcActor.java", "AugustinActor.java", "Viewmodel.java");
        try (var files = Files.list(Path.of("src/main/java/com/mariana/render"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString(), text = Files.readString(file, StandardCharsets.UTF_8);
                boolean writes = text.matches("(?s).*isAnimated\\s*=(?!=).*") || text.contains(".localTransform.set(");
                check(!writes || writers.contains(name), name + " writes bone transforms outside the pose gate");
                boolean animates = text.contains("new AnimationController(") || text.contains("extends AnimationController")
                    || text.contains("new TurnAnimation(");
                check(!animates || animators.contains(name), name + " animates bones outside the gated actors");
            }
        }
        for (String actor : new String[] {"NpcActor.java", "AugustinActor.java"}) {
            String text = Files.readString(Path.of("src/main/java/com/mariana/render", actor), StandardCharsets.UTF_8);
            check(text.contains("new PoseGate("), actor + " owns a pose gate");
            check(text.contains("gate.commit("), actor + " commits its pose through the gate");
            check(text.split("gate\\.release\\(\\)", -1).length - 1 >= 2, actor + " releases the gate before each new pose");
            check(text.split("body\\.calculateTransforms\\(\\)", -1).length - 1 <= 1,
                actor + " recomputes transforms only to read the clip before acting; the gate commits the final pose");
        }
    }

    private static boolean equal(Matrix4 a, Matrix4 b) {
        for (int i = 0; i < 16; i++) if (Math.abs(a.val[i] - b.val[i]) > 1e-6f) return false;
        return true;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
