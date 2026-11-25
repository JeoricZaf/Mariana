package com.mariana.debug;

import com.mariana.model.GameSession.Phase;
import com.mariana.MarianaGame.HomecomingView;

public final class AgentScreen {
    private AgentScreen() {}
    public static String name(Phase phase,HomecomingView view,boolean title,boolean picker,boolean confirm,boolean paused,boolean help,boolean credits) {
        String screen=switch(phase) {
            case STORY -> "story";case PLAYING -> "playing";case DAY_END -> "day-end";
            case SHOP -> "shop";case FAILED -> "failed";case WON -> "won";
        };
        screen=switch(view) {
            case NONE -> screen;case SUMMARY -> "homecoming:summary";case CINEMATIC -> "homecoming:cinematic";case DEBRIEF -> "homecoming:debrief";
            case VILLAGE -> "homecoming:village";case SHOP -> "homecoming:shop";case DEPARTURE -> "homecoming:departure";
            case ASHORE_FILM -> "homecoming:ashore-film";
        };
        return help?"settings":credits?"credits":paused?"pause":title?(picker?"practice-menu":confirm?"confirm-new":"title"):screen;
    }
}
