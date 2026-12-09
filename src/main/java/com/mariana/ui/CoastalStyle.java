package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;

/**
 * The one palette and set of measures every player-facing surface shares: soft translucent slate cards
 * with hairline ivory borders and gentle rounded corners, warm ivory text, sea-foam and amber accents.
 * No textured panels: surfaces are drawn as plain rounded shapes over the live scene.
 */
public final class CoastalStyle {
    private CoastalStyle() {}

    /** Deep coastal slate: the fill of cards and pills, and the text shadow. */
    public static final Color SLATE = Color.valueOf("0E2230");
    /** A lifted slate for hovered and selected surfaces. */
    public static final Color SLATE_LIGHT = Color.valueOf("1D3A49");
    /** Warm ivory: body text and hairline borders. */
    public static final Color IVORY = Color.valueOf("FFF4E0");
    /** Soft sand ivory: secondary text on dark surfaces. */
    public static final Color SAND = Color.valueOf("EADFC8");
    /** Sea mist: muted captions and disabled controls. */
    public static final Color MIST = Color.valueOf("B3C7C6");
    /** Sea-foam: the main accent (progress, done ticks, selection). */
    public static final Color SEAFOAM = Color.valueOf("8FD6C6");
    /** Warm amber: optional goals, the waypoint and headings that need warmth. */
    public static final Color AMBER = Color.valueOf("F2BC72");
    /** Soft coral: warnings. */
    public static final Color CORAL = Color.valueOf("FF9A84");
    /** Ink and softer pencil for the notebook's paper. */
    public static final Color NOTEBOOK_INK = Color.valueOf("293D44");
    public static final Color NOTEBOOK_PENCIL = Color.valueOf("526965");

    /** Corner radius of cards and sheets, in HUD units. */
    public static final float RADIUS = 14;
    /** Corner radius of small controls (key caps, rows). */
    public static final float SMALL_RADIUS = 7;
    /** Hairline border opacity on dark surfaces. */
    public static final float HAIRLINE = .2f;
    /** Card fill opacity over the live scene. */
    public static final float CARD = .72f;
    /** Opacity of the whole-screen dim behind a sheet. */
    public static final float SHEET_DIM = .3f;
}
