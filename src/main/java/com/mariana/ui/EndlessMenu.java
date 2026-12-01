package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.mariana.model.EndlessDifficulty;
import com.mariana.model.Fish;
import com.mariana.model.EndlessRunStats;
import com.mariana.model.GameSession.FailureCause;
import com.mariana.model.UpgradeId;
import java.util.List;

/** Front-end panels for an Endless run. This class presents data only; the game owns all state changes. */
public final class EndlessMenu {
    private static final Color INK = Color.valueOf("10232E");
    private static final Color TEAL = Color.valueOf("91C7BB");
    private static final Color GOLD = Color.valueOf("E6B56B");
    private static final Color FAINT = Color.valueOf("B6C8C7");

    public record DifficultyResult(EndlessDifficulty difficulty, boolean start, boolean back) {}

    public enum SummaryAction { NONE, NEW_RUN, MAIN_MENU, QUIT }

    private EndlessDifficulty selected = EndlessDifficulty.MEDIUM;

    public DifficultyResult drawDifficulty(GameHud h, boolean inputReady) {
        h.sheet(125, 58, 1030, 604);
        h.menuStyle(true);
        h.text("display", "Endless", 174, 615, 44, GameHud.PAPER);
        h.text("body", "Choose a difficulty", 177, 555, 23, FAINT);

        EndlessDifficulty[] modes = EndlessDifficulty.values();
        float y = 412;
        for (int i = 0; i < modes.length; i++) {
            EndlessDifficulty mode = modes[i];
            boolean active = selected == mode;
            float rowY = y - i * 88;
            h.panel(176, rowY, 928, 70, active ? .96f : .72f);
            h.rect(176, rowY, 4, 70, active ? TEAL : FAINT, active ? 1 : .35f);
            h.text("bold", mode.title(), 203, rowY + 48, 22, active ? GOLD : Color.valueOf("FFF1D6"));
            h.text("body", description(mode), 203, rowY + 24, 15, FAINT);
            if (h.button("Select " + mode.title(), "", 875, rowY + 11, 194, 46,
                    inputReady, false) && inputReady) selected = mode;
        }
        boolean back = h.button("Back", "Esc", 176, 91, 250, 55, inputReady, false);
        boolean start = h.button("Start Endless", "", 824, 91, 280, 55, inputReady, true);
        return new DifficultyResult(selected, start && inputReady, back && inputReady);
    }

    /** Draws a run recap and returns one requested navigation action. */
    public SummaryAction drawSummary(GameHud h, EndlessRunStats.Snapshot s, int balance, EndlessDifficulty difficulty,
                                     FailureCause failure, boolean inputReady) {
        h.sheet(70, 38, 1140, 644);
        h.menuStyle(true);
        h.text("bold", "Endless / " + difficulty.title(), 108, 648, 16, TEAL);
        h.text("display", failure == null ? "Run ended" : "Lost at sea", 108, 617, 36, GameHud.PAPER);
        h.text("body", failure == null ? "Balance  PHP " + balance : failureLabel(failure) + "  /  Balance  PHP " + balance,
            108, 572, 16, FAINT);

        stat(h, "FISH LANDED", Integer.toString(s.totalFish()), 110, 479);
        stat(h, "MONEY EARNED", "PHP " + s.moneyEarned(), 388, 479);
        stat(h, "DISASTERS SURVIVED", Integer.toString(s.disastersSurvived()), 666, 479);
        stat(h, "DAYS COMPLETED", Integer.toString(s.daysCompleted()), 944, 479);

        h.text("bold", "CATCH BY SPECIES", 112, 447, 16, TEAL);
        h.inkRule(112, 425, 500, INK, .32f);
        List<Fish.Species> species = Fish.Species.active();
        for (int i = 0; i < species.size(); i++) {
            Fish.Species fish = species.get(i);
            float y = 398 - i * 35;
            h.fishSketch(fish, 118, y - 15, 44, FAINT);
            h.text("body", fish.displayName(), 180, y + 3, 17, GameHud.PAPER);
            h.centered("bold", Integer.toString(s.speciesCounts().getOrDefault(fish, 0)), 574, y + 3, 17, GOLD);
        }

        h.text("bold", "UPGRADES", 666, 447, 16, TEAL);
        h.inkRule(666, 425, 500, INK, .32f);
        if (s.upgradesAcquired() == 0) h.text("body", "No upgrades acquired", 670, 397, 16, FAINT);
        List<UpgradeId> upgradeIds = List.of(UpgradeId.values());
        int shown = 0;
        for (UpgradeId upgrade : upgradeIds) {
            int levels = s.upgradeCounts().getOrDefault(upgrade, 0);
            if (levels == 0) continue;
            h.text("body", upgrade.title() + "  ×" + levels, 670, 397 - shown * 37, 16, Color.valueOf("FFF1D6"));
            shown++;
        }
        h.inkRule(110, 158, 1060, INK, .2f);
        if (h.button("Sail again", "", 110, 80, 270, 58, inputReady, true)) return SummaryAction.NEW_RUN;
        if (h.button("Return to title", "", 405, 80, 300, 58, inputReady, false)) return SummaryAction.MAIN_MENU;
        if (h.button("Quit game", "", 730, 80, 270, 58, inputReady, false)) return SummaryAction.QUIT;
        return SummaryAction.NONE;
    }

    private static void stat(GameHud h, String label, String value, float x, float y) {
        h.panel(x, y, 246, 72, .75f);
        h.text("bold", label, x + 14, y + 58, 14, TEAL);
        h.text("bold", value, x + 14, y + 33, 24, GameHud.PAPER);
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
            case FLOODING -> "The boat sank";
            case SHARK -> "Shark damage broke the hull";
            case WAVE -> "The boat capsized";
            case HEATSTROKE -> "Fatal heat exposure";
            case HULL -> "The hull broke apart";
        };
    }
}
