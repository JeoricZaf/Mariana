package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;

/**
 * Shared Hybrid C two-material oceanic harbor palette and geometry constants:
 * deep harbor slate-navy chrome with salt ivory, sea-foam and sunlit brass over
 * the live 3D scene; weathered harbor chart paper printed in deep sailor's ink
 * and maritime teal for full-screen ledger sheets.
 */
public final class CoastalStyle {
    private CoastalStyle() {}

    /** Deep harbor slate-navy: live chrome, washes, shadows and left rails. */
    public static final Color SLATE = Color.valueOf("0C1E2A");
    /** Darker harbor slate for top/bottom chrome bars and keycap bases. */
    public static final Color SLATE_DARK = Color.valueOf("091620");
    /** Lifted harbor slate for hovered chrome and active controls. */
    public static final Color SLATE_LIGHT = Color.valueOf("1B384A");
    /** Salt ivory: primary text and crisp strokes on dark surfaces. */
    public static final Color IVORY = Color.valueOf("FAF5EA");
    /** Warm off-ivory: secondary copy on dark surfaces. */
    public static final Color SAND = Color.valueOf("E7DFCE");
    /** Sea mist: captions, metadata and muted controls on dark surfaces. */
    public static final Color MIST = Color.valueOf("BDD0D3");
    /** Sea-foam: live HUD progress, completed ticks and calm hull health. */
    public static final Color SEAFOAM = Color.valueOf("76C5B5");
    /** Sunlit brass: headings, compass marks, active highlights and funds. */
    public static final Color AMBER = Color.valueOf("E4B45A");
    /** Coral warning: hull danger, shortfall alerts and miss feedback. */
    public static final Color CORAL = Color.valueOf("E37C68");

    /** Deep sailor's ink on harbor chart paper and Carlo's notebook. */
    public static final Color NOTEBOOK_INK = Color.valueOf("1B323F");
    /** Soft sailor's ink for secondary labels and descriptions on paper. */
    public static final Color NOTEBOOK_PENCIL = Color.valueOf("4F6570");
    /** Faint sailor's ink for maxed or disabled labels on paper. */
    public static final Color PAPER_FAINT = Color.valueOf("7A8B91");
    /** Maritime teal: primary interactive accent and buttons on paper. */
    public static final Color PAPER_TEAL = Color.valueOf("1E5A66");
    /** Highlighted maritime teal for primary button gradients and hover. */
    public static final Color PAPER_TEAL_HI = Color.valueOf("266E7C");
    /** Deep maritime teal for button bevels and focused control borders. */
    public static final Color PAPER_TEAL_DARK = Color.valueOf("144049");
    /** Antique brass for stat deltas and accents on paper. */
    public static final Color PAPER_BRASS = Color.valueOf("9C6F22");
    /** Muted rust warning for unaffordable prices or shortfalls on paper. */
    public static final Color PAPER_WARN = Color.valueOf("8B4E40");
    /** Warm sunlit cream for paper keycaps and mechanical control fills. */
    public static final Color PAPER_CREAM = Color.valueOf("FBF6EA");

    /** Corner radius of chrome panels and cards, in virtual 1280x720 units. */
    public static final float RADIUS = 6f;
    /** Corner radius of compact controls and keycaps. */
    public static final float SMALL_RADIUS = 4f;
    /** Hairline border opacity on dark surfaces. */
    public static final float HAIRLINE = .22f;
    /** Card fill opacity over the live scene. */
    public static final float CARD = .78f;
    /** Opacity of the full-screen dim behind full-screen modal sheets. */
    public static final float SHEET_DIM = .64f;
}
