package com.fifthtide.model;

/** Pure-Java pending/apply/cancel and real-time display-confirmation state machine. */
public final class SettingsEdit {
    public static final long TRIAL_NANOS=15_000_000_000L;
    private GameSettings confirmed,draft;
    private long deadline;
    public SettingsEdit(GameSettings initial){confirmed=draft=initial;}
    public GameSettings confirmed(){return confirmed;} public GameSettings draft(){return draft;}
    public void draft(GameSettings s){draft=s;} public void reset(){draft=new GameSettings();}
    public void cancel(){draft=confirmed;deadline=0;}
    public boolean displayChanged(){return !confirmed.display().equals(draft.display());}
    public void trial(long now){deadline=now+TRIAL_NANOS;}
    public boolean trial(){return deadline!=0;}
    public boolean expired(long now){return trial()&&now>=deadline;}
    public int seconds(long now){return (int)Math.max(0,(deadline-now+999_999_999L)/1_000_000_000L);}
    public void confirm(){confirmed=draft;deadline=0;}
}
