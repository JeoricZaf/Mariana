package com.fifthtide.render.vulkan;

import java.nio.file.Path;

/** Explicit real-GPU test; intentionally separate from the headless model suite. */
public final class VulkanGpuTests {
    public static void main(String[] args) throws Exception {
        // Reflection lets RED compile before the native backend exists.
        Class<?> fixture;
        try { fixture = Class.forName("com.fifthtide.render.vulkan.VulkanBoatFixture"); }
        catch (ClassNotFoundException absent) {
            throw new AssertionError("Missing native Vulkan boat/HUD render path (no OpenGL context permitted)", absent);
        }
        fixture.getMethod("verify", Path.class).invoke(null, Path.of(args.length == 0
            ? "build/verification/vulkan/gpu" : args[0]));
    }
}
