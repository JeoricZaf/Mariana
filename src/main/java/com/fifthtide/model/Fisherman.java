package com.fifthtide.model;

import java.util.EnumSet;

/** Encapsulated interaction context and heat status. There is no general health meter. */
public final class Fisherman {
    private float x;
    private float z = .4f;
    private boolean inShade;
    private final EnumSet<Tool> displacedTools = EnumSet.noneOf(Tool.class);
    private final HeatStatus heat = new HeatStatus();

    public float x() { return x; }
    public float z() { return z; }
    public boolean inShade() { return inShade; }
    public boolean gearAvailable() { return toolAvailable(Tool.ROD); }
    public boolean toolAvailable(Tool tool) { return !displacedTools.contains(tool); }
    public HeatStatus heatStatus() { return heat; }

    void setPosition(float x, float z, boolean inShade) {
        if (!Float.isFinite(x) || !Float.isFinite(z)) return;
        this.x = x; this.z = z; this.inShade = inShade;
    }
    void displaceGear() { displaceTool(Tool.ROD); }
    void displaceTool(Tool tool) { displacedTools.add(tool); }
    void recoverGear() { recoverTool(Tool.ROD); }
    void recoverTool(Tool tool) { displacedTools.remove(tool); }
    void reset() { x = 0f; z = .4f; inShade = false; displacedTools.clear(); heat.reset(); }
}
