package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.AugustinRoutine.Clip;
import com.mariana.model.NpcStaging.Move;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** Checks the shipped animation data and the poses LibGDX evaluates without a graphics context. */
public final class CharacterAnimationChecks {
    private static final String MODELS = "models/characters/";
    private static final String BIND_MODEL = MODELS + "fisherman.g3db";
    private static final float FRAME = 1 / 60f;
    private static final String[] SIDES = {"l", "r"};

    public static void verify() {
        var files = new Lwjgl3Files();
        var paths = new TreeSet<String>();
        paths.add(AugustinActor.PATH);
        for (var profile : NpcActor.Profile.values()) paths.add(profile.path);
        for (FileHandle file : files.local("src/main/resources/" + MODELS).list(".g3db"))
            if (!file.isDirectory()) paths.add(MODELS + file.name());
        var failures = new ArrayList<String>();
        for (String path : paths) {
            var data = new G3dModelLoader(new MeshUBJsonReader()).loadModelData(files.classpath(path));
            if (path.equals(BIND_MODEL)) {
                if (data.animations.isEmpty()) continue;
                failures.add(path + " must remain an unanimated bind model");
            } else if (data.animations.isEmpty()) {
                failures.add(path + " has no animation clips");
            }
            var model = AugustinModelChecks.skeleton(data);
            try {
                verifyClips(path, model, failures);
                if (path.equals(AugustinActor.PATH)) {
                    verifyBlends(path, model, .3f, failures, Clip.STAND.id, Clip.TURN_LEFT.id, Clip.WALK.id, Clip.STAND.id);
                } else if (path.equals(NpcActor.Profile.MARIA.path)) {
                    verifyBlends(path, model, .16f, failures, Move.IDLE.clip, Move.TURN.clip, Move.WALK.clip, Move.IDLE.clip);
                }
            } finally {
                model.dispose();
            }
        }
        if (!failures.isEmpty()) throw new AssertionError(String.join(System.lineSeparator(), failures));
    }

    private static void verifyClips(String path, Model model, List<String> failures) {
        for (int i = 0; i < model.animations.size; i++) {
            var animation = model.animations.get(i);
            String name = path + " / " + animation.id;
            verifyKeys(name, animation, failures);
            if (!(animation.duration > 0 && Float.isFinite(animation.duration))) {
                failures.add(name + " has invalid duration " + animation.duration);
                continue;
            }
            var body = new ModelInstance(model);
            var controller = new AnimationController(body);
            var clip = controller.setAnimation(animation.id, 1);
            int frames = Math.max(1, (int) Math.ceil(animation.duration / FRAME));
            boolean idle = animation.id.equals(Move.IDLE.clip);
            boolean standing = idle || animation.id.equals(Move.WALK.clip) || animation.id.startsWith("turn-")
                || animation.id.equals(Move.WALK_RELAXED.clip) || animation.id.equals(Move.CARRY.clip);
            var wrists = new Limit("wrist rotation", 52);
            var elbows = new Limit("elbow bend", 5, false);
            var knees = new Limit("standing knee bend", 25);
            var legs = new Limit("outward leg splay", 9);
            for (int frame = 0; frame <= frames; frame++) {
                float time = animation.duration * frame / frames;
                clip.time = Math.min(time, Math.nextDown(clip.duration));
                controller.update(0);
                var left = idle ? segment(body, "thigh_r", "thigh_l") : null;
                if (idle) left.set(left.x, 0, left.z).nor();
                for (String side : SIDES) {
                    String hand = "hand_" + side;
                    var posed = body.getNode(hand).localTransform.getRotation(new Quaternion(), true);
                    wrists.sample(hand, time, rotationFromRest(posed, model.getNode(hand).rotation));
                    if (standing)
                        elbows.sample("lowerarm_" + side, time, bend(body, "upperarm_", "lowerarm_", "hand_", side));
                    if (idle) {
                        knees.sample("calf_" + side, time, bend(body, "thigh_", "calf_", "foot_", side));
                        float sign = side.equals("l") ? 1 : -1;
                        legs.sample("thigh_" + side, time, splay(segment(body, "thigh_" + side, "calf_" + side), left, sign));
                        legs.sample("calf_" + side, time, splay(segment(body, "calf_" + side, "foot_" + side), left, sign));
                    }
                }
            }
            for (Limit limit : List.of(wrists, elbows, knees, legs)) limit.verify(name, failures);
        }
    }

    private static void verifyKeys(String name, Animation animation, List<String> failures) {
        var scale = new Limit("scale deviation from 1", .001f);
        var translation = new Limit("translation from rest (m)", .002f);
        var mouthTranslation = new Limit("mouth translation from rest (m)", .000001f);
        var mouthRotation = new Limit("mouth rotation from rest (degrees)", .001f);
        for (var track : animation.nodeAnimations) {
            String bone = track.node.id;
            if (track.scaling != null) for (var key : track.scaling) {
                Vector3 s = key.value;
                scale.sample(bone, key.keytime, Math.max(Math.abs(s.x - 1), Math.max(Math.abs(s.y - 1), Math.abs(s.z - 1))));
            }
            boolean mouth = bone.equals("jaw") || bone.startsWith("mouth_") || bone.startsWith("lip_")
                || bone.startsWith("cheek_");
            boolean root = bone.equals("root") && !track.node.hasParent();
            if (track.translation != null && !bone.equals("pelvis") && !root) for (var key : track.translation) {
                (mouth ? mouthTranslation : translation).sample(bone, key.keytime, key.value.dst(track.node.translation));
            }
            if (mouth && track.rotation != null) for (var key : track.rotation)
                mouthRotation.sample(bone, key.keytime, rotationFromRest(key.value, track.node.rotation));
        }
        for (Limit limit : List.of(scale, translation, mouthTranslation, mouthRotation)) limit.verify(name, failures);
    }

