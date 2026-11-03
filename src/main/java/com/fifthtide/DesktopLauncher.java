package com.fifthtide;

import com.fifthtide.debug.DebugOptions;
import com.fifthtide.platform.VulkanGameHost;

/** Desktop entry point. Vulkan owns the window and all graphics. */
public final class DesktopLauncher {
    public static void main(String[] args) {
        try {
            RendererOption.parse(args);
            VulkanGameHost.launch(DebugOptions.parse(RendererOption.gameArguments(args)));
        } catch (Exception e) {
            System.err.println("Launch error: " + e.getMessage());
            System.exit(1);
        }
    }
}
