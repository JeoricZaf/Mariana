package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.graphics.g3d.model.data.ModelNode;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.AugustinRoutine;
import com.mariana.model.AugustinRoutine.Clip;
import com.mariana.model.AugustinVoice;
import java.util.HashSet;
import java.util.Set;

/**
 * The bind export and the bangka model load. The bangka model carries exactly the routine's retargeted clips, at the
 * lengths the routine times them by, with the bones live acting layers on keyed and the mouth left alone.
 */
public final class AugustinModelChecks {
    public static void verify() {
        var files = new Lwjgl3Files();
        var loader = new G3dModelLoader(new MeshUBJsonReader());
        var seat = new JsonReader().parse(files.local("assets/source/characters/fisherman-bangka/seat.json"));
        if (Math.abs(AugustinActor.SIT_SEAT_Y - seat.getFloat("seatY_m")) > .001f)
            throw new AssertionError("Augustin's engine seat differs from the measured seated clip");
        if (Math.abs(AugustinRoutine.WALK_SPEED - seat.getFloat("walkSpeed_mps")) > .01f)
            throw new AssertionError("Augustin's deck speed differs from the walk clip's measured stride");
        var axes = seat.get("actingAxes");
        if (AugustinActor.BLINK_SIGN != axes.get("eyelid_upper_l").getInt("sign") ||
            AugustinActor.BLINK_SIGN != axes.get("eyelid_upper_r").getInt("sign"))
            throw new AssertionError("Augustin's live acting signs differ from the measured rig");
        var base = loader.loadModelData(files.classpath("models/characters/fisherman.g3db"));
        var data = loader.loadModelData(files.classpath(AugustinActor.PATH));
        if (!base.animations.isEmpty()) throw new AssertionError("Expected a base model without clips");
        Set<String> clips = new HashSet<>();
        for (var clip : data.animations) {
            if (!clips.add(clip.id)) throw new AssertionError("Duplicate bangka clip " + clip.id);
            AugustinRoutine.Clip routine = AugustinRoutine.Clip.of(clip.id);
            if (routine == null) throw new AssertionError("The routine never plays " + clip.id);
            var keyed = new HashSet<String>();
            float length = 0;
            for (var track : clip.nodeAnimations) {
                String bone = track.nodeId;
                if (bone.equals("jaw") || bone.startsWith("mouth_") || bone.startsWith("lip_") || bone.startsWith("cheek_"))
                    throw new AssertionError(clip.id + " animates the mouth");
                if (track.rotation != null && track.rotation.notEmpty()) {
                    keyed.add(bone);
                    for (var key : track.rotation) length = Math.max(length, key.keytime);
                }
            }
            for (String bone : AugustinActor.ACTING)
                if (!keyed.contains(bone)) throw new AssertionError(clip.id + " must key " + bone + " for gaze and blinks");
            if (Math.abs(length - routine.seconds) > .02f)
                throw new AssertionError(clip.id + " lasts " + length + " s but the routine times it as " + routine.seconds);
        }
        for (AugustinRoutine.Clip clip : AugustinRoutine.Clip.values())
            if (!clips.contains(clip.id)) throw new AssertionError("Missing bangka clip " + clip.id);
        for (String act : AugustinVoice.clips()) {
            AugustinRoutine.Clip clip = AugustinRoutine.Clip.of(act);
            if (clip == null || !clip.gesture()) throw new AssertionError("Acting cue " + act + " is not a gesture clip");
        }
        for (var model : java.util.List.of(base, data))
            for (var material : model.materials) for (var texture : material.textures)
                if (!files.classpath(texture.fileName).exists()) throw new AssertionError("Missing map " + texture.fileName);
        var skeleton = skeleton(data);
        verifyGaze(skeleton);
        verifyTurns(skeleton);
        verifySteadyActing(skeleton);
    }

    static Model skeleton(ModelData data) {
        GdxNativesLoader.load();
        data.materials.clear();
        data.meshes.clear();
        for (var root : data.nodes) stripMeshes(root);
        return new Model(data);
    }

    private static void stripMeshes(ModelNode node) {
        node.parts = null;
        if (node.children != null) for (var child : node.children) stripMeshes(child);
    }

