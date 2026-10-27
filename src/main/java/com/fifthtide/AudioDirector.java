package com.fifthtide;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Map;

/** Small composed audio service with a graceful silent fallback. */
public final class AudioDirector implements Disposable {
    private final Map<String,Sound> sounds=new HashMap<>();
    private boolean muted;
    private long sea=-1,wind=-1,rain=-1;
    public AudioDirector(boolean disabled) {
        muted=disabled;
        if(disabled)return;
        try {
            for(String name:new String[]{"sea","wind","rain","catch","buy","bite","fail","thunder","bark"})
                sounds.put(name,Gdx.audio.newSound(Gdx.files.internal("assets/"+name+".wav")));
            sea=sounds.get("sea").loop(.20f);wind=sounds.get("wind").loop(0);rain=sounds.get("rain").loop(0);
        } catch(RuntimeException e) { System.err.println("Audio unavailable; continuing silently: "+e.getMessage()); dispose(); }
    }
    public void update(float storm,boolean playing) {
        if(sounds.isEmpty())return;
        float volume=muted?0:playing?1:.45f;
        sounds.get("sea").setVolume(sea,volume*(.20f+storm*.18f));
        sounds.get("wind").setVolume(wind,volume*storm*.18f);
        sounds.get("rain").setVolume(rain,volume*Math.max(0,storm-.2f)*.26f);
    }
    public void play(String name) { if(!muted&&sounds.containsKey(name)) sounds.get(name).play(.45f); }
    public boolean toggle() { muted=!muted;return muted; }
    public boolean muted() { return muted; }
    @Override public void dispose() { for(Sound s:sounds.values())s.dispose();sounds.clear(); }
}
