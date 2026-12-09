package com.mariana.model;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/** Best runs rank and persist apart from the Checkpoint; Today's sea is the same sea for everyone that date. */
public final class BestRunsChecks {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

    public static void verify() throws Exception {
        ranking();
        listsAreSeparate();
        persistence();
        todaysSea();
        finishedRun();
    }

    private static BestRuns.Run run(int days, int earned, int fish, LocalDate date) {
        return new BestRuns.Run(EndlessDifficulty.MEDIUM, date, null, days, earned, fish);
    }

    private static void ranking() {
        BestRuns best = new BestRuns();
        check(best.record(run(2, 900, 30, DAY)) == 1, "The first run is the best");
        check(best.record(run(3, 100, 5, DAY)) == 1, "More Days beats more PHP");
        check(best.record(run(2, 900, 31, DAY)) == 2, "Fish landed breaks a PHP tie");
        check(best.record(run(2, 900, 31, DAY.plusDays(1))) == 3, "On a full tie the older run keeps its place");
        check(best.record(run(2, 950, 0, DAY)) == 2, "PHP earned breaks a Days tie");
        for (int i = 0; i < 20; i++) best.record(run(5, i, 0, DAY));
        List<BestRuns.Run> top = best.top(EndlessDifficulty.MEDIUM, null);
        check(top.size() == BestRuns.KEPT && top.get(0).earned() == 19 && top.get(9).earned() == 10, "Only the ten best are kept");
        check(best.record(run(0, 0, 0, DAY)) == 0 && best.all().size() == BestRuns.KEPT, "A run off the list is not kept");
        check(BestRuns.place(1).equals("1st") && BestRuns.place(2).equals("2nd") && BestRuns.place(3).equals("3rd")
            && BestRuns.place(4).equals("4th") && BestRuns.place(11).equals("11th") && BestRuns.place(22).equals("22nd"), "Places read naturally");
    }

    private static void listsAreSeparate() {
        BestRuns best = new BestRuns();
        best.record(new BestRuns.Run(EndlessDifficulty.EASY, DAY, null, 9, 9000, 90));
        check(best.record(new BestRuns.Run(EndlessDifficulty.HARD, DAY, null, 1, 10, 1)) == 1, "Each difficulty has its own list");
        check(best.record(new BestRuns.Run(EndlessDifficulty.HARD, DAY, DAY, 0, 0, 0)) == 1, "Today's sea has its own list");
        check(best.top(EndlessDifficulty.HARD, null).size() == 1 && best.top(EndlessDifficulty.HARD, DAY).size() == 1
            && best.top(EndlessDifficulty.HARD, DAY.minusDays(1)).isEmpty(), "Another date's sea is another list");
        best.record(new BestRuns.Run(EndlessDifficulty.HARD, DAY.plusDays(30), DAY.plusDays(30), 1, 1, 1));
        check(best.top(EndlessDifficulty.HARD, DAY).isEmpty() && best.top(EndlessDifficulty.EASY, null).size() == 1,
            "Old Today's sea lists are dropped; any-sea lists stay");
    }

    private static void persistence() throws Exception {
        Path folder = Files.createTempDirectory("mariana-best-runs-");
        Path file = folder.resolve("best-runs.properties");
        try {
            check(BestRuns.load(file).all().isEmpty(), "No file means no runs yet");
            BestRuns best = new BestRuns();
            best.record(run(4, 1234, 56, DAY));
            best.record(new BestRuns.Run(EndlessDifficulty.HARD, DAY, DAY, 2, 300, 9));
            best.save(file);
            BestRuns again = BestRuns.load(file);
            check(again.all().size() == 2 && again.top(EndlessDifficulty.MEDIUM, null).equals(best.top(EndlessDifficulty.MEDIUM, null))
                && again.top(EndlessDifficulty.HARD, DAY).equals(best.top(EndlessDifficulty.HARD, DAY)), "Best runs survive a reload");
            Files.writeString(file, Files.readString(file) + "\nrun.1=HARD:garbage\n");
            check(BestRuns.load(file).all().size() == 1, "A damaged run is skipped, the rest still load");
            Files.writeString(file, "runs=banana");
            check(BestRuns.load(file).all().isEmpty(), "A damaged file loads as empty instead of failing");
            check(!Files.exists(folder.resolve("save.properties")), "Best runs never touch the Checkpoint");
        } finally {
            try (var list = Files.list(folder)) { for (Path p : list.toList()) Files.deleteIfExists(p); }
            Files.deleteIfExists(folder);
        }
    }

    private static void todaysSea() {
        check(TodaysSea.seed(DAY) == TodaysSea.seed(LocalDate.of(2026, 12, 10)), "One date, one sea");
        check(TodaysSea.seed(DAY) != TodaysSea.seed(DAY.plusDays(1)), "The next date is a new sea");
        GameSession a = GameSession.startTodaysSea(DAY, EndlessDifficulty.MEDIUM);
        GameSession b = GameSession.startTodaysSea(DAY, EndlessDifficulty.MEDIUM);
        check(a.todaysSea().equals(DAY) && a.endlessMode(), "Today's sea is an Endless run");
        check(a.fish().equals(b.fish()), "Everyone on Today's sea starts with the same fish");
        for (int i = 0; i < 400; i++) { a.tick(.05f, 0, .4f, true); b.tick(.05f, 0, .4f, true); }
        check(a.fish().equals(b.fish()) && a.hazards().size() == b.hazards().size(), "The same sea plays out the same way");
        check(GameSession.startEndless(1, EndlessDifficulty.MEDIUM).todaysSea() == null, "An ordinary Endless run is on any sea");
    }

    private static void finishedRun() {
        GameSession game = GameSession.startTodaysSea(DAY, EndlessDifficulty.HARD);
        boolean refused = false;
        try { game.endlessRun(DAY); } catch (IllegalStateException e) { refused = true; }
        check(refused, "A run at sea has no result yet");
        check(game.endEndlessRun(), "The run can end");
        BestRuns.Run run = game.endlessRun(DAY);
        check(run.difficulty() == EndlessDifficulty.HARD && DAY.equals(run.sea()) && run.days() == 0 && run.fish() == 0,
            "The finished run carries its difficulty, sea and result");
    }
}
