package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.mariana.model.Fish;
import com.mariana.model.Settlement;
import com.mariana.model.ShoreChoice;

import static com.mariana.ui.GameHud.*;

/**
 * Two-page harbor logbook spread for the daily catch and shore settlement: first the keep-or-sell choice
 * (Days 2 to 4), then the tally of what went home, what sold and what the bills took.
 */
public final class DaySummaryMenu {
    /** The keep-or-sell page. Returns true when Carlo settles at the shore. */
    public boolean drawChoice(GameHud h, ShoreChoice choice, int day, boolean practice, boolean inputReady) {
        h.ledgerShell("Daily catch report", "Day " + day + " / Keep or sell", "Balance now", "PHP " + choice.balanceBefore(), true);
        h.drawBookSpine(664f, 92f, 528f);

        float lx = 92f, lw = 534f;
        h.text("bold", "Keep for the family", lx, 606f, 22f, PAPER_INK);
        h.textRight("hand", "Day " + day, lx + lw, 606f, 22f, PAPER_TEAL);
        h.rect(lx, 574f, lw, 2f, PAPER_INK, .85f);
        h.text("uibold", "Species", lx + 78f, 560f, 12.5f, PAPER_SOFT);
        h.textRight("uibold", "Kept", lx + 352f, 560f, 12.5f, PAPER_SOFT);
        h.rect(lx, 540f, lw, 1f, PAPER_INK, .25f);

        var rows = choice.rows();
        if (rows.isEmpty()) h.centered("body", "No catch remained at the end of the day.", lx + lw / 2f, 360f, 18.5f, PAPER_SOFT);
        float stride = rows.isEmpty() ? 54f : Math.min(54f, 376f / rows.size());
        float size = Math.min(16f, stride * .42f);
        for (int i = 0; i < rows.size(); i++) {
            ShoreChoice.Row row = rows.get(i);
            float rowTop = 536f - i * stride, rowBottom = rowTop - stride, midY = rowBottom + stride / 2f;
            float labelTop = midY + size * .36f;
            if (i % 2 == 1) h.rect(lx, rowBottom, lw, stride, PAPER_INK, .035f);
            h.rect(lx, rowBottom, lw, 1f, PAPER_INK, .14f);
            h.fishSketch(row.species(), lx + 6f, midY, Math.min(62f, stride * 1.35f), PAPER_INK);
            h.text("bold", row.species().displayName(), lx + 78f, labelTop, size, PAPER_INK);
            h.text("ui", row.caught() + " caught, " + Fish.weightLabel(row.caughtGrams()), lx + 78f, labelTop - size - 3f, size * .78f, PAPER_SOFT);
            h.textRight("uibold", row.kept() + " / " + row.caught(), lx + 352f, labelTop, size, row.kept() > 0 ? PAPER_TEAL : PAPER_INK);
            float bh = Math.min(30f, stride - 10f), by = midY - bh / 2f;
            if (h.chromeButton("Sell", "", lx + 368f, by, 76f, bh, inputReady && row.canSell(), false)) choice.sell(row.species());
            if (h.chromeButton("Keep", "", lx + 452f, by, 76f, bh, inputReady && row.canKeepMore(), false)) choice.keep(row.species());
        }

        float rx = 704f, rw = 484f;
        h.text("bold", "Shore settlement", rx, 606f, 22f, PAPER_INK);
        h.textRight("hand", "Trintsera", rx + rw, 606f, 22f, PAPER_TEAL);
        h.rect(rx, 574f, rw, 2f, PAPER_INK, .85f);
        boolean fed = choice.keptGrams() >= choice.provisionGrams();
        float lineY = 530f, stepY = 40f;
        receiptLine(h, practice ? "Fish kept" : "Family provision",
            Fish.weightLabel(choice.keptGrams()) + " of " + Fish.weightLabel(choice.provisionGrams()), rx, rw, lineY, fed ? PAPER_TEAL : PAPER_WARN);
        lineY -= stepY;
        receiptLine(h, "Sale proceeds", "+ PHP " + choice.saleIncome(), rx, rw, lineY, PAPER_TEAL);
        if (choice.bills() > 0) {
            lineY -= stepY;
            receiptLine(h, "Bills: fuel, ice" + (day == com.mariana.model.Household.ELECTRIC_DAY ? ", electric" : ""),
                "- PHP " + choice.bills(), rx, rw, lineY, PAPER_INK);
        }
        lineY -= stepY;
        receiptLine(h, "Balance now", "PHP " + choice.balanceBefore(), rx, rw, lineY, PAPER_INK);
        float totTop = lineY - 26f;
        h.rect(rx, totTop, rw, 2f, PAPER_INK, .86f);
        h.text("bold", "Balance after", rx, totTop - 16f, 17f, PAPER_INK);
        h.textRight("bold", "PHP " + choice.balanceAfter(), rx + rw, totTop - 13f, 25f, PAPER_TEAL);
        h.rect(rx, totTop - 48f, rw, 1f, PAPER_INK, .82f);
        StringBuilder note = new StringBuilder(fed ? "Enough goes home for the family tonight."
            : "The family will be " + Fish.weightLabel(choice.provisionGrams() - choice.keptGrams()) + " short tonight.");
        if (choice.unpaidAfter() > 0) note.append(" PHP ").append(choice.unpaidAfter()).append(" of the bills will be owed tomorrow.");
        if (day == 3 && rows.stream().anyMatch(r -> r.species() == Fish.Species.TUNA)) note.append(" A tuna goes home to Vincent.");
        h.handWrap(note.toString(), rx, totTop - 66f, rw, 20f, PAPER_SOFT);

        boolean clicked = h.tealButton("Settle at the shore", "Enter", rx + rw - 246f, 110f, 246f, 44f, inputReady);
        h.paperMode(false);
        h.keyLegendItem("Enter", "Settle at the shore", 72f, 35f, 1f);
        h.textRight("ui", "Keep fish for the family, sell the rest", 1206f, 49f, 13f, MUTED);
        return clicked;
    }

