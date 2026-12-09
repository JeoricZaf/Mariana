package com.mariana.render;

/** Height above the surface Carlo is standing or sitting on, in metres. */
public final class EyeHeight {
    public static final float CHILD_STANDING = com.mariana.model.Reach.CHILD_EYE;
    public static final float CHILD_SEATED = .96f;
    public static final float ADULT_STANDING = com.mariana.model.CapsizeMotion.STANDING;
    public static final float ADULT_SEATED = com.mariana.model.CapsizeMotion.SEATED;

    private EyeHeight() {}
}
