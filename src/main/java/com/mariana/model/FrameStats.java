package com.mariana.model;

/** Frame intervals covering up to three seconds, bounded even with an uncapped frame rate. */
public final class FrameStats {
    private final float[] seconds = new float[2048];
    private int first, size;
    private double elapsed;
    private float shortest, longest;

    public void clear() {
        size = 0;
        elapsed = 0;
    }

    public void record(float duration) {
        if (!(duration > 0) || !Float.isFinite(duration)) return;
        while (size > 0 && (size == seconds.length || elapsed + duration > 3)) {
            elapsed -= seconds[first];
            first = (first + 1) % seconds.length;
            size--;
        }
        if (size == 0) elapsed = 0;
        seconds[(first + size) % seconds.length] = duration;
        size++;
        elapsed += duration;
        shortest = longest = duration;
        for (int i = 0; i < size - 1; i++) {
            float sample = interval(i);
            shortest = Math.min(shortest, sample);
            longest = Math.max(longest, sample);
        }
    }

    private float interval(int index) { return seconds[(first + index) % seconds.length]; }
    public int size() { return size; }
    public float fpsAt(int index) { return 1 / interval(index); }
    public float currentFps() { return size == 0 ? 0 : fpsAt(size - 1); }
    public float averageFps() { return size == 0 ? 0 : (float)(size / elapsed); }
    public float maxFps() { return size == 0 ? 0 : 1 / shortest; }
    public float minFps() { return size == 0 ? 0 : 1 / longest; }
    public float frameMsAt(int index) { return interval(index) * 1000; }
    public float frameMs() { return size == 0 ? 0 : frameMsAt(size - 1); }
    public float averageMs() { return size == 0 ? 0 : (float)(elapsed * 1000 / size); }
    public float minMs() { return size == 0 ? 0 : shortest * 1000; }
    public float maxMs() { return size == 0 ? 0 : longest * 1000; }
}
