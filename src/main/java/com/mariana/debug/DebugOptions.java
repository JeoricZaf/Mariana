package com.mariana.debug;

import java.nio.file.Path;

public record DebugOptions(boolean smoke, boolean muted, Path captures, Path save,
                           int width, int height, boolean debug, Path script, Path settings, boolean sizeOverride, boolean agent, boolean cheats) {
    public static DebugOptions parse(String[] args) {
        boolean smoke = false, muted = false, debug = false, captureOverride = false, saveOverride = false, agent = false;
        boolean cheats=false;
        Path captures = Path.of("build", "screenshots");
        Path save = Path.of(System.getProperty("user.home"), ".fifth-tide", "save.properties");
        Path script = null, settings = null;
        boolean sizeOverride=false;
        int width = 1440, height = 810;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--smoke" -> smoke = true;
                case "--mute" -> muted = true;
                case "--debug" -> debug = true;
                case "--agent" -> agent = true;
                case "--cheats" -> cheats = true;
                case "--screenshots", "--save-dir", "--debug-script", "--size", "--settings-dir" -> {
                    if (++i == args.length || args[i].startsWith("--") || args[i].isBlank())
                        throw new IllegalArgumentException("Missing value for " + arg);
                    String value = args[i];
                    switch (arg) {
                        case "--screenshots" -> { captures = Path.of(value); captureOverride = true; }
                        case "--save-dir" -> { save = Path.of(value, "save.properties"); saveOverride = true; }
                        case "--debug-script" -> script = Path.of(value);
                        case "--settings-dir" -> settings = Path.of(value, "settings.properties");
                        case "--size" -> {
                            sizeOverride=true;
                            String[] parts = value.split("x", -1);
                            try {
                                if (parts.length != 2) throw new NumberFormatException();
                                width = Integer.parseInt(parts[0]); height = Integer.parseInt(parts[1]);
                                if (width <= 0 || height <= 0) throw new NumberFormatException();
                            } catch (NumberFormatException e) { throw new IllegalArgumentException("Invalid --size: " + value); }
                        }
                    }
                }
                default -> throw new IllegalArgumentException("Unknown argument: " + arg);
            }
        }
        if (agent && (cheats || debug || smoke || captureOverride || saveOverride || settings != null || script != null))
            throw new IllegalArgumentException("--agent locks save, settings and output; cannot combine with debug/smoke/path overrides");
        if (script != null && !debug) throw new IllegalArgumentException("--debug-script requires --debug");
        if (debug && (cheats || smoke || captureOverride || saveOverride || settings != null))
            throw new IllegalArgumentException("--debug locks save, settings and output; cannot combine with --smoke or path overrides");
        if (smoke) save = captures.resolve("smoke-save.properties");
        if(cheats) {
            if(smoke||captureOverride)throw new IllegalArgumentException("--cheats cannot combine with --smoke or --screenshots");
            if(!saveOverride)save=Path.of("build/playtest-save/save.properties");
            if(settings==null)settings=Path.of("build/playtest-settings/settings.properties");
            sandboxPath(save);sandboxPath(settings);
        }
        return new DebugOptions(smoke, muted, captures, save, width, height, debug, script, settings, sizeOverride, agent, cheats);
    }
    public static void sandboxPath(Path path) {
        Path absolute=path.toAbsolutePath().normalize(),root=Path.of("build").toAbsolutePath().normalize();
        if(!absolute.startsWith(root)||absolute.equals(root))throw new IllegalArgumentException("Developer saves and settings must stay under build/");
        Path part=absolute.getRoot();
        try {
            for(Path component:absolute) {
                part=part.resolve(component);
                if(java.nio.file.Files.isSymbolicLink(part)||(java.nio.file.Files.exists(part)&&!part.toRealPath().equals(part)))
                    throw new IllegalArgumentException("Developer paths must not contain symlinks");
            }
        } catch(java.io.IOException e) { throw new IllegalArgumentException("Could not validate developer path",e); }
    }
}
