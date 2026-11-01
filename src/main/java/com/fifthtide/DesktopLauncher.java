package com.fifthtide;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.fifthtide.debug.DebugOptions;
import com.fifthtide.debug.DebugScript;
import java.nio.file.Files;
import java.nio.file.Path;

/** Desktop entry point. Java remains the actual game runtime. */
public final class DesktopLauncher {
    public static void main(String[] args) {
        try {
            DebugOptions options = DebugOptions.parse(args);
            DebugScript script = options.script() == null ? null : DebugScript.parse(options.script());
            Path run = null;
            if (options.debug()) {
                Path root = Path.of("build", "verification", "developer-mode", "runtime").toAbsolutePath().normalize();
                Path part = root.getRoot();
                for (Path component : root) {
                    part = part.resolve(component);
                    if (Files.isSymbolicLink(part) || (Files.exists(part) && !part.toRealPath().equals(part)))
                        throw new IllegalArgumentException("Debug output directory must not contain symlinks");
                    if (!Files.exists(part)) Files.createDirectory(part);
                }
                if (!root.toRealPath().equals(root)) throw new IllegalArgumentException("Debug output directory must not contain symlinks");
                run = Files.createTempDirectory(root, "run-");
            }
            Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
            config.setTitle("FIFTH TIDE | A fisherman's five-day story");
            config.setWindowedMode(options.width(), options.height());
            config.setWindowSizeLimits(960, 540, -1, -1);
            config.setResizable(true);
            config.useVsync(!options.smoke());
            config.setForegroundFPS(options.smoke() || script != null ? 0 : 60);
            config.setIdleFPS(30);
            config.setBackBufferConfig(8, 8, 8, 8, 24, 8, options.smoke() ? 0 : 4);
            config.disableAudio(options.muted() || options.smoke());
            config.setInitialVisible(!options.smoke() && script == null);
            new Lwjgl3Application(new FifthTideGame(options.save(), options.debug() ? run : options.captures(),
                    options.smoke(), options.muted() || options.smoke(), options.debug(), script), config);
        } catch (Exception e) {
            System.err.println("Usage error: " + e.getMessage());
            System.exit(1);
        }
    }
}
