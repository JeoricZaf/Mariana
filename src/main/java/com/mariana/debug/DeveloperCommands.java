package com.mariana.debug;

import java.util.*;
import java.util.function.BiFunction;

/** Shared game-thread commands; transport and console both use this table. */
public final class DeveloperCommands {
    public static final Map<String,String> HELP=new TreeMap<>(Map.ofEntries(
        Map.entry("help","List shared game-thread commands; agent.py help also lists client helpers"),
        Map.entry("step","Advance 1..600 exact fixed simulation frames while paused"),
        Map.entry("state","Read current model, camera, selection and evidence state"),
        Map.entry("status","Read current state"),
        Map.entry("capture","Capture frame and same-frame state; agent: crop=<target-id> zoom=1..8"),
        Map.entry("inspect","Read session.field or a target id (selection for selected object)"),
        Map.entry("report","Bug report: report [note]; frame, state, last 2000 events, save and settings into build/reports/<time>/ (agent: run/reports); Shift+F9 in playtests"),
        Map.entry("events","Read latest 1..1000 recorded events; default 100; type=<name> keeps one type (sound, phase, command, ...)"),
        Map.entry("ui","Read current HUD text, buttons and enabled state"),
        Map.entry("anchors","List meaningful world and UI screen anchors (same as targets)"),
        Map.entry("press","Agent virtual input: key or MOUSE_LEFT for one step"),
        Map.entry("hold","Agent virtual input: hold key across steps"),
        Map.entry("release","Agent virtual input: release key"),
        Map.entry("look","Agent virtual input: dx dy pixels on next step"),
        Map.entry("click","Agent virtual input: button label; then step"),
        Map.entry("scroll","Agent virtual input: signed wheel notches; then step"),
        Map.entry("goto","Setup: goto practice:1..5 | homecoming:shot-1..5 | shop [day=1..5] (practice); debug story: morning day=1..5 (title Day select entry, replaces the story save, stops on the morning card) | sea day=1..5 (Morning skipped) | ashore day=1..4 (that day fished too); earlier days a fair run"),
        Map.entry("aim_at","Macro: aim_at <target-id>; normal body aim, detached camera must be off"),
        Map.entry("walk_to","Macro: walk_to x z [maxSteps=600]; measured deck collision and normal movement"),
        Map.entry("wait_until","Macro: wait_until session.field=value [maxSteps=600]"),
        Map.entry("console","Console: console open|close|exec <command>"),
        Map.entry("pause","Observation: pause on|off"), Map.entry("speed","Observation: speed .05..1; fixed steps stay exact"),
        Map.entry("freecam","Camera: freecam on|off; WASD, Space/Ctrl vertical, Shift fast, mouse look"),
        Map.entry("camera","Camera: camera position x y z | move dx dy dz | look yaw pitch | speed 0.1..100"),
        Map.entry("overlay","Sight: overlay spatial|water|fishing|interaction|collision|regions|ui on|off"),
        Map.entry("cel-shading","Render: cel-shading on|off"),
        Map.entry("targets","Sight: targets [id-prefix]; visible village sample or up to32 manifest matches; select/inspect full id"),Map.entry("select","Sight: select <id>|none|pick (crosshair; village bounds ray)"),
        Map.entry("scenario","Setup: scenario calm|rough|fishing|practice:1..5; replaces isolated session"),
        Map.entry("reset","Setup: repeat seeded recipe, or reload saved sandbox campaign checkpoint"),Map.entry("spawn","Setup: spawn leak|wave|shark|heatwave|typhoon|bird (normal eligibility/caps)"),
        Map.entry("skip","Setup: skip fishing (end the day now with the actual catch; same as before) | skip day (alias: skip fishing force) bypasses the Story catch goal and Day 4 strange fish that block Finish Day (M), skipping the Morning first if needed, then settles the actual catch and rides home")));
    /** What a {@code skip} command ends. */
    public enum Skip { FISHING, DAY }
    /** Parses the argument of {@code skip}: {@code fishing}, {@code day} or {@code fishing force}. */
    public static Skip skip(String argument) {
        String value=argument==null?"":argument.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+"," ");
        return switch(value) {
            case "fishing" -> Skip.FISHING;
            case "day", "fishing force" -> Skip.DAY;
            default -> throw new IllegalArgumentException("skip fishing | skip day (alias: skip fishing force)");
        };
    }
    private final BiFunction<String,String,Object> handler;
    private final ArrayDeque<String> recent=new ArrayDeque<>();
    public DeveloperCommands(BiFunction<String,String,Object> handler) { this.handler=handler; }

    public Object execute(String action,String argument) {
        if(action==null||argument==null)throw new IllegalArgumentException("Command and argument are required");
        if(!HELP.containsKey(action))throw new IllegalArgumentException("Unknown command: "+action+"; use help");
        if(argument.length()>512)throw new IllegalArgumentException("Argument exceeds 512 characters");
        Object result=handler.apply(action,argument.trim());
        recent.addLast(action+(argument.isBlank()?"":" "+argument));
        if(recent.size()>20)recent.removeFirst();
        return result;
    }

    public List<String> recent() { return List.copyOf(recent); }

    public static boolean toggle(String value) {
        if(value.equals("on"))return true;
        if(value.equals("off"))return false;
        throw new IllegalArgumentException("Expected on or off");
    }

    public static float number(String value,float min,float max) {
        float n=Float.parseFloat(value);
        if(!Float.isFinite(n)||n<min||n>max)
            throw new IllegalArgumentException("Expected finite number "+min+".."+max);
        return n;
    }
}