    private static void verifyGaze(Model model) {
        var actor = new AugustinActor(model);
        var boat = new Matrix4();
        var clip = AugustinRoutine.Clip.STAND;
        var pose = new AugustinRoutine.Pose(0, 0, 0, clip, 0, 0, 1, false);
        var chest = actor.instance().getNode("spine_03");
        var head = actor.instance().getNode("head");
        var chestBind = model.getNode(chest.id).globalTransform.getRotation(new Quaternion(), true);
        var frame = new Quaternion();
        var target = new Vector3(2, 2, 2);
        float dt = 1 / 60f;
        for (int i = 0; i < 180; i++) {
            frame.set(chest.globalTransform.getRotation(new Quaternion(), true)).mul(new Quaternion(chestBind).conjugate());
            target.set(3, 4, 1).mul(frame).add(head.globalTransform.getTranslation(new Vector3()))
                .mul(actor.instance().transform);
            actor.update(dt, boat, pose, target, 0);
        }
        checkGaze(model, actor.instance(), "head", 50, 28);
        checkGaze(model, actor.instance(), "neck_01", 20, 11.2f);
    }

    static void checkGaze(Model model, ModelInstance body, String bone, float yaw, float pitch) {
        var facing = chestRelativeRotation(model, body, bone);
        var forward = new Vector3(Vector3.Z).mul(facing);
        var right = new Vector3(Vector3.X).mul(facing);
        if (Math.abs(right.y) > .005f || Math.abs(NpcActor.Gaze.yaw(forward) - yaw) > .6f
            || Math.abs(NpcActor.Gaze.pitch(forward) - pitch) > .6f)
            throw new AssertionError(bone + " gaze must reach " + yaw + " yaw and " + pitch
                + " pitch without rolling: " + forward + ", right=" + right);
    }

    private static Quaternion chestRelativeRotation(Model model, ModelInstance body, String bone) {
        return relativeRotation(model, body, "spine_03").conjugate().mul(relativeRotation(model, body, bone));
    }

    static void checkGazeSharing(Model model, ModelInstance body, float expectedYaw) {
        var neck = chestRelativeRotation(model, body, "neck_01");
        var head = chestRelativeRotation(model, body, "head");
        float neckYaw = NpcActor.Gaze.yaw(new Vector3(Vector3.Z).mul(neck));
        float headYaw = NpcActor.Gaze.yaw(new Vector3(Vector3.Z).mul(head));
        float roll = MathUtils.atan2(new Vector3(Vector3.X).mul(head).y, new Vector3(Vector3.Y).mul(head).y)
            * MathUtils.radDeg;
        float neckShare = neckYaw / headYaw;
        float headShare = (headYaw - neckYaw) / headYaw;
        if (!(Math.abs(headYaw - expectedYaw) <= .6f && neckShare >= .25f && neckShare <= .5f
            && headShare >= .5f && headShare <= .75f && Math.abs(roll) <= 3))
            throw new AssertionError("Diagonal gaze must share " + expectedYaw + " degrees of yaw without rolling"
                + " (neck " + neckYaw + ", total " + headYaw + ", roll " + roll + ")");
    }

    static Quaternion relativeRotation(Model model, ModelInstance body, String bone) {
        return body.getNode(bone).globalTransform.getRotation(new Quaternion(), true)
            .mul(model.getNode(bone).globalTransform.getRotation(new Quaternion(), true).conjugate());
    }

    static void unkeyEyelids(Animation animation) {
        for (int i = animation.nodeAnimations.size - 1; i >= 0; i--)
            if (animation.nodeAnimations.get(i).node.id.startsWith("eyelid_upper_")) animation.nodeAnimations.removeIndex(i);
    }

    private static void verifySteadyActing(Model model) {
        var stand = model.getAnimation(Clip.STAND.id);
        unkeyEyelids(stand);
        // Hold the first authored pose so the actor can advance blinks and gaze toward a fixed world point.
        for (var track : stand.nodeAnimations) {
            if (track.rotation != null) track.rotation.truncate(1);
            if (track.translation != null) track.translation.truncate(1);
            if (track.scaling != null) track.scaling.truncate(1);
        }
        var actor = new AugustinActor(model);
        var boat = new Matrix4();
        var pose = new AugustinRoutine.Pose(0, 0, 0, Clip.STAND, 0, 0, 1, false);
        actor.update(0, boat, pose, new Vector3(0, 2, 1), 0);
        var body = actor.instance();
        var target = new Vector3(1, .4f, 1).mul(relativeRotation(model, body, "spine_03"))
            .add(body.getNode("head").globalTransform.getTranslation(new Vector3())).mul(body.transform);
        float dt = 1 / 60f;
        for (int i = 0; i < 180; i++) actor.update(dt, boat, pose, target, 0);
        checkGazeSharing(model, body, 45);
        verifyActingStability(body, () -> actor.update(dt, boat, pose, target, 0));
    }