    public boolean draw(GameHud h, DaySummary tally, int day, boolean practice, boolean inputReady) {
        Settlement result = tally.settlement();
        int income = tally.displayedIncome();
        int required = result.foodRequired();
        int prevBalance = result.balance() + result.billsPaid() - result.saleIncome();
        int balance = prevBalance + income - (tally.complete() ? result.billsPaid() : 0);
        int soldCount = 0;
        for (int i = 0; i < tally.rows().size(); i++) soldCount += tally.displayedRow(i).surplus();

        String subtitle = "Day " + day + (practice ? " / Practice tally" : " / Harbor tally");
        h.ledgerShell("Daily catch report", subtitle,
            practice ? "Sale proceeds" : "Balance after sale",
            "PHP " + (practice ? income : balance), true);

        // Visible vertical book spine fold shadow separating Left & Right logbook pages
        h.drawBookSpine(664f, 92f, 528f);

        // ============================================================
        // LEFT PAGE: Catch on board (x = 92..626)
        // ============================================================
        float lx = 92f, lw = 534f;
        h.text("bold", "Catch on board", lx, 606f, 22f, PAPER_INK);
        h.textRight("hand", "Day " + day, lx + lw, 606f, 22f, PAPER_TEAL);
        h.rect(lx, 574f, lw, 2f, PAPER_INK, .85f);

        float colCaught = lx + lw - 156f;
        float colHome = lx + lw - 78f;
        float colSold = lx + lw - 4f;
        h.text("uibold", "Species", lx + 78f, 560f, 12.5f, PAPER_SOFT);
        h.textRight("uibold", "On board", colCaught, 560f, 12.5f, PAPER_SOFT);
        h.textRight("uibold", "Reserved", colHome, 560f, 12.5f, PAPER_SOFT);
        h.textRight("uibold", "Sold", colSold, 560f, 12.5f, PAPER_SOFT);
        h.rect(lx, 540f, lw, 1f, PAPER_INK, .25f);

        drawRows(h, tally, lx, lw, colCaught, colHome, colSold);

        h.rect(lx, 152f, lw, 1.5f, PAPER_INK, .82f);
        h.text("uibold", "Total catch retained", lx + 4f, 136f, 15f, PAPER_INK);
        int grams = tally.settlement().reservedFish().stream().mapToInt(com.mariana.model.Fish::grams).sum()
            + tally.settlement().soldFish().stream().mapToInt(com.mariana.model.Fish::grams).sum();
        h.textRight("uibold", tally.displayedCaught() + " fish" + (tally.complete() && grams > 0
            ? "  /  " + com.mariana.model.Fish.weightLabel(grams) : ""), lx + lw - 4f, 136f, 15f, PAPER_INK);

        // ============================================================
        // RIGHT PAGE: Shore settlement (x = 704..1188)
        // ============================================================
        float rx = 704f, rw = 484f;
        h.text("bold", "Shore settlement", rx, 606f, 22f, PAPER_INK);
        h.textRight("hand", "Trintsera", rx + rw, 606f, 22f, PAPER_TEAL);
        h.rect(rx, 574f, rw, 2f, PAPER_INK, .85f);

        // Harbor ink seal stamp
        if (practice) {
            h.harborStamp("PRACTICE", rx, 520f, PAPER_BRASS);
        } else if (tally.settlement().success()) {
            h.harborStamp("PROVISION MET", rx, 520f, PAPER_TEAL);
        } else {
            h.harborStamp("SHORTFALL", rx, 520f, PAPER_WARN);
        }

        // Itemized dotted-leader harbor receipt
        float lineY = 486f;
        float stepY = 40f;
        boolean met = tally.displayedHome() >= required;
        receiptLine(h, practice ? "Fish kept" : "Family provision",
            Fish.weightLabel(tally.displayedHome()) + " of " + Fish.weightLabel(required), rx, rw, lineY, met ? PAPER_TEAL : PAPER_WARN);
        lineY -= stepY;
        receiptLine(h, "Surplus sold", soldCount + " fish", rx, rw, lineY, PAPER_INK);
        lineY -= stepY;
        receiptLine(h, "Sale proceeds", "+ PHP " + income, rx, rw, lineY, PAPER_TEAL);
        if (result.billsDue() > 0) {
            lineY -= stepY;
            receiptLine(h, "Bills paid", "- PHP " + (tally.complete() ? result.billsPaid() : 0)
                + (result.billsUnpaid() > 0 ? "  (owe " + result.billsUnpaid() + ")" : ""), rx, rw, lineY, PAPER_INK);
        }
        if (!practice) {
            lineY -= stepY;
            receiptLine(h, "Previous balance", "PHP " + prevBalance, rx, rw, lineY, PAPER_INK);
        }

        // Double-ruled total block
        float totTop = lineY - 26f;
        h.rect(rx, totTop, rw, 2f, PAPER_INK, .86f);
        h.text("bold", practice ? "Session proceeds" : "Balance after sale", rx, totTop - 16f, 17f, PAPER_INK);
        h.textRight("bold", "PHP " + (practice ? income : balance), rx + rw, totTop - 13f, 25f, PAPER_TEAL);
        h.rect(rx, totTop - 48f, rw, 1f, PAPER_INK, .82f);

        // Concise factual note
        String note;
        if (practice) {
            note = "Practice earnings apply to this session.";
        } else if (tally.complete() && !tally.settlement().success()) {
            int missing = required - result.foodReserved();
            note = "The family provision was " + Fish.weightLabel(missing) + " short."
                + (result.billsUnpaid() > 0 ? " PHP " + result.billsUnpaid() + " of the bills is owed tomorrow." : "");
        } else if (tally.complete() && result.billsUnpaid() > 0) {
            note = "PHP " + result.billsUnpaid() + " of the bills is owed tomorrow.";
        } else {
            note = "Day " + day + " catch tallied for home and shore sale.";
        }
        h.handWrap(note, rx, totTop - 66f, rw, 20f, PAPER_SOFT);

        // Primary action button at bottom-right of Right Page
        String btnLabel = tally.complete() ? "Begin return trip" : "Show totals";
        boolean clicked = h.tealButton(btnLabel, "Enter", rx + rw - 246f, 110f, 246f, 44f, inputReady);

        // Docked bottom dark chrome bar
        h.paperMode(false);
        h.keyLegendItem("Enter", btnLabel, 72f, 35f, 1f);
        h.textRight("ui", practice ? "Practice session" : "Return to Barangay Trintsera", 1206f, 49f, 13f, MUTED);

        return clicked;
    }

