package com.fifthtide.input;

import java.util.ArrayList;
import java.util.List;

/** Physical button edges and ownership shared by fishing input and deck movement. */
public final class FishingButtons {
    public record Frame(boolean hookHeld, boolean spacePressed, boolean mousePressed,
                        List<Character> letterPresses, boolean consumeA, boolean consumeD) {
        public Frame { letterPresses = List.copyOf(letterPresses); }
    }

    private static final int A = 1;
    private static final int D = 1 << ('D' - 'A');
    private boolean previousSpace;
    private boolean previousMouse;
    private int previousLetters;
    private boolean consumedA;
    private boolean consumedD;
    private boolean waitingForRelease;

    /** Menu-closing controls cannot become a gameplay press or a held reel action. */
    public void blockUntilRelease() { waitingForRelease = true; }

    /**
     * Poll once before movement in each active frame. The caller supplies physical held
     * state, rather than OS key-repeat events. Letters are returned in alphabetical order;
     * the caller must not treat multiple simultaneous edges as a timed input sequence.
     */
    public Frame poll(boolean alternating, boolean spaceDown, boolean mouseDown, String lettersDown) {
        int letters = letterMask(lettersDown);
        consumedA = (letters & A) != 0 && (consumedA || alternating);
        consumedD = (letters & D) != 0 && (consumedD || alternating);

        boolean blocked = waitingForRelease;
        if (waitingForRelease && !spaceDown && !mouseDown && letters == 0)
            waitingForRelease = false;

        List<Character> presses = new ArrayList<>();
        if (!blocked) {
            int freshLetters = letters & ~previousLetters;
            for (char key = 'A'; key <= 'Z'; key++)
                if ((freshLetters & (1 << (key - 'A'))) != 0) presses.add(key);
        }
        Frame frame = new Frame(!blocked && (spaceDown || mouseDown),
            !blocked && spaceDown && !previousSpace, !blocked && mouseDown && !previousMouse,
            presses, consumedA, consumedD);

        previousSpace = spaceDown;
        previousMouse = mouseDown;
        previousLetters = letters;
        return frame;
    }

    private static int letterMask(String letters) {
        int mask = 0;
        for (int index = 0; index < letters.length(); index++) {
            char key = Character.toUpperCase(letters.charAt(index));
            if (key >= 'A' && key <= 'Z') mask |= 1 << (key - 'A');
        }
        return mask;
    }
}