    static void verifyActingStability(ModelInstance body, Runnable step) {
        var neck = body.getNode("neck_01");
        var head = body.getNode("head");
        var neckStart = neck.localTransform.getRotation(new Quaternion(), true);
        var headStart = head.localTransform.getRotation(new Quaternion(), true);
        var lids = new Node[] {
            body.getNode("eyelid_upper_l"), body.getNode("eyelid_upper_r")
        };
        var rotation = new Quaternion();
        var blinked = new boolean[lids.length];
        var reopened = new boolean[lids.length];
        var offRestFrames = new int[lids.length];
        for (int frame = 1; frame <= 500; frame++) {
            step.run();
            checkRotation(neck.localTransform.getRotation(rotation, true), neckStart, .1f, "neck drift", frame);
            checkRotation(head.localTransform.getRotation(rotation, true), headStart, .1f, "head drift", frame);
            for (int i = 0; i < lids.length; i++) {
                var lid = lids[i];
                float angle = CharacterAnimationChecks.rotationFromRest(lid.localTransform.getRotation(rotation, true), lid.rotation);
                if (!(angle <= 34.1f)) throw new AssertionError(lid.id + " exceeded the blink arc at frame " + frame);
                if (angle > 25) blinked[i] = true;
                if (angle < .1f) {
                    reopened[i] |= blinked[i];
                    offRestFrames[i] = 0;
                } else if (++offRestFrames[i] > 12) {
                    throw new AssertionError(lid.id + " stayed away from rest after a blink at frame " + frame);
                }
            }
        }
        for (int i = 0; i < lids.length; i++)
            if (!reopened[i]) throw new AssertionError(lids[i].id + " must blink and return to rest");
    }

    private static void checkRotation(Quaternion current, Quaternion expected, float limit, String measure, int frame) {
        float angle = CharacterAnimationChecks.rotationFromRest(current, expected);
        if (!(angle <= limit)) throw new AssertionError(measure + " was " + angle + " degrees at frame " + frame);
    }

    private static void verifyTurns(Model model) {
        var boat = new Matrix4();
        var target = new Vector3(0, 1.5f, 1);
        for (Clip turn : new Clip[] {Clip.TURN_LEFT, Clip.TURN_RIGHT, Clip.TURN_AROUND}) {
            for (Clip next : new Clip[] {Clip.STAND, Clip.WALK}) {
                var actor = new AugustinActor(model);
                var incoming = new ModelInstance(model);
                var controller = new AnimationController(incoming);
                float from = 135;
                float to = AugustinActor.wrap(from + turn.turn);
                float start = next == Clip.WALK ? 1 / 3f : 0;
                controller.setAnimation(next.id, -1).time = start;
                actor.update(0, boat, new AugustinRoutine.Pose(0, 0, from, Clip.STAND, 0, 0, 0, false), target, 0);
                float dt = 1 / 60f;
                float direction = Math.signum(turn.turn);
                for (float t = 0; t < turn.seconds; t += dt)
                    actor.update(dt, boat, new AugustinRoutine.Pose(0, 0, from, turn, t, 1, 0, false), target, 0);
                // The clip can anticipate the turn. Check for backward motion from its final pose into the blend.
                float bestHeading = worldHeading(model, actor.instance());
                if (!(Math.abs(AugustinActor.wrap(bestHeading - to)) <= 3f))
                    throw new AssertionError(turn.id + " finishes at " + bestHeading + " degrees instead of " + to);
                float elapsed = 0;
                for (int i = 0; i < 20; i++) {
                    dt = i % 3 == 0 ? 1 / 30f : 1 / 60f;
                    actor.update(dt, boat, new AugustinRoutine.Pose(0, 0, to, next, start + elapsed, 2, 0, false), target, 0);
                    controller.update(dt);
                    elapsed += dt;
                    float nativeYaw = NpcActor.Gaze.yaw(new Vector3(Vector3.Z).mul(relativeRotation(model, incoming, "pelvis")));
                    // Remove the incoming clip's own sway to isolate the turn's heading.
                    float current = worldHeading(model, actor.instance()) - nativeYaw * MathUtils.clamp(elapsed / .3f, 0, 1);
                    float step = direction * AugustinActor.wrap(current - bestHeading);
                    if (!(step >= -.15f))
                        throw new AssertionError(turn.id + " to " + next.id + " reverses heading by " + -step
                            + " degrees at " + elapsed + " s into the blend");
                    if (!(Math.abs(AugustinActor.wrap(current - to)) <= .15f))
                        throw new AssertionError(turn.id + " to " + next.id + " loses its facing at " + elapsed);
                    if (step > 0) bestHeading = current;
                }
            }
        }
    }

    private static float worldHeading(Model model, ModelInstance body) {
        var forward = new Vector3(Vector3.Z).mul(relativeRotation(model, body, "pelvis"))
            .mul(body.transform.getRotation(new Quaternion(), true));
        return NpcActor.Gaze.yaw(forward);
    }
}
