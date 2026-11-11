package com.fifthtide.debug;

import java.nio.file.Path;

/** Validated launch arguments, independent of the graphics backend. */
public record DebugOptions(boolean smoke, boolean muted, Path captures, Path save,
                           int width, int height, boolean debug, Path script, Path settings, boolean sizeOverride, boolean agent) {
    public static DebugOptions parse(String[] args) {
        boolean smoke = false, muted = false, debug = false, captureOverride = false, saveOverride = false, agent = false;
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
        if (agent && (debug || smoke || captureOverride || saveOverride || settings != null || script != null))
            throw new IllegalArgumentException("--agent locks save, settings and output; cannot combine with debug/smoke/path overrides");
        if (script != null && !debug) throw new IllegalArgumentException("--debug-script requires --debug");
        if (debug && (smoke || captureOverride || saveOverride))
            throw new IllegalArgumentException("--debug cannot be combined with --smoke, --screenshots or --save-dir");
        if (smoke) save = captures.resolve("smoke-save.properties");
        return new DebugOptions(smoke, muted, captures, save, width, height, debug, script, settings, sizeOverride, agent);
    }
}
