package com.mariana.model;

/** A gust displaces a tool onto a reachable deck position until the player retrieves it. */
public final class WindHazard extends Hazard {
    private float warning = 4.5f;
    private final Tool tool;
    private boolean displaced;
    private float recovery;

    WindHazard(int id, float x, float z) { this(id,x,z,Tool.ROD); }
    WindHazard(int id, float x, float z, Tool tool) {
        super(id, Type.WIND, x, z);this.tool=java.util.Objects.requireNonNull(tool);
    }
    public Tool tool() { return tool; }
    public static String displacementMessage(Tool tool) {
        return "The wind blew your equipment! Recover your "+tool.label()+".";
    }
    public boolean displaced() { return displaced; }
    @Override public float severity() { return displaced ? 1f : Math.max(0f, 1f - warning / 4.5f); }
    @Override public float progress() { return recovery; }
    @Override public float timeRemaining() { return displaced ? -1f : Math.max(0f, warning); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        if (displaced) return;
        warning -= dt;
        if (warning <= 0f) {
            displaced = true;
            context.fisherman.displaceTool(tool);
            context.announce(displacementMessage(tool));
        }
    }

    void recover(float dt, HazardContext context) {
        if (!displaced) return;
        recovery = Math.min(1f, recovery + dt / 1.6f);
        if (recovery >= 1f) {
            context.fisherman.recoverTool(tool);
            context.announce("Your "+tool.label()+" is recovered and ready to use.");
            resolve();
        }
    }
}
