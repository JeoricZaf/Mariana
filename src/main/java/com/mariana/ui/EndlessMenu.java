package com.mariana.ui;

import com.mariana.model.BestRuns;
import com.mariana.model.EndlessDifficulty;
import com.mariana.model.EndlessRunStats;
import com.mariana.model.Fish;
import com.mariana.model.GameSession.FailureCause;
import com.mariana.model.UpgradeId;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static com.mariana.ui.GameHud.*;

/** Front-end panels for an Endless run on cohesive harbor ledger sheets. */
public final class EndlessMenu {
    public record DifficultyResult(EndlessDifficulty difficulty, boolean todaysSea, boolean start, boolean back) {}

    public enum SummaryAction { NONE, NEW_RUN, MAIN_MENU, QUIT }

    private static final DateTimeFormatter SEA_DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter RUN_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private EndlessDifficulty selected = EndlessDifficulty.MEDIUM;
    private boolean todaysSea;
    private boolean showingBestRuns;

    /** Esc on the Best runs page returns to the difficulty choice; true when it did. */
    public boolean closeBestRuns() {
        boolean was = showingBestRuns;
        showingBestRuns = false;
        return was;
    }

    public boolean showingBestRuns() { return showingBestRuns; }

    public DifficultyResult drawDifficulty(GameHud h, boolean inputReady, BestRuns best, LocalDate today) {
        if (showingBestRuns) {
            if (drawBestRuns(h, inputReady, best, today)) { showingBestRuns = false; h.resetFocus(); }
            return new DifficultyResult(selected, todaysSea, false, false);
        }
        h.ledgerDialog(136, 62, 1008, 596, "Endless", "Fish, upgrade, and survive");

        h.text("bold", "Choose a difficulty", 180, 566, 17f, PAPER_SOFT);
        h.rect(180, 540, 920, 1.5f, PAPER_INK, .28f);

        LocalDate sea = todaysSea ? today : null;
        EndlessDifficulty[] modes = EndlessDifficulty.values();
        float startY = 452f;
        for (int i = 0; i < modes.length; i++) {
            EndlessDifficulty mode = modes[i];
            boolean active = selected == mode;
            float rowY = startY - i * 84f;
            if (h.paperSelectRow("Select " + mode.title(), 180, rowY, 920, 72, active, inputReady) && inputReady) {
                selected = mode;
            }
            h.text("bold", mode.title(), 216, rowY + 52, 20f, active ? PAPER_TEAL : PAPER_INK);
            h.text("body", description(mode), 216, rowY + 26, 15.5f, PAPER_SOFT);
            BestRuns.Run top = best.best(mode, sea);
            h.textRight("uibold", active ? "Selected" : "Choose", 1080, rowY + 52, 14f, active ? PAPER_TEAL : PAPER_FAINT);
            h.textRight("body", top == null ? "No runs yet" : "Best: " + days(top.days()) + ", PHP " + top.earned(),
                1080, rowY + 28, 14.5f, PAPER_SOFT);
        }

        float seaY = 196f;
        if (h.paperSelectRow("Today's sea", 180, seaY, 920, 72, todaysSea, inputReady) && inputReady) todaysSea = !todaysSea;
        h.text("bold", "Today's sea", 216, seaY + 52, 20f, todaysSea ? PAPER_TEAL : PAPER_INK);
        h.text("body", "The same sea for everyone on " + SEA_DATE.format(today) + ", with its own Best runs.", 216, seaY + 26, 15.5f, PAPER_SOFT);
        h.textRight("uibold", todaysSea ? "On" : "Off", 1080, seaY + 46, 14f, todaysSea ? PAPER_TEAL : PAPER_FAINT);

        // Docked bottom dark chrome bar
        h.paperMode(false);
        boolean back = h.chromeButton("Back", "Esc", 156, 70, 148, 32, inputReady, false);
        if (h.chromeButton("Best runs", "", 318, 70, 170, 32, inputReady, false) && inputReady) { showingBestRuns = true; h.resetFocus(); }
        boolean start = h.chromeButton("Start Endless", "Enter", 904, 70, 220, 32, inputReady, true);
        return new DifficultyResult(selected, todaysSea, start && inputReady, back && inputReady);
    }

    /** The ten best runs for the chosen difficulty and sea. Returns true when Back is pressed. */
    private boolean drawBestRuns(GameHud h, boolean inputReady, BestRuns best, LocalDate today) {
        LocalDate sea = todaysSea ? today : null;
        h.ledgerDialog(136, 62, 1008, 596, "Best runs",
            "Endless / " + selected.title() + " / " + (sea == null ? "Any sea" : "Today's sea, " + SEA_DATE.format(sea)));
        float[] columns = {216, 470, 690, 860, 1080};
        h.text("bold", "Place", columns[0], 566, 15f, PAPER_SOFT);
        h.textRight("bold", "Days", columns[1], 566, 15f, PAPER_SOFT);
        h.textRight("bold", "PHP earned", columns[2], 566, 15f, PAPER_SOFT);
        h.textRight("bold", "Fish", columns[3], 566, 15f, PAPER_SOFT);
        h.textRight("bold", "Date", columns[4], 566, 15f, PAPER_SOFT);
        h.rect(180, 540, 920, 1.5f, PAPER_INK, .28f);
        List<BestRuns.Run> runs = best.top(selected, sea);
        if (runs.isEmpty()) h.text("body", "No runs yet. Finish a run to set the first.", columns[0], 500, 16f, PAPER_SOFT);
        for (int i = 0; i < runs.size(); i++) {
            BestRuns.Run run = runs.get(i);
            float y = 504 - i * 38f;
            var ink = i == 0 ? PAPER_TEAL : PAPER_INK;
            h.text("uibold", BestRuns.place(i + 1), columns[0], y, 16f, ink);
            h.textRight("uibold", Integer.toString(run.days()), columns[1], y, 16f, ink);
            h.textRight("uibold", "PHP " + run.earned(), columns[2], y, 16f, ink);
            h.textRight("uibold", Integer.toString(run.fish()), columns[3], y, 16f, ink);
            h.textRight("body", RUN_DATE.format(run.date()), columns[4], y, 15f, PAPER_SOFT);
            h.rect(180, y - 14, 920, 1f, PAPER_INK, .12f);
        }
        h.paperMode(false);
        return h.chromeButton("Back", "Esc", 156, 70, 148, 32, inputReady, false) && inputReady;
    }

