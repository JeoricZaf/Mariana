package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.mariana.model.CatchLog;
import com.mariana.model.Fish;
import com.mariana.model.FishGuide;
import com.mariana.model.GameSession;
import java.util.ArrayList;
import java.util.List;

import static com.mariana.ui.GameHud.*;

/** Presentation-only notebook. Opening and reading never changes catch records. */
public final class CatchLogMenu {
    private static final Color PEN = CoastalStyle.NOTEBOOK_INK, FAINT = CoastalStyle.NOTEBOOK_PENCIL;
    private Fish.Species selected = Fish.Species.SARDINE;
    private boolean sources;

    public void open(CatchLog log) {
        if (log.latestDiscovery() != null) selected = log.latestDiscovery();
        else if (!log.entries().isEmpty()) selected = log.entries().get(0).species();
        sources = false;
    }

    public int initialFocus() {
        return selected == Fish.Species.UNIDENTIFIED ? Fish.Species.active().size()
            : Math.max(0, Fish.Species.active().indexOf(selected));
    }

    public boolean draw(GameHud h, GameSession session) {
        h.journal(40, 35, 1200, 650);
        h.text("hand", "Carlo's notebook", 118, 628, 34, PEN);
        long discovered = Fish.Species.active().stream().filter(s -> session.catchLog().entry(s) != null).count();
        h.text("uibold", "Fish groups found   " + discovered + " / " + Fish.Species.active().size(), 120, 580, 14f, PAPER_TEAL);
        h.inkRule(120, 554, 459, PEN, .24f);

        List<Fish.Species> list = new ArrayList<>(Fish.Species.active());
        for (var e : session.catchLog().entries()) if (!list.contains(e.species())) list.add(e.species());
        boolean legacy = !Fish.Species.active().contains(selected);
        List<Fish.Species> visible = list.stream().filter(s -> legacy ? !Fish.Species.active().contains(s) : Fish.Species.active().contains(s)).toList();

        for (int i = 0; i < visible.size(); i++) {
            var species = visible.get(i);
            boolean known = session.catchLog().entry(species) != null;
            float y = 496 - i * 56;
            if (h.journalChoice(known ? species.displayName() : "Undiscovered fish", 118, y, 466, 48, selected == species)) {
                selected = species;
                sources = false;
            }
            h.fishSketch(known ? species : Fish.Species.SARDINE, 129, y + 24, 68, known ? PEN : new Color(1, 1, 1, .20f));
        }

        if (list.size() > 6 && h.paperCategory(legacy ? "Current fish groups" : "Earlier voyage records", 118, 136, 466, 36, false)) {
            selected = legacy ? list.get(0) : list.get(6);
            sources = false;
        }
        if (h.tealButton("Close catch log", "Esc", 118, 74, 240, 42, true)) return true;
        if (session.practiceMode()) h.text("ui", "Practice notes / separate from your voyage", 374, 100, 11.5f, FAINT);

        // Right Page
        CatchLog.Entry entry = session.catchLog().entry(selected);
        h.text("hand", entry == null ? "Still to discover" : selected.displayName(), 695, 628, 34, PEN);
        if (entry == null) {
            h.fishSketch(Fish.Species.SARDINE, 704, 465, 430, new Color(1, 1, 1, .20f));
            h.handWrap("A blank page, waiting for a catch. Land this fish to add its story to your field guide.", 704, 318, 438, 22, PEN);
        } else if (selected == Fish.Species.UNIDENTIFIED) {
            h.fishSketch(selected, 696, 472, 458, PEN);
            h.handWrap("I've never seen one of these in Sogod Bay.", 704, 351, 438, 22, PEN);
            h.text("uibold", "First catch: Day " + entry.firstDay()
                + (entry.recordGrams() > 0 ? "   |   " + Fish.weightLabel(entry.recordGrams()) : ""), 704, 116, 13f, FAINT);
        } else {
            FishGuide.Page page = FishGuide.page(selected);
            h.text("uibold", page.group(), 700, 582, 13.5f, PAPER_TEAL);
            if (sources) {
                h.text("hand", "Reading and sources", 704, 534, 26, PEN);
                float y = 486;
                for (var source : page.sources()) {
                    y -= h.wrap("bold", source.title(), 704, y, 438, 15f, PEN) + 10;
                    y -= h.wrap("ui", source.url(), 704, y, 438, 11.5f, FAINT) + 20;
                }
                if (page.sources().isEmpty()) h.wrap("body", "This older game label has no species-level identification.", 704, 466, 438, 16f, PEN);
                h.wrap("ui", "These entries describe fish groups. The sketches are field-guide studies, not identification keys.", 704, 214, 438, 13.5f, FAINT);
            } else {
                h.fishSketch(selected, 696, 474, 444, PEN);
                h.text("ui", "A field-guide study", 704, 378, 12f, FAINT);
                float y = 354;
                String[] labels = {"Habitat", "Diet", "Field note"};
                String[] copy = {page.habitat(), page.diet(), page.note()};
                for (int i = 0; i < 3; i++) {
                    h.text("uibold", labels[i], 704, y, 13f, PAPER_TEAL);
                    float height = h.handWrap(copy[i], 704, y - 19, 438, 18f, PEN);
                    y -= height + 29;
                }
                h.inkRule(704, 132, 438, PEN, .24f);
                h.text("ui", "First catch: " + (entry.firstDay() == 0 ? "unknown (earlier save)" : "Day " + entry.firstDay())
                    + "   |   Recorded: " + entry.count()
                    + (entry.recordGrams() > 0 ? "   |   Heaviest: " + Fish.weightLabel(entry.recordGrams()) : ""), 704, 118, 12.5f, FAINT);
            }
            if (h.tealButton(sources ? "Back to field notes" : "Sources and reading", "", 914, 68, 232, 34, true)) sources = !sources;
        }
        return false;
    }
}
