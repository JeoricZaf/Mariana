package com.mariana.input;

/** Physical cast/reel edges; a menu-closing hold cannot become a charge or hook. */
public final class FishingButtons {
    public record CastFrame(boolean held,boolean pressed,boolean released) { }
    private boolean castPrevious,castBlocked;
    public CastFrame pollCast(boolean down) {
        if(castBlocked) {
            if(!down)castBlocked=false;
            castPrevious=down;return new CastFrame(false,false,false);
        }
        CastFrame result=new CastFrame(down,down&&!castPrevious,!down&&castPrevious);
        castPrevious=down;return result;
    }
    public void blockUntilRelease() {castBlocked=true;}
}
