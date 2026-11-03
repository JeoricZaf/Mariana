package com.fifthtide;

import com.fifthtide.debug.DebugOptions;
import java.util.Arrays;

/** CPU-only launch contract; no window, driver or personal save is opened. */
public final class RendererOptionChecks {
    public static void verify() {
        if(RendererOption.parse(new String[0])!=RendererOption.VULKAN)throw new AssertionError("Vulkan default");
        String[] args={"--mute","--renderer=vulkan","--size","960x540"};
        if(RendererOption.parse(args)!=RendererOption.VULKAN)throw new AssertionError("Vulkan compatibility flag");
        String[] game=RendererOption.gameArguments(args);
        if(!Arrays.equals(game,new String[]{"--mute","--size","960x540"})||!DebugOptions.parse(game).muted())throw new AssertionError("Game arguments changed");
        for(String[] rejected:new String[][]{{"--renderer=opengl"},{"--renderer=bogus"},{"--renderer="},{"--renderer=vulkan","--renderer=vulkan"}}) {
            try{RendererOption.parse(rejected);throw new AssertionError("Accepted "+Arrays.toString(rejected));}
            catch(IllegalArgumentException expected){if(expected.getMessage().isBlank())throw new AssertionError("Missing launch guidance");}
        }
        for(String[] rejected:new String[][]{{"--renderer"},{"--renderer","vulkan"}}) {
            try{DebugOptions.parse(RendererOption.gameArguments(rejected));throw new AssertionError("Accepted malformed renderer flag");}
            catch(IllegalArgumentException expected){}
        }
        try{Class.forName("org.lwjgl.opengl.GL");throw new AssertionError("OpenGL binding on runtime classpath");}
        catch(ClassNotFoundException expected){}
    }
}
