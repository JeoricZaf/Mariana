package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.FatherRoutine;
import com.mariana.model.FatherVoice;
import java.util.HashSet;
import java.util.Set;

/**
 * The bind export and the bangka model load. The bangka model carries exactly the routine's retargeted clips, at the
 * lengths the routine times them by, with the bones live acting layers on keyed and the mouth left alone.
 */
public final class FatherModelChecks {
    public static void verify() {
        var files = new Lwjgl3Files();
        var loader = new G3dModelLoader(new MeshUBJsonReader());
        var seat = new JsonReader().parse(files.local("assets/source/characters/fisherman-bangka/seat.json"));
        if (Math.abs(FatherActor.SIT_SEAT_Y - seat.getFloat("seatY_m")) > .001f)
            throw new AssertionError("Augustin's engine seat differs from the measured seated clip");
        if (Math.abs(FatherRoutine.WALK_SPEED - seat.getFloat("walkSpeed_mps")) > .01f)
            throw new AssertionError("Augustin's deck speed differs from the walk clip's measured stride");
        var axes = seat.get("actingAxes");
        if (FatherActor.BLINK_SIGN != axes.get("eyelid_upper_l").getInt("sign") ||
            FatherActor.BLINK_SIGN != axes.get("eyelid_upper_r").getInt("sign"))
            throw new AssertionError("Augustin's live acting signs differ from the measured rig");
        var base = loader.loadModelData(files.classpath("models/characters/fisherman.g3db"));
        var data = loader.loadModelData(files.classpath(FatherActor.PATH));
        if (!base.animations.isEmpty()) throw new AssertionError("Expected a base model without clips");
        Set<String> clips = new HashSet<>();
        for (var clip : data.animations) {
            if (!clips.add(clip.id)) throw new AssertionError("Duplicate bangka clip " + clip.id);
            FatherRoutine.Clip routine = FatherRoutine.Clip.of(clip.id);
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
            for (String bone : FatherActor.ACTING)
                if (!keyed.contains(bone)) throw new AssertionError(clip.id + " must key " + bone + " for gaze and blinks");
            if (Math.abs(length - routine.seconds) > .02f)
                throw new AssertionError(clip.id + " lasts " + length + " s but the routine times it as " + routine.seconds);
        }
        for (FatherRoutine.Clip clip : FatherRoutine.Clip.values())
            if (!clips.contains(clip.id)) throw new AssertionError("Missing bangka clip " + clip.id);
        for (String act : FatherVoice.clips()) {
            FatherRoutine.Clip clip = FatherRoutine.Clip.of(act);
            if (clip == null || !clip.gesture()) throw new AssertionError("Acting cue " + act + " is not a gesture clip");
        }
        for (var model : java.util.List.of(base, data))
            for (var material : model.materials) for (var texture : material.textures)
                if (!files.classpath(texture.fileName).exists()) throw new AssertionError("Missing map " + texture.fileName);
    }
}
