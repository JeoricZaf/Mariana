package com.fifthtide.debug;

import java.util.ArrayDeque;
import java.util.List;

/** Bounded CPU wall-time and GLFW virtual cursor observations. */
public final class DebugTelemetry {
    public record Input(long timestampNanos, double x, double y, double rawDx, double rawDy,
                        double appliedDx, double appliedDy, boolean captured) {}
    private final ArrayDeque<Input> inputs = new ArrayDeque<>();
    private final ArrayDeque<Double> frames = new ArrayDeque<>();
    private boolean enabled, hasPosition, lastCaptured;
    private double previousX, previousY;
    public boolean enabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; hasPosition = false; }
    public void toggle() { setEnabled(!enabled); }
    public void captureChanged() { hasPosition = false; }
    public void recordInput(long timestampNanos, double x, double y, double appliedDx, double appliedDy, boolean captured) {
        if (!enabled) return;
        boolean valid = Double.isFinite(x) && Double.isFinite(y);
        boolean ready = valid && hasPosition && captured && lastCaptured;
        add(inputs, new Input(timestampNanos, x, y, ready ? x - previousX : 0, ready ? y - previousY : 0, appliedDx, appliedDy, captured));
        previousX = x; previousY = y; hasPosition = valid; lastCaptured = captured;
    }
    public void recordFrame(double milliseconds) { if (Double.isFinite(milliseconds) && milliseconds >= 0) add(frames, milliseconds); }
    public List<Input> inputs() { return List.copyOf(inputs); }
    public List<Double> frames() { return List.copyOf(frames); }
    public String timingKind() { return "CPU wall time"; }
    public double currentMs() { return frames.isEmpty() ? 0 : frames.getLast(); }
    public double averageMs() { return frames.stream().mapToDouble(Double::doubleValue).average().orElse(0); }
    public double maxMs() { return frames.stream().mapToDouble(Double::doubleValue).max().orElse(0); }
    private static <T> void add(ArrayDeque<T> queue, T value) { if (queue.size() == 120) queue.removeFirst(); queue.addLast(value); }
}
