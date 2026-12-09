package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.graphics.g3d.model.data.ModelNode;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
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
    private static final Set<String> SHORE_CREW_CLIPS = clips(Move.IDLE, Move.PLACE, Move.PICKUP);
    private static final Set<String> MECHANIC_CLIPS = clips(Move.IDLE, Move.WALK_RELAXED, Move.PICKUP);
    private static final Set<String> ACTING_BONES = Set.of("head", "eyelid_upper_l", "eyelid_upper_r");
    private static final Set<String> REQUIRED_NODES = Set.of(
        "pelvis", "spine_03", "neck_01", "head", "hand_l", "hand_r", "middle_01_l", "middle_01_r");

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
                case ECRU_SANDO, OCHRE_TEE, SEA_GLASS_DRESS, BRICK_JERSEY, INDIGO_BLOUSE -> BYSTANDER_CLIPS;
                case SILT_SHIRT -> MECHANIC_CLIPS;
                case PANDAN_BRIM, SALT_TOWEL -> SHORE_CREW_CLIPS;
                default -> FAMILY_CLIPS;
            };
            check(clips.equals(required), path + " has clips " + clips);
            check(NpcStaging.moves(profile.model).stream().map(move -> move.clip).collect(Collectors.toSet()).equals(clips),
                "NpcStaging.moves matches the clips " + profile.model + " ships");
            check(skinnedParts > 0, path + " must include skinned mesh parts");
            for (var material : data.materials) {
                check(material.textures != null && material.textures.notEmpty(), path + " needs maps for " + material.id);
                for (var texture : material.textures)
                    check(files.classpath(texture.fileName).exists(), path + " is missing " + texture.fileName);
            }
            if (profile == NpcActor.Profile.MARIA) {
                verifyActing(AugustinModelChecks.skeleton(data));
            } else if (profile == NpcActor.Profile.VINCENT) {
                verifyTurn(AugustinModelChecks.skeleton(data));
            } else if (profile == NpcActor.Profile.VINCENT_CHILD || profile == NpcActor.Profile.SEA_GLASS_DRESS) {
                var seat = new JsonReader().parse(files.local("assets/source/characters/" + profile.model + "/seat.json"));
                verifyFloor(AugustinModelChecks.skeleton(data), profile, seat.get("floorSit"));
            }
        }
    }

    private static void verifyActing(Model model) {
        var actor = new NpcActor(model, NpcActor.Profile.MARIA);
        var pose = pose("MARIA", Cast.MARIA, 2);
        var target = new Vector3();
        float dt = 1 / 60f;
        for (int i = 0; i < 180; i++) {
            actor.update(pose, 0, dt);
            var frame = AugustinModelChecks.relativeRotation(model, actor.instance(), "spine_03");
            target.set(-3, -4, 1).mul(frame).add(actor.headPosition(new Vector3()));
            actor.lookAt(target, dt);
        }
        AugustinModelChecks.checkGaze(model, actor.instance(), "head", -50, -25);
        AugustinModelChecks.checkGaze(model, actor.instance(), "neck_01", -20, -10);

        AugustinModelChecks.unkeyEyelids(model.getAnimation(Move.IDLE.clip));
        var steady = new NpcActor(model, NpcActor.Profile.MARIA);
        var held = new Pose(pose.id(), pose.cast(), pose.model(), 0, 0, 0, 0, Move.IDLE, 0, Look.AHEAD);
        steady.update(held, 0, 0);
        var frame = AugustinModelChecks.relativeRotation(model, steady.instance(), "spine_03");
        target.set(-1, .4f, 1).mul(frame).add(steady.headPosition(new Vector3()));
        steady.lookAt(target, 0);
        AugustinModelChecks.checkGazeSharing(model, steady.instance(), -45);
        AugustinModelChecks.verifyActingStability(steady.instance(), () -> {
            steady.update(held, 0, dt);
            steady.lookAt(target, dt);
            steady.lookAt(target, 0);
        });
    }

    private static void verifyTurn(Model model) {
        var profile = NpcActor.Profile.VINCENT;
        var actor = new NpcActor(model, profile);
        float dt = 1 / 60f;
        for (int i = 0; i <= 42; i++) {
            float phase = i / 42f;
            float yaw = 160 + 90 * phase;
            var pose = new Pose("VINCENT", Cast.VINCENT, profile.model, 0, 0, yaw, 1, Move.TURN, phase, Look.AHEAD);
            actor.update(pose, 0, dt);
            var forward = new Vector3(Vector3.Z).mul(AugustinModelChecks.relativeRotation(model, actor.instance(), "pelvis"))
                .mul(actor.instance().transform.getRotation(new Quaternion(), true));
            check(Math.abs(AugustinActor.wrap(NpcActor.Gaze.yaw(forward) - yaw)) < .15f,
                "Vincent's turn must follow its staging yaw");
        }
        var incoming = new ModelInstance(model);
        var animation = new AnimationController(incoming);
        animation.setAnimation(Move.SIT.clip, -1);
        var seated = new Pose("VINCENT", Cast.VINCENT, profile.model, 0, 0, -110, 1, Move.SIT, -1, Look.AHEAD);
        for (int i = 1; i <= 12; i++) {
            actor.update(seated, 0, dt);
            animation.update(dt);
            var forward = new Vector3(Vector3.Z).mul(AugustinModelChecks.relativeRotation(model, actor.instance(), "pelvis"))
                .mul(actor.instance().transform.getRotation(new Quaternion(), true));
            float nativeYaw = NpcActor.Gaze.yaw(new Vector3(Vector3.Z)
                .mul(AugustinModelChecks.relativeRotation(model, incoming, "pelvis")));
            float expected = seated.yaw() + nativeYaw * Math.min(1, i * dt / .16f);
            check(Math.abs(AugustinActor.wrap(NpcActor.Gaze.yaw(forward) - expected)) < .15f,
                "Vincent's turn must blend into his seated stance without a yaw snap");
        }
    }

    private static void verifyFloor(Model model, NpcActor.Profile profile, JsonValue ground) {
        float floor = .3f;
        var actor = new NpcActor(model, profile);
        actor.update(new Pose(profile.model, Cast.VINCENT, profile.model, 0, 0, 80, -1, Move.SIT_GROUND, -1, Look.AHEAD),
            floor, 0);
        var translation = actor.instance().transform.getTranslation(new Vector3());
        var forward = new Vector3(Vector3.Z).rot(actor.instance().transform);
        check(Math.abs(translation.y - floor - ground.getFloat("lift_m")) <= .001f
            && Math.abs(NpcActor.Gaze.pitch(forward) + ground.getFloat("pitch_deg")) <= .01f,
            profile.model + " floor sit must match its measured placement");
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
