package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.graphics.g3d.model.data.ModelNode;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.NpcStaging;
import com.mariana.model.NpcStaging.Cast;
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.stream.Collectors;
import java.util.Set;

public final class NpcModelChecks {
    private static final Set<String> FAMILY_CLIPS = clips(Move.IDLE, Move.PLACE);
    private static final Set<String> CHILD_CLIPS = clips(Move.IDLE, Move.PLACE, Move.SIT_GROUND);
    private static final Set<String> VINCENT_CLIPS = clips(Move.IDLE, Move.PLACE, Move.SLEEP);
    private static final Set<String> BYSTANDER_CLIPS = clips(Move.IDLE, Move.WALK_RELAXED);
    private static final Set<String> ACTING_BONES = Set.of("head", "eyelid_upper_l", "eyelid_upper_r");
    private static final Set<String> REQUIRED_NODES = Set.of(
        "pelvis", "spine_03", "head", "hand_l", "hand_r", "middle_01_l", "middle_01_r");

    public static void verify() {
        verifyModelsByDay();
        var files = new Lwjgl3Files();
        var binaryLoader = new G3dModelLoader(new MeshUBJsonReader());
        for (var profile : NpcActor.Profile.values()) {
            String path = profile.path;
            var file = files.classpath(path);
            check(file.exists(), path + " is missing");
            var data = binaryLoader.loadModelData(file);
            verifyMeasurements(files, profile, data);
            var nodeIds = new HashSet<String>();
            int skinnedParts = 0;
            for (var node : data.nodes) skinnedParts += checkPalettes(path, node, nodeIds);
            for (String name : REQUIRED_NODES) check(nodeIds.contains(name), path + " is missing node " + name);
            var clips = new HashSet<String>();
            for (var clip : data.animations) {
                check(clips.add(clip.id), path + " has duplicate clip " + clip.id);
                var keyed = new HashSet<String>();
                for (var track : clip.nodeAnimations) {
                    check(!isMouthBone(track.nodeId), path + " animates the mouth in " + clip.id);
                    if (track.rotation != null && track.rotation.notEmpty()) keyed.add(track.nodeId);
                }
                check(keyed.containsAll(ACTING_BONES), path + " must key each acting bone in " + clip.id);
            }
            var required = switch (profile) {
                case VINCENT_CHILD -> CHILD_CLIPS;
                case VINCENT, VINCENT_SHORTS -> VINCENT_CLIPS;
                case ECRU_SANDO, OCHRE_TEE, SEA_GLASS_DRESS, BRICK_JERSEY, INDIGO_BLOUSE, SILT_SHIRT -> BYSTANDER_CLIPS;
                default -> FAMILY_CLIPS;
            };
            check(clips.equals(required), path + " has clips " + clips);
            check(skinnedParts > 0, path + " must include skinned mesh parts");
            for (var material : data.materials) {
                check(material.textures != null && material.textures.notEmpty(), path + " needs maps for " + material.id);
                for (var texture : material.textures)
                    check(files.classpath(texture.fileName).exists(), path + " is missing " + texture.fileName);
            }
        }
    }

    private static boolean isMouthBone(String name) {
        return name.equals("jaw") || name.startsWith("mouth_") || name.startsWith("lip_") || name.startsWith("cheek_");
    }

