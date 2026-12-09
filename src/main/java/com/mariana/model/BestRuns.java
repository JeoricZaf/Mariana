package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

/**
 * Best runs: the ten best Endless runs for each difficulty, kept in their own file apart from the
 * campaign Checkpoint. Runs on Today's sea are ranked against others on the same sea only.
 * A run ranks by Days completed, then PHP earned (before bills), then fish landed; on a full tie the
 * older run keeps its place.
 */
public final class BestRuns {
    public static final int KEPT = 10;
    /** Today's sea lists older than this many days are dropped, so the file stays small. */
    static final int SEA_DAYS_KEPT = 7;

    /** One finished run. {@code sea} is the date of Today's sea it was played on, or null for any sea. */
    public record Run(EndlessDifficulty difficulty, LocalDate date, LocalDate sea, int days, int earned, int fish) {
        public Run {
            Objects.requireNonNull(difficulty, "difficulty");
            Objects.requireNonNull(date, "date");
            if (days < 0 || earned < 0 || fish < 0) throw new IllegalArgumentException("Negative run result");
        }
        boolean sameList(EndlessDifficulty d, LocalDate s) { return difficulty == d && Objects.equals(sea, s); }
    }

    public static final Comparator<Run> RANK = Comparator.comparingInt(Run::days).reversed()
        .thenComparing(Comparator.comparingInt(Run::earned).reversed())
        .thenComparing(Comparator.comparingInt(Run::fish).reversed())
        .thenComparing(Run::date);

    private final List<Run> runs = new ArrayList<>();

    /** The ranked list for this difficulty on any sea ({@code sea == null}) or on that date's Today's sea. */
    public List<Run> top(EndlessDifficulty difficulty, LocalDate sea) {
        return runs.stream().filter(r -> r.sameList(difficulty, sea)).sorted(RANK).limit(KEPT).toList();
    }

    public Run best(EndlessDifficulty difficulty, LocalDate sea) {
        List<Run> list = top(difficulty, sea);
        return list.isEmpty() ? null : list.get(0);
    }

    /** Adds a finished run. Returns its place (1 to {@link #KEPT}) or 0 when it did not make the list. */
    public int record(Run run) {
        Objects.requireNonNull(run, "run");
        runs.add(run);
        prune(run.date());
        List<Run> list = top(run.difficulty(), run.sea());
        for (int i = 0; i < list.size(); i++) if (list.get(i) == run) return i + 1;
        return 0;
    }

    private void prune(LocalDate today) {
        List<Run> kept = new ArrayList<>();
        for (Run run : runs) {
            if (run.sea() != null && run.sea().isBefore(today.minusDays(SEA_DAYS_KEPT))) continue;
            if (top(run.difficulty(), run.sea()).contains(run)) kept.add(run);
        }
        runs.clear();
        runs.addAll(kept);
    }

    public List<Run> all() { return List.copyOf(runs); }

    /** Reads the Best runs file. A missing or damaged file gives an empty list rather than an error. */
    public static BestRuns load(Path path) {
        BestRuns best = new BestRuns();
        if (path == null || !Files.isRegularFile(path)) return best;
        Properties data = new Properties();
        try (InputStream in = Files.newInputStream(path)) { data.load(in); } catch (IOException e) { return best; }
        int count;
        try { count = Integer.parseInt(data.getProperty("runs", "0")); } catch (NumberFormatException e) { return best; }
        for (int i = 0; i < Math.min(count, 1000); i++) {
            String line = data.getProperty("run." + i);
            if (line == null) continue;
            try { best.runs.add(decode(line)); } catch (IllegalArgumentException | DateTimeParseException e) { /* skip one damaged run */ }
        }
        if (!best.runs.isEmpty()) best.prune(best.runs.stream().map(Run::date).max(LocalDate::compareTo).orElseThrow());
        return best;
    }

    public void save(Path path) throws IOException {
        Properties data = new Properties();
        data.setProperty("runs", Integer.toString(runs.size()));
        for (int i = 0; i < runs.size(); i++) data.setProperty("run." + i, encode(runs.get(i)));
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(temp)) { data.store(out, "Mariana Endless best runs"); }
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String encode(Run run) {
        return run.difficulty().name() + ":" + run.date() + ":" + (run.sea() == null ? "any" : run.sea().toString())
            + ":" + run.days() + ":" + run.earned() + ":" + run.fish();
    }

    private static Run decode(String line) {
        String[] part = line.split(":");
        if (part.length != 6) throw new IllegalArgumentException("Damaged run");
        try {
            return new Run(EndlessDifficulty.valueOf(part[0]), LocalDate.parse(part[1]),
                part[2].equals("any") ? null : LocalDate.parse(part[2]),
                Integer.parseInt(part[3]), Integer.parseInt(part[4]), Integer.parseInt(part[5]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Damaged run", e);
        }
    }

    /** "1st", "2nd", "3rd", "4th" ... */
    public static String place(int rank) {
        if (rank % 100 >= 11 && rank % 100 <= 13) return rank + "th";
        return rank + switch (rank % 10) { case 1 -> "st"; case 2 -> "nd"; case 3 -> "rd"; default -> "th"; };
    }
}
