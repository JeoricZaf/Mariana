package com.mariana;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import com.mariana.debug.DebugOptions;
import com.mariana.debug.DebugScript;
import java.nio.file.Files;
import com.mariana.model.GameSettings;
import com.mariana.model.SettingsStore;
import com.mariana.render.TextureSettings;
import java.nio.file.Path;

public final class DesktopLauncher {
    public static void main(String[] args) {
        java.io.PrintStream glOutput=null;
        try {
            if (java.util.Arrays.equals(args,new String[]{"--agent-help"})) { System.out.println(com.mariana.debug.AgentSession.help()); return; }
            DebugOptions options = DebugOptions.parse(args);
            DebugScript script = options.script() == null ? null : DebugScript.parse(options.script());
            if(script!=null&&script.agentInput())throw new IllegalArgumentException("Input recordings replay under --agent: use tools/agent.py replay");
            Path run = null;
            if (options.debug() || options.agent() || options.cheats()) {
                Path root = (options.agent()?Path.of("build", "verification", "agent"):Path.of("build", "verification", "developer-mode", "runtime")).toAbsolutePath().normalize();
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
            if(options.agent()) {System.out.println("AGENT_PID "+ProcessHandle.current().pid());System.out.println("AGENT_RUN "+run); }
            Path preferences=options.agent()?run.resolve("settings.properties"):options.settings();
            if(preferences==null)preferences=(options.debug()?run:options.smoke()?options.captures():options.save().getParent()).resolve("settings.properties");
            SettingsStore store=new SettingsStore(preferences);
            GameSettings settings=store.load();
            boolean isolated=options.smoke()||options.debug()||options.agent();
            if(isolated&&options.settings()==null)settings=new GameSettings();
            TextureSettings.quality(settings.get(GameSettings.Key.TEXTURES));
            Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
            config.setTitle("MARIANA | A fisherman's five-day story");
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
            config.setForegroundFPS(options.smoke() || script != null || options.agent() ? 0 : settings.get(GameSettings.Key.FPS));
            config.setIdleFPS(30);
            config.setBackBufferConfig(8, 8, 8, 8, 24, 8, options.smoke() ? 0 : settings.get(GameSettings.Key.MSAA));
            config.disableAudio(options.muted() || options.smoke());
            config.setInitialVisible(!options.smoke() && script == null && !options.agent());
            if(options.agent()) { config.useVsync(false); config.setPauseWhenLostFocus(false); glOutput=com.mariana.debug.FlightRecorder.openGlLog(run.resolve("gl.log")); config.enableGLDebugOutput(true,glOutput); }
            int requestedSamples=options.smoke()?0:settings.get(GameSettings.Key.MSAA);
            while(true) {
                try {
                    MarianaGame game = new MarianaGame((options.agent()||options.debug())?run.resolve("save.properties"):options.save(), options.debug()||options.agent()||options.cheats()?run:options.captures(),
                        options.smoke(),options.muted()||options.smoke(),options.debug()||options.agent(),script,store,settings)
                        .agent(options.agent()).cheats(options.cheats()).loadingScreens(!isolated && script == null);
                    config.setWindowListener(new Lwjgl3WindowAdapter() {
                        @Override public boolean closeRequested() { return game.windowCloseRequested(); }
                    });
                    new Lwjgl3Application(game,config);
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
        } finally {if(glOutput!=null)glOutput.close();}
    }
}
