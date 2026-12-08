package com.mariana.debug;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** One folder holding what a bug needs: the frame, its state, recent events, the save and the settings. */
public final class BugReport {
    public static final int EVENT_LINES = 2000;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private BugReport() {}

    /** Creates {@code root/<stamp>/} with everything but the frame, which {@link #attachCapture} adds after the frame is drawn. */
    public static Path open(Path root, LocalDateTime time, String note, Map<String, Object> facts,
                            Path events, Path save, Path settings) throws IOException {
        Files.createDirectories(root);
        String stamp = time.format(STAMP);
        Path dir = root.resolve(stamp);
        for (int n = 2; Files.exists(dir); n++) dir = root.resolve(stamp + "-" + n);
        Files.createDirectory(dir);
        int copied = 0;
        if (events != null && Files.isRegularFile(events)) {
            List<String> tail = tail(events, EVENT_LINES);
            Files.write(dir.resolve("events.jsonl"), tail);
            copied = tail.size();
        }
        copy(save, dir.resolve("save.properties"));
        copy(settings, dir.resolve("settings.properties"));
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("note", note == null ? "" : note.trim());
        report.put("time", time.toString());
        report.put("build", DebugEvidence.buildIdentity());
        report.put("eventLines", copied);
        report.put("hasSave", Files.exists(dir.resolve("save.properties")));
        report.put("hasSettings", Files.exists(dir.resolve("settings.properties")));
        if (facts != null) report.putAll(facts);
        Files.writeString(dir.resolve("report.json"), DebugEvidence.json(report));
        return dir.toAbsolutePath();
    }

    /** Copies a capture's frame and same-frame state into the report. */
    public static void attachCapture(Path report, Path capture) throws IOException {
        copy(capture.resolve("frame.png"), report.resolve("frame.png"));
        copy(capture.resolve("state.json"), report.resolve("state.json"));
    }

    static List<String> tail(Path file, int count) throws IOException {
        ArrayDeque<String> tail = new ArrayDeque<>();
        try (var lines = Files.newBufferedReader(file)) {
            for (String line; (line = lines.readLine()) != null; ) {
                tail.addLast(line);
                if (tail.size() > count) tail.removeFirst();
            }
        }
        return List.copyOf(tail);
    }

    private static void copy(Path from, Path to) throws IOException {
        if (from != null && Files.isRegularFile(from)) Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
    }
}
