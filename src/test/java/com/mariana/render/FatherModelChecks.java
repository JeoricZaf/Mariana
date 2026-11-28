package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.FatherVoice;
import java.util.HashSet;
import java.util.List;

/** Both fisherman exports load, and the Day 1 model carries the clips and live-acting tracks. */
public final class FatherModelChecks {
    public static void verify() {
        var files = new Lwjgl3Files();
        var loader = new G3dModelLoader(new MeshUBJsonReader());
        var seat = new JsonReader().parse(files.local("assets/source/characters/fisherman-day1/seat.json"));
        if (Math.abs(FatherActor.SEAT_Y - seat.getFloat("seatY_m")) > .001f ||
            Math.abs(FatherActor.EDGE_Z - seat.getFloat("edgeZ_m")) > .001f)
            throw new AssertionError("Augustin's boat placement differs from the measured seat and edge");
        var axes = seat.get("actingAxes");
        if (FatherActor.BLINK_SIGN != axes.get("eyelid_upper_l").getInt("sign") ||
            FatherActor.BLINK_SIGN != axes.get("eyelid_upper_r").getInt("sign"))
            throw new AssertionError("Augustin's live acting signs differ from the measured rig");
        var base = loader.loadModelData(files.classpath("models/characters/fisherman.g3db"));
        var data = loader.loadModelData(files.classpath(FatherActor.PATH));
        if (!base.animations.isEmpty()) throw new AssertionError("Expected a base model without clips");
        var clips = new HashSet<String>();
        for (var clip : data.animations) {
            if (!clips.add(clip.id)) throw new AssertionError("Duplicate Day 1 clip " + clip.id);
            var keyed = new HashSet<String>();
            for (var track : clip.nodeAnimations)
                if (track.rotation != null && track.rotation.notEmpty()) keyed.add(track.nodeId);
            for (String bone : FatherActor.LAYERED)
                if (!keyed.contains(bone)) throw new AssertionError(clip.id + " must key " + bone + " for gaze and blinks");
        }
        // The shared export still includes the retired farewell animations.
        clips.removeAll(List.of("shoulder", "shoulder-hold"));
        if (!clips.equals(FatherVoice.clips()))
            throw new AssertionError("Day 1 clips differ from the acting cues: " + clips);
        for (var model : List.of(base, data))
            for (var material : model.materials) for (var texture : material.textures)
                if (!files.classpath(texture.fileName).exists()) throw new AssertionError("Missing map " + texture.fileName);
    }
}