    private static void receiptLine(GameHud h, String label, String value, float x, float w, float top, Color valColor) {
        h.text("uibold", label, x, top, 15f, PAPER_SOFT);
        h.textRight("uibold", value, x + w, top, 16.5f, valColor);
        float lw = h.textWidth("uibold", label, 15f);
        float vw = h.textWidth("uibold", value, 16.5f);
        if (x + lw + 16f < x + w - vw - 12f) {
            h.dottedLeader(x + lw + 12f, x + w - vw - 12f, top - 11f, PAPER_INK, .28f);
        }
    }

    private static void drawRows(GameHud h, DaySummary tally, float lx, float lw,
                                 float colCaught, float colHome, float colSold) {
        if (tally.rows().isEmpty()) {
            h.centered("body", "No catch remained at the end of the day.", lx + lw / 2f, 360f, 18.5f, PAPER_SOFT);
            return;
        }
        int count = tally.rows().size();
        float availH = 376f;
        float stride = Math.min(54f, availH / count);
        float size = Math.min(16f, stride * .42f);
        for (int i = 0; i < count; i++) {
            var row = tally.displayedRow(i);
            float rowTop = 536f - i * stride;
            float rowBottom = rowTop - stride;
            float midY = rowBottom + stride / 2f;
            float labelTop = midY + size * 0.36f;
            boolean active = tally.rowProgress(i) > 0;
            Color ink = active ? PAPER_INK : PAPER_FAINT;

            if (i % 2 == 1) h.rect(lx, rowBottom, lw, stride, PAPER_INK, .035f);
            h.rect(lx, rowBottom, lw, 1f, PAPER_INK, .14f);

            h.fishSketch(row.species(), lx + 6f, midY, Math.min(62f, stride * 1.35f), ink);
            h.text("bold", row.species().displayName(), lx + 78f, labelTop, size, ink);
            h.textRight("uibold", Integer.toString(row.caught()), colCaught, labelTop, size, ink);
            h.textRight("uibold", Integer.toString(row.home()), colHome, labelTop, size, ink);
            h.textRight("uibold", Integer.toString(row.surplus()), colSold, labelTop, size,
                row.surplus() > 0 && active ? PAPER_TEAL : ink);
        }
    }
}
