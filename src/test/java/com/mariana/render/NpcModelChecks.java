package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelNode;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.NpcStaging;
import com.mariana.model.NpcStaging.Cast;
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import java.util.HashSet;
import java.util.Set;

public final class NpcModelChecks {
    private record Role(String id, Cast cast, String model, int blinkSign) {}
    private static final Set<String> VILLAGE_CLIPS = Set.of("idle-subtle", "idle-talking");
    private static final Set<String> FATHER_CLIPS = Set.of("idle-subtle", "idle-talking", "walk", "sitting-idle", "sitting-talking");
    private static final Set<String> ACTING_BONES = Set.of("head", "eyelid_upper_l", "eyelid_upper_r");
    private static final Set<String> REQUIRED_NODES = Set.of("pelvis", "spine_03", "head", "hand_r", "middle_01_r");

    public static void verify() {
        verifyModelsByDay();
        var files = new Lwjgl3Files();
        var binaryLoader = new G3dModelLoader(new MeshUBJsonReader());
        var jsonLoader = new G3dModelLoader(new JsonReader());
        var checkedPaths = new HashSet<String>();
        for (Role role : new Role[]{
            new Role("AUGUSTIN", Cast.AUGUSTIN, "fisherman-ashore", 1),
            new Role("home-father", Cast.AUGUSTIN, "fisherman-ashore", 1),
            new Role("lina", Cast.NEIGHBOUR, "fish-seller", 1),
            new Role("rosa", Cast.NEIGHBOUR, "madder-wrap", 1),
            new Role("beto", Cast.NEIGHBOUR, "dock-worker", -1),
            new Role("salt-towel", Cast.NEIGHBOUR, "salt-towel", 1),
            new Role("pandan-brim", Cast.NEIGHBOUR, "pandan-brim", -1),
            new Role("MARIA", Cast.MARIA, "mannequin", 0),
            new Role("VINCENT", Cast.VINCENT, "mannequin", 0)
        }) {
            var pose = pose(role.id(), role.cast(), 1);
            var profile = NpcActor.Profile.forPose(pose);
            boolean legacy = role.cast() == Cast.AUGUSTIN;
            String path = "models/characters/" + role.model() + (legacy ? ".g3dj" : ".g3db");
            check(path.equals(profile.path) && profile.blinkSign == role.blinkSign(), "Wrong model or blink sign for " + role.id());
            if (!checkedPaths.add(path)) continue;

            var data = (legacy ? jsonLoader : binaryLoader).loadModelData(files.classpath(path));
            var nodeIds = new HashSet<String>();
            int skinnedParts = 0;
            for (var node : data.nodes) skinnedParts += checkPalettes(path, node, nodeIds);
            for (String name : REQUIRED_NODES) check(nodeIds.contains(name), path + " is missing node " + name);
            if (role.blinkSign() == 0) continue;

            var clips = new HashSet<String>();
            for (var clip : data.animations) {
                check(clips.add(clip.id), path + " has duplicate clip " + clip.id);
                var keyed = new HashSet<String>();
                for (var track : clip.nodeAnimations)
                    if (track.rotation != null && track.rotation.notEmpty()) keyed.add(track.nodeId);
                check(keyed.containsAll(ACTING_BONES), path + " must key each acting bone in " + clip.id);
            }
            check(clips.equals(role.cast() == Cast.AUGUSTIN ? FATHER_CLIPS : VILLAGE_CLIPS), path + " has clips " + clips);
            check(skinnedParts > 0, path + " must include skinned mesh parts");
            for (var material : data.materials) {
                check(material.textures != null && material.textures.notEmpty(), path + " needs maps for " + material.id);
                for (var texture : material.textures)
                    check(files.classpath(texture.fileName).exists(), path + " is missing " + texture.fileName);
            }
        }
    }

    private static void verifyModelsByDay() {
        for (int day = 1; day <= 5; day++) {
            Pose maria = pose("MARIA", Cast.MARIA, day);
            Pose vincent = pose("VINCENT", Cast.VINCENT, day);
            check(maria.model().equals(day == 1 ? "maria-day1" : "maria"), "Maria's model on Day " + day);
            check(vincent.model().equals(day == 1 ? "vincent-child" : "vincent"), "Vincent's model on Day " + day);
            check(NpcActor.Profile.forPose(maria) == NpcActor.Profile.MARIA, "Maria's mannequin profile");
            check(NpcActor.Profile.forPose(vincent) == NpcActor.Profile.VINCENT, "Vincent's mannequin profile");
            if (day > 1) {
                try {
                    NpcStaging.model(Cast.AUGUSTIN, "home-father", day);
                    throw new AssertionError("Augustin should only appear on Day 1");
                } catch (IllegalArgumentException expected) {
                    // The staging model rejects Augustin after Day 1.
                }
            }
        }
    }

    private static Pose pose(String id, Cast cast, int day) {
        return new Pose(id, cast, NpcStaging.model(cast, id, day), 0, 0, 0, 1, 0, Move.IDLE, -1, Look.AHEAD);
    }

    private static int checkPalettes(String path, ModelNode node, Set<String> nodeIds) {
        nodeIds.add(node.id);
        int skinnedParts = 0;
        if (node.parts != null) for (var part : node.parts) {
            if (part.bones == null) continue;
            check(part.bones.size <= 36, path + " exceeds 36 bones in " + part.meshPartId);
            if (part.bones.size > 0) skinnedParts++;
        }
        if (node.children != null) for (var child : node.children) skinnedParts += checkPalettes(path, child, nodeIds);
        return skinnedParts;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
