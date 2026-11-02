package com.fifthtide;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.fifthtide.debug.DebugOptions;
import com.fifthtide.debug.DebugScript;
import java.nio.file.Files;
import com.fifthtide.model.GameSettings;
import com.fifthtide.model.SettingsStore;
import com.fifthtide.render.TextureSettings;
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
            Path preferences=options.settings();
            if(preferences==null)preferences=(options.debug()?run:options.smoke()?options.captures():options.save().getParent()).resolve("settings.properties");
            SettingsStore store=new SettingsStore(preferences);
            GameSettings settings=store.load();
            boolean isolated=options.smoke()||options.debug();
            if(isolated&&options.settings()==null)settings=new GameSettings();
            TextureSettings.quality(settings.get(GameSettings.Key.TEXTURES));
            Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
            config.setTitle("FIFTH TIDE | A fisherman's five-day story");
            var desktop=Lwjgl3ApplicationConfiguration.getDisplayMode();
            int windowWidth=options.sizeOverride()?options.width():settings.display().fullscreen()?settings.display().windowWidth():settings.display().width();
            int windowHeight=options.sizeOverride()?options.height():settings.display().fullscreen()?settings.display().windowHeight():settings.display().height();
            config.setWindowedMode(Math.max(960,Math.min(desktop.width,windowWidth)),Math.max(540,Math.min(desktop.height,windowHeight)));
            if(!isolated&&!options.sizeOverride()&&settings.display().fullscreen()) {
                var monitors=Lwjgl3ApplicationConfiguration.getMonitors();
                var monitor=monitors[Math.min(monitors.length-1,settings.display().monitor())];
                var selected=settings.display();
                var mode=java.util.Arrays.stream(Lwjgl3ApplicationConfiguration.getDisplayModes(monitor)).filter(m->m.width==selected.width()&&m.height==selected.height()&&(selected.hz()==0||m.refreshRate==selected.hz())).findFirst().orElse(Lwjgl3ApplicationConfiguration.getDisplayMode(monitor));
                config.setFullscreenMode(mode);
            }
            config.setWindowSizeLimits(960, 540, -1, -1);
            config.setResizable(true);
            config.useVsync(!options.smoke()&&settings.on(GameSettings.Key.VSYNC));
            config.setForegroundFPS(options.smoke() || script != null ? 0 : settings.get(GameSettings.Key.FPS));
            config.setIdleFPS(30);
            config.setBackBufferConfig(8, 8, 8, 8, 24, 8, options.smoke() ? 0 : settings.get(GameSettings.Key.MSAA));
            config.disableAudio(options.muted() || options.smoke());
            config.setInitialVisible(!options.smoke() && script == null);
            int requestedSamples=options.smoke()?0:settings.get(GameSettings.Key.MSAA);
            while(true) {
                try {
                    new Lwjgl3Application(new FifthTideGame(options.save(), options.debug()?run:options.captures(),
                            options.smoke(),options.muted()||options.smoke(),options.debug(),script,store,settings),config);
                    break;
                } catch(com.badlogic.gdx.utils.GdxRuntimeException failure) {
                    // Retry only failures before a window/context was created, never gameplay failures.
                    if(requestedSamples==0||failure.getMessage()==null||!failure.getMessage().contains("Couldn't create window"))throw failure;
                    requestedSamples=requestedSamples>=8?4:requestedSamples>=4?2:0;
                    System.err.println("Window samples unavailable; retrying with "+requestedSamples+"x MSAA.");
                    config.setBackBufferConfig(8,8,8,8,24,8,requestedSamples);
                }
            }
        } catch (Exception e) {
            System.err.println("Usage error: " + e.getMessage());
            System.exit(1);
        }
    }
}
