package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.FatherVoice;
import java.util.HashSet;

/** The shipped father model carries every clip the game plays, keys the live-acting bones, and finds its maps. */
public final class FatherModelChecks {
    public static void verify() {
        var files = new Lwjgl3Files();
        var file = files.classpath(FatherActor.PATH);
        if (!file.exists()) throw new AssertionError("Missing " + FatherActor.PATH);
        var data = new G3dModelLoader(new JsonReader()).loadModelData(file);
        var clips = new HashSet<String>();
        for (var clip : data.animations) {
            clips.add(clip.id);
            var keyed = new HashSet<String>();
            for (var track : clip.nodeAnimations) keyed.add(track.nodeId);
            for (String bone : FatherActor.LAYERED)
                if (!keyed.contains(bone)) throw new AssertionError(clip.id + " must key " + bone + " for gaze, blinks and the jaw");
        }
        for (String clip : FatherActor.CLIPS) if (!clips.contains(clip)) throw new AssertionError("Missing clip " + clip);
        for (String moment : FatherVoice.MOMENTS) {
            String gesture = FatherVoice.gesture(moment);
            if (!gesture.isEmpty() && !clips.contains(gesture)) throw new AssertionError(moment + " gestures " + gesture + ", which has no clip");
        }
        for (var material : data.materials) for (var texture : material.textures)
            if (!files.classpath(texture.fileName).exists()) throw new AssertionError("Missing map " + texture.fileName);
    }
}
