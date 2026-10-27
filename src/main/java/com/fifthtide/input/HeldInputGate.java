package com.fifthtide.input;

/** Prevents a menu-closing button from also becoming a held gameplay action. */
public final class HeldInputGate {
    private boolean waitingForRelease;

    public void blockUntilRelease() { waitingForRelease = true; }

    public boolean accepts(boolean held) {
        if (waitingForRelease) {
            if (!held) waitingForRelease = false;
            return false;
        }
        return held;
    }
}