    static float rotationFromRest(Quaternion rotation, Quaternion rest) {
        var delta = new Quaternion(rotation).mul(new Quaternion(rest).conjugate());
        float imaginaryLength = Vector3.len(delta.x, delta.y, delta.z);
        return 2 * (float) Math.atan2(imaginaryLength, Math.abs(delta.w)) * MathUtils.radDeg;
    }

    private static float bend(ModelInstance body, String upper, String lower, String end, String side) {
        var first = segment(body, upper + side, lower + side).nor();
        var second = segment(body, lower + side, end + side).nor();
        return (float) Math.atan2(new Vector3(first).crs(second).len(), first.dot(second)) * MathUtils.radDeg;
    }

    private static Vector3 segment(ModelInstance body, String from, String to) {
        return position(body.getNode(to)).sub(position(body.getNode(from)));
    }

    /** Project the leg segment into the vertical plane across the hips, as in the export check. */
    private static float splay(Vector3 segment, Vector3 left, float sign) {
        return (float) Math.atan2(segment.dot(left) * sign, -segment.y) * MathUtils.radDeg;
    }

    private static Vector3 position(Node node) {
        return node.globalTransform.getTranslation(new Vector3());
    }

    private static void verifyBlends(String path, Model model, float blend, List<String> failures, String... sequence) {
        var body = new ModelInstance(model);
        var controller = new AnimationController(body);
        var points = List.of(body.getNode("pelvis"), body.getNode("ball_l"), body.getNode("ball_r"));
        controller.setAnimation(sequence[0], -1);
        controller.update(0);
        for (Node node : body.nodes) verifyFinite(node, path + " / " + sequence[0]);
        var last = points.stream().map(CharacterAnimationChecks::position).toArray(Vector3[]::new);
        for (int i = 1; i < sequence.length; i++) {
            String transition = path + " / " + sequence[i - 1] + " -> " + sequence[i];
            var pelvis = new Limit("pelvis displacement per 60 Hz frame (m)", .035f);
            var feet = new Limit("foot displacement per 60 Hz frame (m)", .075f);
            // Play a full turn before the crossfade to the walk. Keep its final pose as the outgoing sample.
            boolean turn = sequence[i].startsWith("turn-");
            var incoming = controller.animate(sequence[i], turn ? 1 : -1, turn ? 0 : 1, null, blend);
            int frames = (int) Math.ceil(Math.max(blend + .25f, turn ? incoming.duration : 0) / FRAME);
            for (int frame = 1; frame <= frames; frame++) {
                if (turn) incoming.time = Math.min(incoming.duration * frame / frames, Math.nextDown(incoming.duration));
                controller.update(FRAME);
                for (Node node : body.nodes) verifyFinite(node, transition);
                for (int p = 0; p < points.size(); p++) {
                    Node point = points.get(p);
                    var current = position(point);
                    (p == 0 ? pelvis : feet).sample(point.id, frame * FRAME, current.dst(last[p]));
                    last[p] = current;
                }
            }
            pelvis.verify(transition, failures);
            feet.verify(transition, failures);
        }
    }

    private static void verifyFinite(Node node, String transition) {
        for (var transform : List.of(node.localTransform, node.globalTransform))
            for (float value : transform.val)
                if (!Float.isFinite(value)) throw new AssertionError(transition + " has a non-finite transform on " + node.id);
        for (Node child : node.getChildren()) verifyFinite(child, transition);
    }

    private static final class Limit {
        private final String measure;
        private final float bound;
        private final boolean maximum;
        private float excess = Float.NEGATIVE_INFINITY;
        private float worst;
        private String bone;
        private float time;

        Limit(String measure, float maximum) {
            this(measure, maximum, true);
        }

        Limit(String measure, float bound, boolean maximum) {
            this.measure = measure;
            this.bound = bound;
            this.maximum = maximum;
        }

        void sample(String bone, float time, float value) {
            float error = maximum ? value - bound : bound - value;
            if (!Float.isFinite(value)) error = Float.POSITIVE_INFINITY;
            if (error <= excess) return;
            excess = error;
            worst = value;
            this.bone = bone;
            this.time = time;
        }

        void verify(String name, List<String> failures) {
            if (excess > 0)
                failures.add(String.format(Locale.ROOT, "%s / %s at %.3f s: %s %.6f (required %s %s)",
                    name, bone, time, measure, worst, maximum ? "<=" : ">=", bound));
        }
    }
}
