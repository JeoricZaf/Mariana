package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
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
        var facing = relativeRotation(model, body, "spine_03").conjugate()
            .mul(relativeRotation(model, body, bone));
        var forward = new Vector3(Vector3.Z).mul(facing);
        var right = new Vector3(Vector3.X).mul(facing);
        if (Math.abs(right.y) > .005f || Math.abs(NpcActor.Gaze.yaw(forward) - yaw) > .6f
            || Math.abs(NpcActor.Gaze.pitch(forward) - pitch) > .6f)
            throw new AssertionError(bone + " gaze must reach " + yaw + " yaw and " + pitch
                + " pitch without rolling: " + forward + ", right=" + right);
    }

    static Quaternion relativeRotation(Model model, ModelInstance body, String bone) {
        return body.getNode(bone).globalTransform.getRotation(new Quaternion(), true)
            .mul(model.getNode(bone).globalTransform.getRotation(new Quaternion(), true).conjugate());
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
                for (float t = 0; t < turn.seconds; t += dt)
                    actor.update(dt, boat, new AugustinRoutine.Pose(0, 0, from, turn, t, 1, 0, false), target, 0);
                float elapsed = 0;
                for (int i = 0; i < 20; i++) {
                    dt = i % 3 == 0 ? 1 / 30f : 1 / 60f;
                    actor.update(dt, boat, new AugustinRoutine.Pose(0, 0, to, next, start + elapsed, 2, 0, false), target, 0);
                    controller.update(dt);
                    elapsed += dt;
                    float nativeYaw = NpcActor.Gaze.yaw(new Vector3(Vector3.Z).mul(relativeRotation(model, incoming, "pelvis")));
                    var worldForward = new Vector3(Vector3.Z).mul(relativeRotation(model, actor.instance(), "pelvis"))
                        .mul(actor.instance().transform.getRotation(new Quaternion(), true));
                    float expected = to + nativeYaw * MathUtils.clamp(elapsed / .3f, 0, 1);
                    if (Math.abs(AugustinActor.wrap(NpcActor.Gaze.yaw(worldForward) - expected)) > .15f)
                        throw new AssertionError(turn.id + " to " + next.id + " loses its facing at " + elapsed);
                }
            }
        }
    }
}
