package com.mariana;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Map;

/** Audio service with a silent fallback. */
public final class AudioDirector implements Disposable {
    private static final int THRASH_PULSES_PER_SPLASH=3;
    private final Map<String,Sound> sounds=new HashMap<>();
    private boolean muted;
    private final boolean forcedMute;
    private com.mariana.model.GameSettings settings=new com.mariana.model.GameSettings();
    private final Map<String,java.util.ArrayDeque<Long>> voices=new HashMap<>();
    public void configure(com.mariana.model.GameSettings next){float oldGain=settings.gain(false,forcedMute);creakVolume*=oldGain>0?next.gain(false,forcedMute)/oldGain:0;settings=next;muted=forcedMute||next.on(com.mariana.model.GameSettings.Key.MUTE);for(var e:voices.entrySet())for(long id:e.getValue())sounds.get(e.getKey()).setVolume(id,.45f*settings.gain(false,forcedMute));if(muted&&!sounds.isEmpty()){sounds.get("sea").setVolume(sea,0);sounds.get("wind").setVolume(wind,0);sounds.get("rain").setVolume(rain,0);sounds.get("creak").setVolume(creak,0);creakVolume=0;}}

    private long sea=-1,wind=-1,rain=-1,creak=-1,engine=-1;
    private float creakVolume;
    private int lastFightPulse=-1;
    public AudioDirector(boolean disabled) {
        forcedMute=disabled;muted=disabled;
        if(disabled)return;
        try {
            for(String name:new String[]{"sea","wind","rain","catch","buy","bite","cast-reel","fishing-splash",
                    "fish-thrash","shark-crunch","bail-scoop","bail-pour","fail","thunder","creak","tally-tick","tally-complete",
                    "ending-engine","bird-call","bird-flap"})
                sounds.put(name,Gdx.audio.newSound(Gdx.files.internal("assets/"+name+".wav")));
            for(var voice:com.mariana.model.VoiceBlips.Voice.values())
                for(int variant=0;variant<com.mariana.model.VoiceBlips.VARIANTS;variant++)
                    sounds.put(voice.sample(variant),Gdx.audio.newSound(Gdx.files.internal("assets/"+voice.sample(variant)+".wav")));
            sea=sounds.get("sea").loop(.20f);wind=sounds.get("wind").loop(0);rain=sounds.get("rain").loop(0);
            creak=sounds.get("creak").loop(0);
        } catch(RuntimeException e) { System.err.println("Audio unavailable; continuing silently: "+e.getMessage()); dispose(); }
    }
    public void endingEngine(float throttle) {
        if(sounds.isEmpty())return;
        Sound motor=sounds.get("ending-engine");
        if(throttle<=0||muted) {
            if(engine>=0){motor.stop(engine);engine=-1;}
            return;
        }
        float pitch=.65f+throttle*.6f;
        float volume=settings.gain(false,forcedMute)*(.14f+.29f*throttle);
        if(engine<0)engine=motor.loop(volume,pitch,0);
        else {motor.setVolume(engine,volume);motor.setPitch(engine,pitch);}
    }
    public void update(float storm,boolean playing) { update(storm,playing,0); }
    /** Tilt is the normalized magnitude used by the boat's balance warning. */
    public void update(float storm,boolean playing,float tilt) { update(storm,playing,tilt,1); }
    /** {@code level} 0..1 fades the whole soundscape, e.g. to silence on a black screen. */
    public void update(float storm,boolean playing,float tilt,float level) {
        if(sounds.isEmpty())return;
        level=Math.max(0,Math.min(1,level));
        float volume=settings.gain(true,forcedMute)*(playing?1:.45f)*level;
        sounds.get("sea").setVolume(sea,volume*(.20f+storm*.18f));
        sounds.get("wind").setVolume(wind,volume*storm*.18f);
        sounds.get("rain").setVolume(rain,volume*Math.max(0,storm-.2f)*.26f);
        float strain=Math.max(0,Math.min(1,(Math.abs(tilt)-.08f)/.92f));
        float target=playing&&!muted&&strain>0?(.10f+strain*.46f)*settings.gain(false,forcedMute)*level:0;
        // Stop immediately for menus/mute; ease changing strain so the hull does not pop.
        if(target==0)creakVolume=0;
        else creakVolume+=(target-creakVolume)*Math.min(1,Gdx.graphics.getDeltaTime()*7f);
        sounds.get("creak").setVolume(creak,creakVolume);
        sounds.get("creak").setPitch(creak,.78f+strain*.40f);
    }
    /** Sound the first thrash after the hook-set, then every third visual pulse. */
    public void updateFishFight(int thrashPulse,boolean playing) {
        if(thrashPulse==lastFightPulse)return;
        lastFightPulse=thrashPulse;
        if(playing&&thrashPulse%THRASH_PULSES_PER_SPLASH==1) {
            int splash=thrashPulse/THRASH_PULSES_PER_SPLASH;
            play("fish-thrash",.94f+.06f*(splash%3));
        }
    }
    public void play(String name) { play(name,1); }
    public void play(String name,float pitch) {
        if(!Float.isFinite(pitch))throw new IllegalArgumentException("Invalid sound pitch");
        if(!muted&&sounds.containsKey(name)) {
            Sound sound=sounds.get(name);
            long id=sound.play(.45f*settings.gain(false,forcedMute),Math.max(.8f,Math.min(1.4f,pitch)),0);
            var ids=voices.computeIfAbsent(name,k->new java.util.ArrayDeque<>());
            ids.addLast(id);if(ids.size()>64)ids.removeFirst();
        }
    }
    /** One voice blip; short enough that it is never tracked for volume changes. */
    public void blip(String sample,float pitch) {
        if(muted||!sounds.containsKey(sample)||!Float.isFinite(pitch))return;
        sounds.get(sample).play(.30f*settings.gain(false,forcedMute),Math.max(.5f,Math.min(2f,pitch)),0);
    }
    public boolean muted() { return muted; }
    @Override public void dispose() { for(Sound s:sounds.values())s.dispose();sounds.clear();voices.clear(); }
}
