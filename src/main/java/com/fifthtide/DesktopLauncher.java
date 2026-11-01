package com.fifthtide;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import java.nio.file.Path;

/** Desktop entry point. Java remains the actual game runtime. */
public final class DesktopLauncher {
    public static void main(String[] args) {
        boolean smoke = false, muted = false;
        Path captures = Path.of("build", "screenshots");
        Path save = Path.of(System.getProperty("user.home"), ".fifth-tide", "save.properties");
        int width = 1440, height = 810;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--smoke" -> smoke = true;
                case "--mute" -> muted = true;
                case "--screenshots" -> captures = Path.of(args[++i]);
                case "--save-dir" -> save = Path.of(args[++i], "save.properties");
                case "--size" -> {
                    String[] parts = args[++i].split("x");
                    width = Integer.parseInt(parts[0]); height = Integer.parseInt(parts[1]);
                }
                default -> System.err.println("Unknown argument: " + args[i]);
            }
        }
        if (smoke) save = captures.resolve("smoke-save.properties");
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("FIFTH TIDE | A fisherman's five-day story");
        config.setWindowedMode(width, height);
        config.setWindowSizeLimits(960, 540, -1, -1);
        config.setResizable(true);
        config.useVsync(!smoke);
        config.setForegroundFPS(smoke ? 0 : 60);
        config.setIdleFPS(30);
        config.setBackBufferConfig(8, 8, 8, 8, 24, 8, smoke ? 0 : 4);
        config.disableAudio(muted || smoke);
        config.setInitialVisible(!smoke);
        new Lwjgl3Application(new FifthTideGame(save, captures, smoke, muted || smoke), config);
    }
}
