package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;

import static com.mariana.ui.GameHud.*;

/** Two-page harbor logbook spread for the daily catch and shore settlement. */
public final class DaySummaryMenu {
    public boolean draw(GameHud h, DaySummary tally, int day, boolean practice, boolean inputReady) {
        int income = tally.displayedIncome();
        int required = tally.settlement().foodRequired();
        int balance = tally.settlement().balance() - tally.settlement().saleIncome() + income;
        int prevBalance = tally.settlement().balance() - tally.settlement().saleIncome();
        int soldCount = Math.max(0, tally.displayedCaught() - tally.displayedHome());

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
        h.textRight("uibold", tally.displayedCaught() + " fish", lx + lw - 4f, 136f, 15f, PAPER_INK);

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
        receiptLine(h, practice ? "Fish reserved" : "Family provision",
            tally.displayedHome() + " of " + required, rx, rw, lineY, met ? PAPER_TEAL : PAPER_WARN);
        lineY -= stepY;
        receiptLine(h, "Surplus sold", soldCount + " fish", rx, rw, lineY, PAPER_INK);
        lineY -= stepY;
        receiptLine(h, "Sale proceeds", "+ PHP " + income, rx, rw, lineY, PAPER_TEAL);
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
            int missing = required - tally.settlement().foodReserved();
            note = "The family provision was " + missing + " fish below the target.";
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