    private static String days(int days) { return days + (days == 1 ? " Day" : " Days"); }

    /** Draws a run recap on a two-column harbor ledger sheet. */
    public SummaryAction drawSummary(GameHud h, EndlessRunStats.Snapshot s, int balance, EndlessDifficulty difficulty,
                                     FailureCause failure, boolean todaysSea, int place, boolean inputReady) {
        String title = failure == null ? "Run ended" : "Lost at sea";
        String sub = "Endless / " + difficulty.title() + (todaysSea ? " / Today's sea" : "")
            + (failure == null ? "" : " / " + failureLabel(failure))
            + (place > 0 ? " / " + BestRuns.place(place) + " best run" : "");
        h.ledgerShell(title, sub, "Final balance", "PHP " + balance, true);

        // Top 4 harbor metric plates
        float mx = 86f, mw = 264f, gap = 18f;
        h.statusMetric("Fish landed", Integer.toString(s.totalFish()), mx, 542f, mw);
        h.statusMetric("Money earned", "PHP " + s.moneyEarned(), mx + (mw + gap), 542f, mw);
        h.statusMetric("Disasters survived", Integer.toString(s.disastersSurvived()), mx + 2 * (mw + gap), 542f, mw);
        h.statusMetric("Days completed", Integer.toString(s.daysCompleted()), mx + 3 * (mw + gap), 542f, mw);

        // Two-column ledger breakdown
        h.rect(640f, 108f, 1.5f, 412f, PAPER_INK, .24f);

        // Left: Catch by species
        h.text("bold", "Catch by species", 88f, 514f, 18f, PAPER_INK);
        h.rect(88f, 488f, 520f, 1.5f, PAPER_INK, .65f);
        List<Fish.Species> species = Fish.Species.active();
        for (int i = 0; i < species.size(); i++) {
            Fish.Species fish = species.get(i);
            float rowTop = 472f - i * 54f;
            float rowBot = rowTop - 48f;
            h.rect(88f, rowBot, 520f, 1f, PAPER_INK, .14f);
            h.fishSketch(fish, 96f, rowBot + 24f, 54f, PAPER_INK);
            h.text("bold", fish.displayName(), 164f, rowBot + 31f, 16f, PAPER_INK);
            h.textRight("uibold", Integer.toString(s.speciesCounts().getOrDefault(fish, 0)), 600f, rowBot + 31f, 16.5f, PAPER_TEAL);
        }

        // Right: Upgrades installed
        h.text("bold", "Upgrades fitted", 672f, 514f, 18f, PAPER_INK);
        h.rect(672f, 488f, 520f, 1.5f, PAPER_INK, .65f);
        if (s.upgradesAcquired() == 0) {
            h.text("body", "No upgrades acquired on this run.", 674f, 464f, 16f, PAPER_SOFT);
        } else {
            int shown = 0;
            for (UpgradeId upgrade : UpgradeId.values()) {
                int levels = s.upgradeCounts().getOrDefault(upgrade, 0);
                if (levels == 0) continue;
                float ry = 468f - shown * 46f;
                h.text("bold", upgrade.title(), 674f, ry, 16f, PAPER_INK);
                h.textRight("uibold", "Tier " + levels, 1188f, ry, 15.5f, PAPER_TEAL);
                h.rect(672f, ry - 26f, 520f, 1f, PAPER_INK, .14f);
                shown++;
            }
        }

        // Docked bottom dark chrome bar
        h.paperMode(false);
        if (h.chromeButton("Quit game", "", 72f, 29f, 142f, 32f, inputReady, false)) return SummaryAction.QUIT;
        if (h.chromeButton("Return to title", "", 796f, 29f, 184f, 32f, inputReady, false)) return SummaryAction.MAIN_MENU;
        if (h.chromeButton("Sail again", "Enter", 994f, 29f, 214f, 32f, inputReady, true)) return SummaryAction.NEW_RUN;
        return SummaryAction.NONE;
    }

    private static String description(EndlessDifficulty difficulty) {
        return switch (difficulty) {
            case EASY -> "More fish and fewer emergencies.";
            case MEDIUM -> "Standard fish and emergency spawn rates.";
            case HARD -> "Fewer fish and more frequent emergencies.";
        };
    }

    private static String failureLabel(FailureCause failure) {
        return switch (failure) {
            case FLOODING -> "The bangka sank";
            case SHARK -> "Shark damage broke the hull";
            case WAVE -> "The bangka capsized";
            case HEATSTROKE -> "Fatal heat exposure";
            case HULL -> "The hull broke apart";
        };
    }
}