    private static void verifyMeasurements(Lwjgl3Files files, NpcActor.Profile profile, ModelData model) {
        var json = new JsonReader();
        String root = "assets/source/characters/";
        boolean augustin = profile == NpcActor.Profile.AUGUSTIN;
        var seat = json.parse(files.local(root + profile.model + "/seat.json"));
        var recipe = json.parse(files.local(root + (augustin ? "fisherman" : profile.model) + "/recipe.json"));
        float standingHeight = seat.getFloat(augustin ? "standingHeight_m" : "standingHeight");
        check(Math.abs(standingHeight - recipe.getFloat("height_m")) <= .02f,
            profile.model + " measured standing height differs from the recipe");
        float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
        for (var mesh : model.meshes) {
            int stride = 0, position = -1;
            for (var attribute : mesh.attributes) {
                if (attribute.usage == Usage.Position) position = stride;
                stride += attribute.getSizeInBytes() / Float.BYTES;
            }
            check(position >= 0 && mesh.vertices.length % stride == 0, profile.model + " has an invalid mesh stride");
            for (int i = position + 1; i < mesh.vertices.length; i += stride) {
                low = Math.min(low, mesh.vertices[i]);
                high = Math.max(high, mesh.vertices[i]);
            }
        }
        check(Math.abs(high - low - seat.getFloat(augustin ? "bindHeight_m" : "bindHeight")) <= .001f,
            profile.model + " runtime bind mesh height differs from the measured bind body");
        check(Math.abs(profile.seatY - seat.getFloat(augustin ? "seatY_m" : "seatY")) <= .001f,
            profile.model + " seat contact differs from the measurement");
        for (String lid : Set.of("eyelid_upper_l", "eyelid_upper_r"))
            check(profile.blinkSign == seat.get("actingAxes").get(lid).getInt("sign"),
                profile.model + " blink differs from the measured sign for " + lid);
        if (profile == NpcActor.Profile.VINCENT_CHILD) {
            var ground = seat.get("floorSit");
            check(Math.abs(NpcActor.CHILD_FLOOR_LIFT - ground.getFloat("lift_m")) <= .001f
                && Math.abs(NpcActor.CHILD_FLOOR_PITCH - ground.getFloat("pitch_deg")) <= .01f,
                "Small Vincent's floor sit must match the measured mat placement");
        }
    }

    private static void verifyModelsByDay() {
        for (int day = 1; day <= 5; day++) {
            Pose maria = pose("MARIA", Cast.MARIA, day);
            Pose vincent = pose("VINCENT", Cast.VINCENT, day);
            check(maria.model().equals(day == 1 ? "maria-day1" : "maria"), "Maria's model on Day " + day);
            var vincentProfile = switch (day) {
                case 1 -> NpcActor.Profile.VINCENT_CHILD;
                case 5 -> NpcActor.Profile.VINCENT_SHORTS;
                default -> NpcActor.Profile.VINCENT;
            };
            check(vincent.model().equals(vincentProfile.model), "Vincent's model on Day " + day);
            check(NpcActor.Profile.forPose(maria) == (day == 1 ? NpcActor.Profile.MARIA_DAY1 : NpcActor.Profile.MARIA),
                "Maria's profile on Day " + day);
            check(NpcActor.Profile.forPose(vincent) == vincentProfile,
                "Vincent's profile on Day " + day);
            for (Pose bystander : NpcStaging.bystanders(day, true))
                check(NpcActor.Profile.forPose(bystander).model.equals(bystander.model()), "Profile for " + bystander.id());
            Pose mechanic = NpcStaging.boatMechanic(day, com.mariana.model.VillageLayout.SHOP);
            if (mechanic != null) check(NpcActor.Profile.forPose(mechanic) == NpcActor.Profile.SILT_SHIRT,
                "Profile for the boat mechanic");
            if (day > 1) {
                try {
                    NpcStaging.model(Cast.AUGUSTIN, "home-augustin", day);
                    throw new AssertionError("Augustin should only appear on Day 1");
                } catch (IllegalArgumentException expected) {
                    // The staging model rejects Augustin after Day 1.
                }
            }
        }
    }

    private static Pose pose(String id, Cast cast, int day) {
        return new Pose(id, cast, NpcStaging.model(cast, id, day), 0, 0, 0, 0, Move.IDLE, -1, Look.AHEAD);
    }

    private static Set<String> clips(Move first, Move last, Move... extras) {
        var moves = EnumSet.range(first, last);
        for (Move extra : extras) moves.add(extra);
        return moves.stream().map(move -> move.clip).collect(Collectors.toUnmodifiableSet());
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
